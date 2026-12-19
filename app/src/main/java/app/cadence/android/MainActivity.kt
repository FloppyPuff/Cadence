package app.cadence.android

import android.content.Intent
import android.os.Bundle
import android.os.SystemClock
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import app.cadence.android.reminder.ReminderScheduler
import app.cadence.android.ui.navigation.DeepLinkRequest
import app.cadence.android.ui.navigation.CadenceRoot
import app.cadence.android.ui.theme.LinenCobaltTheme
import app.cadence.android.widget.WidgetDeepLinks
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.time.LocalDate

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    private val viewModel: MainViewModel by viewModels()
    private val pendingDeepLink = mutableStateOf<DeepLinkRequest?>(null)
    private var lastResumeSyncElapsedMs = 0L

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        parseIntentDeepLink(intent)

        setContent {
            val uiState by viewModel.uiState.collectAsStateWithLifecycle()

            LinenCobaltTheme(
                themeMode = uiState.preferences.themeMode,
                colorScheme = uiState.preferences.colorScheme,
                displayFont = uiState.preferences.displayFont,
                hapticsEnabled = uiState.preferences.hapticsEnabled,
                motionSpeed = uiState.preferences.motionSpeed,
                glassBlurEnabled = uiState.preferences.glassBlurEnabled,
            ) {
                CadenceRoot(
                    uiState = uiState,
                    deepLinkRequest = pendingDeepLink.value,
                    onDeepLinkConsumed = { pendingDeepLink.value = null },
                    calculateCurrentWeek = viewModel.calculateCurrentWeek,
                    getDayCourses = viewModel.getDayCourses,
                    buildWeekGrid = viewModel.buildWeekGrid,
                    onSaveCourse = viewModel::saveCourse,
                    onDeleteCourseNode = viewModel::deleteCourseNode,
                    onDeleteWholeCourse = viewModel::deleteWholeCourse,
                    onSelectSchedule = viewModel::selectSchedule,
                    onSaveSchedule = viewModel::saveSchedule,
                    onUpdateScheduleDirect = viewModel::updateScheduleDirect,
                    onDeleteSchedule = viewModel::deleteSchedule,
                    onBindTemplateToActiveSchedule = viewModel::bindTemplateToActiveSchedule,
                    onSaveTemplate = viewModel::saveTemplate,
                    onDeleteTemplate = viewModel::deleteTemplate,
                    onSaveSwap = viewModel::saveSwap,
                    onDeleteSwap = viewModel::deleteSwap,
                    onParsePdfUri = viewModel::parsePdfUri,
                    onImportParsedCourses = viewModel::importParsedCourses,
                    onBuildJsonBackup = viewModel::buildJsonBackup,
                    onRestoreJsonBackup = viewModel::restoreJsonBackup,
                    onBuildIcsContent = viewModel::buildIcsForActiveSchedule,
                    onThemeModeChange = viewModel::setThemeMode,
                    onColorSchemeChange = viewModel::setColorScheme,
                    onDisplayFontChange = viewModel::setDisplayFont,
                    onHapticsEnabledChange = viewModel::setHapticsEnabled,
                    onMotionSpeedChange = viewModel::setMotionSpeed,
                    onTodayLayoutStyleChange = viewModel::setTodayLayoutStyle,
                    onNotificationGuideCompleted = viewModel::markNotificationGuideCompleted,
                    onChristmasSnowEnabledChange = viewModel::setChristmasSnowEnabled,
                    onGlassBlurEnabledChange = viewModel::setGlassBlurEnabled,
                )
            }
        }
    }

    override fun onStart() {
        super.onStart()
        // 前台标志与活跃窗口检查下沉到 IO 线程，避免冷启动首帧主线程触发 NotificationManager Binder IPC
        val appCtx = applicationContext
        lifecycleScope.launch(Dispatchers.IO) {
            runCatching { ReminderScheduler.setAppInForeground(appCtx, true) }
        }
    }

    override fun onStop() {
        ReminderScheduler.setAppInForeground(applicationContext, false)
        super.onStop()
    }

    override fun onResume() {
        super.onResume()
        val nowElapsed = SystemClock.elapsedRealtime()
        if (lastResumeSyncElapsedMs != 0L && (nowElapsed - lastResumeSyncElapsedMs) < 3_000L) {
            return
        }
        lastResumeSyncElapsedMs = nowElapsed
        // 回到前台时的轻量自愈（严格在 IO 线程执行，零主线程 Binder/Canvas 阻塞）
        val appCtx = applicationContext
        lifecycleScope.launch(Dispatchers.IO) {
            runCatching {
                ReminderScheduler.syncInProgressLiveUpdateIfNeeded(
                    context = appCtx,
                    allowCatchUp = true,
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        parseIntentDeepLink(intent)
    }

    private fun parseIntentDeepLink(intent: Intent?) {
        val uri = intent?.data ?: return
        if (uri.scheme != WidgetDeepLinks.SCHEME) return

        when (uri.host) {
            "schedule" -> {
                val scheduleId = uri.pathSegments.firstOrNull()?.toLongOrNull() ?: return
                if (scheduleId > 0L) {
                    pendingDeepLink.value = DeepLinkRequest(scheduleId = scheduleId)
                }
            }
            "course" -> {
                // cadence://course/{courseId}/node/{nodeId}?scheduleId={scheduleId}&date={yyyy-MM-dd}
                val segs = uri.pathSegments
                val courseId = segs.getOrNull(0)?.toLongOrNull()
                val nodeId = segs.getOrNull(2)?.toLongOrNull()
                val scheduleId = uri.getQueryParameter("scheduleId")?.toLongOrNull()
                val date = uri.getQueryParameter("date")?.let { raw ->
                    runCatching { LocalDate.parse(raw) }.getOrNull()
                }
                pendingDeepLink.value = DeepLinkRequest(
                    scheduleId = scheduleId?.takeIf { it > 0L },
                    courseId = courseId?.takeIf { it > 0L },
                    nodeId = nodeId?.takeIf { it > 0L },
                    date = date,
                )
            }
        }
    }
}
