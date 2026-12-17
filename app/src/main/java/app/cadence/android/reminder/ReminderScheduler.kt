package app.cadence.android.reminder

import android.Manifest
import android.annotation.SuppressLint
import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.graphics.drawable.Icon
import android.os.Build
import android.util.Log
import androidx.annotation.RequiresApi
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import app.cadence.android.R
import app.cadence.android.data.local.db.ScheduleDatabase
import app.cadence.android.data.local.prefs.UserPreferencesDataStore
import app.cadence.android.widget.WidgetDeepLinks
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.flow.first
import java.time.Duration
import java.time.Instant
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter

@EntryPoint
@InstallIn(SingletonComponent::class)
interface ReminderEntryPoint {
    fun database(): ScheduleDatabase
    fun prefsDataStore(): UserPreferencesDataStore
    fun reminderFinder(): NextClassReminderFinder
}

data class ClassNotificationPayload(
    val scheduleId: Long,
    val courseId: Long,
    val nodeId: Long,
    val courseName: String,
    val room: String,
    val teacher: String,
    val startTimeText: String,
    val endTimeText: String = "",
    val classStartMillis: Long = 0L,
    val classEndMillis: Long = 0L,
    val startNode: Int = 1,
    val endNode: Int = 2,
    val colorHex: String = "",
    val subSlots: List<ClassSubSlot> = emptyList(),
    val phase: LiveUpdatePhase = LiveUpdatePhase.PRE_CLASS,
)

enum class LiveUpdatePhase {
    PRE_CLASS,
    IN_CLASS,
}

data class LiveUpdateSendResult(
    val posted: Boolean,
    val supportedOnOs: Boolean,
    val canPostPromoted: Boolean,
    val hasPromotableCharacteristics: Boolean,
)

/**
 * 流体云实况上课提醒调度器（省电零轮询接力）：
 * - 永远只通过 [AlarmManager] 注册下一节即将上课的**单次**闹钟；
 * - Android 12+ 自动检查 `canScheduleExactAlarms()`，无权限时优雅降级为 `setAndAllowWhileIdle`；
 * - Android 13+ 发送通知前检查 `POST_NOTIFICATIONS` 权限；
 * - Android 16+ (API 36) 走原生 Live Updates (`ProgressStyle` + `Promoted Ongoing`) 流体云胶囊，
 *   Android 15 及以下自动降级为带进度条的实况持续通知；
 * - 复用开课整点/连堂小节/紧邻交棒边界实现单槽位零轮询接力与下课自动收回。
 */
object ReminderScheduler {

    const val CHANNEL_ID_LIVE_UPDATE = "linen_class_live_updates"

    private const val REQUEST_CODE_NEXT_ALARM = 61001
    private const val REQUEST_CODE_LIVE_PULSE = 61002
    private const val REQUEST_CODE_LIVE_DISMISS = 61003
    const val NOTIFICATION_ID_LIVE_UPDATE = 61900
    private const val NOTIFICATION_ID_TEST_LIVE_UPDATE = 61998
    private const val TAG = "CadenceReminder"

    /** 用户手动划掉/移除流体云时由通知 deleteIntent 触发，用于在活跃课程期内静默恢复 */
    const val ACTION_LIVE_UPDATE_DISMISSED = "app.cadence.android.action.LIVE_UPDATE_DISMISSED"

    /** 最近一次构建的实况通知：供前台哨兵 startForeground 复用同一个通知槽位 */
    @Volatile
    private var lastLiveUpdateNotification: Notification? = null

    internal fun currentLiveUpdateNotification(): Notification? = lastLiveUpdateNotification

    /** 课中离散进度脉冲步长（分钟），网格锚定 classStart */
    const val LIVE_PULSE_STEP_MINUTES = 5L

    private const val PREFS_LIVE_GUARD = "cadence_live_guard"
    private const val KEY_GUARD_ACTIVE = "guard_active"
    private const val KEY_GUARD_UNTIL = "guard_until"

    /** 静默恢复/脉冲专用通知分组：借用 GROUP_ALERT_SUMMARY 抑制横幅与声音（平台 Builder 无 setSilent） */
    private const val SILENT_LIVE_UPDATE_GROUP = "cadence_silent_live_update"

    const val EXTRA_LIVE_PULSE = "extra_live_pulse"

    /** App 前台标志：仅前台期间允许启动任务划掉哨兵（后台静默弹出绝不启动） */
    @Volatile
    var isAppInForeground: Boolean = false
        private set

    fun setAppInForeground(context: Context, foreground: Boolean) {
        isAppInForeground = foreground
        if (foreground) {
            LiveReminderTaskGuardService.startIfNeeded(context.applicationContext)
        }
    }

    /**
     * 进程内相位去重：同一节课的同一相位只自动投递一次。
     * 刻意不落盘——ColorOS 等系统把「从最近任务划掉」当成 force-stop，
     * 会连带清空通知；进程重建后该键自然失效，重新打开 App 才能补回实况胶囊。
     */
    @Volatile
    private var lastPostedPhaseKey: String? = null

    const val EXTRA_SCHEDULE_ID = "extra_schedule_id"
    const val EXTRA_COURSE_ID = "extra_course_id"
    const val EXTRA_NODE_ID = "extra_node_id"
    const val EXTRA_COURSE_NAME = "extra_course_name"
    const val EXTRA_ROOM = "extra_room"
    const val EXTRA_TEACHER = "extra_teacher"
    const val EXTRA_START_TIME = "extra_start_time"
    const val EXTRA_END_TIME = "extra_end_time"
    const val EXTRA_CLASS_START_MILLIS = "extra_class_start_millis"
    const val EXTRA_CLASS_END_MILLIS = "extra_class_end_millis"
    const val EXTRA_START_NODE = "extra_start_node"
    const val EXTRA_END_NODE = "extra_end_node"
    const val EXTRA_COLOR_HEX = "extra_color_hex"
    const val EXTRA_SUB_SLOTS = "extra_sub_slots"

    fun ensureNotificationChannel(context: Context) {
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (manager.getNotificationChannel(CHANNEL_ID_LIVE_UPDATE) == null) {
            val liveChannel = NotificationChannel(
                CHANNEL_ID_LIVE_UPDATE,
                "上课流体云提醒",
                NotificationManager.IMPORTANCE_HIGH,
            ).apply {
                description = "课前与上课中的状态栏流体云胶囊与实况进度通知"
                enableVibration(true)
            }
            manager.createNotificationChannel(liveChannel)
        }
    }

    fun isLiveUpdateSupported(): Boolean = Build.VERSION.SDK_INT >= Build.VERSION_CODES.BAKLAVA

    fun canPostPromotedNotifications(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.BAKLAVA) return false
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        return runCatching { manager.canPostPromotedNotifications() }.getOrDefault(false)
    }

    fun hasNotificationPermission(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
                PackageManager.PERMISSION_GRANTED
        } else {
            NotificationManagerCompat.from(context).areNotificationsEnabled()
        }
    }

    fun canScheduleExactAlarms(context: Context): Boolean {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            alarmManager.canScheduleExactAlarms()
        } else {
            true
        }
    }

    suspend fun previewNextReminder(context: Context): UpcomingClassReminder? {
        val ep = EntryPointAccessors.fromApplication(context.applicationContext, ReminderEntryPoint::class.java)
        val db = ep.database()
        val prefs = ep.prefsDataStore().preferencesFlow.first()
        val schedule = prefs.activeScheduleId?.let { db.scheduleTableDao().getById(it) }
            ?: db.scheduleTableDao().getFirst()
            ?: return null
        val courses = db.courseDao().getCoursesWithNodes(schedule.id)
        val swaps = db.scheduleSwapDao().getBySchedule(schedule.id)
        val slots = db.timeTableTemplateDao().getByIdWithSlots(schedule.timeTableTemplateId)?.sortedSlots.orEmpty()
        return ep.reminderFinder().findNextReminder(schedule, courses, swaps, slots)
    }

    suspend fun scheduleNext(context: Context) {
        val appContext = context.applicationContext
        ensureNotificationChannel(appContext)
        cancelScheduled(appContext)

        val ep = EntryPointAccessors.fromApplication(appContext, ReminderEntryPoint::class.java)
        val db = ep.database()
        val prefs = ep.prefsDataStore().preferencesFlow.first()
        val schedule = prefs.activeScheduleId?.let { db.scheduleTableDao().getById(it) }
            ?: db.scheduleTableDao().getFirst()
            ?: return

        if (!schedule.reminderEnabled) {
            cancelLiveUpdate(appContext)
            return
        }

        val courses = db.courseDao().getCoursesWithNodes(schedule.id)
        val swaps = db.scheduleSwapDao().getBySchedule(schedule.id)
        val slots = db.timeTableTemplateDao().getByIdWithSlots(schedule.timeTableTemplateId)?.sortedSlots.orEmpty()
        val next = ep.reminderFinder().findNextReminder(schedule, courses, swaps, slots) ?: return

        val triggerMillis = next.triggerDateTime
            .atZone(ZoneId.systemDefault())
            .toInstant()
            .toEpochMilli()
        val classStartMillis = next.classStartDateTime
            .atZone(ZoneId.systemDefault())
            .toInstant()
            .toEpochMilli()
        val classEndMillis = next.classEndDateTime
            .atZone(ZoneId.systemDefault())
            .toInstant()
            .toEpochMilli()

        val intent = Intent(appContext, ClassReminderReceiver::class.java).apply {
            putExtra(EXTRA_SCHEDULE_ID, next.scheduleId)
            putExtra(EXTRA_COURSE_ID, next.courseId)
            putExtra(EXTRA_NODE_ID, next.nodeId)
            putExtra(EXTRA_COURSE_NAME, next.courseName)
            putExtra(EXTRA_ROOM, next.room)
            putExtra(EXTRA_TEACHER, next.teacher)
            putExtra(EXTRA_START_TIME, next.startTimeText)
            putExtra(EXTRA_END_TIME, next.endTimeText)
            putExtra(EXTRA_CLASS_START_MILLIS, classStartMillis)
            putExtra(EXTRA_CLASS_END_MILLIS, classEndMillis)
            putExtra(EXTRA_START_NODE, next.startNode)
            putExtra(EXTRA_END_NODE, next.endNode)
            putExtra(EXTRA_COLOR_HEX, next.colorHex)
            putExtra(EXTRA_SUB_SLOTS, LiveUpdateFormatter.encodeSubSlots(next.subSlots))
        }
        val pending = PendingIntent.getBroadcast(
            appContext,
            REQUEST_CODE_NEXT_ALARM,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val alarmManager = appContext.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        if (canScheduleExactAlarms(appContext)) {
            // 优先用 AlarmClock 语义排程：ColorOS 等厂商会把 setExactAndAllowWhileIdle
            // 批处理成 1 小时窗口，而闹钟类闹钟不会被省电策略放宽，能保证课前准点触发。
            val showIntent = PendingIntent.getActivity(
                appContext,
                REQUEST_CODE_NEXT_ALARM,
                WidgetDeepLinks.buildCourseIntent(
                    context = appContext,
                    scheduleId = next.scheduleId,
                    courseId = next.courseId,
                    nodeId = next.nodeId,
                    date = next.classStartDateTime.toLocalDate(),
                ),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            val scheduledAsAlarmClock = runCatching {
                alarmManager.setAlarmClock(
                    AlarmManager.AlarmClockInfo(triggerMillis, showIntent),
                    pending,
                )
                true
            }.getOrDefault(false)
            if (!scheduledAsAlarmClock) {
                runCatching {
                    alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerMillis, pending)
                }.onFailure { error ->
                    Log.w(TAG, "Exact alarm rejected, downgrading to inexact", error)
                    alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerMillis, pending)
                }
            }
        } else {
            Log.w(TAG, "Exact alarm permission missing, scheduling inexact reminder")
            alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerMillis, pending)
        }
    }

    fun cancelScheduled(context: Context) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val intent = Intent(context.applicationContext, ClassReminderReceiver::class.java)
        val pending = PendingIntent.getBroadcast(
            context.applicationContext,
            REQUEST_CODE_NEXT_ALARM,
            intent,
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE,
        )
        if (pending != null) {
            alarmManager.cancel(pending)
            pending.cancel()
        }
    }

    fun cancelLiveUpdate(context: Context) {
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        manager.cancel(NOTIFICATION_ID_LIVE_UPDATE)
        lastLiveUpdateNotification = null
        clearGuardSnapshot(context)
        cancelLivePulse(context)
        LiveReminderTaskGuardService.stopIfIdle(context)
    }

    // ===== 任务划掉哨兵 / 离散脉冲状态 =====

    /** 当前是否存在活跃流体云（供哨兵在 onTaskRemoved 毫秒级判断） */
    fun hasActiveLiveWindow(context: Context): Boolean {
        if (!hasNotificationPermission(context)) return false
        val prefs = context.getSharedPreferences(PREFS_LIVE_GUARD, Context.MODE_PRIVATE)
        return LiveUpdatePulsePlanner.isLiveWindowActive(
            active = prefs.getBoolean(KEY_GUARD_ACTIVE, false),
            activeUntilMillis = prefs.getLong(KEY_GUARD_UNTIL, 0L),
            nowMillis = System.currentTimeMillis(),
        )
    }

    private fun writeGuardSnapshot(context: Context, activeUntilMillis: Long) {
        context.getSharedPreferences(PREFS_LIVE_GUARD, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_GUARD_ACTIVE, true)
            .putLong(KEY_GUARD_UNTIL, activeUntilMillis)
            .apply()
    }

    private fun clearGuardSnapshot(context: Context) {
        context.getSharedPreferences(PREFS_LIVE_GUARD, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_GUARD_ACTIVE, false)
            .putLong(KEY_GUARD_UNTIL, 0L)
            .apply()
    }

    internal fun isLiveUpdateShowing(context: Context): Boolean = runCatching {
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        manager.activeNotifications.any { it.id == NOTIFICATION_ID_LIVE_UPDATE }
    }.getOrDefault(false)

    /**
     * 课中离散脉冲链（requestCode 61002）：
     * - 若流体云仍在状态栏则仅刷新进度；若已被用户划掉/系统清理则静默补发恢复；
     * - 使用 [AlarmManager.setExactAndAllowWhileIdle]，**不使用 setAlarmClock**，避免状态栏闹钟图标闪烁。
     */
    suspend fun scheduleLivePulseNext(context: Context, requireVisible: Boolean = true) {
        val appContext = context.applicationContext
        if (requireVisible && !isLiveUpdateShowing(appContext)) {
            cancelLivePulse(appContext)
            return
        }
        val ep = EntryPointAccessors.fromApplication(appContext, ReminderEntryPoint::class.java)
        val db = ep.database()
        val prefs = ep.prefsDataStore().preferencesFlow.first()
        val schedule = prefs.activeScheduleId?.let { db.scheduleTableDao().getById(it) }
            ?: db.scheduleTableDao().getFirst()
        if (schedule == null || !schedule.reminderEnabled) {
            cancelLivePulse(appContext)
            return
        }
        val courses = db.courseDao().getCoursesWithNodes(schedule.id)
        val swaps = db.scheduleSwapDao().getBySchedule(schedule.id)
        val slots = db.timeTableTemplateDao().getByIdWithSlots(schedule.timeTableTemplateId)?.sortedSlots.orEmpty()
        val now = LocalDateTime.now()
        val todayReminders = ep.reminderFinder().getDayClassReminders(
            schedule = schedule,
            courses = courses,
            swaps = swaps,
            timeSlots = slots,
            targetDate = now.toLocalDate(),
            zoneId = ZoneId.systemDefault(),
        )
        val plan = LiveUpdatePulsePlanner.plan(
            todayCourses = todayReminders,
            now = now,
            pulseStepMinutes = LIVE_PULSE_STEP_MINUTES,
        )
        val nextPulse = plan.nextPulseAt
        if (nextPulse == null) {
            cancelLivePulse(appContext)
            return
        }
        val triggerMillis = nextPulse.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
        val intent = Intent(appContext, ClassReminderReceiver::class.java).apply {
            putExtra(EXTRA_LIVE_PULSE, true)
        }
        val pending = PendingIntent.getBroadcast(
            appContext,
            REQUEST_CODE_LIVE_PULSE,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        scheduleExactNoAlarmClock(appContext, triggerMillis, pending)
    }

    fun cancelLivePulse(context: Context) {
        cancelPendingIntent(context, REQUEST_CODE_LIVE_PULSE, ClassReminderReceiver::class.java)
    }

    private fun cancelPendingIntent(context: Context, requestCode: Int, receiver: Class<*>) {
        val appContext = context.applicationContext
        val alarmManager = appContext.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val intent = Intent(appContext, receiver)
        val pending = PendingIntent.getBroadcast(
            appContext,
            requestCode,
            intent,
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE,
        ) ?: return
        alarmManager.cancel(pending)
        pending.cancel()
    }

    /** 5 分钟离散进度脉冲：RTC_WAKEUP 精确闹钟；绝不使用 setAlarmClock（避免状态栏闹钟图标） */
    private fun scheduleExactNoAlarmClock(context: Context, triggerMillis: Long, pending: PendingIntent) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        // ColorOS 会把 setExactAndAllowWhileIdle 批成带窗口的闹钟（实测 window 数分钟）；
        // 划掉恢复必须亚秒级，这里直接尝试不带 AllowWhileIdle 的 setExact（仍不触发闹钟图标），
        // 无权限/被拒时再安全降级，绝不抛 SecurityException。
        val exactScheduled = runCatching {
            alarmManager.setExact(AlarmManager.RTC_WAKEUP, triggerMillis, pending)
            true
        }.getOrDefault(false)
        if (!exactScheduled) {
            Log.w(TAG, "Exact pulse/restore rejected, downgrading to inexact")
            runCatching {
                alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerMillis, pending)
            }
        }
    }

    /**
     * 自愈补发的去重键：同一节课的同一相位（即将上课 / 上课中）只认一个键。
     * 任何一次投递（闹钟、边界 tick、补发）都会记录该键；键随进程销毁而失效。
     */
    private fun catchUpKey(reminder: UpcomingClassReminder, phase: LiveUpdatePhase): String {
        val startMillis = reminder.classStartDateTime
            .atZone(ZoneId.systemDefault())
            .toInstant()
            .toEpochMilli()
        return "${reminder.courseId}:${reminder.nodeId}:$startMillis:${phase.name}"
    }

    private fun hasPostedPhase(key: String): Boolean = lastPostedPhaseKey == key

    private fun markPhasePosted(key: String) {
        lastPostedPhaseKey = key
    }

    /**
     * 统一同步流体云实况通知状态机（复用开课/小节/交棒/结课整点边界唤醒或课前闹钟触发）：
     * - 通过 [LiveUpdateStateMachine] 裁决当前应展示「即将上课」「正在上课」还是「收回」；
     * - 所有实况通知复用单一固定槽位 [NOTIFICATION_ID_LIVE_UPDATE]，杜绝紧邻课程并存或旧课残留。
     */
    suspend fun syncInProgressLiveUpdateIfNeeded(
        context: Context,
        forceFromAlarm: Boolean = false,
        allowCatchUp: Boolean = false,
        forceRestore: Boolean = false,
        pulseOnly: Boolean = false,
    ): Boolean {
        val appContext = context.applicationContext
        if (!hasNotificationPermission(appContext)) return false
        if (forceRestore) {
            // 任务划掉恢复：必须显式清空进程内相位去重，确保即使进程存活也能 100% 补发
            lastPostedPhaseKey = null
            Log.i(TAG, "sync live update forced restore")
        }

        val ep = EntryPointAccessors.fromApplication(appContext, ReminderEntryPoint::class.java)
        val prefs = ep.prefsDataStore().preferencesFlow.first()
        val db = ep.database()
        val schedule = prefs.activeScheduleId?.let { db.scheduleTableDao().getById(it) }
            ?: db.scheduleTableDao().getFirst()
            ?: run {
                cancelLiveUpdate(appContext)
                return false
            }
        if (!schedule.reminderEnabled) {
            cancelLiveUpdate(appContext)
            return false
        }

        val courses = db.courseDao().getCoursesWithNodes(schedule.id)
        val swaps = db.scheduleSwapDao().getBySchedule(schedule.id)
        val slots = db.timeTableTemplateDao().getByIdWithSlots(schedule.timeTableTemplateId)?.sortedSlots.orEmpty()
        val now = LocalDateTime.now()
        val zoneId = ZoneId.systemDefault()
        val todayReminders = ep.reminderFinder().getDayClassReminders(
            schedule = schedule,
            courses = courses,
            swaps = swaps,
            timeSlots = slots,
            targetDate = now.toLocalDate(),
            zoneId = zoneId,
        )

        val decision = LiveUpdateStateMachine.resolve(
            todayCourses = todayReminders,
            now = now,
        )
        when (decision) {
            LiveUpdateDecision.Dismiss -> {
                cancelLiveUpdate(appContext)
                return false
            }

            is LiveUpdateDecision.Show -> {
                val reminder = decision.reminder
                val phaseKey = catchUpKey(reminder, decision.phase)
                val manager = appContext.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
                val alreadyShowing = runCatching {
                    manager.activeNotifications.any { it.id == NOTIFICATION_ID_LIVE_UPDATE }
                }.getOrDefault(false)

                // 5 分钟脉冲：通知仍在状态栏则刷新进度；若被划掉/清理则静默补发恢复（deleteIntent 未达时的兜底）
                if (pulseOnly && !alreadyShowing) {
                    Log.i(TAG, "live update missing on pulse, restoring silently")
                    lastPostedPhaseKey = null
                }

                if (!forceFromAlarm && !forceRestore && !pulseOnly && !alreadyShowing) {
                    // 该相位已经投递过、只是被用户划掉：边界 tick / 打开 App 都不再重弹，
                    // 直到进入下一节课或下一相位（键会变化）。
                    if (hasPostedPhase(phaseKey)) return true

                    val allowFreshPost = when (decision.phase) {
                        LiveUpdatePhase.IN_CLASS -> {
                            Duration.between(reminder.classStartDateTime, now).toMinutes() in 0L..5L
                        }

                        LiveUpdatePhase.PRE_CLASS -> {
                            val nearTrigger = Duration.between(reminder.triggerDateTime, now).toMinutes() in 0L..5L
                            val nearHandoff = LiveUpdateStateMachine.computeHandoffBoundaries(todayReminders).any {
                                Duration.between(it, now).toMinutes() in 0L..5L
                            }
                            nearTrigger || nearHandoff
                        }
                    }
                    if (!allowFreshPost) {
                        // 进程启动 / 回到前台的自愈补发（allowCatchUp）：
                        // 课前窗口内或正在上课中都允许补一次，兜住闹钟被覆盖安装、强制停止或
                        // 厂商冻结导致的静默漏提醒。
                        val allowCatchUpPost = allowCatchUp &&
                            (decision.phase == LiveUpdatePhase.IN_CLASS ||
                                now.isBefore(reminder.classStartDateTime))
                        if (!allowCatchUpPost) return true
                    }
                }

                val classStartMillis = reminder.classStartDateTime.atZone(zoneId).toInstant().toEpochMilli()
                val classEndMillis = decision.effectiveTimeoutEnd.atZone(zoneId).toInstant().toEpochMilli()

                markPhasePosted(phaseKey)
                showClassNotification(
                    context = appContext,
                    payload = ClassNotificationPayload(
                        scheduleId = reminder.scheduleId,
                        courseId = reminder.courseId,
                        nodeId = reminder.nodeId,
                        courseName = reminder.courseName,
                        room = reminder.room,
                        teacher = reminder.teacher,
                        startTimeText = reminder.startTimeText,
                        endTimeText = reminder.endTimeText,
                        classStartMillis = classStartMillis,
                        classEndMillis = classEndMillis,
                        startNode = reminder.startNode,
                        endNode = reminder.endNode,
                        colorHex = reminder.colorHex,
                        subSlots = reminder.subSlots,
                        phase = decision.phase,
                    ),
                    silent = forceRestore || pulseOnly,
                )
                // 投递成功后统一重排下一跳脉冲（课前 -> 开课；课中 -> 下一个 5 分钟网格）
                scheduleLivePulseNext(appContext, requireVisible = false)
                return true
            }
        }
    }

    fun showClassNotification(
        context: Context,
        payload: ClassNotificationPayload,
        silent: Boolean = false,
    ) {
        if (!hasNotificationPermission(context)) return
        ensureNotificationChannel(context)

        val notificationId = NOTIFICATION_ID_LIVE_UPDATE
        val detailIntent = WidgetDeepLinks.buildCourseIntent(
            context = context,
            scheduleId = payload.scheduleId,
            courseId = payload.courseId,
            nodeId = payload.nodeId,
            date = if (payload.classStartMillis > 0L) {
                Instant.ofEpochMilli(payload.classStartMillis)
                    .atZone(ZoneId.systemDefault())
                    .toLocalDate()
            } else {
                null
            },
        )
        val contentPending = PendingIntent.getActivity(
            context,
            notificationId,
            detailIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val nowMs = System.currentTimeMillis()
        val effectiveEndMs = when {
            payload.classEndMillis > nowMs -> payload.classEndMillis
            payload.classStartMillis > nowMs -> payload.classStartMillis + 90 * 60_000L
            else -> nowMs + 45 * 60_000L
        }
        val timeoutMs = (effectiveEndMs - nowMs).coerceAtLeast(60_000L)
        // 原生倒计时：仅当目标时刻确实在未来时启用，避免临界点出现负倒计时
        val countdownTargetMs = when (payload.phase) {
            LiveUpdatePhase.PRE_CLASS -> payload.classStartMillis
            LiveUpdatePhase.IN_CLASS -> effectiveEndMs
        }.takeIf { it > nowMs }
        val progressSpec = LiveUpdateFormatter.buildProgressBarSpec(
            phase = payload.phase,
            nowMs = nowMs,
            classStartMillis = payload.classStartMillis,
            classEndMillis = effectiveEndMs,
            subSlots = payload.subSlots,
        )

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.BAKLAVA) {
            val notification = buildLiveUpdateNotificationApi36(
                context = context,
                payload = payload,
                progressSpec = progressSpec,
                timeoutMs = timeoutMs,
                contentPending = contentPending,
                silent = silent,
                countdownTargetMs = countdownTargetMs,
            )
            val posted = runCatching {
                val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
                manager.notify(notificationId, notification)
            }.isSuccess
            if (posted) onLiveUpdatePosted(context, effectiveEndMs, notification)
            return
        }

        // Android 15 及以下优雅降级为带进度条的持续实况通知
        val copy = LiveUpdateFormatter.buildLiveUpdateCopy(
            courseName = payload.courseName,
            room = payload.room,
            teacher = payload.teacher,
            startTimeText = payload.startTimeText,
            endTimeText = payload.endTimeText,
            phase = payload.phase,
        )
        val fallbackBuilder = NotificationCompat.Builder(context, CHANNEL_ID_LIVE_UPDATE)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setLargeIcon(buildPeriodBadgeBitmap(payload.startNode, payload.endNode, payload.colorHex, payload.phase))
            .setContentTitle(copy.title)
            .setContentText(copy.secondLine)
            .setProgress(100, progressSpec.progress, false)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setAutoCancel(false)
            .setTimeoutAfter(timeoutMs)
            .setContentIntent(contentPending)
            .setDeleteIntent(buildLiveDismissRestorePending(context))
            .setSilent(silent)
        if (countdownTargetMs != null) {
            fallbackBuilder
                .setWhen(countdownTargetMs)
                .setShowWhen(true)
                .setUsesChronometer(true)
                .setChronometerCountDown(true)
        } else {
            fallbackBuilder.setShowWhen(false)
        }
        if (copy.thirdLine.isNotBlank()) {
            fallbackBuilder.setSubText(copy.thirdLine)
        }

        val notification = fallbackBuilder.build()
        val posted = runCatching {
            NotificationManagerCompat.from(context).notify(notificationId, notification)
        }.isSuccess
        if (posted) onLiveUpdatePosted(context, effectiveEndMs, notification)
    }

    private fun buildLiveDismissRestorePending(context: Context): PendingIntent {
        val appContext = context.applicationContext
        val intent = Intent(appContext, ClassReminderReceiver::class.java).apply {
            action = ACTION_LIVE_UPDATE_DISMISSED
        }
        return PendingIntent.getBroadcast(
            appContext,
            REQUEST_CODE_LIVE_DISMISS,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    /** 投递成功后的统一收尾：缓存通知实体 + 写快照 + 启动前台哨兵 */
    private fun onLiveUpdatePosted(context: Context, activeUntilMillis: Long, notification: Notification) {
        lastLiveUpdateNotification = notification
        writeGuardSnapshot(context, activeUntilMillis)
        Log.i(TAG, "live update posted until=$activeUntilMillis foreground=$isAppInForeground")
        LiveReminderTaskGuardService.startIfNeeded(context, requireShowing = false)
    }

    @RequiresApi(Build.VERSION_CODES.BAKLAVA)
    @SuppressLint("NewApi")
    private fun buildLiveUpdateNotificationApi36(
        context: Context,
        payload: ClassNotificationPayload,
        progressSpec: ProgressBarSpec,
        timeoutMs: Long,
        contentPending: PendingIntent,
        silent: Boolean,
        countdownTargetMs: Long?,
    ): Notification {
        val phase = payload.phase
        val accentColor = LiveUpdateFormatter.parseHexColorOrNull(payload.colorHex)
            ?: LiveUpdateFormatter.COBALT_DEFAULT_COLOR
        val prepSegmentColor = LiveUpdateFormatter.resolvePreClassSegmentColorInt(accentColor, phase)
        val pointColor = when (phase) {
            LiveUpdatePhase.PRE_CLASS -> LiveUpdateFormatter.POINT_PRE_CLASS_COLOR
            LiveUpdatePhase.IN_CLASS -> LiveUpdateFormatter.POINT_PASSED_COLOR
        }

        val copy = LiveUpdateFormatter.buildLiveUpdateCopy(
            courseName = payload.courseName,
            room = payload.room,
            teacher = payload.teacher,
            startTimeText = payload.startTimeText,
            endTimeText = payload.endTimeText,
            phase = phase,
        )
        val trackerBitmap = when (phase) {
            LiveUpdatePhase.PRE_CLASS -> buildBellTrackerBitmap()
            LiveUpdatePhase.IN_CLASS -> buildBookTrackerBitmap()
        }

        val progressStyle = Notification.ProgressStyle()
            .setStyledByProgress(true)
            .apply {
                for (segment in progressSpec.segments) {
                    val segColor = when (segment.kind) {
                        ProgressSegmentKind.PRE_CLASS -> prepSegmentColor
                        ProgressSegmentKind.IN_CLASS -> accentColor
                        ProgressSegmentKind.BREAK -> LiveUpdateFormatter.BREAK_SEGMENT_COLOR
                    }
                    addProgressSegment(
                        Notification.ProgressStyle.Segment(segment.length).setColor(segColor),
                    )
                }
            }
            .addProgressPoint(
                Notification.ProgressStyle.Point(progressSpec.transitionPointPosition).setColor(pointColor),
            )
            .setProgress(progressSpec.progress.coerceIn(0, 100))
            .setProgressTrackerIcon(Icon.createWithBitmap(trackerBitmap))

        val builder = Notification.Builder(context, CHANNEL_ID_LIVE_UPDATE)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setLargeIcon(buildPeriodBadgeBitmap(payload.startNode, payload.endNode, payload.colorHex, phase))
            .setContentTitle(copy.title)
            .setContentText(copy.secondLine)
            .setStyle(progressStyle)
            .setCategory(Notification.CATEGORY_REMINDER)
            .setOngoing(true)
            .setRequestPromotedOngoing(true)
            .setShortCriticalText(copy.capsuleText)
            .setOnlyAlertOnce(true)
            .setAutoCancel(false)
            .setTimeoutAfter(timeoutMs)
            .setContentIntent(contentPending)
            .setDeleteIntent(buildLiveDismissRestorePending(context))

        // 平台 Builder 无 setSilent：按 NotificationCompat 的等价做法静音（无声/无振动/无横幅）。
        // 恢复与 5 分钟脉冲必须绝对静默，只有首次课前提醒允许正常提示。
        if (silent) {
            builder
                .setSound(null)
                .setVibrate(null)
                .setDefaults(0)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                builder.setGroup(SILENT_LIVE_UPDATE_GROUP)
                builder.setGroupAlertBehavior(Notification.GROUP_ALERT_SUMMARY)
            }
        }

        // 原生倒计时（system_server/SystemUI 渲染，零进程内定时器）；仅未来时刻启用，杜绝负倒计时
        if (countdownTargetMs != null) {
            builder
                .setWhen(countdownTargetMs)
                .setShowWhen(true)
                .setUsesChronometer(true)
                .setChronometerCountDown(true)
        } else {
            builder.setShowWhen(false)
        }

        if (copy.thirdLine.isNotBlank()) {
            builder.setSubText(copy.thirdLine)
        }
        return builder.build()
    }

    private fun blendWithWhite(color: Int, whiteRatio: Float): Int {
        val ratio = whiteRatio.coerceIn(0f, 1f)
        val r = (Color.red(color) * (1f - ratio) + 255f * ratio).toInt().coerceIn(0, 255)
        val g = (Color.green(color) * (1f - ratio) + 255f * ratio).toInt().coerceIn(0, 255)
        val b = (Color.blue(color) * (1f - ratio) + 255f * ratio).toInt().coerceIn(0, 255)
        return Color.rgb(r, g, b)
    }

    private fun blendWithBlack(color: Int, blackRatio: Float): Int {
        val ratio = blackRatio.coerceIn(0f, 1f)
        val r = (Color.red(color) * (1f - ratio)).toInt().coerceIn(0, 255)
        val g = (Color.green(color) * (1f - ratio)).toInt().coerceIn(0, 255)
        val b = (Color.blue(color) * (1f - ratio)).toInt().coerceIn(0, 255)
        return Color.rgb(r, g, b)
    }

    /**
     * 绘制 96×96 课程主题色微渐变圆角「节次徽标」（LargeIcon）：
     * - 优先复用课程主题色；若无独立配色，课前态回退暖琥珀橙、课中态回退钴蓝；
     * - 使用 [Paint.getTextBounds] 测量真实字形墨迹包围盒，消除 ascent/descent 虚空，确保视觉垂直居中。
     */
    private fun buildPeriodBadgeBitmap(
        startNode: Int,
        endNode: Int,
        colorHex: String,
        phase: LiveUpdatePhase,
    ): Bitmap {
        val size = 96
        val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val baseColor = LiveUpdateFormatter.resolveBadgeBaseColorInt(colorHex, phase)
        val topColor = blendWithWhite(baseColor, 0.20f)
        val bottomColor = blendWithBlack(baseColor, 0.10f)

        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f, 0f, 0f, size.toFloat(),
                topColor,
                bottomColor,
                Shader.TileMode.CLAMP,
            )
            style = Paint.Style.FILL
        }
        canvas.drawRoundRect(RectF(2f, 2f, size - 2f, size - 2f), 24f, 24f, bgPaint)

        val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0x33FFFFFF
            style = Paint.Style.STROKE
            strokeWidth = 2f
        }
        canvas.drawRoundRect(RectF(3f, 3f, size - 3f, size - 3f), 23f, 23f, strokePaint)

        val periodDigits = if (startNode == endNode) "$startNode" else "$startNode-$endNode"
        val numberSize = when {
            periodDigits.length <= 2 -> 38f
            periodDigits.length == 3 -> 34f
            periodDigits.length == 4 -> 29f
            else -> 24f
        }
        val numPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = numberSize
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
            letterSpacing = if (periodDigits.length >= 4) -0.04f else 0f
        }
        val unitPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xCCFFFFFF.toInt()
            textSize = 18f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }

        val numBounds = Rect()
        numPaint.getTextBounds(periodDigits, 0, periodDigits.length, numBounds)
        val unitBounds = Rect()
        unitPaint.getTextBounds("节", 0, 1, unitBounds)

        val numInkH = numBounds.height().toFloat()
        val unitInkH = unitBounds.height().toFloat()
        val gap = 8f
        val totalInkH = numInkH + gap + unitInkH
        val blockTop = (size - totalInkH) / 2f

        val numBaseline = blockTop - numBounds.top
        val unitBaseline = blockTop + numInkH + gap - unitBounds.top
        canvas.drawText(periodDigits, size / 2f, numBaseline, numPaint)
        canvas.drawText("节", size / 2f, unitBaseline, unitPaint)

        return bitmap
    }

    /** 游标画布顶部内边距：整体下移，使图标重心与进度条中轴对齐。 */
    private const val TRACKER_TOP_INSET = 5f

    /** 课前态进度条游标：极简白色铃铛矢量图标。 */
    private fun buildBellTrackerBitmap(): Bitmap {
        val size = 64
        val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.translate(0f, TRACKER_TOP_INSET)

        val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            style = Paint.Style.FILL
            setShadowLayer(3f, 0f, 1f, 0x66000000)
        }
        canvas.drawCircle(32f, 13.5f, 3.2f, fillPaint)
        val bellPath = Path().apply {
            moveTo(32f, 15.5f)
            cubicTo(22.5f, 15.5f, 18.5f, 22.5f, 18.5f, 32f)
            lineTo(18.5f, 39.5f)
            lineTo(14f, 44.5f)
            quadTo(13.2f, 46.5f, 15.5f, 46.5f)
            lineTo(48.5f, 46.5f)
            quadTo(50.8f, 46.5f, 50f, 44.5f)
            lineTo(45.5f, 39.5f)
            lineTo(45.5f, 32f)
            cubicTo(45.5f, 22.5f, 41.5f, 15.5f, 32f, 15.5f)
            close()
        }
        canvas.drawPath(bellPath, fillPaint)
        canvas.drawArc(RectF(26.5f, 46.5f, 37.5f, 54.5f), 0f, 180f, true, fillPaint)

        return bitmap
    }

    /** 课中态进度条游标：极简白色展开书本矢量图标。 */
    private fun buildBookTrackerBitmap(): Bitmap {
        val size = 64
        val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.translate(0f, TRACKER_TOP_INSET)

        val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            style = Paint.Style.FILL
            setShadowLayer(3f, 0f, 1f, 0x66000000)
        }
        val leftPage = Path().apply {
            moveTo(30.2f, 21f)
            cubicTo(25f, 17.5f, 17f, 17f, 12f, 18.5f)
            lineTo(12f, 44.5f)
            cubicTo(17f, 43f, 25f, 43.8f, 30.2f, 47.2f)
            close()
        }
        val rightPage = Path().apply {
            moveTo(33.8f, 21f)
            cubicTo(39f, 17.5f, 47f, 17f, 52f, 18.5f)
            lineTo(52f, 44.5f)
            cubicTo(47f, 43f, 39f, 43.8f, 33.8f, 47.2f)
            close()
        }
        canvas.drawPath(leftPage, fillPaint)
        canvas.drawPath(rightPage, fillPaint)

        return bitmap
    }

    fun sendTestLiveUpdateNotification(
        context: Context,
        scheduleId: Long,
        upcoming: UpcomingClassReminder?,
        phase: LiveUpdatePhase = LiveUpdatePhase.PRE_CLASS,
    ): LiveUpdateSendResult {
        if (!hasNotificationPermission(context)) {
            return LiveUpdateSendResult(
                posted = false,
                supportedOnOs = isLiveUpdateSupported(),
                canPostPromoted = false,
                hasPromotableCharacteristics = false,
            )
        }
        ensureNotificationChannel(context)

        val zoneId = ZoneId.systemDefault()
        val nowMs = System.currentTimeMillis()
        val courseName = upcoming?.courseName ?: "人工智能导论"
        val room = upcoming?.room?.takeIf { it.isNotBlank() } ?: "东校区第一教学楼A217"
        val teacher = upcoming?.teacher.orEmpty()
        val startNode = upcoming?.startNode ?: 1
        val endNode = upcoming?.endNode ?: 2
        val colorHex = upcoming?.colorHex ?: "#4E6AF0"
        val startText = upcoming?.startTimeText?.takeIf { it.isNotBlank() }
            ?: LocalTime.now().plusMinutes(15).format(DateTimeFormatter.ofPattern("HH:mm"))
        val endText = upcoming?.endTimeText?.takeIf { it.isNotBlank() }
            ?: LocalTime.now().plusMinutes(115).format(DateTimeFormatter.ofPattern("HH:mm"))

        val demoStartMs = upcoming?.classStartDateTime?.atZone(zoneId)?.toInstant()?.toEpochMilli()
            ?: (nowMs + 15 * 60_000L)
        val demoEndMs = upcoming?.classEndDateTime?.atZone(zoneId)?.toInstant()?.toEpochMilli()
            ?: (demoStartMs + 100 * 60_000L)
        val demoSubSlots = upcoming?.subSlots?.takeIf { it.size >= 2 }
            ?: if (endNode > startNode) {
                listOf(
                    ClassSubSlot(demoStartMs, demoStartMs + 45 * 60_000L),
                    ClassSubSlot(demoStartMs + 55 * 60_000L, demoEndMs),
                )
            } else {
                emptyList()
            }

        val openIntent = WidgetDeepLinks.buildCourseIntent(
            context = context,
            scheduleId = scheduleId,
            courseId = upcoming?.courseId ?: -1L,
            nodeId = upcoming?.nodeId ?: -1L,
            date = upcoming?.classStartDateTime?.toLocalDate(),
        )
        val pending = PendingIntent.getActivity(
            context,
            NOTIFICATION_ID_TEST_LIVE_UPDATE,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.BAKLAVA) {
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            val canPromote = runCatching { manager.canPostPromotedNotifications() }.getOrDefault(false)
            val simulatedNowMs = if (phase == LiveUpdatePhase.PRE_CLASS) {
                demoStartMs - 10 * 60_000L
            } else {
                demoStartMs + ((demoEndMs - demoStartMs) * 0.36).toLong()
            }
            val testPayload = ClassNotificationPayload(
                scheduleId = scheduleId,
                courseId = upcoming?.courseId ?: -1L,
                nodeId = upcoming?.nodeId ?: -1L,
                courseName = courseName,
                room = room,
                teacher = teacher,
                startTimeText = startText,
                endTimeText = endText,
                classStartMillis = demoStartMs,
                classEndMillis = demoEndMs,
                startNode = startNode,
                endNode = endNode,
                colorHex = colorHex,
                subSlots = demoSubSlots,
                phase = phase,
            )
            val progressSpec = LiveUpdateFormatter.buildProgressBarSpec(
                phase = phase,
                nowMs = simulatedNowMs,
                classStartMillis = demoStartMs,
                classEndMillis = demoEndMs,
                subSlots = demoSubSlots,
            )
            val notification = buildLiveUpdateNotificationApi36(
                context = context,
                payload = testPayload,
                progressSpec = progressSpec,
                timeoutMs = 5 * 60_000L,
                contentPending = pending,
                silent = false,
                countdownTargetMs = (if (phase == LiveUpdatePhase.PRE_CLASS) demoStartMs else demoEndMs)
                    .takeIf { it > System.currentTimeMillis() },
            )
            val promotable = runCatching { notification.hasPromotableCharacteristics() }.getOrDefault(false)
            val posted = runCatching {
                manager.notify(NOTIFICATION_ID_TEST_LIVE_UPDATE, notification)
                true
            }.getOrDefault(false)
            return LiveUpdateSendResult(
                posted = posted,
                supportedOnOs = true,
                canPostPromoted = canPromote,
                hasPromotableCharacteristics = promotable,
            )
        }

        // Android 15 及以下优雅降级为带进度条的持续实况通知
        val copy = LiveUpdateFormatter.buildLiveUpdateCopy(
            courseName = courseName,
            room = room,
            teacher = teacher,
            startTimeText = startText,
            endTimeText = endText,
            phase = phase,
        )
        val fallbackBuilder = NotificationCompat.Builder(context, CHANNEL_ID_LIVE_UPDATE)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setLargeIcon(buildPeriodBadgeBitmap(startNode, endNode, colorHex, phase))
            .setContentTitle(copy.title)
            .setContentText(copy.secondLine)
            .setProgress(100, if (phase == LiveUpdatePhase.PRE_CLASS) 12 else 52, false)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setOngoing(true)
            .setTimeoutAfter(5 * 60_000L)
            .setContentIntent(pending)
        if (copy.thirdLine.isNotBlank()) {
            fallbackBuilder.setSubText(copy.thirdLine)
        }
        val posted = runCatching {
            NotificationManagerCompat.from(context).notify(NOTIFICATION_ID_TEST_LIVE_UPDATE, fallbackBuilder.build())
            true
        }.getOrDefault(false)
        return LiveUpdateSendResult(
            posted = posted,
            supportedOnOs = false,
            canPostPromoted = false,
            hasPromotableCharacteristics = false,
        )
    }

    fun cancelTestLiveUpdate(context: Context) {
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        manager.cancel(NOTIFICATION_ID_TEST_LIVE_UPDATE)
    }
}
