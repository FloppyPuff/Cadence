package app.cadence.android

import android.app.Application
import android.content.ComponentCallbacks2
import android.content.Context
import android.content.res.Configuration
import app.cadence.android.reminder.ReminderScheduler
import app.cadence.android.ui.appearance.ScheduleBackgroundStore
import app.cadence.android.widget.WidgetRefreshHelper
import app.cadence.android.widget.WidgetUpdateScheduler
import dagger.hilt.android.HiltAndroidApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

@HiltAndroidApp
class CadenceApp : Application() {

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()
        // 将通知渠道、WorkManager 兜底、冷启动对账与深浅色缓存检查全部下沉到后台 IO 线程，主线程零磁盘/Binder 阻塞
        val initialConfig = Configuration(resources.configuration)
        appScope.launch {
            runCatching { ReminderScheduler.ensureNotificationChannel(this@CadenceApp) }
            runCatching { WidgetUpdateScheduler.ensureDailyFallbackWorker(this@CadenceApp) }
            runCatching { syncWidgetsIfNightModeChanged(initialConfig) }
            reconcileScheduledWorkInternal()
        }

        registerComponentCallbacks(object : ComponentCallbacks2 {
            override fun onConfigurationChanged(newConfig: Configuration) {
                val copy = Configuration(newConfig)
                appScope.launch { syncWidgetsIfNightModeChanged(copy) }
            }

            override fun onTrimMemory(level: Int) {
                if (level >= ComponentCallbacks2.TRIM_MEMORY_UI_HIDDEN ||
                    level >= ComponentCallbacks2.TRIM_MEMORY_RUNNING_LOW
                ) {
                    ScheduleBackgroundStore.trimMemory()
                }
            }

            @Deprecated("Deprecated in Java")
            override fun onLowMemory() {
                ScheduleBackgroundStore.trimMemory()
            }
        })
    }

    /**
     * 覆盖安装、强制停止与系统清理都会让 AlarmManager 丢失排程，而闹钟一旦丢失，
     * 之前设置的课前提醒会静默失效（直到下一次改设置或 12h 兜底任务）。
     * 因此每次进程启动都统一对账一次：补排小组件边界 tick 与下一节课提醒，
     * 并在课前提醒窗口内补展示实况通知。
     */
    private suspend fun reconcileScheduledWorkInternal() {
        runCatching { WidgetUpdateScheduler.scheduleNextTick(this@CadenceApp) }
        runCatching { ReminderScheduler.scheduleNext(this@CadenceApp) }
        runCatching {
            ReminderScheduler.syncInProgressLiveUpdateIfNeeded(
                context = this@CadenceApp,
                allowCatchUp = true,
            )
        }
    }

    private suspend fun syncWidgetsIfNightModeChanged(config: Configuration) {
        val night = config.uiMode and Configuration.UI_MODE_NIGHT_MASK
        val prefs = getSharedPreferences(PREFS_WIDGET_STATE, Context.MODE_PRIVATE)
        val last = prefs.getInt(KEY_LAST_NIGHT_MODE, -1)
        if (last == night) return
        prefs.edit().putInt(KEY_LAST_NIGHT_MODE, night).apply()
        if (last == -1) return // 首次安装无需刷新
        WidgetRefreshHelper.refreshAll(this@CadenceApp)
    }

    private companion object {
        const val PREFS_WIDGET_STATE = "linen_widget_state"
        const val KEY_LAST_NIGHT_MODE = "last_night_mode"
    }
}
