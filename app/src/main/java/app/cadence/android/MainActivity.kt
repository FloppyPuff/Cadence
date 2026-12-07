package app.cadence.android

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.cadence.android.ui.navigation.DeepLinkRequest
import app.cadence.android.ui.navigation.CadenceRoot
import app.cadence.android.ui.theme.LinenCobaltTheme
import app.cadence.android.widget.WidgetDeepLinks
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    private val pendingDeepLink = mutableStateOf<DeepLinkRequest?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        parseIntentDeepLink(intent)

        setContent {
            val viewModel: MainViewModel = hiltViewModel()
            val uiState by viewModel.uiState.collectAsStateWithLifecycle()

            LinenCobaltTheme(
                themeMode = uiState.preferences.themeMode,
                useDynamicColor = uiState.preferences.useDynamicColor,
                hapticsEnabled = uiState.preferences.hapticsEnabled,
                motionSpeed = uiState.preferences.motionSpeed,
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
                    onDynamicColorChange = viewModel::setUseDynamicColor,
                    onHapticsEnabledChange = viewModel::setHapticsEnabled,
                    onMotionSpeedChange = viewModel::setMotionSpeed,
                    onNotificationGuideCompleted = viewModel::markNotificationGuideCompleted,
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
                // cadence://course/{courseId}/node/{nodeId}?scheduleId={scheduleId}
                val segs = uri.pathSegments
                val courseId = segs.getOrNull(0)?.toLongOrNull()
                val nodeId = segs.getOrNull(2)?.toLongOrNull()
                val scheduleId = uri.getQueryParameter("scheduleId")?.toLongOrNull()
                pendingDeepLink.value = DeepLinkRequest(
                    scheduleId = scheduleId?.takeIf { it > 0L },
                    courseId = courseId?.takeIf { it > 0L },
                    nodeId = nodeId?.takeIf { it > 0L },
                )
            }
        }
    }
}
