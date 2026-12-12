package app.cadence.android.ui.navigation

import android.Manifest
import android.appwidget.AppWidgetManager
import android.content.ClipData
import android.content.ClipboardManager
import android.content.ComponentName
import android.content.Intent
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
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
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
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
import app.cadence.android.ui.components.ConfettiBurstOverlay
import app.cadence.android.ui.components.LinenBottomDockContentSpacer
import app.cadence.android.ui.components.LinenBottomDockScrim
import app.cadence.android.ui.components.LinenCollapsingTopBar
import app.cadence.android.ui.components.LinenFloatingTabBar
import app.cadence.android.ui.components.LinenGroupedCard
import app.cadence.android.ui.components.LinenInsetDivider
import app.cadence.android.ui.components.LinenListRow
import app.cadence.android.ui.components.LinenModalDialog
import app.cadence.android.ui.components.LinenPrimaryButton
import app.cadence.android.ui.components.LinenRuledSectionHead
import app.cadence.android.ui.components.LinenSecondaryButton
import app.cadence.android.ui.components.LinenSegmentedPillRow
import app.cadence.android.ui.components.LinenStatusBadge
import app.cadence.android.ui.components.LinenSwitchRow
import app.cadence.android.ui.components.LinenTabItem
import app.cadence.android.ui.components.LinenToastMessage
import app.cadence.android.ui.components.LinenToastOverlay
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
import app.cadence.android.ui.motion.ContainerMotionTokens
import app.cadence.android.ui.motion.ContainerTransformHost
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
import app.cadence.android.ui.schedule.CourseDetailScreen
import app.cadence.android.ui.schedule.TodayLayoutStyle
import app.cadence.android.ui.schedule.TodayScheduleScreen
import app.cadence.android.ui.schedule.WeekScheduleScreen
import app.cadence.android.ui.swap.SwapScreen
import app.cadence.android.ui.widget.WidgetHubScreen
import app.cadence.android.ui.theme.CadenceMotion
import app.cadence.android.ui.theme.LinenCobaltRadius
import app.cadence.android.ui.theme.LinenCobaltSpacing
import app.cadence.android.ui.theme.LinenCobaltStroke
import app.cadence.android.ui.theme.LinenCobaltTypography
import app.cadence.android.ui.theme.LinenColorScheme
import app.cadence.android.ui.theme.LinenMotion
import app.cadence.android.ui.theme.LinenThemeMode
import app.cadence.android.ui.theme.LocalLinenColors
import app.cadence.android.widget.DualDayWidgetReceiver
import app.cadence.android.widget.FocusNextWidgetReceiver
import app.cadence.android.widget.TodayListWidgetReceiver
import app.cadence.android.widget.WeekGridWidgetReceiver
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.absoluteValue

private const val TAB_TODAY = 0
private const val TAB_SCHEDULE = 1
private const val TAB_SETTINGS = 2

data class DeepLinkRequest(
    val scheduleId: Long? = null,
    val courseId: Long? = null,
    val nodeId: Long? = null,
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
    onDynamicColorChange: (Boolean) -> Unit,
    onHapticsEnabledChange: (Boolean) -> Unit,
    onMotionSpeedChange: (MotionSpeedPreset) -> Unit,
    onTodayLayoutStyleChange: (TodayLayoutStyle) -> Unit,
    onNotificationGuideCompleted: () -> Unit,
) {
    val colors = LocalLinenColors.current
    val haptics = LocalLinenHaptics.current
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val effectiveMotionSpeed = rememberEffectiveMotionSpeed()
    val motionProfile = ContainerMotionTokens.profileFor(effectiveMotionSpeed)
    val reducedMotion = !motionProfile.isContainerTransformEnabled
    val coroutineScope = rememberCoroutineScope()
    val liveUpdateSupported = remember { ReminderScheduler.isLiveUpdateSupported() }

    // 冷启动默认落在「课表」Tab（索引 1）；用权威 activeTabIndex + 双状态锁隔离 Pager 中间态，杜绝反向污染底栏
    val tabPagerState = rememberPagerState(initialPage = TAB_SCHEDULE, pageCount = { 3 })
    var activeTabIndex by remember { mutableIntStateOf(TAB_SCHEDULE) }
    var isDraggingTabBar by remember { mutableStateOf(false) }
    var isProgrammaticTabSwitch by remember { mutableStateOf(false) }
    var lastProgrammaticTarget by remember { mutableIntStateOf(-1) }
    var tabSwitchJob by remember { mutableStateOf<Job?>(null) }
    var tabSwitchTargetPage by remember { mutableIntStateOf(-1) }
    var tabSwitchToken by remember { mutableLongStateOf(0L) }
    val tabCrossfadeAlpha = remember { Animatable(1f) }
    val tabCrossfadeScale = remember { Animatable(1f) }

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
        if (clamped == activeTabIndex &&
            tabPagerState.currentPage == clamped &&
            tabPagerState.targetPage == clamped &&
            !isProgrammaticTabSwitch
        ) {
            return
        }
        // 防松手顿挫：拖拽跨档已启动同目标页滚动动画且仍在途时直接复用，不取消重启 tween
        if (animate && !reducedMotion && tabSwitchJob?.isActive == true && tabSwitchTargetPage == clamped) {
            activeTabIndex = clamped
            lastProgrammaticTarget = clamped
            return
        }
        activeTabIndex = clamped
        lastProgrammaticTarget = clamped
        tabSwitchJob?.cancel()
        val myToken = ++tabSwitchToken
        tabSwitchTargetPage = clamped
        isProgrammaticTabSwitch = true

        val scrollMs = motionProfile.tabPagerScrollMs
        val distance = (clamped - tabPagerState.currentPage).absoluteValue
        val crossJump = distance == 2 &&
            animate &&
            !reducedMotion &&
            !liveDragSwitch &&
            !fromDragRelease &&
            motionProfile.isContainerTransformEnabled

        tabSwitchJob = coroutineScope.launch(start = CoroutineStart.UNDISPATCHED) {
            try {
                if (crossJump) {
                    // 0↔2 不扫过中间课表：EffectsExit 50ms 快速淡出 → 静默切页 → EffectsEnter 120ms 淡入
                    // 高频连点时保留当前淡出进度，避免重新 snap 到 1 造成闪白
                    tabCrossfadeAlpha.animateTo(
                        targetValue = 0f,
                        animationSpec = tween(
                            durationMillis = CadenceMotion.effectsExitMs(effectiveMotionSpeed, baseMs = 50),
                            easing = CadenceMotion.EffectsExitEasing,
                        ),
                    )
                    tabPagerState.scrollToPage(clamped)
                    tabCrossfadeScale.snapTo(0.988f)
                    kotlinx.coroutines.coroutineScope {
                        launch {
                            tabCrossfadeAlpha.animateTo(
                                targetValue = 1f,
                                animationSpec = tween(
                                    durationMillis = CadenceMotion.effectsEnterMs(effectiveMotionSpeed, baseMs = 120),
                                    easing = CadenceMotion.EffectsEnterEasing,
                                ),
                            )
                        }
                        launch {
                            tabCrossfadeScale.animateTo(
                                targetValue = 1f,
                                animationSpec = tween(
                                    durationMillis = CadenceMotion.effectsEnterMs(effectiveMotionSpeed, baseMs = 120),
                                    easing = CadenceMotion.EffectsEnterEasing,
                                ),
                            )
                        }
                    }
                } else if (!animate || reducedMotion || scrollMs <= 0) {
                    tabCrossfadeAlpha.snapTo(1f)
                    tabCrossfadeScale.snapTo(1f)
                    tabPagerState.scrollToPage(clamped)
                } else {
                    tabCrossfadeAlpha.snapTo(1f)
                    tabCrossfadeScale.snapTo(1f)
                    tabPagerState.animateScrollToPage(
                        page = clamped,
                        animationSpec = tween(
                            durationMillis = scrollMs,
                            easing = LinenMotion.EmphasizedEasing,
                        ),
                    )
                }
            } finally {
                if (tabSwitchToken == myToken) {
                    withContext(NonCancellable) {
                        tabCrossfadeAlpha.snapTo(1f)
                        tabCrossfadeScale.snapTo(1f)
                    }
                    tabSwitchTargetPage = -1
                    isProgrammaticTabSwitch = false
                }
            }
        }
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
    // 双层栈统一单源锚点绑定：顶层编辑页优先，否则由课程详情/设置二级页派生；
    // 用 derivedStateOf 隔离飞行进度读取，避免收起期 120Hz 触发全场 60+ 张课卡无意义重绘！
    val derivedHiddenAnchorKey by remember(primaryController, editorController) {
        derivedStateOf {
            editorController.hiddenAnchorKey ?: primaryController.hiddenAnchorKey
        }
    }
    DisposableEffect(anchorRegistry, primaryController, editorController) {
        anchorRegistry.bindHiddenKeyProvider { derivedHiddenAnchorKey }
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
            anchorRegistry.bindHiddenKeyProvider { null }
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
    var activeToast by remember { mutableStateOf<LinenToastMessage?>(null) }
    var nextToastId by remember { mutableLongStateOf(1L) }
    var confettiTrigger by remember { mutableIntStateOf(0) }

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
                showToast("通知权限已开启，继续开启流体云权限即可展示状态栏胶囊", false)
            } else {
                haptics.confirm()
                showNotificationGuide = false
                onNotificationGuideCompleted()
                showToast("流体云上课提醒已开启", false)
            }
        } else {
            haptics.reject()
            showNotificationGuide = false
            onNotificationGuideCompleted()
            showToast("未授予通知权限，可随时在「设置 → 流体云上课提醒」中开启", true)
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

        activeTabIndex = TAB_SCHEDULE
        lastProgrammaticTarget = TAB_SCHEDULE
        tabPagerState.scrollToPage(TAB_SCHEDULE)
        editorController.dismissImmediate()
        primaryController.dismissImmediate()

        val targetCourseId = req.courseId
        if (targetCourseId != null) {
            val foundCourse = uiState.courses.firstOrNull { it.course.id == targetCourseId }
            val foundNode = foundCourse?.nodes?.firstOrNull { it.id == req.nodeId }
                ?: foundCourse?.nodes?.firstOrNull()
            if (foundCourse != null && foundNode != null) {
                val weekNum = uiState.currentWeekInfo?.displayWeek ?: 1
                val item = DayCourseItem(
                    course = foundCourse.course,
                    node = foundNode,
                    isCurrentWeek = weekNum in foundNode.weeks,
                )
                val deepGroup = CourseConflictGroup(
                    primary = item,
                    allItems = listOf(item),
                    spanStartNode = item.startNode,
                    spanEndNode = item.endNode,
                )
                // 小组件 / 流体云 DeepLink 直达无源锚点，自动降级为居中柔和放大展开
                primaryController.open(
                    payload = PrimaryOverlayRoute.CourseDetail(deepGroup, sourceTag = "deeplink"),
                    anchorKey = null,
                    fallbackCornerDp = 16f,
                )
            }
        }
        onDeepLinkConsumed()
    }
    val hasFullOverlay = editorController.isVisible || primaryController.isVisible
    // 「今日」页内置跟手翻日 HorizontalPager，因此仅在「设置」页允许外层向右滑入「课表」，且底栏拖拽/程序化切页期间锁定
    val canSwipeToSchedule by remember(hasFullOverlay) {
        derivedStateOf {
            !hasFullOverlay &&
                !isDraggingTabBar &&
                !isProgrammaticTabSwitch &&
                tabPagerState.settledPage == TAB_SETTINGS
        }
    }

    val overlayEnter = if (reducedMotion) {
        fadeIn(tween(LinenMotion.REDUCED_MOTION_FADE_MS))
    } else {
        fadeIn(tween(220, easing = LinenMotion.EmphasizedEasing)) +
            slideInVertically(tween(280, easing = LinenMotion.EmphasizedEasing)) { it / 14 }
    }
    val overlayExit = if (reducedMotion) {
        fadeOut(tween(LinenMotion.REDUCED_MOTION_FADE_MS))
    } else {
        fadeOut(tween(180, easing = LinenMotion.EmphasizedEasing)) +
            slideOutVertically(tween(220, easing = LinenMotion.EmphasizedEasing)) { it / 16 }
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
                        fallbackCornerDp = 20f,
                        ownerTab = TAB_SCHEDULE,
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
                        fallbackCornerDp = 16f,
                        ownerTab = TAB_TODAY,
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
                        fallbackCornerDp = 16f,
                        ownerTab = TAB_SETTINGS,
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
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(colors.paper),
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
                // 3 个主 Tab 全量常驻（beyondViewportPageCount = 2），切「设置」或回「今日」零建树、零销毁嵌套 Pager
                HorizontalPager(
                    state = tabPagerState,
                    userScrollEnabled = canSwipeToSchedule,
                    beyondViewportPageCount = 2,
                    key = { it },
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            alpha = tabCrossfadeAlpha.value
                            scaleX = tabCrossfadeScale.value
                            scaleY = tabCrossfadeScale.value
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
                                onAddCourse = stableAddCourseFromToday,
                                onOpenCourseDetail = stableOpenCourseDetailFromToday,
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
                                onSwitchScheduleHint = stableOpenScheduleSheet,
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

                // 底部悬浮横向展开 Tab 栏与主空间同层，随母页同步进出景深模糊；
                // 仅在静止态（!anchorRegistry.isUpdatesFrozen）上报底栏真实上沿坐标，防止景深缩放期间视差漂移。
                CadenceFloatingTabOverlay(
                    tabPagerState = tabPagerState,
                    activeTabIndex = activeTabIndex,
                    isDraggingTabBar = isDraggingTabBar,
                    isProgrammaticTabSwitch = isProgrammaticTabSwitch,
                    items = tabItems,
                    onSelect = { tab, fromDragRelease ->
                        // 底栏切页前先原子清场，杜绝旧 Tab 的源快照跨页滞留
                        if (editorController.isVisible) editorController.dismissImmediate()
                        if (primaryController.isVisible) primaryController.dismissImmediate()
                        navigateToTab(tab, animate = true, fromDragRelease = fromDragRelease)
                    },
                    onDragTabChanged = { tab ->
                        // 滑动跨档实时切页（无需松手）
                        if (editorController.isVisible) editorController.dismissImmediate()
                        if (primaryController.isVisible) primaryController.dismissImmediate()
                        navigateToTab(tab, animate = true, fromDragRelease = false, liveDragSwitch = true)
                    },
                    onDragStateChanged = { dragging ->
                        isDraggingTabBar = dragging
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
                            if (colors.isDark) {
                                // 深色 Dock 已无刺眼白斑，退让收敛为从容跟手的一体景深
                                translationY = 12.dp.toPx() * depth
                                alpha = (1f - depth * 0.55f).coerceIn(0.45f, 1f)
                            } else {
                                // 浅色模式让底栏留在奶油模糊层内，仅做轻微景深跟随
                                translationY = 8.dp.toPx() * depth
                                alpha = (1f - depth * 0.25f).coerceIn(0.75f, 1f)
                            }
                        },
                )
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
                predictiveBackEnabled = !editorController.isVisible && pendingDeleteItem == null && !showNotificationGuide,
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
                            showToast("已复制教室：$room", false)
                        },
                        onAnchorInvalidated = { primaryController.invalidateAnchor() },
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
                                showToast("已切换当前课表", false)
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
                                    showToast("已绑定到当前课表", false)
                                }
                            },
                            onSaveTemplate = { template, slots ->
                                onSaveTemplate(template, slots) { msg -> showToast(msg, false) }
                            },
                            onDeleteTemplate = { template ->
                                onDeleteTemplate(template) { result ->
                                    result.fold(
                                        onSuccess = { showToast("已删除模板「${template.name}」", false) },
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
                                        showToast("调休规则已生效", false)
                                    }
                                },
                                onDeleteSwap = { swapId ->
                                    onDeleteSwap(swapId) {
                                        showToast("已移除调休记录", false)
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
                                useDynamicColor = uiState.preferences.useDynamicColor,
                                onBack = dismissPrimary,
                                onUpdateSchedule = onUpdateScheduleDirect,
                                onThemeModeChange = onThemeModeChange,
                                onColorSchemeChange = onColorSchemeChange,
                                onDynamicColorChange = onDynamicColorChange,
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
                predictiveBackEnabled = pendingDeleteItem == null && !showNotificationGuide,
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

            // 课表顶栏快捷切换课表抽屉（常驻组合，退场完成后再收状态）
            QuickScheduleSwitchSheet(
                visible = showQuickScheduleSheet,
                schedules = uiState.allSchedules,
                activeScheduleId = uiState.activeSchedule?.id,
                onSelectSchedule = { id ->
                    onSelectSchedule(id)
                    showToast("已切换当前课表", false)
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
                    text = if (targetCourseNodeCount > 1) "删除整门课" else "确认删除",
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
            if (targetDelete != null) {
                val slotDesc = "${WeekRangeFormatter.dayOfWeekFullLabel(targetDelete.node.dayOfWeek)} 第 ${targetDelete.startNode}-${targetDelete.endNode} 节"
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        text = if (targetCourseNodeCount > 1) {
                            "该课程共有 $targetCourseNodeCount 个上课时段。你可以仅删除当前时段（$slotDesc），或直接删除整门课程。"
                        } else {
                            "确认要删除「${targetDelete.course.name}」（$slotDesc）吗？此操作无法撤销。"
                        },
                        color = colors.secondary,
                        style = LinenCobaltTypography.body,
                    )
                    if (targetCourseNodeCount > 1) {
                        LinenSecondaryButton(
                            text = "仅删除当前时段（$slotDesc）",
                            onClick = {
                                haptics.confirm()
                                pendingDeleteItem = null
                                primaryController.invalidateAnchor()
                                onDeleteCourseNode(targetDelete.course.id, targetDelete.node.id) {
                                    primaryController.dismiss()
                                    showToast("已删除该上课时段", false)
                                }
                            },
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }
        }

        // 首次使用通知与流体云权限引导弹窗
        LinenModalDialog(
            visible = showNotificationGuide && pendingDeleteItem == null,
            onDismissRequest = {
                showNotificationGuide = false
                onNotificationGuideCompleted()
            },
            title = "开启流体云上课提醒",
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
                    text = if (!guideNotifGranted) "立即开启" else "去开流体云权限",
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
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = "允许通知后，Cadence 将在课前与上课中通过顶部流体云胶囊展示教室、下课时间与连堂进度；纯本地零轮询，不额外耗电。",
                    color = colors.secondary,
                    style = LinenCobaltTypography.body,
                )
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
                            text = "系统通知权限",
                            color = colors.ink,
                            style = LinenCobaltTypography.rowLabel,
                            modifier = Modifier.weight(1f),
                        )
                        LinenStatusBadge(
                            text = if (guideNotifGranted) "已开启" else "待开启",
                            isSuccess = guideNotifGranted,
                        )
                    }
                    if (liveUpdateSupported) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "流体云 / 实况通知权限",
                                color = colors.ink,
                                style = LinenCobaltTypography.rowLabel,
                                modifier = Modifier.weight(1f),
                            )
                            LinenStatusBadge(
                                text = if (guidePromotedGranted) "已开启" else "待开启",
                                isSuccess = guidePromotedGranted,
                            )
                        }
                    }
                }
            }
        }

        // 钴蓝单色彩带撒花叠加层（PDF 导入 / 备份恢复成功触发，减弱动态效果自动跳过）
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
                    // 详情页底部操作区约 118dp（52dp CTA + 10dp 间距 + 34dp 删除 + 22dp 内边距），再留 10dp 安全距
                    isCourseDetailOverlay -> 128.dp
                    hasFullOverlay -> 20.dp
                    else -> LinenCobaltSpacing.bottomNavHeight +
                        LinenCobaltSpacing.floatingDockBottomMargin + 12.dp
                },
                modifier = Modifier.align(Alignment.BottomCenter),
            )
        }
    }
}

@Composable
private fun CadenceFloatingTabOverlay(
    tabPagerState: PagerState,
    activeTabIndex: Int,
    isDraggingTabBar: Boolean,
    isProgrammaticTabSwitch: Boolean,
    items: List<LinenTabItem>,
    onSelect: (targetIndex: Int, fromDragRelease: Boolean) -> Unit,
    onDragTabChanged: (Int) -> Unit,
    onDragStateChanged: (Boolean) -> Unit,
    onBarTopPositioned: (Float) -> Unit,
    modifier: Modifier = Modifier,
) {
    // 严格隔离：仅在用户真正手动横滑外层 Pager（非底栏拖拽、非底栏点击程序化切换）时才允许 Pager 反向驱动底栏
    val isExternalPagerSwipe by remember(tabPagerState, isDraggingTabBar, isProgrammaticTabSwitch) {
        derivedStateOf {
            !isDraggingTabBar && !isProgrammaticTabSwitch && tabPagerState.isScrollInProgress
        }
    }
    LinenFloatingTabBar(
        items = items,
        selectedIndex = activeTabIndex,
        onSelect = { target -> onSelect(target, false) },
        onSelectWithSource = onSelect,
        onDragTabChanged = onDragTabChanged,
        onDragStateChanged = onDragStateChanged,
        swipePositionProvider = { tabPagerState.currentPage + tabPagerState.currentPageOffsetFraction },
        isSwipeActive = isExternalPagerSwipe,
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
    val schemeShortLabel = uiState.preferences.colorScheme.label
    val appearanceSummary = if (uiState.activeSchedule?.appearance?.backgroundUri != null) {
        "$themeShortLabel · $schemeShortLabel · 壁纸"
    } else {
        "$themeShortLabel · $schemeShortLabel"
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
        Column(
            modifier = Modifier
                .fillMaxSize()
                .linenEdgeArrivalHaptics(scrollState)
                .verticalScroll(scrollState)
                .statusBarsPadding()
                // 大标题（top 16dp + 高度 34dp = 50dp）下方留 10dp 呼吸间距，确保首屏完整露出底部「动画速度」四档胶囊
                .padding(top = 60.dp, start = LinenCobaltSpacing.margin, end = LinenCobaltSpacing.margin),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Column(modifier = Modifier.widthIn(max = 560.dp).fillMaxWidth()) {
                // 分组 1：课表
                LinenRuledSectionHead(title = "课表")
                LinenGroupedCard {
                    LinenListRow(
                        icon = CadenceLineIcons.CalendarGrid,
                        label = "课表管理",
                        trailingText = "${uiState.schedulesCount} 个",
                        minHeight = LinenCobaltSpacing.rowHeightCompact,
                        onClick = onOpenScheduleManager,
                        modifier = Modifier.motionAnchor(
                            key = SharedMotionKeys.settingItem("schedule_manager"),
                            cornerRadiusDp = 16f,
                            surfaceColor = colors.card.copy(alpha = 1f),
                            viewportClipProvider = settingsViewportProvider,
                            respectBottomOccludingBar = true,
                        )
                        .motionPressScale(),
                    )
                    LinenInsetDivider()
                    LinenListRow(
                        icon = CadenceLineIcons.Clock,
                        label = "作息时间",
                        trailingText = uiState.activeTemplate?.template?.name ?: "默认作息",
                        minHeight = LinenCobaltSpacing.rowHeightCompact,
                        onClick = onOpenTimeTemplates,
                        modifier = Modifier.motionAnchor(
                            key = SharedMotionKeys.settingItem("time_templates"),
                            cornerRadiusDp = 16f,
                            surfaceColor = colors.card.copy(alpha = 1f),
                            viewportClipProvider = settingsViewportProvider,
                            respectBottomOccludingBar = true,
                        )
                        .motionPressScale(),
                    )
                    LinenInsetDivider()
                    LinenListRow(
                        icon = CadenceLineIcons.CalendarClock,
                        label = "调休与放假",
                        trailingText = if (uiState.swaps.isNotEmpty()) "${uiState.swaps.size} 条" else null,
                        minHeight = LinenCobaltSpacing.rowHeightCompact,
                        onClick = onOpenSwapManager,
                        modifier = Modifier.motionAnchor(
                            key = SharedMotionKeys.settingItem("swap_manager"),
                            cornerRadiusDp = 16f,
                            surfaceColor = colors.card.copy(alpha = 1f),
                            viewportClipProvider = settingsViewportProvider,
                            respectBottomOccludingBar = true,
                        )
                        .motionPressScale(),
                    )
                    LinenInsetDivider()
                    LinenListRow(
                        icon = CadenceLineIcons.ArrowsSwap,
                        label = "导入与备份",
                        trailingText = "PDF · 备份 · 日历",
                        minHeight = LinenCobaltSpacing.rowHeightCompact,
                        onClick = onOpenImportExport,
                        modifier = Modifier.motionAnchor(
                            key = SharedMotionKeys.settingItem("import_export"),
                            cornerRadiusDp = 16f,
                            surfaceColor = colors.card.copy(alpha = 1f),
                            viewportClipProvider = settingsViewportProvider,
                            respectBottomOccludingBar = true,
                        )
                        .motionPressScale(),
                    )
                }

                Spacer(Modifier.height(16.dp))

                // 分组 2：显示与组件
                LinenRuledSectionHead(title = "显示与组件")
                LinenGroupedCard {
                    LinenListRow(
                        icon = CadenceLineIcons.Palette,
                        label = "外观与主题",
                        trailingText = appearanceSummary,
                        minHeight = LinenCobaltSpacing.rowHeightCompact,
                        onClick = onOpenAppearance,
                        modifier = Modifier.motionAnchor(
                            key = SharedMotionKeys.settingItem("appearance"),
                            cornerRadiusDp = 16f,
                            surfaceColor = colors.card.copy(alpha = 1f),
                            viewportClipProvider = settingsViewportProvider,
                            respectBottomOccludingBar = true,
                        )
                        .motionPressScale(),
                    )
                    LinenInsetDivider()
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
                        Spacer(Modifier.height(7.dp))
                        Text(
                            text = uiState.preferences.todayLayoutStyle.description,
                            color = colors.tertiary,
                            style = LinenCobaltTypography.caption,
                            modifier = Modifier.padding(start = 2.dp),
                        )
                    }
                    LinenInsetDivider()
                    LinenListRow(
                        icon = CadenceLineIcons.Widgets,
                        label = "桌面小组件",
                        trailingText = if (placedWidgetCount > 0) "已添加 $placedWidgetCount 个" else "4 款样式",
                        minHeight = LinenCobaltSpacing.rowHeightCompact,
                        onClick = onOpenWidgetHub,
                        modifier = Modifier.motionAnchor(
                            key = SharedMotionKeys.settingItem("widget_hub"),
                            cornerRadiusDp = 16f,
                            surfaceColor = colors.card.copy(alpha = 1f),
                            viewportClipProvider = settingsViewportProvider,
                            respectBottomOccludingBar = true,
                        )
                        .motionPressScale(),
                    )
                }

                Spacer(Modifier.height(16.dp))

                // 分组 3：提醒与交互
                LinenRuledSectionHead(title = "提醒与交互")
                LinenGroupedCard {
                    LinenListRow(
                        icon = CadenceLineIcons.Bell,
                        label = "流体云上课提醒",
                        trailingText = if (uiState.activeSchedule?.reminderEnabled == true) {
                            val mins = uiState.activeSchedule.reminderMinutesBefore.coerceIn(0, 30)
                            if (mins == 0) "开课时弹出" else "提前 $mins 分钟"
                        } else {
                            "已关闭"
                        },
                        minHeight = LinenCobaltSpacing.rowHeightCompact,
                        onClick = onOpenReminder,
                        modifier = Modifier.motionAnchor(
                            key = SharedMotionKeys.settingItem("reminder"),
                            cornerRadiusDp = 16f,
                            surfaceColor = colors.card.copy(alpha = 1f),
                            viewportClipProvider = settingsViewportProvider,
                            respectBottomOccludingBar = true,
                        )
                        .motionPressScale(),
                    )
                    LinenInsetDivider()
                    LinenSwitchRow(
                        icon = CadenceLineIcons.Haptics,
                        label = "触感反馈",
                        checked = uiState.preferences.hapticsEnabled,
                        minHeight = LinenCobaltSpacing.rowHeightCompact,
                        onCheckedChange = onHapticsEnabledChange,
                    )
                    LinenInsetDivider()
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

        LinenBottomDockScrim(modifier = Modifier.align(Alignment.BottomCenter))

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
