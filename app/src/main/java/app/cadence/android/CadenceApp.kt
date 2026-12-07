package app.cadence.android

import android.app.Application
import android.content.ComponentCallbacks
import android.content.Context
import android.content.res.Configuration
import app.cadence.android.reminder.ReminderScheduler
import app.cadence.android.widget.WidgetRefreshHelper
import app.cadence.android.widget.WidgetUpdateScheduler
import dagger.hilt.android.HiltAndroidApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

@HiltAndroidApp
class CadenceApp : Application() {

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    override fun onCreate() {
        super.onCreate()
        ReminderScheduler.ensureNotificationChannel(this)
        WidgetUpdateScheduler.ensureDailyFallbackWorker(this)

        // 小组件颜色在渲染时固定：系统深浅色变化后需主动重绘。
        // 进程存活时由回调即时触发；进程被回收期间发生的切换，在下次启动时对账补刷。
        syncWidgetsIfNightModeChanged(resources.configuration)
        registerComponentCallbacks(object : ComponentCallbacks {
            override fun onConfigurationChanged(newConfig: Configuration) {
                syncWidgetsIfNightModeChanged(newConfig)
            }

            @Deprecated("Deprecated in Java")
            override fun onLowMemory() = Unit
        })
    }

    private fun syncWidgetsIfNightModeChanged(config: Configuration) {
        val night = config.uiMode and Configuration.UI_MODE_NIGHT_MASK
        val prefs = getSharedPreferences(PREFS_WIDGET_STATE, Context.MODE_PRIVATE)
        val last = prefs.getInt(KEY_LAST_NIGHT_MODE, -1)
        if (last == night) return
        prefs.edit().putInt(KEY_LAST_NIGHT_MODE, night).apply()
        if (last == -1) return // 首次安装无需刷新
        appScope.launch { WidgetRefreshHelper.refreshAll(this@CadenceApp) }
    }

    private companion object {
        const val PREFS_WIDGET_STATE = "linen_widget_state"
        const val KEY_LAST_NIGHT_MODE = "last_night_mode"
    }
}
