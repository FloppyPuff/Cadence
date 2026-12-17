package app.cadence.android.reminder

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import app.cadence.android.widget.WidgetRefreshHelper
import app.cadence.android.widget.WidgetUpdateScheduler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private const val LIVE_DISMISS_RESTORE_DELAY_MS = 450L

/**
 * 接收单次课前提醒闹钟 -> 走单槽位流体云状态机推送实况通知 -> 链式注册下一节课闹钟并刷新小组件。
 * 同时接收通知 deleteIntent：课程进行中用户手动划掉流体云时，静默补发恢复实况胶囊。
 */
class ClassReminderReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == ReminderScheduler.ACTION_LIVE_UPDATE_DISMISSED) {
            val pendingResult = goAsync()
            CoroutineScope(Dispatchers.IO).launch {
                try {
                    // 等待系统完成移除动画后再静默补发，避免刚移除就被系统吞掉
                    delay(LIVE_DISMISS_RESTORE_DELAY_MS)
                    runCatching {
                        ReminderScheduler.syncInProgressLiveUpdateIfNeeded(
                            context = context,
                            forceRestore = true,
                        )
                    }
                } finally {
                    pendingResult.finish()
                }
            }
            return
        }

        val scheduleId = intent.getLongExtra(ReminderScheduler.EXTRA_SCHEDULE_ID, -1L)
        val courseId = intent.getLongExtra(ReminderScheduler.EXTRA_COURSE_ID, -1L)
        val nodeId = intent.getLongExtra(ReminderScheduler.EXTRA_NODE_ID, -1L)
        val courseName = intent.getStringExtra(ReminderScheduler.EXTRA_COURSE_NAME).orEmpty()
        val room = intent.getStringExtra(ReminderScheduler.EXTRA_ROOM).orEmpty()
        val teacher = intent.getStringExtra(ReminderScheduler.EXTRA_TEACHER).orEmpty()
        val startTime = intent.getStringExtra(ReminderScheduler.EXTRA_START_TIME).orEmpty()
        val endTime = intent.getStringExtra(ReminderScheduler.EXTRA_END_TIME).orEmpty()
        val classStartMillis = intent.getLongExtra(ReminderScheduler.EXTRA_CLASS_START_MILLIS, 0L)
        val classEndMillis = intent.getLongExtra(ReminderScheduler.EXTRA_CLASS_END_MILLIS, 0L)
        val startNode = intent.getIntExtra(ReminderScheduler.EXTRA_START_NODE, 1)
        val endNode = intent.getIntExtra(ReminderScheduler.EXTRA_END_NODE, startNode)
        val colorHex = intent.getStringExtra(ReminderScheduler.EXTRA_COLOR_HEX).orEmpty()
        val subSlots = LiveUpdateFormatter.decodeSubSlots(
            intent.getStringExtra(ReminderScheduler.EXTRA_SUB_SLOTS),
        )
        val isLivePulse = intent.getBooleanExtra(ReminderScheduler.EXTRA_LIVE_PULSE, false)

        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                when {
                    isLivePulse -> {
                        // 5 分钟离散脉冲：通知仍在则刷新进度；已被划掉则静默补发恢复
                        runCatching {
                            ReminderScheduler.syncInProgressLiveUpdateIfNeeded(
                                context = context,
                                pulseOnly = true,
                            )
                        }
                    }

                    else -> {
                        val handledByStateMachine = runCatching {
                            ReminderScheduler.syncInProgressLiveUpdateIfNeeded(
                                context = context,
                                forceFromAlarm = true,
                            )
                        }.getOrDefault(false)

                        if (!handledByStateMachine && courseName.isNotBlank()) {
                            val nowMs = System.currentTimeMillis()
                            val fallbackPhase = if (classStartMillis > 0L && nowMs >= classStartMillis - 30_000L) {
                                LiveUpdatePhase.IN_CLASS
                            } else {
                                LiveUpdatePhase.PRE_CLASS
                            }
                            ReminderScheduler.showClassNotification(
                                context = context,
                                payload = ClassNotificationPayload(
                                    scheduleId = scheduleId,
                                    courseId = courseId,
                                    nodeId = nodeId,
                                    courseName = courseName,
                                    room = room,
                                    teacher = teacher,
                                    startTimeText = startTime,
                                    endTimeText = endTime,
                                    classStartMillis = classStartMillis,
                                    classEndMillis = classEndMillis,
                                    startNode = startNode,
                                    endNode = endNode,
                                    colorHex = colorHex,
                                    subSlots = subSlots,
                                    phase = fallbackPhase,
                                ),
                            )
                            // 兜底路径未经过状态机：补排一次脉冲链（刚投递成功，无需再查 activeNotifications）
                            runCatching {
                                ReminderScheduler.scheduleLivePulseNext(context, requireVisible = false)
                            }
                        }

                        ReminderScheduler.scheduleNext(context)
                        WidgetRefreshHelper.refreshAll(context)
                        WidgetUpdateScheduler.scheduleNextTick(context)
                    }
                }
            } finally {
                pendingResult.finish()
            }
        }
    }
}

/**
 * 覆盖安装（APK 更新）后系统会清空应用全部 AlarmManager 闹钟：
 * 收到 MY_PACKAGE_REPLACED 后立即重建提醒与小组件排程，避免次日课前提醒静默失效。
 */
class AppUpdateReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_MY_PACKAGE_REPLACED) return

        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                // 小组件刷新失败不能阻断提醒排程，逐步隔离异常。
                runCatching { WidgetRefreshHelper.refreshAll(context) }
                runCatching { WidgetUpdateScheduler.scheduleNextTick(context) }
                runCatching { WidgetUpdateScheduler.ensureDailyFallbackWorker(context) }
                runCatching { ReminderScheduler.scheduleNext(context) }
                runCatching { ReminderScheduler.syncInProgressLiveUpdateIfNeeded(context, allowCatchUp = true) }
            } finally {
                pendingResult.finish()
            }
        }
    }
}

/**
 * 开机自启、系统时间/时区变更、精确闹钟权限变更恢复接收器：
 * 重新排程流体云上课提醒、脉冲链与小组件定时刷新。
 */
class BootCompletedReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        if (action != Intent.ACTION_BOOT_COMPLETED &&
            action != Intent.ACTION_TIME_CHANGED &&
            action != Intent.ACTION_TIMEZONE_CHANGED &&
            action != ACTION_EXACT_ALARM_PERMISSION_CHANGED
        ) {
            return
        }

        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                runCatching { WidgetRefreshHelper.refreshAll(context) }
                runCatching { WidgetUpdateScheduler.scheduleNextTick(context) }
                runCatching { WidgetUpdateScheduler.ensureDailyFallbackWorker(context) }
                runCatching { ReminderScheduler.scheduleNext(context) }
                runCatching { ReminderScheduler.syncInProgressLiveUpdateIfNeeded(context, allowCatchUp = true) }
            } finally {
                pendingResult.finish()
            }
        }
    }

    private companion object {
        /** Android 12+ 精确闹钟授权状态变化（授予/撤销）后立即重建排程 */
        const val ACTION_EXACT_ALARM_PERMISSION_CHANGED =
            "android.app.action.SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED"
    }
}
