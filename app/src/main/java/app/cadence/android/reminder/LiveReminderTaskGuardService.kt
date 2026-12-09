package app.cadence.android.reminder

import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.util.Log
import androidx.core.content.ContextCompat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * 流体云前台哨兵（**仅在活跃提醒期间**使用，非活跃时立即结束、零常驻）：
 * - 复用同一个实况通知槽位 [ReminderScheduler.NOTIFICATION_ID_LIVE_UPDATE] `startForeground`，
 *   不额外增加任何通知；
 * - ColorOS 划掉任务时会杀掉普通进程并清空该包全部 Alarm，只有前台服务能保住进程与通知；
 * - `onTaskRemoved` 不取消通知、不 stopSelf，700ms 后在**存活进程内**直接无痕补发，
 *   随后继续由 5 分钟脉冲与下课超时接管；
 * - 流体云撤回 / 开关关闭时由 [ReminderScheduler.cancelLiveUpdate] 停止本服务。
 */
class LiveReminderTaskGuardService : Service() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val notification = ReminderScheduler.currentLiveUpdateNotification()
        if (!ReminderScheduler.hasActiveLiveWindow(this) || notification == null) {
            stopSelf()
            return START_NOT_STICKY
        }
        val notificationId = ReminderScheduler.NOTIFICATION_ID_LIVE_UPDATE
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(
                notificationId,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE,
            )
        } else {
            startForeground(notificationId, notification)
        }
        Log.i(TAG, "guard foreground started activeUntil-driven")
        return START_NOT_STICKY
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        Log.i(TAG, "guard onTaskRemoved (foreground keeps process alive)")
        ReminderScheduler.setAppInForeground(this, false)
        // 前台服务保住进程；若系统仍顺手清掉通知，700ms 后在本进程内静默补发
        scope.launch {
            delay(RESTORE_DELAY_MS)
            runCatching {
                ReminderScheduler.syncInProgressLiveUpdateIfNeeded(
                    context = applicationContext,
                    forceRestore = true,
                )
            }
        }
        super.onTaskRemoved(rootIntent)
    }

    override fun onDestroy() {
        // 刻意不取消流体云通知：撤回只允许由 cancelLiveUpdate 触发
        scope.cancel()
        super.onDestroy()
    }

    companion object {
        private const val TAG = "CadenceReminder"
        private const val RESTORE_DELAY_MS = 700L

        fun startIfNeeded(context: Context, requireShowing: Boolean = true) {
            if (!ReminderScheduler.hasActiveLiveWindow(context)) return
            // 非「刚投递」路径必须确认通知仍在状态栏：用户已手动划掉时绝不复活
            if (requireShowing && !ReminderScheduler.isLiveUpdateShowing(context)) return
            if (ReminderScheduler.currentLiveUpdateNotification() == null) return
            val appContext = context.applicationContext
            runCatching {
                ContextCompat.startForegroundService(
                    appContext,
                    Intent(appContext, LiveReminderTaskGuardService::class.java),
                )
            }.onFailure { error ->
                // Android 12+ 后台启动限制：精确闹钟有临时白名单，被拒时保留普通通知即可
                Log.w(TAG, "Foreground guard start rejected", error)
            }
        }

        /** 流体云已撤回 / 开关关闭：立即结束前台哨兵，恢复零常驻 */
        fun stopIfIdle(context: Context) {
            if (ReminderScheduler.hasActiveLiveWindow(context)) return
            val appContext = context.applicationContext
            runCatching {
                appContext.stopService(Intent(appContext, LiveReminderTaskGuardService::class.java))
            }
        }
    }
}
