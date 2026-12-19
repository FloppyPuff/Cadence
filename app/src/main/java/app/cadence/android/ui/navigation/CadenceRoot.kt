package app.cadence.android.ui.navigation

import android.Manifest
import android.appwidget.AppWidgetManager
import android.content.ClipData
import android.content.ClipboardManager
import android.content.ComponentName
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.SystemClock
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Icon
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerId
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import app.cadence.android.MainUiState
import app.cadence.android.data.local.db.entity.CourseEntity
import app.cadence.android.data.local.db.entity.CourseTimeNodeEntity
import app.cadence.android.data.local.db.entity.ScheduleSwapEntity
import app.cadence.android.data.local.db.entity.ScheduleTableEntity
import app.cadence.android.data.local.db.entity.TimeSlotEntity
import app.cadence.android.data.local.db.entity.TimeTableTemplateEntity
import app.cadence.android.data.parser.BackupRestoreMode
import app.cadence.android.data.parser.ParsedCourseItem
import app.cadence.android.data.parser.PdfParseResult
import app.cadence.android.data.parser.ScheduleBackupPayload
import app.cadence.android.domain.model.CourseConflictGroup
import app.cadence.android.domain.model.DayCourseItem
import app.cadence.android.domain.usecase.BuildWeekGridUseCase
import app.cadence.android.domain.usecase.CalculateCurrentWeekUseCase
import app.cadence.android.domain.usecase.GetDayCoursesUseCase
import app.cadence.android.domain.util.WeekRangeFormatter
import app.cadence.android.reminder.ReminderScheduler
import app.cadence.android.ui.appearance.AppearanceScreen
import app.cadence.android.ui.components.CadenceLineIcons
import app.cadence.android.ui.components.CadenceNavIcons
import app.cadence.android.ui.components.ChristmasSnowField
import app.cadence.android.ui.components.ChristmasSnowLayer
import app.cadence.android.ui.components.ConfettiBurstOverlay
import app.cadence.android.ui.components.LocalChristmasSnowBackdropActive
import app.cadence.android.ui.components.LocalGlassBackdrop
import app.cadence.android.ui.components.LocalMainGlassScrollTracker
import app.cadence.android.ui.components.MainGlassScrollTracker
import app.cadence.android.ui.components.cadenceGlassSource
import app.cadence.android.ui.components.rememberCadenceGlassBackdropState
import app.cadence.android.ui.components.rememberChristmasSnowController
import app.cadence.android.ui.components.LinenBottomDockContentSpacer
import app.cadence.android.ui.components.LinenBottomDockScrim
import app.cadence.android.ui.components.LinenCollapsingTopBar
import app.cadence.android.ui.components.LinenFloatingTabBar
import app.cadence.android.ui.components.LinenGroupedCard
import app.cadence.android.ui.components.LinenListRow
import app.cadence.android.ui.components.LinenModalDialog
import app.cadence.android.ui.components.LinenPrimaryButton
import app.cadence.android.ui.components.LinenRuledSectionHead
import app.cadence.android.ui.components.LinenSecondaryButton
import app.cadence.android.ui.components.LinenSegmentedPillRow
import app.cadence.android.ui.components.LinenStatusBadge
import app.cadence.android.ui.components.LinenStatusBadgeTone
import app.cadence.android.ui.components.LinenSwitchRow
import app.cadence.android.ui.components.LinenTabItem
import app.cadence.android.ui.components.JellyPhysics
import app.cadence.android.ui.components.LinenToastMessage
import app.cadence.android.ui.components.LinenToastOverlay
import app.cadence.android.ui.components.blurCapturedFrameToBackdrop
import app.cadence.android.ui.components.captureBlurredWindowBackdrop
import app.cadence.android.ui.components.linenEdgeArrivalHaptics
import app.cadence.android.ui.components.linenPressScale
import app.cadence.android.ui.editor.CourseEditorScreen
import app.cadence.android.ui.editor.CourseEditorTarget
import app.cadence.android.ui.editor.QuickScheduleSwitchSheet
import app.cadence.android.ui.editor.ScheduleManagerScreen
import app.cadence.android.ui.editor.TimeTemplateScreen
import app.cadence.android.ui.haptics.LocalLinenHaptics
import app.cadence.android.ui.importexport.ImportExportScreen
import app.cadence.android.ui.motion.BindMotionScrollDismiss
import app.cadence.android.ui.motion.CornerRadiiDp
import app.cadence.android.ui.motion.ContainerTransformHost
import app.cadence.android.ui.motion.ContainerTransformScene
import app.cadence.android.ui.motion.DepthScrimOverlay
import app.cadence.android.ui.motion.LocalMotionActiveSources
import app.cadence.android.ui.motion.LocalMotionAnchorRegistry
import app.cadence.android.ui.motion.LocalMotionDismissOwnedBy
import app.cadence.android.ui.motion.LocalMotionEntryOwner
import app.cadence.android.ui.motion.LocalMotionSilentScroll
import app.cadence.android.ui.motion.LocalMotionTabIndex
import app.cadence.android.ui.motion.MotionActiveSources
import app.cadence.android.ui.motion.MotionAnchorRegistry
import app.cadence.android.ui.motion.MotionConcurrencyPolicy
import app.cadence.android.ui.motion.MotionSilentScrollTargets
import app.cadence.android.ui.motion.MotionSpeedPreset
import app.cadence.android.ui.motion.SharedMotionKeys
import app.cadence.android.ui.motion.blockUnderlyingTouches
import app.cadence.android.ui.motion.depthBackgroundTransition
import app.cadence.android.ui.motion.motionAnchor
import app.cadence.android.ui.motion.motionPressScale
import app.cadence.android.ui.motion.rememberContainerTransformController
import app.cadence.android.ui.motion.rememberEffectiveMotionSpeed
import app.cadence.android.ui.reminder.ReminderSettingsScreen
import app.cadence.android.ui.reminder.openAppNotificationSettings
import app.cadence.android.ui.reminder.openPromotedNotificationSettings
import app.cadence.android.ui.schedule.CourseActionMenuTarget
import app.cadence.android.ui.schedule.CourseDetailScreen
import app.cadence.android.ui.schedule.CourseGlassActionMenuOverlay
import app.cadence.android.ui.schedule.GlassMenuSwipeState
import app.cadence.android.ui.schedule.LocalActiveContextMenuAnchorKey
import app.cadence.android.ui.schedule.TodayLayoutStyle
import app.cadence.android.ui.schedule.TodayScheduleScreen
import app.cadence.android.ui.schedule.WeekPickerBottomSheet
import app.cadence.android.ui.schedule.WeekPickerSheetRequest
import app.cadence.android.ui.schedule.WeekScheduleScreen
import app.cadence.android.ui.swap.SwapScreen
import app.cadence.android.ui.widget.WidgetHubScreen
import app.cadence.android.ui.theme.CadenceMotion
import app.cadence.android.ui.theme.ContinuousRoundedCornerShape
import app.cadence.android.ui.theme.LinenCobaltRadius
import app.cadence.android.ui.theme.LinenCobaltSpacing
import app.cadence.android.ui.theme.LinenCobaltStroke
import app.cadence.android.ui.theme.LinenCobaltTypography
import app.cadence.android.ui.theme.LinenColorScheme
import app.cadence.android.ui.theme.LinenDisplayFont
import app.cadence.android.ui.theme.LinenThemeMode
import app.cadence.android.ui.theme.LocalLinenColors
import app.cadence.android.ui.theme.rememberReducedMotion
import app.cadence.android.widget.DualDayWidgetReceiver
import app.cadence.android.widget.FocusNextWidgetReceiver
import app.cadence.android.widget.TodayListWidgetReceiver
import app.cadence.android.widget.WeekGridWidgetReceiver
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.TemporalAdjusters
import kotlin.math.abs
import kotlin.math.absoluteValue
import kotlin.math.hypot

private const val TAB_TODAY = 0
private const val TAB_SCHEDULE = 1
private const val TAB_SETTINGS = 2

private const val CONTEXT_MENU_BACKDROP_MAX_WIDTH = 400
private const val CONTEXT_MENU_BACKDROP_BLUR_RADIUS = 10
private const val CONTEXT_MENU_BACKDROP_BLUR_PASSES = 3
private const val COURSE_MENU_DOCK_FADE_MS = 140
private const val CONTEXT_MENU_TOUCH_POINT_RECENT_MS = 1000L
private const val MENU_DRAG_REBOUND_DAMPING = 0.62f
private const val MENU_DRAG_REBOUND_RESPONSE = 0.26f

data class DeepLinkRequest(
    val scheduleId: Long? = null,
    val courseId: Long? = null,
    val nodeId: Long? = null,
    val date: LocalDate? = null,
)

private enum class SubScreen {
    NONE,
    SCHEDULE_MANAGER,
    TIME_TEMPLATES,
    SWAP_MANAGER,
    APPEARANCE,
    IMPORT_EXPORT,
    REMINDER,
    WIDGET_HUB,
}

private sealed interface PrimaryOverlayRoute {
    data class SettingsSub(val screen: SubScreen) : PrimaryOverlayRoute
    data class CourseDetail(val initialGroup: CourseConflictGroup, val sourceTag: String) : PrimaryOverlayRoute
}

@Composable
fun CadenceRoot(
    uiState: MainUiState,
    deepLinkRequest: DeepLinkRequest?,
    onDeepLinkConsumed: () -> Unit,
    calculateCurrentWeek: CalculateCurrentWeekUseCase,
    getDayCourses: GetDayCoursesUseCase,
    buildWeekGrid: BuildWeekGridUseCase,
    onSaveCourse: (CourseEntity, List<CourseTimeNodeEntity>, () -> Unit) -> Unit,
    onDeleteCourseNode: (Long, Long, () -> Unit) -> Unit,
    onDeleteWholeCourse: (Long, () -> Unit) -> Unit,
    onSelectSchedule: (Long) -> Unit,
    onSaveSchedule: (ScheduleTableEntity, Boolean, (String) -> Unit) -> Unit,
    onUpdateScheduleDirect: (ScheduleTableEntity) -> Unit,
    onDeleteSchedule: (ScheduleTableEntity, (Result<Unit>) -> Unit) -> Unit,
    onBindTemplateToActiveSchedule: (Long, () -> Unit) -> Unit,
    onSaveTemplate: (TimeTableTemplateEntity, List<TimeSlotEntity>, (String) -> Unit) -> Unit,
    onDeleteTemplate: (TimeTableTemplateEntity, (Result<Unit>) -> Unit) -> Unit,
    onSaveSwap: (ScheduleSwapEntity, () -> Unit) -> Unit,
    onDeleteSwap: (Long, () -> Unit) -> Unit,
    onParsePdfUri: suspend (Uri) -> Result<PdfParseResult>,
    onImportParsedCourses: (List<ParsedCourseItem>, Long?, String?, Boolean, () -> Unit) -> Unit,
    onBuildJsonBackup: suspend () -> String,
    onRestoreJsonBackup: suspend (ScheduleBackupPayload, BackupRestoreMode) -> Result<Int>,
    onBuildIcsContent: suspend () -> Result<Pair<String, Int>>,
    onThemeModeChange: (LinenThemeMode) -> Unit,
    onColorSchemeChange: (LinenColorScheme) -> Unit,
    onDisplayFontChange: (LinenDisplayFont) -> Unit,
    onHapticsEnabledChange: (Boolean) -> Unit,
    onMotionSpeedChange: (MotionSpeedPreset) -> Unit,
    onTodayLayoutStyleChange: (TodayLayoutStyle) -> Unit,
    onNotificationGuideCompleted: () -> Unit,
    onChristmasSnowEnabledChange: (Boolean) -> Unit,
    onGlassBlurEnabledChange: (Boolean) -> Unit,
) {
    val colors = LocalLinenColors.current
    val haptics = LocalLinenHaptics.current
    val context = LocalContext.current
    val rootView = LocalView.current
    val contentCaptureLayer = rememberGraphicsLayer()
    val mainGlassBackdrop = rememberCadenceGlassBackdropState(externalLayer = contentCaptureLayer)
    val mainGlassScrollTracker = remember { MainGlassScrollTracker() }
    // 根级瞬态浮层（底部抽屉、全局对话框、Toast）按需录制源，平时暂停零开销
    val rootOverlayBackdrop = rememberCadenceGlassBackdropState()
    val lifecycleOwner = LocalLifecycleOwner.current
    val effectiveMotionSpeed = rememberEffectiveMotionSpeed()
    val reducedMotion = rememberReducedMotion()
    val coroutineScope = rememberCoroutineScope()
    val liveUpdateSupported = remember { ReminderScheduler.isLiveUpdateSupported() }

    // 冷启动默认落在「课表」Tab（索引 1）；用权威 activeTabIndex + 双状态锁隔离 Pager 中间态，杜绝反向污染底栏
    val tabPagerState = rememberPagerState(initialPage = TAB_SCHEDULE, pageCount = { 3 })
    var activeTabIndex by remember { mutableIntStateOf(TAB_SCHEDULE) }
    var todayTargetDateRequest by remember { mutableStateOf<LocalDate?>(null) }
    var isDraggingTabBar by remember { mutableStateOf(false) }
    var isProgrammaticTabSwitch by remember { mutableStateOf(false) }
    var lastProgrammaticTarget by remember { mutableIntStateOf(-1) }
    var tabSwitchJob by remember { mutableStateOf<Job?>(null) }
    var tabSwitchTargetPage by remember { mutableIntStateOf(-1) }
    var tabSwitchToken by remember { mutableLongStateOf(0L) }
    // 仅点击驱动的程序化切页让底栏几何直接跟随 Pager 连续进度，保证快速连点也不跑在页面前面
    var isTapPagerDriven by remember { mutableStateOf(false) }
    // 单调递增点击序号闸门：取消旧协程的 finally 只有仍持有当前序号时才能释放 isTapPagerDriven
    val tapSwitchGate = remember { TapSwitchDriveGate() }

    // 首帧渲染完成后在后台线程预热全应用线性图标，消除冷启动首次切去「设置 / 今日」时的 lazy 矢量构建毛刺
    LaunchedEffect(Unit) {
        delay(120L)
        withContext(Dispatchers.Default) {
            CadenceLineIcons.warmUp()
        }
    }

    fun navigateToTab(
        targetTab: Int,
        animate: Boolean = true,
        fromDragRelease: Boolean = false,
        liveDragSwitch: Boolean = false,
    ) {
        val clamped = targetTab.coerceIn(TAB_TODAY, TAB_SETTINGS)
        val pagerExactAtTarget = tabPagerState.currentPage == clamped &&
            tabPagerState.targetPage == clamped &&
            abs(tabPagerState.currentPageOffsetFraction) < 0.001f
        if (!isProgrammaticTabSwitch && pagerExactAtTarget) {
            if (clamped == activeTabIndex) return
            // 例如底栏拖到越界橡皮筋区后松手：Pager 已在边界目标页，仅静默对齐 activeTabIndex，
            // 不启动额外翻页动画，让底栏执行自身的橡皮筋回弹
            activeTabIndex = clamped
            lastProgrammaticTarget = clamped
            tabSwitchJob?.cancel()
            tabSwitchJob = null
            tabSwitchToken += 1L
            tapSwitchGate.beginNonTapDriven()
            isTapPagerDriven = tapSwitchGate.isDriven
            tabSwitchTargetPage = -1
            isProgrammaticTabSwitch = false
            return
        }
        val motionEnabled = !reducedMotion
        val isPagerSynced = animate && motionEnabled && !liveDragSwitch
        // 防松手顿挫：同目标跟手动画仍在途时直接复用；非跟手任务需重启为受控驱动
        if (
            isPagerSynced &&
            tabSwitchJob?.isActive == true &&
            tabSwitchTargetPage == clamped &&
            tapSwitchGate.isDriven
        ) {
            activeTabIndex = clamped
            lastProgrammaticTarget = clamped
            return
        }
        activeTabIndex = clamped
        lastProgrammaticTarget = clamped
        // 单一可取消协程 Job：每次新点击/松手立即取消上一次未完成的 animateScrollToPage，并从当前位置直投新目标页
        tabSwitchJob?.cancel()
        val myToken = ++tabSwitchToken
        val tapToken = when {
            !isPagerSynced -> tapSwitchGate.beginNonTapDriven()
            fromDragRelease -> tapSwitchGate.beginPagerSyncedSettlement()
            else -> tapSwitchGate.beginTapDriven()
        }
        isTapPagerDriven = tapSwitchGate.isDriven
        tabSwitchTargetPage = clamped
        isProgrammaticTabSwitch = true

        tabSwitchJob = coroutineScope.launch(start = CoroutineStart.UNDISPATCHED) {
            try {
                if (!animate || !motionEnabled) {
                    tabPagerState.scrollToPage(clamped)
                } else {
                    // 今日 ↔ 课表 ↔ 设置统一走 HorizontalPager 同款 PagerSnap 空间滑动切页；
                    // 点击切页期间底栏由同一 Pager 进度驱动，无需额外弹簧追赶
                    tabPagerState.animateScrollToPage(
                        page = clamped,
                        animationSpec = CadenceMotion.spatialSpec(
                            token = CadenceMotion.Spatial.PagerSnap,
                            preset = effectiveMotionSpeed,
                        ),
                    )
                }
            } finally {
                // 旧协程被新点击取消后 next 帧才执行 finally：序号已过期，绝不清新任务的跟手标志
                if (tapSwitchGate.isCurrent(tapToken)) {
                    tapSwitchGate.release(tapToken)
                    isTapPagerDriven = tapSwitchGate.isDriven
                }
                if (tabSwitchToken == myToken) {
                    tabSwitchTargetPage = -1
                    isProgrammaticTabSwitch = false
                }
            }
        }
    }

    fun cancelProgrammaticTabSwitchForUserGesture() {
        if (!isProgrammaticTabSwitch && !isTapPagerDriven) return
        tabSwitchJob?.cancel()
        tabSwitchJob = null
        tabSwitchToken += 1L
        tapSwitchGate.invalidateForInterception()
        isTapPagerDriven = tapSwitchGate.isDriven
        tabSwitchTargetPage = -1
        isProgrammaticTabSwitch = false
    }

    LaunchedEffect(tabPagerState) {
        snapshotFlow { tabPagerState.settledPage }
            .distinctUntilChanged()
            .drop(1)
            .collect { settled ->
                if (isProgrammaticTabSwitch || isDraggingTabBar) {
                    if (settled == lastProgrammaticTarget) {
                        lastProgrammaticTarget = -1
                    }
                    return@collect
                }
                if (settled == lastProgrammaticTarget) {
                    lastProgrammaticTarget = -1
                } else {
                    lastProgrammaticTarget = -1
                    activeTabIndex = settled
                    haptics.tick()
                }
            }
    }

    val anchorRegistry = remember { MotionAnchorRegistry() }
    val tabActiveSources = remember { MotionActiveSources() }
    val silentScrollTargets = remember { MotionSilentScrollTargets() }
    val primaryController = rememberContainerTransformController<PrimaryOverlayRoute>(
        anchorRegistry = anchorRegistry,
        silentScrollTargets = silentScrollTargets,
        bindToRegistry = false,
    )
    val editorController = rememberContainerTransformController<CourseEditorTarget>(
        anchorRegistry = anchorRegistry,
        silentScrollTargets = silentScrollTargets,
        bindToRegistry = false,
    )
    // 顶层浮层归属：Z=2 编辑页优先，否则 Z=1 详情/设置二级页；DeepLink 为 null
    val topEntryOwner: () -> Int? = remember(primaryController, editorController) {
        {
            val editorEntry = editorController.currentEntry
            if (editorEntry != null) editorEntry.ownerTab else primaryController.currentEntry?.ownerTab
        }
    }
    // 滚动/翻页清场：仅当顶层 entry 归属该 Tab 时，两层一起立即清场
    val dismissOwnedBy: (Int) -> Unit = remember(primaryController, editorController) {
        { tab ->
            val editorOwned = editorController.currentEntry?.ownerTab == tab
            val primaryOwned = primaryController.currentEntry?.ownerTab == tab
            if (editorOwned || primaryOwned) {
                editorController.dismissImmediate()
                primaryController.dismissImmediate()
            }
        }
    }
    // 多 Session 活跃隐藏锚点集合：任意在飞 Session（含低 Z-order 收起尾段）的源槽位都严格隐藏占位
    DisposableEffect(anchorRegistry, primaryController, editorController) {
        anchorRegistry.bindHiddenKeysProvider {
            val keys = LinkedHashSet<String>(
                primaryController.hiddenAnchorKeys.size + editorController.hiddenAnchorKeys.size,
            )
            keys.addAll(primaryController.hiddenAnchorKeys)
            keys.addAll(editorController.hiddenAnchorKeys)
            keys
        }
        anchorRegistry.bindSourceAlphaProvider { key ->
            minOf(
                editorController.sourceAlphaForKey(key),
                primaryController.sourceAlphaForKey(key),
            )
        }
        anchorRegistry.bindFreezeUpdatesProvider {
            MotionConcurrencyPolicy.shouldFreezeAnchorUpdates(
                entryVisible = primaryController.isVisible || editorController.isVisible,
                pagerMoving = MotionConcurrencyPolicy.shouldTreatPagerAsMoving(
                    currentPage = tabPagerState.currentPage,
                    targetPage = tabPagerState.targetPage,
                    offsetFraction = tabPagerState.currentPageOffsetFraction,
                ),
                tabContentActive = tabActiveSources.isAnyActive(),
            )
        }
        onDispose {
            anchorRegistry.bindHiddenKeysProvider { emptySet() }
            anchorRegistry.bindSourceAlphaProvider(null)
            anchorRegistry.bindFreezeUpdatesProvider { false }
        }
    }
    // 切 Tab 安全网：程序化/手势使 Pager 离开 entry 归属页时，立即清场，杜绝旧 Tab 快照跨页闪现；
    // 仅当存在浮层时才求值，避免常态划动时逐帧分配 Triple
    LaunchedEffect(tabPagerState, primaryController, editorController) {
        snapshotFlow {
            val owner = topEntryOwner() ?: return@snapshotFlow false
            MotionConcurrencyPolicy.shouldDismissForTabChange(
                ownerTab = owner,
                currentPage = tabPagerState.currentPage,
                targetPage = tabPagerState.targetPage,
                offsetFraction = tabPagerState.currentPageOffsetFraction,
            )
        }
            .distinctUntilChanged()
            .collect { shouldDismiss ->
                if (shouldDismiss) {
                    editorController.dismissImmediate()
                    primaryController.dismissImmediate()
                }
            }
    }
    // 解冻瞬间主动刷新：切页/滚动停稳后 onGloballyPositioned 不再回调，必须从最新 LayoutCoordinates 补采；
    // 先等一帧让 0.95f 景深缩放矩阵真正回到 1.0f，避免复采读到残缩放坐标
    LaunchedEffect(anchorRegistry) {
        snapshotFlow { anchorRegistry.isUpdatesFrozen }
            .distinctUntilChanged()
            .collect { frozen ->
                if (!frozen) {
                    withFrameNanos { }
                    anchorRegistry.refreshAllFromCoordinates()
                }
            }
    }
    // 页面运动期间拒绝起飞：Pager 滚动/偏移未归零/当前 Tab 有活跃滚动或内层翻页源时忽略 open
    fun canStartMotionForTab(tab: Int): Boolean {
        return !MotionConcurrencyPolicy.shouldRejectOpen(
            currentPage = tabPagerState.currentPage,
            targetPage = tabPagerState.targetPage,
            pageOffsetFraction = tabPagerState.currentPageOffsetFraction,
            tabContentActive = tabActiveSources.isActive(tab),
        )
    }
    /**
     * 弹簧尾段（current == target 且 offset < 0.06f）点击时先把 Pager 对齐到 currentPage，
     * 等一帧布局落定后再起飞：起飞跟手且收起返回精准落位，不做强制横向补偿。
     */
    fun openWithSettledTabPager(block: () -> Unit) {
        val pager = tabPagerState
        val needsSnap = pager.currentPage == pager.targetPage &&
            pager.currentPageOffsetFraction.absoluteValue > 0.001f
        if (needsSnap) {
            coroutineScope.launch {
                pager.scrollToPage(pager.currentPage)
                withFrameNanos { }
                block()
            }
        } else {
            block()
        }
    }
    var showQuickScheduleSheet by remember { mutableStateOf(false) }
    var weekPickerRequest by remember { mutableStateOf<WeekPickerSheetRequest?>(null) }
    var lastWeekPickerRequest by remember { mutableStateOf<WeekPickerSheetRequest?>(null) }
    if (weekPickerRequest != null) {
        lastWeekPickerRequest = weekPickerRequest
    }
    val stableOpenWeekPicker = remember {
        { req: WeekPickerSheetRequest -> weekPickerRequest = req }
    }
    var activeToast by remember { mutableStateOf<LinenToastMessage?>(null) }
    var nextToastId by remember { mutableLongStateOf(1L) }
    var courseActionMenuTarget by remember { mutableStateOf<CourseActionMenuTarget?>(null) }
    var courseMenuRequestJob by remember { mutableStateOf<Job?>(null) }
    var nextCourseMenuId by remember { mutableLongStateOf(1L) }
    var confettiTrigger by remember { mutableIntStateOf(0) }
    val snowController = rememberChristmasSnowController(
        enabled = uiState.preferences.christmasSnowEnabled,
        horizontalPageProvider = {
            tabPagerState.currentPage + tabPagerState.currentPageOffsetFraction
        },
        scheduleTabIndex = TAB_SCHEDULE,
    )
    val glassMenuSwipeState = remember { GlassMenuSwipeState() }
    val isGlassMenuActiveState = rememberUpdatedState(courseActionMenuTarget != null)
    val menuDragReboundSpring = remember(effectiveMotionSpeed) {
        spring<Offset>(
            dampingRatio = MENU_DRAG_REBOUND_DAMPING,
            stiffness = CadenceMotion.responseToStiffness(
                CadenceMotion.effectiveResponse(MENU_DRAG_REBOUND_RESPONSE, effectiveMotionSpeed),
            ),
            visibilityThreshold = Offset(0.5f, 0.5f),
        )
    }
    val latestMenuDragReboundSpring = rememberUpdatedState(menuDragReboundSpring)
    val latestReducedMotionState = rememberUpdatedState(reducedMotion)
    val courseMenuDockAlphaState = animateFloatAsState(
        targetValue = if (courseActionMenuTarget != null) 0f else 1f,
        animationSpec = if (reducedMotion) {
            snap()
        } else {
            tween(durationMillis = COURSE_MENU_DOCK_FADE_MS)
        },
        label = "courseMenuDockAlpha",
    )

    var pendingDeleteItem by remember { mutableStateOf<DayCourseItem?>(null) }
    var showNotificationGuide by remember { mutableStateOf(false) }
    var guideNotifGranted by remember { mutableStateOf(ReminderScheduler.hasNotificationPermission(context)) }
    var guidePromotedGranted by remember { mutableStateOf(ReminderScheduler.canPostPromotedNotifications(context)) }

    // 首次使用时检测并引导开启通知与流体云权限
    LaunchedEffect(uiState.isReady, uiState.preferences.notificationGuideCompleted) {
        if (!uiState.isReady || uiState.preferences.notificationGuideCompleted) return@LaunchedEffect
        val hasNotif = ReminderScheduler.hasNotificationPermission(context)
        val hasPromoted = ReminderScheduler.canPostPromotedNotifications(context)
        guideNotifGranted = hasNotif
        guidePromotedGranted = hasPromoted
        if (hasNotif && (!liveUpdateSupported || hasPromoted)) {
            onNotificationGuideCompleted()
        } else {
            showNotificationGuide = true
        }
    }

    DisposableEffect(lifecycleOwner, showNotificationGuide) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME && showNotificationGuide) {
                val hasNotif = ReminderScheduler.hasNotificationPermission(context)
                val hasPromoted = ReminderScheduler.canPostPromotedNotifications(context)
                guideNotifGranted = hasNotif
                guidePromotedGranted = hasPromoted
                if (hasNotif && (!liveUpdateSupported || hasPromoted)) {
                    uiState.activeSchedule?.let { sched ->
                        if (!sched.reminderEnabled) {
                            onUpdateScheduleDirect(sched.copy(reminderEnabled = true))
                        }
                    }
                    coroutineScope.launch { ReminderScheduler.scheduleNext(context) }
                    showNotificationGuide = false
                    onNotificationGuideCompleted()
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val showToast: (String, Boolean) -> Unit = remember {
        { message, isError ->
            val id = nextToastId++
            activeToast = LinenToastMessage(id = id, message = message, isError = isError)
        }
    }

    // 长按课程卡/课块：记录主体锚点几何（用于聚光挖空与就近菜单定位），
    // 开启背景模糊且非减弱动态效果时截取不含底栏的 GraphicsLayer 做一次性高斯模糊；关闭时零模糊直退清晰压暗层
    val latestGlassBlurEnabledState = rememberUpdatedState(uiState.preferences.glassBlurEnabled)
    val requestCourseMenu: (CourseConflictGroup, String, String) -> Unit =
        remember(rootView, contentCaptureLayer, haptics, glassMenuSwipeState) {
        { group, sourceTag, anchorKey ->
            if (courseActionMenuTarget == null) {
                val snapshot = anchorRegistry.snapshot(anchorKey)
                val rootWidth = rootView.width
                val rootHeight = rootView.height
                val visibleBounds = if (rootWidth > 0 && rootHeight > 0) {
                    anchorRegistry.resolveValidBounds(
                        key = anchorKey,
                        rootSize = Size(rootWidth.toFloat(), rootHeight.toFloat()),
                    )
                } else {
                    null
                }
                val spotlightBounds = visibleBounds
                    ?: snapshot?.boundsInRoot?.takeIf { it.width > 1f && it.height > 1f }
                val spotlightCornerDp = snapshot?.cornerRadiusDp ?: 20f
                val touchPointNow = SystemClock.uptimeMillis()
                val anchorTouchPoint = if (
                    glassMenuSwipeState.hasLastPointerPosition &&
                    (
                        glassMenuSwipeState.lastPointerDown ||
                            touchPointNow - glassMenuSwipeState.lastPointerEventUptimeMs <=
                            CONTEXT_MENU_TOUCH_POINT_RECENT_MS
                        )
                ) {
                    glassMenuSwipeState.lastPointerPosition
                } else {
                    null
                }
                haptics.menuOpen()
                courseMenuRequestJob?.cancel()
                val allowContextBlur = latestGlassBlurEnabledState.value && !latestReducedMotionState.value
                courseMenuRequestJob = coroutineScope.launch {
                    val backdrop = if (allowContextBlur) {
                        val layerSnapshot = try {
                            withTimeoutOrNull(800L) { contentCaptureLayer.toImageBitmap() }
                        } catch (_: Throwable) {
                            null
                        }
                        val layerBackdrop = if (
                            layerSnapshot != null &&
                            layerSnapshot.width > 0 &&
                            layerSnapshot.height > 0
                        ) {
                            blurCapturedFrameToBackdrop(
                                source = layerSnapshot,
                                maxWidthPx = CONTEXT_MENU_BACKDROP_MAX_WIDTH,
                                blurRadius = CONTEXT_MENU_BACKDROP_BLUR_RADIUS,
                                passes = CONTEXT_MENU_BACKDROP_BLUR_PASSES,
                            )
                        } else {
                            null
                        }
                        layerBackdrop ?: captureBlurredWindowBackdrop(
                            anchorView = rootView,
                            maxWidthPx = CONTEXT_MENU_BACKDROP_MAX_WIDTH,
                            blurRadius = CONTEXT_MENU_BACKDROP_BLUR_RADIUS,
                            passes = CONTEXT_MENU_BACKDROP_BLUR_PASSES,
                        )
                    } else {
                        null
                    }
                    courseActionMenuTarget = CourseActionMenuTarget(
                        id = nextCourseMenuId++,
                        group = group,
                        sourceTag = sourceTag,
                        anchorKey = anchorKey,
                        backdrop = backdrop,
                        spotlightBounds = spotlightBounds,
                        spotlightCornerRadiusDp = spotlightCornerDp,
                        anchorTouchPoint = anchorTouchPoint,
                    )
                }
            }
        }
    }

    val onboardingNotifLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        guideNotifGranted = granted
        guidePromotedGranted = ReminderScheduler.canPostPromotedNotifications(context)
        if (granted) {
            uiState.activeSchedule?.let { sched ->
                if (!sched.reminderEnabled) {
                    onUpdateScheduleDirect(sched.copy(reminderEnabled = true))
                }
            }
            coroutineScope.launch { ReminderScheduler.scheduleNext(context) }
            if (liveUpdateSupported && !guidePromotedGranted) {
                haptics.confirm()
                showToast("通知已开启，再开流体云权限即可显示胶囊", false)
            } else {
                haptics.confirm()
                showNotificationGuide = false
                onNotificationGuideCompleted()
                showToast("上课提醒已开启", false)
            }
        } else {
            haptics.reject()
            showNotificationGuide = false
            onNotificationGuideCompleted()
            showToast("未开启通知，可在「设置 → 上课提醒」中开启", true)
        }
    }

    val tabItems = remember {
        listOf(
            LinenTabItem(
                label = "今日",
                icon = CadenceNavIcons.TodayOutline,
                selectedIcon = CadenceNavIcons.TodayFilled,
            ),
            LinenTabItem(
                label = "课表",
                icon = CadenceNavIcons.ScheduleOutline,
                selectedIcon = CadenceNavIcons.ScheduleFilled,
            ),
            LinenTabItem(
                label = "设置",
                icon = CadenceNavIcons.SettingsOutline,
                selectedIcon = CadenceNavIcons.SettingsFilled,
                rotateDegreesOnSelect = 32f,
                iconScale = 0.95f,
            ),
        )
    }

    val sortedTimeSlots = remember(uiState.activeTemplate) {
        uiState.activeTemplate?.sortedSlots.orEmpty()
    }

    // 处理来自桌面小组件或课前提醒通知的 DeepLink（切课表 / 直达课程详情弹窗）
    LaunchedEffect(deepLinkRequest, uiState.isReady, uiState.activeSchedule?.id, uiState.courses) {
        val req = deepLinkRequest ?: return@LaunchedEffect
        if (!uiState.isReady) return@LaunchedEffect

        if (req.scheduleId != null && uiState.activeSchedule?.id != req.scheduleId) {
            if (uiState.allSchedules.any { it.id == req.scheduleId }) {
                onSelectSchedule(req.scheduleId)
                return@LaunchedEffect
            }
        }

        val openInToday = req.courseId != null
        val targetTab = if (openInToday) TAB_TODAY else TAB_SCHEDULE

        val targetCourseId = req.courseId
        var deepGroup: CourseConflictGroup? = null
        var anchorKey: String? = null
        var resolvedDate: LocalDate? = req.date
        if (targetCourseId != null) {
            val foundCourse = uiState.courses.firstOrNull { it.course.id == targetCourseId }
            val foundNode = foundCourse?.nodes?.firstOrNull { it.id == req.nodeId }
                ?: foundCourse?.nodes?.firstOrNull()
            if (foundCourse != null) {
                // 未携带日期的小组件（如周网格）按节点星期映射到本周对应日期
                val dayOfWeek = foundNode?.dayOfWeek ?: foundCourse.nodes.firstOrNull()?.dayOfWeek
                if (resolvedDate == null && dayOfWeek != null) {
                    resolvedDate = LocalDate.now()
                        .with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
                        .plusDays((dayOfWeek - 1).toLong())
                }
            }
            if (foundCourse != null && foundNode != null) {
                val weekNum = uiState.currentWeekInfo?.displayWeek ?: 1
                val item = DayCourseItem(
                    course = foundCourse.course,
                    node = foundNode,
                    isCurrentWeek = weekNum in foundNode.weeks,
                )
                deepGroup = CourseConflictGroup(
                    primary = item,
                    allItems = listOf(item),
                    spanStartNode = item.startNode,
                    spanEndNode = item.endNode,
                )
                if (openInToday && resolvedDate != null) {
                    anchorKey = SharedMotionKeys.courseCard(
                        source = "today_$resolvedDate",
                        courseId = foundCourse.course.id,
                        dayOfWeek = foundNode.dayOfWeek,
                        startSection = foundNode.startNode,
                    )
                }
            }
        }
        if (openInToday && resolvedDate != null) {
            todayTargetDateRequest = resolvedDate
        }

        editorController.dismissImmediate()
        activeTabIndex = targetTab
        lastProgrammaticTarget = targetTab
        if (deepGroup != null) {
            // 冷启动 / 通知直达：先立即全屏落位课程详情再切底层 Tab 与日期，
            // 首帧即覆盖主空间，绝不播放今日页跳日动画或露出今日页；
            // 绑定今日页课程卡锚点，返回时容器可无缝飞回对应卡片。
            // 注意：不能再先调用 primaryController.dismissImmediate()，
            // 其异步 snapTo(0f) 会与直达 snapTo(1f) 竞态导致首帧停在 0f 透明。
            primaryController.openImmediate(
                payload = PrimaryOverlayRoute.CourseDetail(deepGroup, sourceTag = "deeplink"),
                anchorKey = anchorKey,
            )
        } else {
            primaryController.dismissImmediate()
        }
        tabPagerState.scrollToPage(targetTab)
        onDeepLinkConsumed()
    }
    val hasFullOverlay = editorController.isVisible || primaryController.isVisible
    // 「今日」页内置跟手翻日 HorizontalPager，因此仅在「设置」页允许外层向右滑入「课表」，且底栏拖拽/程序化切页期间锁定
    val canSwipeToSchedule by remember(hasFullOverlay) {
        derivedStateOf {
            // 外层仅允许从「设置」向右滑回「课表」；点击切页从设置出发期间也保留手指介入接管能力
            !hasFullOverlay &&
                !isDraggingTabBar &&
                tabPagerState.settledPage == TAB_SETTINGS
        }
    }

    val stableJumpToTodayTab = remember(primaryController, editorController) {
        {
            editorController.dismissImmediate()
            primaryController.dismissImmediate()
            navigateToTab(TAB_TODAY)
        }
    }
    val stableAddCourseFromToday = remember(editorController) {
        // 第三参数由「今日」页按 pageDate 生成的唯一锚点 Key（页头 + / 空态 + 添加课程共用）
        { day: Int?, node: Int?, anchorKey: String? ->
            if (canStartMotionForTab(TAB_TODAY)) {
                openWithSettledTabPager {
                    editorController.open(
                        payload = CourseEditorTarget(
                            prefillDayOfWeek = day,
                            prefillStartNode = node,
                        ),
                        anchorKey = anchorKey,
                        fallbackCornerDp = 22f,
                        ownerTab = TAB_TODAY,
                        scene = ContainerTransformScene.SCENE_B_COMPACT,
                    )
                }
            }
        }
    }
    val stableAddCourseFromWeek = remember(editorController) {
        { day: Int?, node: Int?, step: Int? ->
            if (canStartMotionForTab(TAB_SCHEDULE)) {
                openWithSettledTabPager {
                    val anchor = if (day == null && node == null) {
                        SharedMotionKeys.createAction("week_topbar_add")
                    } else {
                        null
                    }
                    editorController.open(
                        payload = CourseEditorTarget(
                            prefillDayOfWeek = day,
                            prefillStartNode = node,
                            prefillStep = step,
                        ),
                        anchorKey = anchor,
                        fallbackCornerDp = 21f,
                        ownerTab = TAB_SCHEDULE,
                        scene = ContainerTransformScene.SCENE_B_COMPACT,
                    )
                }
            }
        }
    }
    val stableOpenCourseDetailFromToday = remember(primaryController) {
        { group: CourseConflictGroup, sourceTag: String ->
            if (canStartMotionForTab(TAB_TODAY)) {
                openWithSettledTabPager {
                    val p = group.primary
                    primaryController.open(
                        payload = PrimaryOverlayRoute.CourseDetail(group, sourceTag = sourceTag),
                        anchorKey = SharedMotionKeys.courseCard(sourceTag, p.course.id, p.node.dayOfWeek, p.startNode),
                        fallbackCornerDp = 20f,
                        ownerTab = TAB_TODAY,
                        scene = ContainerTransformScene.SCENE_A_WIDE,
                    )
                }
            }
        }
    }
    val stableOpenCourseDetailFromWeek = remember(primaryController) {
        { group: CourseConflictGroup, sourceTag: String ->
            if (canStartMotionForTab(TAB_SCHEDULE)) {
                openWithSettledTabPager {
                    val p = group.primary
                    primaryController.open(
                        payload = PrimaryOverlayRoute.CourseDetail(group, sourceTag = sourceTag),
                        anchorKey = SharedMotionKeys.courseCard(sourceTag, p.course.id, p.node.dayOfWeek, p.startNode),
                        fallbackCornerDp = 12f,
                        ownerTab = TAB_SCHEDULE,
                        scene = ContainerTransformScene.SCENE_B_COMPACT,
                    )
                }
            }
        }
    }
    val stableOpenScheduleSheet = remember { { showQuickScheduleSheet = true } }
    val stableIsSettingsActive = remember(tabPagerState, primaryController, editorController) {
        { !primaryController.isVisible && !editorController.isVisible && tabPagerState.settledPage == TAB_SETTINGS }
    }
    val openSubScreenFromSettings = remember(primaryController) {
        { target: SubScreen, routeKey: String ->
            if (canStartMotionForTab(TAB_SETTINGS)) {
                openWithSettledTabPager {
                    primaryController.open(
                        payload = PrimaryOverlayRoute.SettingsSub(target),
                        anchorKey = SharedMotionKeys.settingItem(routeKey),
                        fallbackCornerDp = LinenCobaltRadius.card.value,
                        ownerTab = TAB_SETTINGS,
                        scene = ContainerTransformScene.SCENE_A_WIDE,
                    )
                }
            }
        }
    }
    val stableOpenScheduleManager = remember(openSubScreenFromSettings) {
        { openSubScreenFromSettings(SubScreen.SCHEDULE_MANAGER, "schedule_manager") }
    }
    val stableOpenTimeTemplates = remember(openSubScreenFromSettings) {
        { openSubScreenFromSettings(SubScreen.TIME_TEMPLATES, "time_templates") }
    }
    val stableOpenSwapManager = remember(openSubScreenFromSettings) {
        { openSubScreenFromSettings(SubScreen.SWAP_MANAGER, "swap_manager") }
    }
    val stableOpenAppearance = remember(openSubScreenFromSettings) {
        { openSubScreenFromSettings(SubScreen.APPEARANCE, "appearance") }
    }
    val stableOpenImportExport = remember(openSubScreenFromSettings) {
        { openSubScreenFromSettings(SubScreen.IMPORT_EXPORT, "import_export") }
    }
    val stableOpenReminder = remember(openSubScreenFromSettings) {
        { openSubScreenFromSettings(SubScreen.REMINDER, "reminder") }
    }
    val stableOpenWidgetHub = remember(openSubScreenFromSettings) {
        { openSubScreenFromSettings(SubScreen.WIDGET_HUB, "widget_hub") }
    }

    CompositionLocalProvider(
        LocalMotionAnchorRegistry provides anchorRegistry,
        LocalMotionEntryOwner provides topEntryOwner,
        LocalMotionDismissOwnedBy provides dismissOwnedBy,
        LocalMotionActiveSources provides tabActiveSources,
        LocalMotionSilentScroll provides silentScrollTargets,
        LocalActiveContextMenuAnchorKey provides courseActionMenuTarget?.anchorKey,
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(colors.paper)
                .pointerInput(Unit) {
                    val touchSlop = viewConfiguration.touchSlop
                    val maxDragXPx = 6.dp.toPx()
                    val maxDragYPx = 8.dp.toPx()
                    val dragDampingXPx = 105.dp.toPx()
                    val dragDampingYPx = 120.dp.toPx()
                    var activePointerId: PointerId? = null
                    var preMenuPointerId: PointerId? = null
                    var dragSessionPointerId: PointerId? = null
                    var postMenuDragPointerId: PointerId? = null
                    var postMenuDragActive = false
                    var menuDragReleaseJob: Job? = null

                    fun cancelMenuDragRelease() {
                        menuDragReleaseJob?.cancel()
                        menuDragReleaseJob = null
                    }

                    fun releaseMenuDrag() {
                        cancelMenuDragRelease()
                        val start = glassMenuSwipeState.menuDragOffset
                        if (latestReducedMotionState.value) {
                            glassMenuSwipeState.menuDragOffset = Offset.Zero
                            return
                        }
                        if (start == Offset.Zero) return
                        menuDragReleaseJob = coroutineScope.launch(start = CoroutineStart.UNDISPATCHED) {
                            glassMenuSwipeState.menuDragReboundDriver.snapTo(start)
                            glassMenuSwipeState.menuDragReboundDriver.animateTo(
                                targetValue = Offset.Zero,
                                animationSpec = latestMenuDragReboundSpring.value,
                                initialVelocity = Offset.Zero,
                            ) {
                                glassMenuSwipeState.menuDragOffset = value
                            }
                        }
                    }

                    fun applyMenuDrag(delta: Offset) {
                        if (latestReducedMotionState.value) {
                            cancelMenuDragRelease()
                            glassMenuSwipeState.menuDragOffset = Offset.Zero
                            return
                        }
                        cancelMenuDragRelease()
                        glassMenuSwipeState.menuDragOffset = Offset(
                            x = JellyPhysics.rubberBand(delta.x, maxDragXPx, dragDampingXPx),
                            y = JellyPhysics.rubberBand(delta.y, maxDragYPx, dragDampingYPx),
                        )
                    }

                    glassMenuSwipeState.cancelDragRebound = { cancelMenuDragRelease() }

                    fun recordPointerPosition(position: Offset, pressed: Boolean) {
                        glassMenuSwipeState.lastPointerPosition = position
                        glassMenuSwipeState.hasLastPointerPosition = true
                        glassMenuSwipeState.lastPointerDown = pressed
                        glassMenuSwipeState.lastPointerEventUptimeMs = SystemClock.uptimeMillis()
                    }

                    awaitPointerEventScope {
                        while (true) {
                            val event = awaitPointerEvent(PointerEventPass.Initial)
                            val changes = event.changes
                            val menuActive = isGlassMenuActiveState.value

                            // 单指追踪：多指参与中断扫选/菜单拖拽会话，不消费事件
                            val participating = changes.count { it.pressed || it.previousPressed }
                            if (participating > 1) {
                                activePointerId = null
                                preMenuPointerId = null
                                dragSessionPointerId = null
                                postMenuDragPointerId = null
                                postMenuDragActive = false
                                glassMenuSwipeState.lastPointerDown = false
                                glassMenuSwipeState.lastPointerEventUptimeMs =
                                    SystemClock.uptimeMillis()
                                glassMenuSwipeState.clearHovered()
                                releaseMenuDrag()
                                continue
                            }
                            val change = changes.firstOrNull { it.pressed || it.previousPressed }
                                ?: changes.firstOrNull()
                                ?: continue

                            if (!menuActive) {
                                val hadMenuDrag = dragSessionPointerId != null ||
                                    postMenuDragPointerId != null ||
                                    postMenuDragActive
                                dragSessionPointerId = null
                                postMenuDragPointerId = null
                                postMenuDragActive = false
                                if (hadMenuDrag) {
                                    preMenuPointerId = null
                                    glassMenuSwipeState.clearHovered()
                                    releaseMenuDrag()
                                }
                            }
                            if (menuActive &&
                                dragSessionPointerId == null &&
                                preMenuPointerId != null
                            ) {
                                val candidate = preMenuPointerId
                                preMenuPointerId = null
                                if (activePointerId == candidate) {
                                    dragSessionPointerId = candidate
                                    glassMenuSwipeState.sessionOrigin =
                                        glassMenuSwipeState.lastPointerPosition
                                    cancelMenuDragRelease()
                                    glassMenuSwipeState.menuDragOffset = Offset.Zero
                                    val initialHover =
                                        glassMenuSwipeState.findActionAt(
                                            glassMenuSwipeState.lastPointerPosition,
                                        )
                                    if (initialHover != null &&
                                        initialHover != glassMenuSwipeState.hoveredAction
                                    ) {
                                        glassMenuSwipeState.hoveredAction = initialHover
                                        glassMenuSwipeState.onHoverTick?.invoke()
                                    }
                                }
                            }

                            val sessionId = dragSessionPointerId
                            if (sessionId != null) {
                                if (change.id == sessionId) {
                                    if (!change.pressed) {
                                        val isCancel = change.isConsumed
                                        change.consume()
                                        val action = if (isCancel) {
                                            null
                                        } else {
                                            glassMenuSwipeState.hoveredAction
                                        }
                                        recordPointerPosition(change.position, pressed = false)
                                        dragSessionPointerId = null
                                        activePointerId = null
                                        preMenuPointerId = null
                                        glassMenuSwipeState.clearHovered()
                                        releaseMenuDrag()
                                        if (action != null) {
                                            glassMenuSwipeState.onAction?.invoke(action)
                                        }
                                    } else if (menuActive) {
                                        change.consume()
                                        activePointerId = sessionId
                                        recordPointerPosition(change.position, pressed = true)
                                        applyMenuDrag(
                                            change.position - glassMenuSwipeState.sessionOrigin,
                                        )
                                        val newHover = glassMenuSwipeState.findActionAt(change.position)
                                        if (newHover != glassMenuSwipeState.hoveredAction) {
                                            glassMenuSwipeState.hoveredAction = newHover
                                            if (newHover != null) {
                                                glassMenuSwipeState.onHoverTick?.invoke()
                                            }
                                        }
                                    }
                                    continue
                                } else {
                                    dragSessionPointerId = null
                                    glassMenuSwipeState.clearHovered()
                                    releaseMenuDrag()
                                }
                            }

                            // 常规状态：仅记录按下单指与最近坐标；仅菜单内直接拖拽激活后才消费事件
                            if (!change.previousPressed && change.pressed) {
                                if (activePointerId == null) {
                                    activePointerId = change.id
                                    recordPointerPosition(change.position, pressed = true)
                                    preMenuPointerId = if (menuActive) null else change.id
                                    if (menuActive) {
                                        val bounds = glassMenuSwipeState.menuBounds
                                        if (bounds != null && bounds.contains(change.position)) {
                                            postMenuDragPointerId = change.id
                                            postMenuDragActive = false
                                            glassMenuSwipeState.sessionOrigin = change.position
                                        }
                                    }
                                } else if (activePointerId != change.id) {
                                    activePointerId = null
                                    preMenuPointerId = null
                                    postMenuDragPointerId = null
                                    postMenuDragActive = false
                                    glassMenuSwipeState.lastPointerDown = false
                                    glassMenuSwipeState.lastPointerEventUptimeMs =
                                        SystemClock.uptimeMillis()
                                    glassMenuSwipeState.clearHovered()
                                    releaseMenuDrag()
                                }
                            } else if (change.pressed) {
                                if (change.id == activePointerId) {
                                    recordPointerPosition(change.position, pressed = true)
                                    if (menuActive && postMenuDragPointerId == change.id) {
                                        val delta =
                                            change.position - glassMenuSwipeState.sessionOrigin
                                        if (!postMenuDragActive &&
                                            hypot(delta.x.toDouble(), delta.y.toDouble()) > touchSlop
                                        ) {
                                            postMenuDragActive = true
                                        }
                                        if (postMenuDragActive) {
                                            change.consume()
                                            applyMenuDrag(delta)
                                        }
                                    }
                                }
                            } else if (change.previousPressed) {
                                if (change.id == postMenuDragPointerId) {
                                    if (postMenuDragActive) {
                                        change.consume()
                                    }
                                    postMenuDragPointerId = null
                                    postMenuDragActive = false
                                    releaseMenuDrag()
                                }
                                if (change.id == activePointerId) {
                                    activePointerId = null
                                }
                                if (change.id == preMenuPointerId) {
                                    preMenuPointerId = null
                                }
                                recordPointerPosition(change.position, pressed = false)
                            }
                        }
                    }
                },
        ) {
            val hasRootGlassOverlay = showQuickScheduleSheet ||
                weekPickerRequest != null ||
                lastWeekPickerRequest != null ||
                pendingDeleteItem != null ||
                showNotificationGuide ||
                activeToast != null
            LaunchedEffect(hasRootGlassOverlay) {
                if (hasRootGlassOverlay) {
                    rootOverlayBackdrop.isPaused = false
                } else {
                    // 等待抽屉/弹窗/Toast 退场动画播完再暂停录制，杜绝退场中途闪烁
                    kotlinx.coroutines.delay(420L)
                    rootOverlayBackdrop.isPaused = true
                }
            }

            // 根级 Z=0/Z=1/Z=2 页面栈：包裹为按需硬件模糊源，供全局抽屉、对话框与 Toast 实时采样（严格兄弟防自采）
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .cadenceGlassSource(rootOverlayBackdrop),
            ) {
            // Z=0 底层主空间画布：3-Tab 内容与底部悬浮横向展开 Tab 栏统一置于同一景深层，
            // 自身持不透明 colors.paper 底色（防止 BlurEffect 边缘采样透明像素），压暗层剥离至独立全屏 DepthScrimOverlay。
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .depthBackgroundTransition(
                        depthProgressProvider = {
                            maxOf(
                                primaryController.effectiveDepthProgress,
                                editorController.effectiveDepthProgress,
                            )
                        },
                        reducedMotion = reducedMotion,
                        isOccludedProvider = {
                            !primaryController.isPredictiveBackInFlight &&
                                !editorController.isPredictiveBackInFlight &&
                                (primaryController.isRestingOpaqueFullscreen ||
                                    editorController.isRestingOpaqueFullscreen)
                        },
                    )
                    .background(colors.paper)
                    .blockUnderlyingTouches {
                        primaryController.shouldBlockUnderlyingTouches ||
                            editorController.shouldBlockUnderlyingTouches
                    },
            ) {
                val isMainRestingOccluded = !primaryController.isPredictiveBackInFlight &&
                    !editorController.isPredictiveBackInFlight &&
                    (primaryController.isRestingOpaqueFullscreen ||
                        editorController.isRestingOpaqueFullscreen)
                LaunchedEffect(isMainRestingOccluded) {
                    mainGlassBackdrop.isPaused = isMainRestingOccluded
                }
                mainGlassBackdrop.invalidationProvider = {
                    val activeTab = tabPagerState.currentPage
                    val scrollVal = mainGlassScrollTracker.readScrollValue(activeTab)
                    val pagerFrac = (tabPagerState.currentPageOffsetFraction * 2048f).toInt()
                    (activeTab shl 24) xor (scrollVal shl 4) xor pagerFrac
                }
                mainGlassBackdrop.activeScrollProvider = {
                    val activeTab = tabPagerState.currentPage
                    mainGlassScrollTracker.isScrolling(activeTab) ||
                        tabPagerState.isScrollInProgress
                }

                // Z=0 页面内容独立录制层：包含底色/壁纸背景与 3-Tab Pager，但不包含底部悬浮胶囊，
                // 同时作为长按上下文菜单截帧源与底部悬浮胶囊 Dock 的零额外开销实时模糊源（严格兄弟关系防自采样）
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .cadenceGlassSource(mainGlassBackdrop)
                        .background(colors.paper),
                ) {
                    // 双层夹心·背景主雪层（占 ~83%）：位于暖纸底与 3-Tab 卡片之间，穿过卡片间隙与留白，完全不遮字
                    ChristmasSnowField(
                        controller = snowController,
                        layer = ChristmasSnowLayer.BACKGROUND,
                        modifier = Modifier.fillMaxSize(),
                    )
                    // 3 个主 Tab 全量常驻（beyondViewportPageCount = 2），切「设置」或回「今日」零建树、零销毁嵌套 Pager
                    CompositionLocalProvider(
                        LocalChristmasSnowBackdropActive provides (snowController.isActive > 0.5f),
                        LocalMainGlassScrollTracker provides mainGlassScrollTracker,
                    ) {
                    val latestProgrammaticForPagerDrag by rememberUpdatedState(isProgrammaticTabSwitch)
                    val latestCanInterceptPagerDrag by rememberUpdatedState(canSwipeToSchedule)
                    val latestCancelForPagerDrag by rememberUpdatedState {
                        cancelProgrammaticTabSwitchForUserGesture()
                    }
                    HorizontalPager(
                        state = tabPagerState,
                        userScrollEnabled = canSwipeToSchedule,
                        beyondViewportPageCount = 2,
                        key = { it },
                        modifier = Modifier
                            .fillMaxSize()
                            .pointerInput(Unit) {
                                val touchSlop = viewConfiguration.touchSlop
                                awaitPointerEventScope {
                                    var activePointerId: PointerId? = null
                                    var downX = 0f
                                    var downY = 0f
                                    while (true) {
                                        val event = awaitPointerEvent(PointerEventPass.Initial)
                                        val downChange = event.changes.firstOrNull {
                                            it.pressed && !it.previousPressed
                                        }
                                        if (downChange != null && activePointerId == null) {
                                            activePointerId = downChange.id
                                            downX = downChange.position.x
                                            downY = downChange.position.y
                                        }
                                        val tracked = activePointerId?.let { id ->
                                            event.changes.firstOrNull { it.id == id }
                                        }
                                        if (tracked == null) continue
                                        if (!tracked.pressed) {
                                            activePointerId = null
                                            continue
                                        }
                                        val dx = abs(tracked.position.x - downX)
                                        val dy = abs(tracked.position.y - downY)
                                        if (
                                            latestProgrammaticForPagerDrag &&
                                            latestCanInterceptPagerDrag &&
                                            dx > touchSlop &&
                                            dx > dy * 1.2f
                                        ) {
                                            // 手指横向介入：立即取消点击切页任务并交还 Pager 手势跟手
                                            latestCancelForPagerDrag()
                                            activePointerId = null
                                        }
                                    }
                                }
                            },
                    ) { page ->
                    CompositionLocalProvider(LocalMotionTabIndex provides page) {
                        Box(modifier = Modifier.fillMaxSize()) {
                            when (page) {
                            TAB_TODAY -> TodayScheduleScreen(
                                schedule = uiState.activeSchedule,
                                timeSlots = sortedTimeSlots,
                                courses = uiState.courses,
                                swaps = uiState.swaps,
                                getDayCourses = getDayCourses,
                                layoutStyle = uiState.preferences.todayLayoutStyle,
                                requestedDate = todayTargetDateRequest,
                                onRequestedDateConsumed = { todayTargetDateRequest = null },
                                onAddCourse = stableAddCourseFromToday,
                                onOpenCourseDetail = stableOpenCourseDetailFromToday,
                                onRequestCourseMenu = requestCourseMenu,
                            )

                            TAB_SCHEDULE -> WeekScheduleScreen(
                                schedule = uiState.activeSchedule,
                                timeSlots = sortedTimeSlots,
                                courses = uiState.courses,
                                swaps = uiState.swaps,
                                currentWeekInfo = uiState.currentWeekInfo,
                                buildWeekGrid = buildWeekGrid,
                                onJumpToTodayTab = stableJumpToTodayTab,
                                onAddCourse = stableAddCourseFromWeek,
                                onOpenCourseDetail = stableOpenCourseDetailFromWeek,
                                onRequestCourseMenu = requestCourseMenu,
                                onSwitchScheduleHint = stableOpenScheduleSheet,
                                onRequestOpenWeekPicker = stableOpenWeekPicker,
                            )

                            TAB_SETTINGS -> SettingsTab(
                                uiState = uiState,
                                isSettingsActiveProvider = stableIsSettingsActive,
                                onOpenScheduleManager = stableOpenScheduleManager,
                                onOpenTimeTemplates = stableOpenTimeTemplates,
                                onOpenSwapManager = stableOpenSwapManager,
                                onOpenAppearance = stableOpenAppearance,
                                onOpenImportExport = stableOpenImportExport,
                                onOpenReminder = stableOpenReminder,
                                onOpenWidgetHub = stableOpenWidgetHub,
                                onHapticsEnabledChange = onHapticsEnabledChange,
                                onMotionSpeedChange = onMotionSpeedChange,
                                onTodayLayoutStyleChange = onTodayLayoutStyleChange,
                            )
                            }
                        }
                    }
                    }
                    }
                }

                // 底部悬浮横向展开 Tab 栏与主空间同层，随母页同步进出景深模糊；
                // 仅在静止态（!anchorRegistry.isUpdatesFrozen）上报底栏真实上沿坐标，防止景深缩放期间视差漂移。
                CompositionLocalProvider(LocalGlassBackdrop provides mainGlassBackdrop) {
                    CadenceFloatingTabOverlay(
                        tabPagerState = tabPagerState,
                        activeTabIndex = activeTabIndex,
                        isDraggingTabBar = isDraggingTabBar,
                        isProgrammaticTabSwitch = isProgrammaticTabSwitch,
                        isTapPagerDriven = isTapPagerDriven,
                        items = tabItems,
                        onSelect = { tab, fromDragRelease ->
                            // 底栏切页前先原子清场，杜绝旧 Tab 的源快照跨页滞留
                            if (editorController.isVisible) editorController.dismissImmediate()
                            if (primaryController.isVisible) primaryController.dismissImmediate()
                            navigateToTab(tab, animate = true, fromDragRelease = fromDragRelease)
                        },
                        onDragStateChanged = { dragging ->
                            isDraggingTabBar = dragging
                            if (dragging) {
                                // 底栏拖拽介入时统一收口程序化切页任务与点击跟手令牌，交由拖拽状态机接管
                                cancelProgrammaticTabSwitchForUserGesture()
                            }
                        },
                        onBarTopPositioned = { barTopPx ->
                            anchorRegistry.updateBottomOccludingTopPx(barTopPx)
                        },
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .graphicsLayer {
                                // 仅做绘制期退让，不改变布局测量，不影响 onBarTopPositioned 的锚点保护
                                val depth = maxOf(
                                    primaryController.effectiveDepthProgress,
                                    editorController.effectiveDepthProgress,
                                )
                                val menuVisibility = courseMenuDockAlphaState.value
                                // 路线 B 深浅模式均为克制深墨/暗浮层，容器过渡统一做轻微景深跟随，不再需要深色特判下沉淡出
                                translationY = 8.dp.toPx() * depth
                                alpha = (1f - depth * 0.25f).coerceIn(0.75f, 1f) * menuVisibility
                            },
                    )
                }
            }

            // Z=0 与 Z=1 之间的独立 100% 全屏压暗层（不随底层 0.95f 缩放，彻底消除四周露白边与硬边矩形灰块）
            DepthScrimOverlay(
                depthProgressProvider = {
                    maxOf(
                        primaryController.effectiveDepthProgress,
                        editorController.effectiveDepthProgress,
                    )
                },
                isDark = colors.isDark,
                reducedMotion = reducedMotion,
                isOccludedProvider = {
                    !primaryController.isPredictiveBackInFlight &&
                        !editorController.isPredictiveBackInFlight &&
                        (primaryController.isRestingOpaqueFullscreen ||
                            editorController.isRestingOpaqueFullscreen)
                },
                modifier = Modifier.zIndex(0.5f),
            )

            // Z=1 第一层容器变形浮层：承载 7 个二级设置页 + 同窗口全屏 CourseDetailScreen；
            // 注意：绝不能在空载的 Z=1 兄弟节点上常驻全屏 pointerInput（会截断下层 Z=0 主页命中测试），
            // 仅当 Z=1 自身可见且 Z=2 盖在上方时，由 ContainerTransformHost 内部按需拦截触摸。
            val activeSchedule = uiState.activeSchedule
            ContainerTransformHost(
                controller = primaryController,
                predictiveBackEnabled = !editorController.isVisible && pendingDeleteItem == null && courseActionMenuTarget == null && !showNotificationGuide,
                blockTouches = editorController.shouldBlockUnderlyingTouches,
                modifier = Modifier
                    .fillMaxSize()
                    .zIndex(1f)
                    .depthBackgroundTransition(
                        depthProgressProvider = { editorController.effectiveDepthProgress },
                        reducedMotion = reducedMotion,
                        isOccludedProvider = {
                            !editorController.isPredictiveBackInFlight &&
                                editorController.isRestingOpaqueFullscreen
                        },
                    ),
            ) { route, dismissPrimary ->
                when (route) {
                    is PrimaryOverlayRoute.CourseDetail -> CourseDetailScreen(
                        initialGroup = route.initialGroup,
                        allCourses = uiState.courses,
                        timeSlots = sortedTimeSlots,
                        onBack = dismissPrimary,
                        onEditCourse = { courseId ->
                            val found = uiState.courses.firstOrNull { it.course.id == courseId }
                            if (found != null) {
                                editorController.open(
                                    payload = CourseEditorTarget(editingCourse = found),
                                    anchorKey = null,
                                    fallbackCornerDp = 20f,
                                    ownerTab = primaryController.currentEntry?.ownerTab,
                                )
                            }
                        },
                        onRequestDelete = { item -> pendingDeleteItem = item },
                        onCopyRoom = { room ->
                            context.getSystemService(ClipboardManager::class.java)
                                ?.setPrimaryClip(ClipData.newPlainText("教室", room))
                            showToast("已复制：$room", false)
                        },
                        onAnchorInvalidated = { primaryController.invalidateAnchor() },
                        totalWeeks = (uiState.activeSchedule?.totalWeeks ?: 16).coerceAtLeast(1),
                        currentWeek = uiState.currentWeekInfo?.actualWeek,
                    )

                    is PrimaryOverlayRoute.SettingsSub -> when (route.screen) {
                        SubScreen.NONE -> Unit

                        SubScreen.SCHEDULE_MANAGER -> ScheduleManagerScreen(
                            schedules = uiState.allSchedules,
                            activeScheduleId = uiState.activeSchedule?.id,
                            templates = uiState.allTemplates,
                            onBack = dismissPrimary,
                            onSelectSchedule = { id ->
                                onSelectSchedule(id)
                                showToast("已切换课表", false)
                            },
                            onSaveSchedule = { entity, switchToIt ->
                                onSaveSchedule(entity, switchToIt) { msg -> showToast(msg, false) }
                            },
                            onDeleteSchedule = { entity ->
                                onDeleteSchedule(entity) { result ->
                                    result.fold(
                                        onSuccess = { showToast("已删除「${entity.name}」", false) },
                                        onFailure = { e ->
                                            haptics.reject()
                                            showToast(e.message ?: "删除失败", true)
                                        },
                                    )
                                }
                            },
                            onValidationError = { msg -> showToast(msg, true) },
                            onDismissToast = { activeToast = null },
                        )

                        SubScreen.TIME_TEMPLATES -> TimeTemplateScreen(
                            templates = uiState.allTemplates,
                            allSchedules = uiState.allSchedules,
                            activeSchedule = uiState.activeSchedule,
                            onBack = dismissPrimary,
                            onBindTemplateToActiveSchedule = { templateId ->
                                onBindTemplateToActiveSchedule(templateId) {
                                    showToast("已应用到当前课表", false)
                                }
                            },
                            onSaveTemplate = { template, slots ->
                                onSaveTemplate(template, slots) { msg -> showToast(msg, false) }
                            },
                            onDeleteTemplate = { template ->
                                onDeleteTemplate(template) { result ->
                                    result.fold(
                                        onSuccess = { showToast("已删除「${template.name}」", false) },
                                        onFailure = { e ->
                                            haptics.reject()
                                            showToast(e.message ?: "删除失败", true)
                                        },
                                    )
                                }
                            },
                            onValidationError = { msg -> showToast(msg, true) },
                        )

                        SubScreen.SWAP_MANAGER -> if (activeSchedule != null) {
                            SwapScreen(
                                schedule = activeSchedule,
                                swaps = uiState.swaps,
                                calculateCurrentWeek = calculateCurrentWeek,
                                onBack = dismissPrimary,
                                onSaveSwap = { swap ->
                                    onSaveSwap(swap) {
                                        showToast("调休已保存", false)
                                    }
                                },
                                onDeleteSwap = { swapId ->
                                    onDeleteSwap(swapId) {
                                        showToast("已删除调休", false)
                                    }
                                },
                                onValidationError = { msg -> showToast(msg, true) },
                                onDismissToast = { activeToast = null },
                            )
                        }

                        SubScreen.APPEARANCE -> if (activeSchedule != null) {
                            AppearanceScreen(
                                schedule = activeSchedule,
                                timeSlots = sortedTimeSlots,
                                courses = uiState.courses,
                                swaps = uiState.swaps,
                                currentWeekInfo = uiState.currentWeekInfo,
                                buildWeekGrid = buildWeekGrid,
                                themeMode = uiState.preferences.themeMode,
                                colorScheme = uiState.preferences.colorScheme,
                                displayFont = uiState.preferences.displayFont,
                                christmasSnowEnabled = uiState.preferences.christmasSnowEnabled,
                                glassBlurEnabled = uiState.preferences.glassBlurEnabled,
                                onBack = dismissPrimary,
                                onUpdateSchedule = onUpdateScheduleDirect,
                                onThemeModeChange = onThemeModeChange,
                                onColorSchemeChange = onColorSchemeChange,
                                onDisplayFontChange = onDisplayFontChange,
                                onChristmasSnowEnabledChange = onChristmasSnowEnabledChange,
                                onGlassBlurEnabledChange = onGlassBlurEnabledChange,
                                onToast = showToast,
                            )
                        }

                        SubScreen.IMPORT_EXPORT -> ImportExportScreen(
                            activeSchedule = uiState.activeSchedule,
                            coursesCount = uiState.courses.size,
                            onBack = dismissPrimary,
                            onParsePdfUri = onParsePdfUri,
                            onImportParsedCourses = onImportParsedCourses,
                            onBuildJsonBackup = onBuildJsonBackup,
                            onRestoreJsonBackup = onRestoreJsonBackup,
                            onBuildIcsContent = onBuildIcsContent,
                            onCelebrateSuccess = { msg ->
                                confettiTrigger++
                                // 导入成功需要立即切回课表：先原子清场，避免设置二级页快照跨 Tab 滞留
                                primaryController.dismissImmediate()
                                navigateToTab(TAB_SCHEDULE, animate = false)
                                showToast(msg, false)
                            },
                            onToast = showToast,
                        )

                        SubScreen.REMINDER -> if (activeSchedule != null) {
                            ReminderSettingsScreen(
                                schedule = activeSchedule,
                                onBack = dismissPrimary,
                                onUpdateSchedule = onUpdateScheduleDirect,
                                onToast = showToast,
                            )
                        }

                        SubScreen.WIDGET_HUB -> WidgetHubScreen(
                            onBack = dismissPrimary,
                            onToast = showToast,
                        )
                    }
                }
            }

            // Z=1 与 Z=2 之间的独立 100% 全屏压暗层
            DepthScrimOverlay(
                depthProgressProvider = { editorController.effectiveDepthProgress },
                isDark = colors.isDark,
                reducedMotion = reducedMotion,
                isOccludedProvider = {
                    !editorController.isPredictiveBackInFlight &&
                        editorController.isRestingOpaqueFullscreen
                },
                modifier = Modifier.zIndex(1.5f),
            )

            // Z=2 第二层容器变形浮层：承载全屏课程新建 / 编辑页（支持从顶栏 `+` 原位展开或从详情页双层叠加推入）
            ContainerTransformHost(
                controller = editorController,
                predictiveBackEnabled = pendingDeleteItem == null && courseActionMenuTarget == null && !showNotificationGuide,
                modifier = Modifier
                    .fillMaxSize()
                    .zIndex(2f),
            ) { currentTarget, dismissEditor ->
                if (activeSchedule != null) {
                    CourseEditorScreen(
                        schedule = activeSchedule,
                        timeSlots = sortedTimeSlots,
                        existingCourseCount = uiState.courses.size,
                        target = currentTarget,
                        onBack = dismissEditor,
                        onValidationError = { msg -> showToast(msg, true) },
                        onSaveCourse = { courseEntity, nodeEntities ->
                            val isUpdate = courseEntity.id != 0L
                            onSaveCourse(courseEntity, nodeEntities) {
                                // 从「今日」空态新增成功后，原「+ 添加课程」胶囊会消失；
                                // 主动失效锚点，让收起统一走引擎已有的原位微缩淡出兜底，绝不飞向空槽。
                                if (SharedMotionKeys.isTodayEmptyAdd(editorController.currentEntry?.anchorKey)) {
                                    editorController.invalidateAnchor()
                                }
                                dismissEditor()
                                showToast(if (isUpdate) "课程已更新" else "已添加课程「${courseEntity.name}」", false)
                            }
                        },
                    )
                }
            }
            } // end rootOverlayBackdrop source Box (Z=0/Z=1/Z=2)

            CompositionLocalProvider(LocalGlassBackdrop provides rootOverlayBackdrop) {
            // 课表顶栏快捷切换课表抽屉（常驻组合，退场完成后再收状态）
            QuickScheduleSwitchSheet(
                visible = showQuickScheduleSheet,
                schedules = uiState.allSchedules,
                activeScheduleId = uiState.activeSchedule?.id,
                onSelectSchedule = { id ->
                    onSelectSchedule(id)
                    showToast("已切换课表", false)
                },
                onOpenFullManager = {
                    primaryController.open(
                        payload = PrimaryOverlayRoute.SettingsSub(SubScreen.SCHEDULE_MANAGER),
                        anchorKey = null,
                        fallbackCornerDp = 16f,
                        ownerTab = tabPagerState.settledPage,
                    )
                },
                onDismiss = { showQuickScheduleSheet = false },
            )

            // 周次选择底部抽屉（与全局 LinenModalBottomSheet 统一物理弹簧、快照退场与预测性返回）
            val activeWeekPicker = lastWeekPickerRequest
            if (activeWeekPicker != null) {
                WeekPickerBottomSheet(
                    visible = weekPickerRequest != null,
                    totalWeeks = activeWeekPicker.totalWeeks,
                    selectedWeek = activeWeekPicker.selectedWeek,
                    currentWeekInfo = activeWeekPicker.currentWeekInfo,
                    onSelectWeek = activeWeekPicker.onSelectWeek,
                    onBackToCurrentWeek = activeWeekPicker.onBackToCurrentWeek,
                    onDismiss = { weekPickerRequest = null },
                    onDismissFinished = {
                        if (weekPickerRequest == null) {
                            lastWeekPickerRequest = null
                        }
                    },
                )
            }

        // 长按课程卡/课块：一次性模糊背景快照 + 冷雾玻璃动作菜单（低于模态对话框与 Toast 层级）
        CourseGlassActionMenuOverlay(
            target = courseActionMenuTarget,
            swipeState = glassMenuSwipeState,
            onDismiss = {
                courseMenuRequestJob?.cancel()
                courseActionMenuTarget = null
            },
            onOpenDetail = { group, sourceTag ->
                val fromToday = sourceTag.startsWith("today")
                val ownerTab = if (fromToday) TAB_TODAY else TAB_SCHEDULE
                val fallbackCorner = if (fromToday) 20f else 12f
                if (canStartMotionForTab(ownerTab)) {
                    openWithSettledTabPager {
                        val primary = group.primary
                        primaryController.open(
                            payload = PrimaryOverlayRoute.CourseDetail(group, sourceTag = sourceTag),
                            anchorKey = SharedMotionKeys.courseCard(
                                source = sourceTag,
                                courseId = primary.course.id,
                                dayOfWeek = primary.node.dayOfWeek,
                                startSection = primary.startNode,
                            ),
                            fallbackCornerDp = fallbackCorner,
                            ownerTab = ownerTab,
                            scene = if (sourceTag.startsWith("today")) {
                                ContainerTransformScene.SCENE_A_WIDE
                            } else {
                                ContainerTransformScene.SCENE_B_COMPACT
                            },
                        )
                    }
                }
            },
            onEdit = { courseId, sourceTag ->
                val found = uiState.courses.firstOrNull { it.course.id == courseId }
                if (found != null) {
                    val ownerTab = if (sourceTag.startsWith("today")) TAB_TODAY else TAB_SCHEDULE
                    editorController.open(
                        payload = CourseEditorTarget(editingCourse = found),
                        anchorKey = null,
                        fallbackCornerDp = 20f,
                        ownerTab = ownerTab,
                    )
                }
            },
            onCopyRoom = { room ->
                context.getSystemService(ClipboardManager::class.java)
                    ?.setPrimaryClip(ClipData.newPlainText("教室", room))
                showToast("已复制：$room", false)
            },
            onDelete = { primary -> pendingDeleteItem = primary },
            modifier = Modifier.zIndex(9f),
        )

        // 删除课程确认模态对话框
        val targetDelete = pendingDeleteItem
        val targetCourseNodeCount = remember(targetDelete, uiState.courses) {
            if (targetDelete == null) 0
            else uiState.courses.firstOrNull { it.course.id == targetDelete.course.id }?.nodes?.size ?: 1
        }
        LinenModalDialog(
            visible = targetDelete != null,
            onDismissRequest = { pendingDeleteItem = null },
            title = if (targetDelete != null) "删除「${targetDelete.course.name}」" else "",
            modifier = Modifier.zIndex(10f),
            dismissButton = {
                LinenSecondaryButton(
                    text = "取消",
                    onClick = {
                        haptics.click()
                        pendingDeleteItem = null
                    },
                )
            },
            confirmButton = {
                LinenSecondaryButton(
                    text = if (targetCourseNodeCount > 1) "删除整门课" else "删除",
                    isDanger = true,
                    onClick = {
                        val item = targetDelete ?: return@LinenSecondaryButton
                        haptics.confirm()
                        pendingDeleteItem = null
                        primaryController.invalidateAnchor()
                        onDeleteWholeCourse(item.course.id) {
                            primaryController.dismiss()
                            showToast("已删除「${item.course.name}」", false)
                        }
                    },
                )
            },
        ) {
            if (targetDelete != null && targetCourseNodeCount > 1) {
                val slotDesc = "${WeekRangeFormatter.dayOfWeekFullLabel(targetDelete.node.dayOfWeek)} 第 ${targetDelete.startNode}-${targetDelete.endNode} 节"
                LinenSecondaryButton(
                    text = "仅删除本时段（$slotDesc）",
                    onClick = {
                        haptics.confirm()
                        pendingDeleteItem = null
                        primaryController.invalidateAnchor()
                        onDeleteCourseNode(targetDelete.course.id, targetDelete.node.id) {
                            primaryController.dismiss()
                            showToast("已删除该时段", false)
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }

        // 首次使用通知与流体云权限引导弹窗
        LinenModalDialog(
            visible = showNotificationGuide && pendingDeleteItem == null,
            onDismissRequest = {
                showNotificationGuide = false
                onNotificationGuideCompleted()
            },
            title = "开启上课提醒",
            modifier = Modifier.zIndex(10f),
            dismissButton = {
                LinenSecondaryButton(
                    text = "暂不开启",
                    onClick = {
                        haptics.click()
                        showNotificationGuide = false
                        onNotificationGuideCompleted()
                    },
                )
            },
            confirmButton = {
                LinenPrimaryButton(
                    text = if (!guideNotifGranted) "开启" else "开启流体云权限",
                    onClick = {
                        haptics.click()
                        if (!guideNotifGranted) {
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                onboardingNotifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                            } else {
                                showNotificationGuide = false
                                onNotificationGuideCompleted()
                                openAppNotificationSettings(context)
                            }
                        } else {
                            uiState.activeSchedule?.let { sched ->
                                if (!sched.reminderEnabled) {
                                    onUpdateScheduleDirect(sched.copy(reminderEnabled = true))
                                }
                            }
                            coroutineScope.launch { ReminderScheduler.scheduleNext(context) }
                            showNotificationGuide = false
                            onNotificationGuideCompleted()
                            openPromotedNotificationSettings(context)
                        }
                    },
                )
            },
        ) {
            Column {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(colors.well, LinenCobaltRadius.ControlShape)
                        .border(LinenCobaltStroke.hairline, colors.hairline, LinenCobaltRadius.ControlShape)
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "通知权限",
                            color = colors.ink,
                            style = LinenCobaltTypography.rowLabel,
                            modifier = Modifier.weight(1f),
                        )
                        LinenStatusBadge(
                            text = if (guideNotifGranted) "已开启" else "未开启",
                            tone = if (guideNotifGranted) {
                                LinenStatusBadgeTone.SUCCESS
                            } else {
                                LinenStatusBadgeTone.NEUTRAL
                            },
                        )
                    }
                    if (liveUpdateSupported) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "流体云 / 实况通知",
                                color = colors.ink,
                                style = LinenCobaltTypography.rowLabel,
                                modifier = Modifier.weight(1f),
                            )
                            LinenStatusBadge(
                                text = if (guidePromotedGranted) "已开启" else "未开启",
                                tone = if (guidePromotedGranted) {
                                    LinenStatusBadgeTone.SUCCESS
                                } else {
                                    LinenStatusBadgeTone.NEUTRAL
                                },
                            )
                        }
                    }
                }
            }
        }

        // 双层夹心·前景极稀失焦层（占 ~17%）：大柔光雪粒极低透明轻掠底栏深绿胶囊与卡片边缘，零遮字
        ChristmasSnowField(
            controller = snowController,
            layer = ChristmasSnowLayer.FOREGROUND,
            modifier = Modifier.fillMaxSize(),
        )

        // 彩带 / 圣诞雪花撒花叠加层（PDF 导入 / 备份恢复成功触发，减弱动态效果自动跳过）
        ConfettiBurstOverlay(
            trigger = confettiTrigger,
            modifier = Modifier.fillMaxSize(),
        )

            // 悬浮提示微胶囊：课程详情页底部有常驻操作区时上移，避免遮住「编辑课程 / 删除课程」
            val isCourseDetailOverlay = hasFullOverlay &&
                primaryController.activePayload is PrimaryOverlayRoute.CourseDetail
            LinenToastOverlay(
                toast = activeToast,
                onDismiss = { activeToast = null },
                bottomPadding = when {
                    // 详情页底部单行操作区 76dp（12dp 顶距 + 54dp 按钮 + 10dp 底距），再留 16dp 安全距
                    isCourseDetailOverlay -> 92.dp
                    hasFullOverlay -> 20.dp
                    else -> LinenCobaltSpacing.bottomNavHeight +
                        LinenCobaltSpacing.floatingDockBottomMargin + 12.dp
                },
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .zIndex(12f),
            )
            } // end LocalGlassBackdrop provides rootOverlayBackdrop

            // 冷启动课程深链首帧遮罩：详情尚未落位前保持纸面纯色，绝不露出底层课表 / 今日页
            val awaitingCourseDeepLink = deepLinkRequest?.courseId != null &&
                !primaryController.isVisible && !editorController.isVisible
            if (awaitingCourseDeepLink) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .zIndex(10f)
                        .background(colors.paper),
                )
            }
        }
    }
}

@Composable
private fun CadenceFloatingTabOverlay(
    tabPagerState: PagerState,
    activeTabIndex: Int,
    isDraggingTabBar: Boolean,
    isProgrammaticTabSwitch: Boolean,
    isTapPagerDriven: Boolean,
    items: List<LinenTabItem>,
    onSelect: (targetIndex: Int, fromDragRelease: Boolean) -> Unit,
    onDragStateChanged: (Boolean) -> Unit,
    onBarTopPositioned: (Float) -> Unit,
    modifier: Modifier = Modifier,
) {
    // 跟手联动范围：用户手动横滑外层 Pager、或点击切页的程序化滚动期间，底栏几何统一由 Pager 连续进度驱动；
    // 底栏自身拖拽 / 拖拽松手回弹仍由底栏拖拽状态机接管，保留既有果冻与橡皮筋手感。
    val isPagerDriven by remember(
        tabPagerState,
        isDraggingTabBar,
        isProgrammaticTabSwitch,
        isTapPagerDriven,
    ) {
        derivedStateOf {
            !isDraggingTabBar && (
                isTapPagerDriven ||
                    (!isProgrammaticTabSwitch && tabPagerState.isScrollInProgress)
                )
        }
    }
    LinenFloatingTabBar(
        items = items,
        selectedIndex = activeTabIndex,
        onSelect = { target -> onSelect(target, false) },
        onSelectWithSource = onSelect,
        onDragProgressChanged = { rawProgress ->
            // 底栏拖拽期间：底栏 dragProgress 为唯一数据源，单向逐帧镜像驱动 Pager，
            // 使用 Compose Foundation 1.12.1 同步 API requestScrollToPage 避免协程风暴
            val (page, offsetFraction) = mapContinuousProgressToPager(
                progress = rawProgress,
                pageCount = TAB_SETTINGS + 1,
            )
            tabPagerState.requestScrollToPage(page, offsetFraction)
        },
        onDragStateChanged = onDragStateChanged,
        swipePositionProvider = { tabPagerState.currentPage + tabPagerState.currentPageOffsetFraction },
        isSwipeActive = isPagerDriven,
        showBottomScrim = false,
        onBarTopPositioned = onBarTopPositioned,
        modifier = modifier,
    )
}

@Composable
private fun SettingsTab(
    uiState: MainUiState,
    isSettingsActiveProvider: () -> Boolean,
    onOpenScheduleManager: () -> Unit,
    onOpenTimeTemplates: () -> Unit,
    onOpenSwapManager: () -> Unit,
    onOpenAppearance: () -> Unit,
    onOpenImportExport: () -> Unit,
    onOpenReminder: () -> Unit,
    onOpenWidgetHub: () -> Unit,
    onHapticsEnabledChange: (Boolean) -> Unit,
    onMotionSpeedChange: (MotionSpeedPreset) -> Unit,
    onTodayLayoutStyleChange: (TodayLayoutStyle) -> Unit,
) {
    val colors = LocalLinenColors.current
    val haptics = LocalLinenHaptics.current
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scrollState = rememberScrollState()
    val anchorRegistry = LocalMotionAnchorRegistry.current
    val settingsPageBoundsHolder = remember { arrayOfNulls<Rect>(1) }
    val settingsPageCoordsHolder = remember { arrayOfNulls<LayoutCoordinates>(1) }
    val settingsTopBarCoordsHolder = remember { arrayOfNulls<LayoutCoordinates>(1) }
    var topBarBottomPx by remember { mutableFloatStateOf(0f) }
    // 实时视口：优先读取 LayoutCoordinates（仅在无景深缩放态被调用），回退到静止缓存；
    // 转场飞行期间由快照里起飞前缓存的 viewportClipRect 生效，绝不读 0.95f 缩放坐标。
    val settingsViewportProvider = remember {
        {
            val page = settingsPageCoordsHolder[0]?.takeIf { it.isAttached }?.boundsInRoot()
                ?: settingsPageBoundsHolder[0]
            val top = settingsTopBarCoordsHolder[0]?.takeIf { it.isAttached }?.boundsInRoot()?.bottom
                ?: topBarBottomPx
            if (page != null && top > 0f) {
                Rect(left = page.left, top = top, right = page.right, bottom = page.bottom)
            } else {
                null
            }
        }
    }

    // 设置页纵向滚动为真实运动时：登记活跃源并立即清场本 Tab 的浮层
    BindMotionScrollDismiss(scrollState)

    // 幕后静默滚动通道：设置页单列滚动，供被顶栏 / 悬浮底栏遮挡的设置项在全屏遮蔽期推入安全区
    val silentScrollTargets = LocalMotionSilentScroll.current
    val motionTab = LocalMotionTabIndex.current
    DisposableEffect(silentScrollTargets, scrollState, motionTab) {
        silentScrollTargets.register(motionTab, scrollState, scrollState) { true }
        onDispose { silentScrollTargets.unregister(motionTab, scrollState) }
    }

    var resumeTick by remember { mutableIntStateOf(0) }
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                resumeTick++
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    // 在 Dispatchers.IO 异步查询桌面小组件实例数，彻底消除切到「设置」Tab 时的主线程同步 Binder IPC 卡顿
    var placedWidgetCount by remember { mutableIntStateOf(0) }
    LaunchedEffect(context) {
        val receivers = listOf(
            FocusNextWidgetReceiver::class.java,
            TodayListWidgetReceiver::class.java,
            DualDayWidgetReceiver::class.java,
            WeekGridWidgetReceiver::class.java,
        )
        snapshotFlow { isSettingsActiveProvider() to resumeTick }
            .distinctUntilChanged()
            .collect { (active, _) ->
                if (active) {
                    val count = withContext(Dispatchers.IO) {
                        val manager = AppWidgetManager.getInstance(context)
                        receivers.sumOf { cls ->
                            runCatching {
                                manager.getAppWidgetIds(ComponentName(context, cls)).size
                            }.getOrDefault(0)
                        }
                    }
                    placedWidgetCount = count
                }
            }
    }

    val themeShortLabel = when (uiState.preferences.themeMode) {
        LinenThemeMode.SYSTEM -> "跟随系统"
        LinenThemeMode.LIGHT -> "浅色"
        LinenThemeMode.DARK -> "深色"
    }
    val appearanceSummary = "$themeShortLabel · ${uiState.preferences.colorScheme.label}"
    // 分组卡片首/末行真实圆角：仅上圆角 / 仅下圆角 / 中间行直角，避免过渡起止变成四角悬浮胶囊
    val settingsCardRadiusDp = LinenCobaltRadius.card.value
    val settingsTopCorners = CornerRadiiDp(
        topStartDp = settingsCardRadiusDp,
        topEndDp = settingsCardRadiusDp,
        bottomEndDp = 0f,
        bottomStartDp = 0f,
    )
    val settingsBottomCorners = CornerRadiiDp(
        topStartDp = 0f,
        topEndDp = 0f,
        bottomEndDp = settingsCardRadiusDp,
        bottomStartDp = settingsCardRadiusDp,
    )
    val settingsSquareCorners = CornerRadiiDp.all(0f)
    val settingsTopRowClipShape = ContinuousRoundedCornerShape(
        topStart = settingsCardRadiusDp.dp,
        topEnd = settingsCardRadiusDp.dp,
    )
    val settingsBottomRowClipShape = ContinuousRoundedCornerShape(
        bottomStart = settingsCardRadiusDp.dp,
        bottomEnd = settingsCardRadiusDp.dp,
    )

    val settingsBackdrop = rememberCadenceGlassBackdropState()
    settingsBackdrop.invalidationProvider = { scrollState.value }
    settingsBackdrop.activeScrollProvider = { scrollState.isScrollInProgress }
    val mainGlassScrollTracker = LocalMainGlassScrollTracker.current
    LaunchedEffect(mainGlassScrollTracker, scrollState) {
        mainGlassScrollTracker?.register(TAB_SETTINGS, scrollState)
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .onGloballyPositioned { coords ->
                if (coords.isAttached) {
                    settingsPageCoordsHolder[0] = coords
                    if (anchorRegistry?.isUpdatesFrozen != true) {
                        settingsPageBoundsHolder[0] = coords.boundsInRoot()
                    }
                }
            },
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .cadenceGlassSource(settingsBackdrop),
        ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .linenEdgeArrivalHaptics(scrollState)
                .verticalScroll(scrollState)
                .statusBarsPadding()
                // 大标题（top 16dp + 高度 34dp = 50dp）下方留 10dp 呼吸间距，确保首屏完整露出底部「动画速度」三档胶囊
                .padding(top = 60.dp, start = LinenCobaltSpacing.margin, end = LinenCobaltSpacing.margin),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Column(modifier = Modifier.widthIn(max = 560.dp).fillMaxWidth()) {
                // 分组 1：课表
                LinenRuledSectionHead(title = "课表")
                LinenGroupedCard {
                    Spacer(Modifier.height(LinenCobaltSpacing.cardListVerticalPadding))
                    LinenListRow(
                        icon = CadenceLineIcons.CalendarGrid,
                        label = "课表管理",
                        trailingText = "${uiState.schedulesCount} 个",
                        minHeight = LinenCobaltSpacing.rowHeightCompact,
                        onClick = onOpenScheduleManager,
                        modifier = Modifier.motionAnchor(
                            key = SharedMotionKeys.settingItem("schedule_manager"),
                            cornerRadiusDp = LinenCobaltRadius.card.value,
                            surfaceColor = colors.card.copy(alpha = 1f),
                            viewportClipProvider = settingsViewportProvider,
                            respectBottomOccludingBar = true,
                            cornerRadii = settingsTopCorners,
                        )
                        .motionPressScale(),
                    )
                    LinenListRow(
                        icon = CadenceLineIcons.Clock,
                        label = "作息时间",
                        trailingText = uiState.activeTemplate?.template?.name ?: "默认作息",
                        minHeight = LinenCobaltSpacing.rowHeightCompact,
                        onClick = onOpenTimeTemplates,
                        modifier = Modifier.motionAnchor(
                            key = SharedMotionKeys.settingItem("time_templates"),
                            cornerRadiusDp = LinenCobaltRadius.card.value,
                            surfaceColor = colors.card.copy(alpha = 1f),
                            viewportClipProvider = settingsViewportProvider,
                            respectBottomOccludingBar = true,
                            cornerRadii = settingsSquareCorners,
                        )
                        .motionPressScale(),
                    )
                    LinenListRow(
                        icon = CadenceLineIcons.CalendarClock,
                        label = "调休与放假",
                        trailingText = if (uiState.swaps.isNotEmpty()) "${uiState.swaps.size} 条" else null,
                        minHeight = LinenCobaltSpacing.rowHeightCompact,
                        onClick = onOpenSwapManager,
                        modifier = Modifier.motionAnchor(
                            key = SharedMotionKeys.settingItem("swap_manager"),
                            cornerRadiusDp = LinenCobaltRadius.card.value,
                            surfaceColor = colors.card.copy(alpha = 1f),
                            viewportClipProvider = settingsViewportProvider,
                            respectBottomOccludingBar = true,
                            cornerRadii = settingsSquareCorners,
                        )
                        .motionPressScale(),
                    )
                    LinenListRow(
                        icon = CadenceLineIcons.ArrowsSwap,
                        label = "导入与备份",
                        trailingText = "PDF · 备份 · 日历",
                        minHeight = LinenCobaltSpacing.rowHeightCompact,
                        onClick = onOpenImportExport,
                        modifier = Modifier.motionAnchor(
                            key = SharedMotionKeys.settingItem("import_export"),
                            cornerRadiusDp = LinenCobaltRadius.card.value,
                            surfaceColor = colors.card.copy(alpha = 1f),
                            viewportClipProvider = settingsViewportProvider,
                            respectBottomOccludingBar = true,
                            cornerRadii = settingsBottomCorners,
                        )
                        .motionPressScale(),
                    )
                    Spacer(Modifier.height(LinenCobaltSpacing.cardListVerticalPadding))
                }

                Spacer(Modifier.height(16.dp))

                // 分组 2：显示与组件
                LinenRuledSectionHead(title = "显示与组件")
                LinenGroupedCard(clipContent = false) {
                    Spacer(Modifier.height(LinenCobaltSpacing.cardListVerticalPadding))
                    LinenListRow(
                        icon = CadenceLineIcons.Palette,
                        label = "外观与主题",
                        trailingText = appearanceSummary,
                        minHeight = LinenCobaltSpacing.rowHeightCompact,
                        onClick = onOpenAppearance,
                        modifier = Modifier.motionAnchor(
                            key = SharedMotionKeys.settingItem("appearance"),
                            cornerRadiusDp = LinenCobaltRadius.card.value,
                            surfaceColor = colors.card.copy(alpha = 1f),
                            viewportClipProvider = settingsViewportProvider,
                            respectBottomOccludingBar = true,
                            cornerRadii = settingsTopCorners,
                        )
                        .motionPressScale()
                        .clip(settingsTopRowClipShape),
                    )
                    Spacer(Modifier.height(LinenCobaltSpacing.cardSectionLabelGap))
                    val todayLayoutOptions = remember { TodayLayoutStyle.entries }
                    val todayLayoutLabels = remember { todayLayoutOptions.map { it.label } }
                    val selectedTodayLayoutIndex = todayLayoutOptions
                        .indexOf(uiState.preferences.todayLayoutStyle)
                        .coerceAtLeast(0)
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier.size(LinenCobaltSpacing.iconSlot),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = CadenceLineIcons.CalendarToday,
                                    contentDescription = null,
                                    tint = colors.secondary,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                            Spacer(Modifier.width(LinenCobaltSpacing.iconTextGap))
                            Text(
                                text = "今日页样式",
                                color = colors.ink,
                                style = LinenCobaltTypography.rowLabel,
                                modifier = Modifier.weight(1f),
                            )
                            Text(
                                text = uiState.preferences.todayLayoutStyle.label,
                                color = colors.tertiary,
                                style = LinenCobaltTypography.rowSub,
                                maxLines = 1,
                            )
                        }
                        Spacer(Modifier.height(12.dp))
                        LinenSegmentedPillRow(
                            options = todayLayoutLabels,
                            selectedIndex = selectedTodayLayoutIndex,
                            onSelect = { idx -> onTodayLayoutStyleChange(todayLayoutOptions[idx]) },
                        )
                    }
                    LinenListRow(
                        icon = CadenceLineIcons.Widgets,
                        label = "桌面小组件",
                        trailingText = if (placedWidgetCount > 0) "已添加 $placedWidgetCount 个" else "4 款样式",
                        minHeight = LinenCobaltSpacing.rowHeightCompact,
                        onClick = onOpenWidgetHub,
                        modifier = Modifier.motionAnchor(
                            key = SharedMotionKeys.settingItem("widget_hub"),
                            cornerRadiusDp = LinenCobaltRadius.card.value,
                            surfaceColor = colors.card.copy(alpha = 1f),
                            viewportClipProvider = settingsViewportProvider,
                            respectBottomOccludingBar = true,
                            cornerRadii = settingsBottomCorners,
                        )
                        .motionPressScale()
                        .clip(settingsBottomRowClipShape),
                    )
                    Spacer(Modifier.height(LinenCobaltSpacing.cardListVerticalPadding))
                }

                Spacer(Modifier.height(16.dp))

                // 分组 3：提醒与交互
                LinenRuledSectionHead(title = "提醒与交互")
                LinenGroupedCard(clipContent = false) {
                    Spacer(Modifier.height(LinenCobaltSpacing.cardListVerticalPadding))
                    LinenListRow(
                        icon = CadenceLineIcons.Bell,
                        label = "上课提醒",
                        trailingText = if (uiState.activeSchedule?.reminderEnabled == true) {
                            val mins = uiState.activeSchedule.reminderMinutesBefore.coerceIn(0, 30)
                            if (mins == 0) "准时提醒" else "提前 $mins 分钟"
                        } else {
                            "已关闭"
                        },
                        minHeight = LinenCobaltSpacing.rowHeightCompact,
                        onClick = onOpenReminder,
                        modifier = Modifier.motionAnchor(
                            key = SharedMotionKeys.settingItem("reminder"),
                            cornerRadiusDp = LinenCobaltRadius.card.value,
                            surfaceColor = colors.card.copy(alpha = 1f),
                            viewportClipProvider = settingsViewportProvider,
                            respectBottomOccludingBar = true,
                            cornerRadii = settingsTopCorners,
                        )
                        .motionPressScale()
                        .clip(settingsTopRowClipShape),
                    )
                    LinenSwitchRow(
                        icon = CadenceLineIcons.Haptics,
                        label = "触感反馈",
                        checked = uiState.preferences.hapticsEnabled,
                        minHeight = LinenCobaltSpacing.rowHeightCompact,
                        onCheckedChange = onHapticsEnabledChange,
                    )
                    val motionPresets = remember { MotionSpeedPreset.entries }
                    val motionLabels = remember { motionPresets.map { it.label } }
                    val selectedMotionIndex = motionPresets.indexOf(uiState.preferences.motionSpeed).coerceAtLeast(0)
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(
                                modifier = Modifier.size(LinenCobaltSpacing.iconSlot),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = CadenceLineIcons.MotionSpeed,
                                    contentDescription = null,
                                    tint = colors.secondary,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                            Spacer(Modifier.width(LinenCobaltSpacing.iconTextGap))
                            Text(
                                text = "动画速度",
                                color = colors.ink,
                                style = LinenCobaltTypography.rowLabel,
                                modifier = Modifier.weight(1f),
                            )
                        }
                        Spacer(Modifier.height(12.dp))
                        LinenSegmentedPillRow(
                            options = motionLabels,
                            selectedIndex = selectedMotionIndex,
                            onSelect = { idx -> onMotionSpeedChange(motionPresets[idx]) },
                        )
                    }
                    Spacer(Modifier.height(LinenCobaltSpacing.cardListVerticalPadding))
                }

                Spacer(Modifier.height(20.dp))
                val footerInteraction = remember { MutableInteractionSource() }
                Box(
                    modifier = Modifier.fillMaxWidth(),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "Built with ❤ by FloppyPuff",
                        color = colors.tertiary,
                        style = LinenCobaltTypography.caption,
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .linenPressScale(footerInteraction, pressedScale = 0.985f)
                            .clickable(
                                interactionSource = footerInteraction,
                                indication = null,
                                role = Role.Button,
                            ) {
                                haptics.click()
                                val intent = Intent(
                                    Intent.ACTION_VIEW,
                                    Uri.parse("https://github.com/FloppyPuff"),
                                )
                                runCatching { context.startActivity(intent) }
                            }
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                    )
                }
            }
            // 在悬浮胶囊底栏与渐隐遮罩上方留出充足底部空间，确保「动画速度」与页脚完整露出绝不穿帮
            LinenBottomDockContentSpacer()
        }
        }

        LinenBottomDockScrim(modifier = Modifier.align(Alignment.BottomCenter))

        CompositionLocalProvider(LocalGlassBackdrop provides settingsBackdrop) {
            LinenCollapsingTopBar(
                title = "设置",
                scrollState = scrollState,
                onCoordinatesChanged = { coords ->
                    settingsTopBarCoordsHolder[0] = coords
                },
                onBoundsChanged = { bounds ->
                    if (anchorRegistry?.isUpdatesFrozen != true) {
                        topBarBottomPx = bounds.bottom
                    }
                },
            )
        }
    }
}
