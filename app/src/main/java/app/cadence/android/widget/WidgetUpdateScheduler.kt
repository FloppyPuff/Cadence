package app.cadence.android.widget

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import app.cadence.android.reminder.ReminderEntryPoint
import app.cadence.android.reminder.ReminderScheduler
import dagger.hilt.android.EntryPointAccessors
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.util.concurrent.TimeUnit

/**
 * 桌面小组件精准时间点链式刷新调度器 + WorkManager 每日兜底任务。
 */
object WidgetUpdateScheduler {

    private const val REQUEST_CODE_WIDGET_TICK = 62001
    private const val DAILY_WORK_NAME = "linen_daily_widget_refresh"

    suspend fun scheduleNextTick(context: Context) {
        val appContext = context.applicationContext
        val ep = EntryPointAccessors.fromApplication(appContext, ReminderEntryPoint::class.java)
        val db = ep.database()
        val prefs = ep.prefsDataStore().preferencesFlow.first()
        val schedule = prefs.activeScheduleId?.let { db.scheduleTableDao().getById(it) }
            ?: db.scheduleTableDao().getFirst()

        val hasWidgets = WidgetRefreshHelper.hasAnyPlacedWidgets(appContext)
        val needsReminderBoundaries = schedule?.reminderEnabled == true
        val intent = Intent(appContext, WidgetTickReceiver::class.java)
        val pending = PendingIntent.getBroadcast(
            appContext,
            REQUEST_CODE_WIDGET_TICK,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val alarmManager = appContext.getSystemService(Context.ALARM_SERVICE) as AlarmManager

        // 无桌面小组件且关闭上课提醒时直接取消边界唤醒闹钟，彻底零空转耗电
        if (!hasWidgets && !needsReminderBoundaries) {
            alarmManager.cancel(pending)
            return
        }

        val nextTick: LocalDateTime = if (schedule != null) {
            val courses = db.courseDao().getCoursesWithNodes(schedule.id)
            val swaps = db.scheduleSwapDao().getBySchedule(schedule.id)
            val slots = db.timeTableTemplateDao().getByIdWithSlots(schedule.timeTableTemplateId)?.sortedSlots.orEmpty()
            ep.reminderFinder().findNextWidgetBoundary(
                schedule = schedule,
                courses = courses,
                swaps = swaps,
                timeSlots = slots,
                includeLiveUpdateSubBoundaries = needsReminderBoundaries,
            )
        } else {
            LocalDateTime.of(LocalDate.now().plusDays(1), LocalTime.of(0, 1))
        }

        val triggerMillis = nextTick
            .atZone(ZoneId.systemDefault())
            .toInstant()
            .toEpochMilli()

        if (ReminderScheduler.canScheduleExactAlarms(appContext)) {
            runCatching {
                alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC, triggerMillis, pending)
            }.onFailure {
                alarmManager.setWindow(AlarmManager.RTC, triggerMillis, 60_000L, pending)
            }
        } else {
            alarmManager.setWindow(AlarmManager.RTC, triggerMillis, 60_000L, pending)
        }
    }

    fun ensureDailyFallbackWorker(context: Context) {
        val request = PeriodicWorkRequestBuilder<DailyWidgetRefreshWorker>(12, TimeUnit.HOURS).build()
        WorkManager.getInstance(context.applicationContext).enqueueUniquePeriodicWork(
            DAILY_WORK_NAME,
            ExistingPeriodicWorkPolicy.KEEP,
            request,
        )
    }

    suspend fun syncAllAfterDataChange(context: Context) {
        WidgetRefreshHelper.refreshAll(context)
        scheduleNextTick(context)
        ReminderScheduler.scheduleNext(context)
        // 课程/作息/调休变更后立刻幂等对齐流体云内容与脉冲链
        ReminderScheduler.syncInProgressLiveUpdateIfNeeded(context, allowCatchUp = true)
    }
}

class WidgetTickReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                withTimeoutOrNull(8_500L) {
                    WidgetRefreshHelper.refreshAll(context)
                    WidgetUpdateScheduler.scheduleNextTick(context)
                    // 边界 tick 可能被厂商省电策略延迟；allowCatchUp 让错过开课瞬间的
                    // 「上课中」相位仍能补上（同一相位只会投递一次）。
                    ReminderScheduler.syncInProgressLiveUpdateIfNeeded(context, allowCatchUp = true)
                }
            } finally {
                pendingResult.finish()
            }
        }
    }
}

class DailyWidgetRefreshWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {
    override suspend fun doWork(): Result {
        WidgetRefreshHelper.refreshAll(applicationContext)
        WidgetUpdateScheduler.scheduleNextTick(applicationContext)
        ReminderScheduler.scheduleNext(applicationContext)
        return Result.success()
    }
}
