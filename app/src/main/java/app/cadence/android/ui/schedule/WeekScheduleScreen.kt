package app.cadence.android.ui.schedule

import android.os.Build
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.DragInteraction
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.ParentDataModifier
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import kotlin.math.absoluteValue
import kotlin.math.roundToInt
import app.cadence.android.data.local.db.entity.CourseWithNodes
import app.cadence.android.data.local.db.entity.ScheduleSwapEntity
import app.cadence.android.data.local.db.entity.ScheduleTableEntity
import app.cadence.android.data.local.db.entity.TimeSlotEntity
import app.cadence.android.domain.model.CourseConflictGroup
import app.cadence.android.domain.model.CurrentWeekInfo
import app.cadence.android.domain.model.TermPhase
import app.cadence.android.domain.usecase.BuildWeekGridUseCase
import app.cadence.android.domain.usecase.WeekGridData
import app.cadence.android.domain.util.CourseCardFormatter
import app.cadence.android.domain.util.WeekRangeFormatter
import app.cadence.android.ui.appearance.ScheduleBackgroundLayer
import app.cadence.android.ui.components.CadenceGlassPreset
import app.cadence.android.ui.components.CadenceLineIcons
import app.cadence.android.ui.components.CourseGridCard
import app.cadence.android.ui.components.LinenBottomDockContentSpacer
import app.cadence.android.ui.components.LinenBottomDockScrim
import app.cadence.android.ui.components.LocalGlassBackdrop
import app.cadence.android.ui.components.LocalGlassBlurEnabled
import app.cadence.android.ui.components.LocalMainGlassScrollTracker
import app.cadence.android.ui.components.cadenceGlassSource
import app.cadence.android.ui.components.cadenceGlassSurface
import app.cadence.android.ui.components.rememberCadenceGlassBackdropState
import app.cadence.android.ui.components.LinenFloatingReturnCapsule
import app.cadence.android.ui.components.LinenPebbleTone
import app.cadence.android.ui.components.LinenTopBarActionCluster
import app.cadence.android.ui.components.LinenTopBarClusterAction
import app.cadence.android.ui.components.linenEdgeArrivalHaptics
import app.cadence.android.ui.components.linenPebbleAnchorColor
import app.cadence.android.ui.components.linenPressScale
import app.cadence.android.ui.haptics.LocalLinenHaptics
import app.cadence.android.ui.motion.BindMotionPagerDismiss
import app.cadence.android.ui.motion.BindMotionScrollDismiss
import app.cadence.android.ui.motion.LocalMotionAnchorRegistry
import app.cadence.android.ui.motion.LocalMotionSilentScroll
import app.cadence.android.ui.motion.LocalMotionTabIndex
import app.cadence.android.ui.motion.SharedMotionKeys
import app.cadence.android.ui.motion.motionAnchor
import app.cadence.android.ui.motion.motionPressScale
import app.cadence.android.ui.motion.rememberEffectiveMotionSpeed
import app.cadence.android.ui.theme.CadenceMotion
import app.cadence.android.ui.theme.ContinuousRoundedCornerShape
import app.cadence.android.ui.theme.DisplayFontFamily
import app.cadence.android.ui.theme.LinenCobaltSpacing
import app.cadence.android.ui.theme.LinenCobaltStroke
import app.cadence.android.ui.theme.LinenCobaltTypography
import app.cadence.android.ui.theme.LinenCoursePalette
import app.cadence.android.ui.theme.LinenUiFont
import app.cadence.android.ui.theme.LocalLinenColors
import app.cadence.android.ui.theme.cadenceScaleFadeEnter
import app.cadence.android.ui.theme.cadenceScaleFadeExit
import app.cadence.android.ui.theme.rememberReducedMotion
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.filterIsInstance
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalTime

private val TIME_AXIS_WIDTH_FULL = 42.dp
private val TIME_AXIS_WIDTH_COMPACT = 26.dp

private val HeaderDateNormalStyle
    @Composable
    @ReadOnlyComposable
    get() = LinenCobaltTypography.chartLabel.copy(
        fontSize = 12.sp,
        fontWeight = FontWeight.Medium,
    )
private val HeaderDateTodayStyle
    @Composable
    @ReadOnlyComposable
    get() = LinenCobaltTypography.chartLabel.copy(
        fontSize = 12.sp,
        fontWeight = FontWeight.Bold,
    )
private val TimeAxisNodeStyle
    @Composable
    @ReadOnlyComposable
    get() = LinenCobaltTypography.monoSmall.copy(
        fontFamily = DisplayFontFamily,
        fontSize = 12.sp,
        fontWeight = FontWeight.SemiBold,
    )
private val TimeAxisStartStyle
    @Composable
    @ReadOnlyComposable
    get() = LinenCobaltTypography.monoSmall.copy(
        fontFamily = DisplayFontFamily,
        fontSize = 9.sp,
        lineHeight = 11.sp,
    )
private val TimeAxisEndStyle
    @Composable
    @ReadOnlyComposable
    get() = LinenCobaltTypography.monoSmall.copy(
        fontFamily = DisplayFontFamily,
        fontSize = 8.5.sp,
        lineHeight = 10.sp,
    )

private data class TimeAxisEntryLayout(
    val numberLayout: TextLayoutResult,
    val startLayout: TextLayoutResult?,
    val endLayout: TextLayoutResult?,
)

private class TimeAxisDrawCache(
    val entries: List<TimeAxisEntryLayout>,
)

private data class WeekGridSlotData(
    val colIndex: Int,
    val startNode: Int,
    val spanNodes: Int,
)

private data class WeekGridSlotModifier(
    val colIndex: Int,
    val startNode: Int,
    val spanNodes: Int,
) : ParentDataModifier {
    override fun Density.modifyParentData(parentData: Any?): Any =
        WeekGridSlotData(colIndex, startNode, spanNodes)
}

private data class PendingAddSlot(
    val colIndex: Int,
    val dayOfWeek: Int,
    val startNode: Int,
    val span: Int = 1,
)

/** 按引用相等（`===`）比较的周网格缓存，避免 `MutableMap` 判等陷阱。 */
private class WeekGridCache(
    private val schedule: ScheduleTableEntity,
    private val courses: List<CourseWithNodes>,
    private val swaps: List<ScheduleSwapEntity>,
    private val today: LocalDate,
    private val buildWeekGrid: BuildWeekGridUseCase,
) {
    private val cache = HashMap<Int, WeekGridData>()

    fun get(weekNumber: Int): WeekGridData = cache.getOrPut(weekNumber) {
        buildWeekGrid(
            schedule = schedule,
            coursesWithNodes = courses,
            swaps = swaps,
            weekNumber = weekNumber,
            today = today,
        )
    }
}

@Composable
fun WeekScheduleScreen(
    schedule: ScheduleTableEntity?,
    timeSlots: List<TimeSlotEntity>,
    courses: List<CourseWithNodes>,
    swaps: List<ScheduleSwapEntity>,
    currentWeekInfo: CurrentWeekInfo?,
    buildWeekGrid: BuildWeekGridUseCase,
    onJumpToTodayTab: () -> Unit,
    onAddCourse: (prefillDayOfWeek: Int?, prefillStartNode: Int?, prefillStep: Int?) -> Unit,
    onOpenCourseDetail: (CourseConflictGroup, sourceTag: String) -> Unit,
    onRequestCourseMenu: (CourseConflictGroup, sourceTag: String, anchorKey: String) -> Unit,
    onSwitchScheduleHint: () -> Unit,
    onRequestOpenWeekPicker: (WeekPickerSheetRequest) -> Unit,
) {
    val colors = LocalLinenColors.current
    val haptics = LocalLinenHaptics.current
    val reducedMotion = rememberReducedMotion()
    val effectiveMotionSpeed = rememberEffectiveMotionSpeed()
    val screenDensity = LocalDensity.current
    val scope = rememberCoroutineScope()

    val snowBackdropActive = app.cadence.android.ui.components.LocalChristmasSnowBackdropActive.current
    if (schedule == null) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(if (snowBackdropActive) Color.Transparent else colors.paper),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = "加载中…",
                color = colors.secondary,
                style = LinenCobaltTypography.body,
            )
        }
        return
    }

    val totalWeeks = schedule.totalWeeks.coerceAtLeast(1)
    val realCurrentWeek = (currentWeekInfo?.displayWeek ?: 1).coerceIn(1, totalWeeks)
    val initialPage = (realCurrentWeek - 1).coerceIn(0, totalWeeks - 1)

    val pagerState = rememberPagerState(
        initialPage = initialPage,
        pageCount = { totalWeeks },
    )
    val weekJumpAnimator = remember(pagerState, screenDensity) {
        WeekJumpAnimator(screenDensity)
    }
    // 跟手翻周与容器收起并发时：立即清场本 Tab 浮层，杜绝周页快照跨周滞留
    BindMotionPagerDismiss(pagerState)

    // FAB / 顶栏周次选择器 / 选择器内「回到本周」共用的唯一编程式跳转入口
    val stableRequestWeekJump = remember(
        weekJumpAnimator,
        pagerState,
        scope,
        totalWeeks,
        realCurrentWeek,
        effectiveMotionSpeed,
        reducedMotion,
    ) {
        { targetWeek: Int ->
            val targetPage = (targetWeek - 1).coerceIn(0, totalWeeks - 1)
            weekJumpAnimator.requestJump(
                scope = scope,
                pagerState = pagerState,
                targetPage = targetPage,
                speed = effectiveMotionSpeed,
                systemReducedMotion = reducedMotion,
                isReturningToCurrentWeek = targetPage == realCurrentWeek - 1,
            )
        }
    }

    // 切换不同课表时自动对齐到该课表当前周（先停稳并复位任何进行中的折跃动画）
    LaunchedEffect(schedule.id, totalWeeks) {
        weekJumpAnimator.resetNow()
        val target = (realCurrentWeek - 1).coerceIn(0, totalWeeks - 1)
        if (pagerState.currentPage != target) {
            pagerState.scrollToPage(target)
        }
    }

    // 翻周落位轻触感
    LaunchedEffect(pagerState) {
        snapshotFlow { pagerState.settledPage }
            .distinctUntilChanged()
            .drop(1)
            .collect { haptics.tick() }
    }

    // 用户中途开始拖拽 Pager：立即取消折跃协程，finally 会把位移 / 缩放 / 透明度严格归位
    LaunchedEffect(pagerState, weekJumpAnimator) {
        pagerState.interactionSource.interactions
            .filterIsInstance<DragInteraction.Start>()
            .collect { weekJumpAnimator.cancel() }
    }

    // 仅在前台 RESUMED 态每 60 秒刷新当前时钟与日期，后台零唤醒；
    // 通过 lambda 推迟到 drawBehind 读取，每分钟整点更新绝不重组周课表 60+ 张卡片
    val lifecycleOwner = LocalLifecycleOwner.current
    var nowTime by remember { mutableStateOf(LocalTime.now()) }
    var today by remember { mutableStateOf(LocalDate.now()) }
    LaunchedEffect(lifecycleOwner) {
        lifecycleOwner.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            while (true) {
                nowTime = LocalTime.now()
                val currentDate = LocalDate.now()
                if (currentDate != today) today = currentDate
                delay(60_000L)
            }
        }
    }

    // 内层周 Pager 首帧仅构当前周，首帧完成后再开启相邻 1 周预加载（冷启首帧减 66% 建树）
    var innerPreloadPages by remember { mutableIntStateOf(0) }
    LaunchedEffect(Unit) {
        withFrameNanos { }
        innerPreloadPages = 1
    }

    val hasCustomBg = !schedule.appearance.backgroundUri.isNullOrBlank()
    val glassBlurEnabled = LocalGlassBlurEnabled.current && !reducedMotion && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
    val chromeBgColor = when {
        hasCustomBg -> colors.paper.copy(alpha = if (glassBlurEnabled) 0.56f else 0.88f)
        snowBackdropActive -> Color.Transparent
        else -> colors.paper
    }
    val topHairline = colors.hairline
    val slotMap = remember(timeSlots) { timeSlots.associateBy { it.nodeIndex } }
    val maxCourseNode = remember(courses) {
        courses.flatMap { it.nodes }.maxOfOrNull { it.startNode + it.step.coerceAtLeast(1) - 1 } ?: 0
    }
    // 兜底防空行：若课表标称节数超过作息模板且超出部分并无真实排课，按作息模板节数收敛，杜绝底部无时间空行
    val maxNodes = remember(schedule.maxNodesPerDay, timeSlots.size, maxCourseNode) {
        val raw = schedule.maxNodesPerDay.coerceAtLeast(1)
        if (timeSlots.isNotEmpty()) {
            minOf(raw, maxOf(timeSlots.size, maxCourseNode).coerceAtLeast(1))
        } else {
            raw
        }
    }
    val showTimeAxisTimes = schedule.appearance.showTimeAxisTimes
    val cardCornerDp = schedule.appearance.cardCornerRadiusDp.coerceIn(4, 16).dp
    val sharedCardShape = remember(cardCornerDp) { ContinuousRoundedCornerShape(cardCornerDp) }
    val textMeasurer = rememberTextMeasurer()
    // 全局仅测量一次左侧时间轴文字，所有 20 周共享绘制缓存（每翻一周省去 48 个节点建树与 36 次文字排版）
    val timeAxisNodeStyle = TimeAxisNodeStyle
    val timeAxisStartStyle = TimeAxisStartStyle
    val timeAxisEndStyle = TimeAxisEndStyle
    val timeAxisDrawCache = remember(
        maxNodes,
        slotMap,
        showTimeAxisTimes,
        colors.ink,
        colors.tertiary,
        timeAxisNodeStyle,
        timeAxisStartStyle,
        timeAxisEndStyle,
    ) {
        val nodeStyle = timeAxisNodeStyle.copy(color = colors.ink)
        val startStyle = timeAxisStartStyle.copy(color = colors.tertiary)
        val endStyle = timeAxisEndStyle.copy(color = colors.tertiary.copy(alpha = 0.78f))
        TimeAxisDrawCache(
            entries = (1..maxNodes).map { nodeIndex ->
                val slot = slotMap[nodeIndex]
                TimeAxisEntryLayout(
                    numberLayout = textMeasurer.measure(nodeIndex.toString(), style = nodeStyle, maxLines = 1),
                    startLayout = if (showTimeAxisTimes && slot != null) {
                        textMeasurer.measure(slot.startTime, style = startStyle, maxLines = 1)
                    } else {
                        null
                    },
                    endLayout = if (showTimeAxisTimes && slot != null) {
                        textMeasurer.measure(slot.endTime, style = endStyle, maxLines = 1)
                    } else {
                        null
                    },
                )
            },
        )
    }
    val currentTimeLineRowState = remember(timeSlots, maxNodes) {
        derivedStateOf {
            CourseCardFormatter.computeCurrentTimeLineRow(
                now = nowTime,
                timeSlots = timeSlots,
                maxNodes = maxNodes,
            )
        }
    }
    val currentTimeLineRowProvider: () -> Float? = remember(currentTimeLineRowState) {
        { currentTimeLineRowState.value }
    }
    // 按周缓存已构建的网格数据（引用相等封装壳，仅在日历结构相关字段变更时重建，外观滑块微调不丢缓存）
    val weekGridCache = remember(
        schedule.id,
        schedule.startDate,
        schedule.totalWeeks,
        schedule.firstDayOfWeek,
        schedule.effectiveShowSaturday,
        schedule.effectiveShowSunday,
        schedule.showNonCurrentWeekCourses,
        courses,
        swaps,
        today,
        buildWeekGrid,
    ) {
        WeekGridCache(
            schedule = schedule,
            courses = courses,
            swaps = swaps,
            today = today,
            buildWeekGrid = buildWeekGrid,
        )
    }
    val stableOnEmptyCellConfirmAdd = remember(onAddCourse) {
        { dayOfWeek: Int, nodeIndex: Int, span: Int ->
            onAddCourse(dayOfWeek, nodeIndex, span)
        }
    }
    val stableOnCourseGroupLongPress = remember(onRequestCourseMenu) {
        { group: CourseConflictGroup, sourceTag: String, anchorKey: String ->
            onRequestCourseMenu(group, sourceTag, anchorKey)
        }
    }
    val stableOnCourseGroupTap = remember(haptics, onOpenCourseDetail, pagerState, scope) {
        { group: CourseConflictGroup, sourceTag: String ->
            haptics.click()
            // 周 Pager 弹簧尾段点击：先对齐到 currentPage 再起飞，保证起飞跟手且收起返回精准落位
            val needsSnap = pagerState.currentPage == pagerState.targetPage &&
                pagerState.currentPageOffsetFraction.absoluteValue > 0.001f
            if (needsSnap) {
                scope.launch {
                    pagerState.scrollToPage(pagerState.currentPage)
                    withFrameNanos { }
                    onOpenCourseDetail(group, sourceTag)
                }
                Unit
            } else {
                onOpenCourseDetail(group, sourceTag)
            }
        }
    }

    val weekBackdrop = rememberCadenceGlassBackdropState()
    val activeWeekScrollState = remember { mutableStateOf<ScrollState?>(null) }
    val mainGlassScrollTracker = LocalMainGlassScrollTracker.current
    weekBackdrop.invalidationProvider = {
        val scrollVal = activeWeekScrollState.value?.value ?: 0
        val pagerFrac = (pagerState.currentPageOffsetFraction * 2048f).toInt()
        (pagerState.currentPage shl 16) xor (scrollVal shl 3) xor pagerFrac
    }
    weekBackdrop.activeScrollProvider = {
        activeWeekScrollState.value?.isScrollInProgress == true || pagerState.isScrollInProgress
    }
    val isBackToCurrentWeekVisible by remember(pagerState, realCurrentWeek) {
        derivedStateOf { pagerState.targetPage != realCurrentWeek - 1 }
    }
    LaunchedEffect(isBackToCurrentWeekVisible) {
        if (isBackToCurrentWeekVisible) {
            weekBackdrop.isPaused = false
        } else {
            // 等待「回到本周」胶囊退场动画播完再暂停录制，杜绝中途闪回实色
            delay(360L)
            weekBackdrop.isPaused = true
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(if (!hasCustomBg && snowBackdropActive) Color.Transparent else colors.paper),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .cadenceGlassSource(weekBackdrop),
        ) {
            // 自定义背景图 + 静态缓存模糊层：严格置于 HorizontalPager 外底层，120Hz 翻周零重算
            if (hasCustomBg) {
                ScheduleBackgroundLayer(
                    backgroundPath = schedule.appearance.backgroundUri,
                    blurRadius = schedule.appearance.backgroundBlurRadius,
                    dimAlpha = schedule.appearance.backgroundDimAlpha,
                    modifier = Modifier.fillMaxSize(),
                )
            }

            Column(modifier = Modifier.fillMaxSize()) {
            // 独立顶栏组件：仅自身读取 pagerState.targetPage，翻周时外层与 HorizontalPager 零重组
            WeekScheduleTopBar(
                pagerState = pagerState,
                scheduleName = schedule.name,
                realCurrentWeek = realCurrentWeek,
                currentWeekInfo = currentWeekInfo,
                chromeBgColor = chromeBgColor,
                topHairline = topHairline,
                animationsEnabled = !reducedMotion,
                isProgrammaticJump = { weekJumpAnimator.isAnimatingJump },
                onOpenWeekPicker = {
                    onRequestOpenWeekPicker(
                        WeekPickerSheetRequest(
                            totalWeeks = totalWeeks,
                            selectedWeek = pagerState.currentPage + 1,
                            currentWeekInfo = currentWeekInfo,
                            onSelectWeek = { targetWeek -> stableRequestWeekJump(targetWeek) },
                            onBackToCurrentWeek = { stableRequestWeekJump(realCurrentWeek) },
                        ),
                    )
                },
                onJumpToCurrentWeek = { stableRequestWeekJump(realCurrentWeek) },
                onJumpToTodayTab = onJumpToTodayTab,
                onAddCourseClick = { onAddCourse(null, null, null) },
                onSwitchScheduleHint = onSwitchScheduleHint,
            )

            // 周视图水平翻页器：首帧后预加载相邻 1 周（beyondViewportPageCount = 1），兼顾冷启首帧与翻周 0ms 构树延迟
            HorizontalPager(
                state = pagerState,
                beyondViewportPageCount = innerPreloadPages,
                key = { page -> page + 1 },
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    // 跨周折跃的所有逐帧属性仅在绘制层读取，绝不驱动周网格逐帧重组
                    .graphicsLayer {
                        translationX = weekJumpAnimator.translationX.value
                        scaleX = weekJumpAnimator.scale.value
                        scaleY = weekJumpAnimator.scale.value
                        alpha = weekJumpAnimator.alpha.value
                    },
            ) { page ->
                val weekNum = page + 1
                val weekGrid = remember(weekGridCache, weekNum) {
                    weekGridCache.get(weekNum)
                }
                WeekGridPage(
                    schedule = schedule,
                    maxNodes = maxNodes,
                    weekGrid = weekGrid,
                    pagerState = pagerState,
                    page = page,
                    timeAxisDrawCache = timeAxisDrawCache,
                    sharedCardShape = sharedCardShape,
                    reducedMotion = reducedMotion,
                    badgePulseState = weekJumpAnimator.badgePulse,
                    currentTimeLineRowProvider = currentTimeLineRowProvider,
                    hasCustomBg = hasCustomBg,
                    onActiveScrollState = { state ->
                        activeWeekScrollState.value = state
                        mainGlassScrollTracker?.register(1, state)
                    },
                    onEmptyCellConfirmAdd = stableOnEmptyCellConfirmAdd,
                    onCourseGroupTap = stableOnCourseGroupTap,
                    onCourseGroupLongPress = stableOnCourseGroupLongPress,
                )
            }
            }
        }

        // 底部纯画布色渐隐遮罩置于「回到本周」悬浮胶囊之下，保持按钮通体纯色
        LinenBottomDockScrim(modifier = Modifier.align(Alignment.BottomCenter))

        // 与「回到今日」共用同一套轻盈浮层样式与浮起 / 下沉出入场
        CompositionLocalProvider(LocalGlassBackdrop provides weekBackdrop) {
            BackToCurrentWeekFab(
                pagerState = pagerState,
                currentWeekPage = realCurrentWeek - 1,
                isReturningToCurrentWeek = { weekJumpAnimator.returningToCurrentWeek },
                onJumpToCurrentWeek = { stableRequestWeekJump(realCurrentWeek) },
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .navigationBarsPadding()
                    .padding(
                        end = LinenCobaltSpacing.margin,
                        bottom = LinenCobaltSpacing.bottomNavHeight + LinenCobaltSpacing.floatingDockBottomMargin + 14.dp,
                    ),
            )
        }
    }
}

@Composable
private fun WeekScheduleTopBar(
    pagerState: PagerState,
    scheduleName: String,
    realCurrentWeek: Int,
    currentWeekInfo: CurrentWeekInfo?,
    chromeBgColor: androidx.compose.ui.graphics.Color,
    topHairline: androidx.compose.ui.graphics.Color,
    animationsEnabled: Boolean,
    isProgrammaticJump: () -> Boolean,
    onOpenWeekPicker: () -> Unit,
    onJumpToCurrentWeek: () -> Unit,
    onJumpToTodayTab: () -> Unit,
    onAddCourseClick: () -> Unit,
    onSwitchScheduleHint: () -> Unit,
) {
    val colors = LocalLinenColors.current
    val haptics = LocalLinenHaptics.current
    val effectiveSpeed = rememberEffectiveMotionSpeed()
    val density = LocalDensity.current
    val rollOffsetPx = with(density) { 10.dp.roundToPx() }
    val displayedWeek by remember(pagerState) {
        derivedStateOf { pagerState.targetPage + 1 }
    }
    // 手动拖拽翻周保持原有硬切；仅编程式跳转时启用数字滚轮与副标题收放
    val titleTransitionsEnabled = animationsEnabled && isProgrammaticJump()
    val isOtherWeek = displayedWeek != realCurrentWeek
    val baseSubtitle = when {
        isOtherWeek -> scheduleName
        currentWeekInfo?.phase == TermPhase.NOT_STARTED -> "未开学 · 距开学 ${currentWeekInfo.daysUntilStart} 天"
        currentWeekInfo?.phase == TermPhase.ENDED -> "$scheduleName · 已结课"
        else -> scheduleName
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .zIndex(4f)
            .drawBehind {
                // 与下方星期栏自然贯通画布色，移除生硬底线割裂
                drawRect(chromeBgColor)
            }
            .statusBarsPadding()
            .padding(horizontal = LinenCobaltSpacing.margin, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val weekInteraction = remember { MutableInteractionSource() }
        Column(
            modifier = Modifier
                .weight(1f)
                .linenPressScale(weekInteraction, pressedScale = 0.985f)
                .clickable(
                    interactionSource = weekInteraction,
                    indication = null,
                    role = Role.Button,
                ) {
                    haptics.click()
                    onOpenWeekPicker()
                },
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "第 ",
                    color = colors.ink,
                    style = LinenCobaltTypography.sectionHead,
                    maxLines = 1,
                )
                // 数字独立做定向垂直滚轮：与跨周阶段 2 入场同帧触发，不提前抢跑；手动翻周保持硬切
                AnimatedContent(
                    targetState = displayedWeek,
                    transitionSpec = {
                        if (!titleTransitionsEnabled) {
                            (EnterTransition.None togetherWith ExitTransition.None).using(
                                SizeTransform(clip = true) { _, _ -> snap() },
                            )
                        } else {
                            val movingLater = targetState > initialState
                            val slideSpec = CadenceMotion.spatialSpecIntOffset(
                                CadenceMotion.Spatial.Compact,
                                effectiveSpeed,
                            )
                            val enter = fadeIn(
                                CadenceMotion.Effects.enterSpec(
                                    preset = effectiveSpeed,
                                    spatial = CadenceMotion.Spatial.Compact,
                                    ratio = 0.42f,
                                ),
                            ) + slideInVertically(slideSpec) {
                                if (movingLater) rollOffsetPx else -rollOffsetPx
                            }
                            val exit = fadeOut(
                                CadenceMotion.Effects.exitSpec(
                                    preset = effectiveSpeed,
                                    spatial = CadenceMotion.Spatial.Compact,
                                    ratio = 0.35f,
                                ),
                            ) + slideOutVertically(slideSpec) {
                                if (movingLater) -rollOffsetPx else rollOffsetPx
                            }
                            (enter togetherWith exit).using(
                                SizeTransform(clip = true) { _, _ ->
                                    CadenceMotion.spatialSpecIntSize(
                                        CadenceMotion.Spatial.Compact,
                                        effectiveSpeed,
                                    )
                                },
                            )
                        }
                    },
                    contentAlignment = Alignment.Center,
                    label = "weekNumberRoll",
                ) { week ->
                    Text(
                        text = week.toString(),
                        color = colors.ink,
                        style = LinenCobaltTypography.sectionHead,
                        maxLines = 1,
                    )
                }
                Text(
                    text = " 周",
                    color = colors.ink,
                    style = LinenCobaltTypography.sectionHead,
                    maxLines = 1,
                )
                Spacer(Modifier.width(3.dp))
                Icon(
                    imageVector = CadenceLineIcons.ChevronDown,
                    contentDescription = "选择周次",
                    tint = colors.secondary,
                    modifier = Modifier.size(15.dp),
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = baseSubtitle,
                    color = colors.secondary,
                    style = LinenCobaltTypography.rowSub,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                AnimatedVisibility(
                    visible = isOtherWeek,
                    enter = if (titleTransitionsEnabled) {
                        fadeIn(
                            CadenceMotion.Effects.enterSpec(
                                preset = effectiveSpeed,
                                spatial = CadenceMotion.Spatial.Compact,
                                ratio = 0.42f,
                            ),
                        ) + expandHorizontally(
                            animationSpec = CadenceMotion.spatialSpecIntSize(
                                CadenceMotion.Spatial.Compact,
                                effectiveSpeed,
                            ),
                            expandFrom = Alignment.Start,
                        )
                    } else {
                        EnterTransition.None
                    },
                    exit = if (titleTransitionsEnabled) {
                        fadeOut(
                            CadenceMotion.Effects.exitSpec(
                                preset = effectiveSpeed,
                                spatial = CadenceMotion.Spatial.Compact,
                                ratio = 0.35f,
                            ),
                        ) + shrinkHorizontally(
                            animationSpec = CadenceMotion.spatialSpecIntSize(
                                CadenceMotion.Spatial.Compact,
                                effectiveSpeed,
                            ),
                            shrinkTowards = Alignment.Start,
                        )
                    } else {
                        ExitTransition.None
                    },
                ) {
                    Text(
                        text = " · 非本周",
                        color = colors.secondary,
                        style = LinenCobaltTypography.rowSub,
                        maxLines = 1,
                    )
                }
            }
        }

        // 三键聚合胶囊：整颗胶囊一个物理整体跟手位移/形变，同时保留三槽位独立命中/高亮/语义；
        // motionAnchor 保持在静止布局容器上，确保新建课程的容器转场起飞坐标稳定。
        LinenTopBarActionCluster(
            actions = listOf(
                LinenTopBarClusterAction(
                    icon = CadenceLineIcons.CalendarToday,
                    contentDescription = if (isOtherWeek) "回到本周" else "切换今日视图",
                    onClick = if (isOtherWeek) onJumpToCurrentWeek else onJumpToTodayTab,
                ),
                LinenTopBarClusterAction(
                    icon = CadenceLineIcons.Plus,
                    contentDescription = "添加课程",
                    onClick = onAddCourseClick,
                ),
                LinenTopBarClusterAction(
                    icon = CadenceLineIcons.ArrowsSwap,
                    contentDescription = "切换课表",
                    onClick = onSwitchScheduleHint,
                ),
            ),
            modifier = Modifier.motionAnchor(
                key = SharedMotionKeys.createAction("week_topbar_add"),
                cornerRadiusDp = 21f,
                surfaceColor = linenPebbleAnchorColor(LinenPebbleTone.SECONDARY),
            ),
        )
    }
}

@Composable
private fun BackToCurrentWeekFab(
    pagerState: PagerState,
    currentWeekPage: Int,
    isReturningToCurrentWeek: () -> Boolean,
    onJumpToCurrentWeek: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val returningProvider by rememberUpdatedState(isReturningToCurrentWeek)
    val isViewingOtherWeek by remember(pagerState, currentWeekPage) {
        derivedStateOf {
            // 乐观回本周：点击瞬间先收起按钮，不必等静默切页后的 currentPage 更新
            pagerState.currentPage != currentWeekPage && !returningProvider()
        }
    }
    LinenFloatingReturnCapsule(
        visible = isViewingOtherWeek,
        text = "回到本周",
        icon = CadenceLineIcons.Refresh,
        onClick = onJumpToCurrentWeek,
        modifier = modifier,
    )
}

@Composable
private fun WeekGridPage(
    schedule: ScheduleTableEntity,
    maxNodes: Int,
    weekGrid: WeekGridData,
    pagerState: PagerState,
    page: Int,
    timeAxisDrawCache: TimeAxisDrawCache,
    sharedCardShape: Shape,
    reducedMotion: Boolean,
    badgePulseState: WeekBadgePulseState,
    currentTimeLineRowProvider: () -> Float?,
    hasCustomBg: Boolean,
    onActiveScrollState: (ScrollState) -> Unit,
    onEmptyCellConfirmAdd: (dayOfWeek: Int, startNode: Int, span: Int) -> Unit,
    onCourseGroupTap: (CourseConflictGroup, sourceTag: String) -> Unit,
    onCourseGroupLongPress: (CourseConflictGroup, sourceTag: String, anchorKey: String) -> Unit,
) {
    val colors = LocalLinenColors.current
    val haptics = LocalLinenHaptics.current
    val activeMenuAnchorKey = LocalActiveContextMenuAnchorKey.current
    val scrollState = rememberScrollState()
    LaunchedEffect(pagerState.currentPage == page, scrollState) {
        if (pagerState.currentPage == page) {
            onActiveScrollState(scrollState)
        }
    }
    // 收起期开始纵向滚动：立即清场，交还真实滚动网格，杜绝原位空洞与跨行快照
    BindMotionScrollDismiss(scrollState)
    // 幕后静默滚动通道：仅当前可见周页响应，预加载的相邻周即使注册也绝不误滚
    val silentScrollTargets = LocalMotionSilentScroll.current
    val motionTab = LocalMotionTabIndex.current
    DisposableEffect(silentScrollTargets, scrollState, pagerState, page) {
        silentScrollTargets.register(motionTab, scrollState, scrollState) {
            page == pagerState.currentPage
        }
        onDispose { silentScrollTargets.unregister(motionTab, scrollState) }
    }
    var pendingSlot by remember(schedule.id, weekGrid.weekNumber, weekGrid.columns.size) {
        mutableStateOf<PendingAddSlot?>(null)
    }
    var gridWidthPx by remember { mutableIntStateOf(0) }
    val nodeHeightDp = schedule.appearance.nodeHeightDp.coerceIn(40, 96).dp
    val showTimeAxisTimes = schedule.appearance.showTimeAxisTimes
    val timeAxisWidth = if (showTimeAxisTimes) TIME_AXIS_WIDTH_FULL else TIME_AXIS_WIDTH_COMPACT
    val headerBgColor = if (hasCustomBg) colors.paper.copy(alpha = 0.86f) else colors.paper
    val axisBgColor = if (hasCustomBg) colors.paper.copy(alpha = 0.68f) else Color.Transparent
    val headerHairline = if (colors.isDark) {
        Color.White.copy(alpha = 0.05f)
    } else {
        colors.shadowTint.copy(alpha = 0.05f)
    }
    val todayColIndex = remember(weekGrid.columns) { weekGrid.columns.indexOfFirst { it.isToday } }
    val density = LocalDensity.current
    val nodeHeightPx = with(density) { nodeHeightDp.toPx() }
    // 第 5 节午休时段整周无排课时，将其行高压缩至 0.70 倍，让首屏多露出下午与晚间课程
    val compressNoonSlot = remember(weekGrid.columns, maxNodes) {
        maxNodes >= 6 && weekGrid.columns.none { col ->
            col.conflictGroups.any { group ->
                5 in group.spanStartNode..group.spanEndNode
            }
        }
    }
    val rowMetrics = remember(maxNodes, nodeHeightDp, nodeHeightPx, compressNoonSlot) {
        WeekGridRowMetrics(
            maxNodes = maxNodes,
            baseNodeHeightDp = nodeHeightDp,
            baseNodeHeightPx = nodeHeightPx,
            compressNoonSlot = compressNoonSlot,
        )
    }
    val totalGridHeight = rowMetrics.totalHeightDp
    val gridBackdrop = rememberCadenceGlassBackdropState()
    gridBackdrop.invalidationProvider = { scrollState.value }
    gridBackdrop.activeScrollProvider = { scrollState.isScrollInProgress }
    val glassBlurActive = LocalGlassBlurEnabled.current &&
        !reducedMotion &&
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
    val weekdayGlassAlphaProvider = remember(scrollState, density) {
        {
            val fadeSpanPx = with(density) { 14.dp.toPx() }.coerceAtLeast(1f)
            (scrollState.value / fadeSpanPx).coerceIn(0f, 1f)
        }
    }
    var weekdayHeaderHeightPx by remember { mutableIntStateOf(with(density) { 54.dp.roundToPx() }) }
    val weekdayHeaderHeightDp = with(density) { weekdayHeaderHeightPx.toDp() }
    val headerHeightPxHolder = remember { intArrayOf(weekdayHeaderHeightPx) }
    headerHeightPxHolder[0] = weekdayHeaderHeightPx

    Box(modifier = Modifier.fillMaxSize()) {
        // 兄弟 1：可滚动节次网格（含顶部留白，课程滚入星期表头下方时供表头实时毛玻璃采样）
        val anchorRegistry = LocalMotionAnchorRegistry.current
        val gridViewportHolder = remember { arrayOfNulls<Rect>(1) }
        val gridViewportCoordsHolder = remember { arrayOfNulls<LayoutCoordinates>(1) }
        // 实时视口：扣除星期表头高度，避免容器过渡卡片上沿穿透表头
        val gridViewportProvider = remember {
            {
                val raw = gridViewportCoordsHolder[0]?.takeIf { it.isAttached }?.boundsInRoot()
                    ?: gridViewportHolder[0]
                raw?.let { rect ->
                    val clippedTop = (rect.top + headerHeightPxHolder[0]).coerceAtMost(rect.bottom)
                    rect.copy(top = clippedTop)
                }
            }
        }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .cadenceGlassSource(gridBackdrop),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .onGloballyPositioned { coords ->
                        if (coords.isAttached) {
                            gridViewportCoordsHolder[0] = coords
                            if (anchorRegistry?.isUpdatesFrozen != true) {
                                gridViewportHolder[0] = coords.boundsInRoot()
                            }
                        }
                    }
                    .linenEdgeArrivalHaptics(scrollState)
                    .verticalScroll(scrollState),
            ) {
                Spacer(Modifier.height(weekdayHeaderHeightDp))
                Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(totalGridHeight)
                    .padding(end = 4.dp),
            ) {
                // 左侧节次与时间轴：单叶节点直接绘制全局预测量缓存，零节点建树、零排版开销
                Spacer(
                    modifier = Modifier
                        .width(timeAxisWidth)
                        .fillMaxHeight()
                        .drawBehind {
                            if (hasCustomBg) {
                                drawRect(axisBgColor)
                            }
                            val entries = timeAxisDrawCache.entries
                            val axisW = size.width
                            for (idx in entries.indices) {
                                val entry = entries[idx]
                                val rowTop = rowMetrics.rowTopPx(idx)
                                val rowH = rowMetrics.rowHeightPx(idx)
                                val num = entry.numberLayout
                                val start = entry.startLayout
                                val end = entry.endLayout
                                if (start != null && end != null) {
                                    val blockH = num.size.height + start.size.height + end.size.height
                                    var y = rowTop + (rowH - blockH) / 2f
                                    drawText(
                                        textLayoutResult = num,
                                        topLeft = Offset((axisW - num.size.width) / 2f, y),
                                    )
                                    y += num.size.height
                                    drawText(
                                        textLayoutResult = start,
                                        topLeft = Offset((axisW - start.size.width) / 2f, y),
                                    )
                                    y += start.size.height
                                    drawText(
                                        textLayoutResult = end,
                                        topLeft = Offset((axisW - end.size.width) / 2f, y),
                                    )
                                } else {
                                    val y = rowTop + (rowH - num.size.height) / 2f
                                    drawText(
                                        textLayoutResult = num,
                                        topLeft = Offset((axisW - num.size.width) / 2f, y),
                                    )
                                }
                            }
                        },
                )

                // 轻盈去表格感网格线：水平 4.5% / 垂直 2.5%，不抢课程卡主体视线
                val colCount = weekGrid.columns.size.coerceAtLeast(1)
                val showGridLines = schedule.appearance.showGridLines
                val hGridLineColor = if (colors.isDark) {
                    Color.White.copy(alpha = 0.045f)
                } else {
                    colors.shadowTint.copy(alpha = 0.045f)
                }
                val vGridLineColor = if (colors.isDark) {
                    Color.White.copy(alpha = 0.025f)
                } else {
                    colors.shadowTint.copy(alpha = 0.025f)
                }
                val todayColumnTint = colors.lavenderPeak.copy(alpha = if (colors.isDark) 0.045f else 0.035f)
                val otherColDashEffect = remember(density) {
                    with(density) { PathEffect.dashPathEffect(floatArrayOf(3.dp.toPx(), 3.dp.toPx()), 0f) }
                }
                val cornerDp = schedule.appearance.cardCornerRadiusDp.coerceIn(4, 16).dp
                val cardAlpha = schedule.appearance.cardAlpha
                val fontSizeSp = schedule.appearance.fontSizeSp.coerceIn(9, 16)
                val showTeacher = schedule.appearance.showTeacherOnCard
                val showLocation = schedule.appearance.showLocationOnCard
                val showNote = schedule.appearance.showNoteOnCard
                val centerText = schedule.appearance.centerCardText
                val nonCurrentAlpha = schedule.appearance.nonCurrentWeekAlpha

                Layout(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .onSizeChanged { gridWidthPx = it.width }
                        .drawBehind {
                            val colW = size.width / colCount
                            if (todayColIndex in 0 until colCount) {
                                drawRect(
                                    color = todayColumnTint,
                                    topLeft = Offset(todayColIndex * colW, 0f),
                                    size = Size(colW, size.height),
                                )
                            }
                            if (showGridLines) {
                                val stroke = 0.5.dp.toPx()
                                for (row in 1 until maxNodes) {
                                    val y = rowMetrics.rowTopPx(row)
                                    drawLine(
                                        color = hGridLineColor,
                                        start = Offset(0f, y),
                                        end = Offset(size.width, y),
                                        strokeWidth = stroke,
                                    )
                                }
                                for (c in 1 until colCount) {
                                    val x = c * colW
                                    drawLine(
                                        color = vGridLineColor,
                                        start = Offset(x, 0f),
                                        end = Offset(x, size.height),
                                        strokeWidth = stroke,
                                    )
                                }
                            }

                            // 当前时间指示层（节次网格线之上、课程卡片之下）：
                            // 左侧保留紫色圆点；仅今日列绘制清晰 1.5dp 实线与紫雾光晕，其余列降为极淡辅助虚线防拦腰穿插。
                            val currentTimeLineRow = if (todayColIndex in 0 until colCount) {
                                currentTimeLineRowProvider()
                            } else {
                                null
                            }
                            if (todayColIndex in 0 until colCount && currentTimeLineRow != null) {
                                // 上下各留出「圆点 + 隔离环」半径（4dp），从物理上避免首末行时圆点被滚动视口裁切
                                val y = rowMetrics.continuousRowToPx(currentTimeLineRow)
                                    .coerceIn(4.dp.toPx(), size.height - 4.dp.toPx())
                                val indicatorColor = colors.lavenderPeak
                                val otherLineColor = indicatorColor.copy(alpha = 0.22f)
                                val todayAlpha = if (colors.isDark) 0.85f else 0.90f
                                val todayStroke = 1.5.dp.toPx()
                                val otherStroke = 0.75.dp.toPx()
                                val todayStart = todayColIndex * colW
                                val todayEnd = todayStart + colW
                                // 今日列时间线下方极淡向下薰衣草紫雾光晕
                                val glowH = 14.dp.toPx()
                                drawRect(
                                    brush = Brush.verticalGradient(
                                        colorStops = arrayOf(
                                            0f to indicatorColor.copy(alpha = if (colors.isDark) 0.14f else 0.18f),
                                            1f to Color.Transparent,
                                        ),
                                        startY = y,
                                        endY = (y + glowH).coerceAtMost(size.height),
                                    ),
                                    topLeft = Offset(todayStart, y),
                                    size = Size(colW, glowH.coerceAtMost((size.height - y).coerceAtLeast(0f))),
                                )
                                if (todayStart > 0f) {
                                    drawLine(
                                        color = otherLineColor,
                                        start = Offset(0f, y),
                                        end = Offset(todayStart, y),
                                        strokeWidth = otherStroke,
                                        pathEffect = otherColDashEffect,
                                    )
                                }
                                drawLine(
                                    color = indicatorColor.copy(alpha = todayAlpha),
                                    start = Offset(todayStart, y),
                                    end = Offset(todayEnd, y),
                                    strokeWidth = todayStroke,
                                    cap = StrokeCap.Round,
                                )
                                if (todayEnd < size.width) {
                                    drawLine(
                                        color = otherLineColor,
                                        start = Offset(todayEnd, y),
                                        end = Offset(size.width, y),
                                        strokeWidth = otherStroke,
                                        pathEffect = otherColDashEffect,
                                    )
                                }
                                // 紫点圆心严格落在时间轴与周一列交界 x=0：paper 隔离环保证不粘连网格线/时间文字
                                val dotCenter = Offset(0f, y)
                                val dotRadius = 2.75.dp.toPx()
                                val ringWidth = 1.25.dp.toPx()
                                drawCircle(
                                    color = colors.paper,
                                    radius = dotRadius + ringWidth,
                                    center = dotCenter,
                                )
                                drawCircle(
                                    color = indicatorColor,
                                    radius = dotRadius,
                                    center = dotCenter,
                                )
                            }
                        }
                        .pointerInput(weekGrid.columns, rowMetrics, maxNodes) {
                            detectTapGestures { offset ->
                                val colW = size.width.toFloat() / colCount
                                val tappedCol = (offset.x / colW).toInt().coerceIn(0, colCount - 1)
                                val tappedNode = rowMetrics.yPxToNode1Based(offset.y)
                                val dayOfWeek = weekGrid.columns[tappedCol].dayOfWeek
                                haptics.tick()
                                // 第一次点击空白格仅显示加号预选格（防误触）；点击其他空白格则平滑移到新格
                                pendingSlot = PendingAddSlot(
                                    colIndex = tappedCol,
                                    dayOfWeek = dayOfWeek,
                                    startNode = tappedNode,
                                    span = 1,
                                )
                            }
                        },
                    content = {
                        val weekSourceTag = "week_${weekGrid.weekNumber}"
                        val cardHorizontalPad = if (colCount >= 7) 1.5.dp else 2.dp
                        weekGrid.columns.forEachIndexed { colIndex, column ->
                            column.conflictGroups.forEach { group ->
                                val primary = group.primary
                                val clampedStart = primary.startNode.coerceIn(1, maxNodes)
                                val clampedEnd = primary.endNode.coerceIn(clampedStart, maxNodes)
                                val spanNodes = (clampedEnd - clampedStart + 1).coerceAtLeast(1)
                                val blockHeight = rowMetrics.spanHeightDp(clampedStart, spanNodes)
                                val showConflictBadge = group.hasConflict && (
                                    primary.isCurrentWeek || group.allItems.map { it.course.id }.distinct().size > 1
                                )
                                val anchorKey = SharedMotionKeys.courseCard(
                                    source = weekSourceTag,
                                    courseId = primary.course.id,
                                    dayOfWeek = primary.node.dayOfWeek,
                                    startSection = primary.startNode,
                                )
                                val colorScheme = app.cadence.android.ui.theme.LocalColorScheme.current
                                val anchorStyle = remember(
                                    primary.course.colorHex,
                                    primary.isCurrentWeek,
                                    colors.isDark,
                                    cardAlpha,
                                    nonCurrentAlpha,
                                    colors.paper,
                                    colors.ink,
                                    colors.secondary,
                                    colorScheme,
                                ) {
                                    if (primary.isCurrentWeek) {
                                        LinenCoursePalette.resolveCardStyle(
                                            colorHex = primary.course.colorHex,
                                            isDark = colors.isDark,
                                            cardAlpha = cardAlpha,
                                            scheme = colorScheme,
                                        )
                                    } else {
                                        LinenCoursePalette.resolveNonCurrentWeekStyle(
                                            colors = colors,
                                            cardAlpha = cardAlpha,
                                            nonCurrentAlpha = nonCurrentAlpha.coerceIn(0.25f, 0.80f),
                                        )
                                    }
                                }
                                // 飞行底板必须严格等于 CourseGridCard 真实填充色：
                                // 按卡片实际背景（纸面 / 今日列浅蓝高亮）做 SrcOver 合成，p→0 颜色零偏差、无灰蒙白洞。
                                val cardBackdropColor = remember(colors.paper, todayColumnTint, column.isToday) {
                                    if (column.isToday) {
                                        todayColumnTint.compositeOver(colors.paper)
                                    } else {
                                        colors.paper
                                    }
                                }
                                val flightSurfaceColor = remember(anchorStyle.container, cardBackdropColor) {
                                    anchorStyle.container.compositeOver(cardBackdropColor)
                                }

                                CourseGridCard(
                                    title = primary.course.name,
                                    room = primary.node.room,
                                    teacher = primary.node.teacher,
                                    note = primary.course.note,
                                    colorHex = primary.course.colorHex,
                                    isCurrentWeek = primary.isCurrentWeek,
                                    cardCornerRadius = cornerDp,
                                    sharedShape = sharedCardShape,
                                    cardAlpha = cardAlpha,
                                    fontSizeSp = fontSizeSp,
                                    showTeacher = showTeacher,
                                    cardHeightDp = blockHeight,
                                    showLocation = showLocation,
                                    showNote = showNote,
                                    centerText = centerText,
                                    nonCurrentWeekAlpha = nonCurrentAlpha,
                                    conflictBadgeCount = if (showConflictBadge) group.conflictCount else 0,
                                    spanNodes = spanNodes,
                                    resolvedStyle = anchorStyle,
                                    onClick = {
                                        pendingSlot = null
                                        onCourseGroupTap(group, weekSourceTag)
                                    },
                                    onLongClick = {
                                        pendingSlot = null
                                        onCourseGroupLongPress(group, weekSourceTag, anchorKey)
                                    },
                                    modifier = WeekGridSlotModifier(
                                        colIndex = colIndex,
                                        startNode = clampedStart,
                                        spanNodes = spanNodes,
                                    )
                                        .padding(horizontal = cardHorizontalPad, vertical = 1.5.dp)
                                        .motionAnchor(
                                            key = anchorKey,
                                            cornerRadiusDp = cornerDp.value,
                                            surfaceColor = flightSurfaceColor,
                                            accentColor = anchorStyle.accentBar,
                                            isDashedCard = !primary.isCurrentWeek,
                                            viewportClipProvider = gridViewportProvider,
                                            respectBottomOccludingBar = true,
                                        )
                                        .motionPressScale(
                                            suppressPressed = activeMenuAnchorKey == anchorKey,
                                        ),
                                )
                            }
                        }

                        // 空白格预选加号格（仅点击空白格后按需组合，平时翻周零开销；进出走 Micro 轻缩淡变）
                        var lastPendingSlot by remember { mutableStateOf<PendingAddSlot?>(null) }
                        val currentPending = pendingSlot
                        if (currentPending != null) {
                            lastPendingSlot = currentPending
                        }
                        val renderPending = currentPending ?: lastPendingSlot
                        if (renderPending != null && renderPending.colIndex in 0 until colCount && gridWidthPx > 0) {
                            val colWidthDp = with(density) { (gridWidthPx.toFloat() / colCount).toDp() }
                            val slotSpeed = rememberEffectiveMotionSpeed()
                            val slotTopY = rowMetrics.spanTopDp(renderPending.startNode)
                            val targetSlotHeight = rowMetrics.spanHeightDp(renderPending.startNode, renderPending.span)
                            val animatedSlotHeight by animateDpAsState(
                                targetValue = targetSlotHeight,
                                animationSpec = if (reducedMotion) {
                                    snap()
                                } else {
                                    CadenceMotion.spatialSpecDp(
                                        token = CadenceMotion.Spatial.Micro,
                                        preset = slotSpeed,
                                    )
                                },
                                label = "pendingSlotHeight",
                            )
                            val pendingVisible = currentPending != null

                            Box(modifier = Modifier.fillMaxSize()) {
                                val slotInteraction = remember { MutableInteractionSource() }

                                androidx.compose.animation.AnimatedVisibility(
                                    visible = pendingVisible,
                                    enter = cadenceScaleFadeEnter(0.88f),
                                    exit = cadenceScaleFadeExit(0.90f),
                                    modifier = Modifier
                                        .zIndex(6f)
                                        .offset {
                                            IntOffset(
                                                x = (colWidthDp * renderPending.colIndex).roundToPx(),
                                                y = slotTopY.roundToPx(),
                                            )
                                        }
                                        .size(width = colWidthDp, height = animatedSlotHeight),
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .padding(horizontal = cardHorizontalPad, vertical = 1.5.dp)
                                            .linenPressScale(slotInteraction, pressedScale = 0.985f)
                                            .clip(sharedCardShape)
                                            .background(colors.cobaltFill)
                                            .clickable(
                                                interactionSource = slotInteraction,
                                                indication = null,
                                                role = Role.Button,
                                            ) {
                                                val confirmed = pendingSlot ?: return@clickable
                                                haptics.click()
                                                pendingSlot = null
                                                onEmptyCellConfirmAdd(confirmed.dayOfWeek, confirmed.startNode, confirmed.span)
                                            },
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Icon(
                                            imageVector = CadenceLineIcons.Plus,
                                            contentDescription = "再次点击添加课程",
                                            tint = colors.onCobalt,
                                            modifier = Modifier.size(20.dp),
                                        )
                                    }
                                }

                                // 旁侧 ↑/↓ 节数微调扁平条（最右列自动贴左侧，其余列贴右侧防越界，零阴影）
                                val stepperW = 28.dp
                                val stepperH = 58.dp
                                val placeOnLeft = renderPending.colIndex >= colCount - 1 && colCount > 1
                                val stepperX = if (placeOnLeft) {
                                    (colWidthDp * renderPending.colIndex - stepperW - 4.dp).coerceAtLeast(2.dp)
                                } else {
                                    colWidthDp * (renderPending.colIndex + 1) + 4.dp
                                }
                                val stepperY = (slotTopY + (animatedSlotHeight - stepperH) / 2f)
                                    .coerceIn(2.dp, (totalGridHeight - stepperH - 2.dp).coerceAtLeast(2.dp))
                                val canShrink = renderPending.span > 1
                                val canExpand = renderPending.startNode + renderPending.span - 1 < maxNodes

                                androidx.compose.animation.AnimatedVisibility(
                                    visible = pendingVisible,
                                    enter = cadenceScaleFadeEnter(0.86f, delayMillis = 25),
                                    exit = cadenceScaleFadeExit(0.88f),
                                    modifier = Modifier
                                        .zIndex(7f)
                                        .offset {
                                            IntOffset(
                                                x = stepperX.roundToPx(),
                                                y = stepperY.roundToPx(),
                                            )
                                        }
                                        .size(width = stepperW, height = stepperH),
                                ) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .clip(CircleShape)
                                            .background(colors.card)
                                            .border(LinenCobaltStroke.control, colors.borderControl, CircleShape),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.SpaceEvenly,
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .weight(1f)
                                                .fillMaxWidth()
                                                .clickable(enabled = canShrink && pendingVisible, role = Role.Button) {
                                                    val cur = pendingSlot ?: return@clickable
                                                    haptics.tick()
                                                    pendingSlot = cur.copy(
                                                        span = (cur.span - 1).coerceAtLeast(1),
                                                    )
                                                },
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.ArrowUpward,
                                                contentDescription = "减少节数",
                                                tint = if (canShrink) colors.ink else colors.tertiary.copy(alpha = 0.45f),
                                                modifier = Modifier.size(14.dp),
                                            )
                                        }
                                        Box(
                                            modifier = Modifier
                                                .weight(1f)
                                                .fillMaxWidth()
                                                .clickable(enabled = canExpand && pendingVisible, role = Role.Button) {
                                                    val cur = pendingSlot ?: return@clickable
                                                    haptics.tick()
                                                    pendingSlot = cur.copy(
                                                        span = (cur.span + 1).coerceAtMost(maxNodes - cur.startNode + 1),
                                                    )
                                                },
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.ArrowDownward,
                                                contentDescription = "增加节数",
                                                tint = if (canExpand) colors.ink else colors.tertiary.copy(alpha = 0.45f),
                                                modifier = Modifier.size(14.dp),
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    },
                ) { measurables, constraints ->
                    val width = constraints.maxWidth
                    val height = constraints.maxHeight
                    val colW = width.toFloat() / colCount
                    val placements = ArrayList<Triple<androidx.compose.ui.layout.Placeable, Int, Int>>(measurables.size)
                    for (measurable in measurables) {
                        val slot = measurable.parentData as? WeekGridSlotData
                        if (slot != null) {
                            val left = (slot.colIndex * colW).roundToInt()
                            val right = ((slot.colIndex + 1) * colW).roundToInt()
                            val top = rowMetrics.spanTopPx(slot.startNode).roundToInt()
                            val bottom = rowMetrics.spanBottomPx(slot.startNode, slot.spanNodes).roundToInt()
                            val p = measurable.measure(
                                Constraints.fixed(
                                    width = (right - left).coerceAtLeast(0),
                                    height = (bottom - top).coerceAtLeast(0),
                                ),
                            )
                            placements.add(Triple(p, left, top))
                        } else {
                            val p = measurable.measure(Constraints.fixed(width, height))
                            placements.add(Triple(p, 0, 0))
                        }
                    }
                    layout(width, height) {
                        for ((placeable, x, y) in placements) {
                            placeable.placeRelative(x, y)
                        }
                    }
                }
            }

                // 底部安全留白（确保最末节晚课滑到底时完全露出在悬浮胶囊底栏与渐隐遮罩之上）
                LinenBottomDockContentSpacer()
            }
            // 未开启毛玻璃时保留滚动触发的顶部柔和渐隐；开启毛玻璃后交由悬浮星期表头实时模糊承接
            if (!glassBlurActive) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = weekdayHeaderHeightDp)
                        .fillMaxWidth()
                        .height(26.dp)
                        .drawBehind {
                            val baseAlpha = headerBgColor.alpha *
                                (scrollState.value / 16.dp.toPx()).coerceIn(0f, 1f)
                            if (baseAlpha > 0.001f) {
                                drawRect(
                                    brush = Brush.verticalGradient(
                                        colorStops = arrayOf(
                                            0f to headerBgColor.copy(alpha = baseAlpha),
                                            0.52f to headerBgColor.copy(alpha = baseAlpha * 0.68f),
                                            1f to headerBgColor.copy(alpha = 0f),
                                        ),
                                        startY = 0f,
                                        endY = size.height,
                                    ),
                                )
                            }
                        },
                )
            }
        }

        // 兄弟 2：悬浮星期与日期表头（API 31+ 实时毛玻璃采样下方课程网格）
        Row(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .zIndex(3f)
                .fillMaxWidth()
                .onSizeChanged { weekdayHeaderHeightPx = it.height }
                .then(
                    if (glassBlurActive) {
                        Modifier
                            .cadenceGlassSurface(
                                shape = RectangleShape,
                                preset = CadenceGlassPreset.TOP_BAR,
                                backdrop = gridBackdrop,
                                activeAlphaProvider = weekdayGlassAlphaProvider,
                            )
                            .drawBehind {
                                val lineH = 0.5.dp.toPx()
                                drawRect(
                                    color = headerHairline,
                                    topLeft = Offset(0f, size.height - lineH),
                                    size = Size(size.width, lineH),
                                )
                            }
                    } else {
                        Modifier.drawBehind {
                            drawRect(headerBgColor)
                            val lineH = 0.5.dp.toPx()
                            drawRect(
                                color = headerHairline,
                                topLeft = Offset(0f, size.height - lineH),
                                size = Size(size.width, lineH),
                            )
                        }
                    },
                )
                .padding(top = 6.dp, bottom = 6.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier.width(timeAxisWidth),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = weekGrid.monthLabel,
                    color = colors.secondary,
                    style = LinenCobaltTypography.monoSmall,
                    maxLines = 1,
                )
            }
            weekGrid.columns.forEach { col ->
                val secondaryColor = if (col.isToday) colors.lavenderPeak else colors.secondary

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 2.dp, vertical = 4.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                    ) {
                        Text(
                            text = WeekRangeFormatter.dayOfWeekShortLabel(col.dayOfWeek),
                            color = secondaryColor,
                            fontFamily = LinenUiFont,
                            fontSize = 11.sp,
                            fontWeight = if (col.isToday) FontWeight.SemiBold else FontWeight.Medium,
                            maxLines = 1,
                        )
                        if (col.isDayOff || col.isReplaced) {
                            Spacer(Modifier.width(2.dp))
                            Text(
                                text = if (col.isDayOff) "休" else "调",
                                color = if (col.isDayOff) colors.danger else colors.cobalt,
                                fontFamily = LinenUiFont,
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                            )
                        }
                    }
                    Spacer(Modifier.height(3.dp))
                    if (col.isToday) {
                        TodayDateBadge(
                            day = col.date.dayOfMonth,
                            pulseState = badgePulseState,
                        )
                    } else {
                        Box(
                            modifier = Modifier.size(24.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = col.date.dayOfMonth.toString(),
                                color = colors.ink,
                                style = HeaderDateNormalStyle,
                                maxLines = 1,
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * 当前周表头「今天」日期徽章：
 * 仅在跨周折跃入场进行到约 67% 时接收一次 token，做 `1 → 0.86 → 1.08 → 1` 的极克制微呼吸，
 * 并按触感设置触发一次轻 tick；缩放只在 graphicsLayer 绘制阶段读取，不驱动周网格重组。
 */
@Composable
private fun TodayDateBadge(
    day: Int,
    pulseState: WeekBadgePulseState,
) {
    val colors = LocalLinenColors.current
    val haptics = LocalLinenHaptics.current
    val speed = rememberEffectiveMotionSpeed()
    val reducedMotion = rememberReducedMotion()
    val pulseSpring = CadenceMotion.spatialSpring(CadenceMotion.Spatial.Micro, speed)
    val scale = remember { Animatable(1f) }
    var lastToken by remember { mutableIntStateOf(pulseState.token) }

    LaunchedEffect(pulseState.token) {
        val token = pulseState.token
        if (token == lastToken) return@LaunchedEffect
        lastToken = token
        if (reducedMotion) {
            scale.snapTo(1f)
            haptics.tick()
            return@LaunchedEffect
        }
        scale.animateTo(
            targetValue = 0.86f,
            animationSpec = CadenceMotion.interactivePressDown(speed),
        )
        haptics.tick()
        scale.animateTo(targetValue = 1.08f, animationSpec = pulseSpring)
        scale.animateTo(targetValue = 1f, animationSpec = pulseSpring)
    }

    Box(
        modifier = Modifier
            .size(24.dp)
            .graphicsLayer {
                scaleX = scale.value
                scaleY = scale.value
            }
            .background(colors.lavenderPeak, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = day.toString(),
            color = colors.onCobalt,
            style = HeaderDateTodayStyle,
            maxLines = 1,
        )
    }
}

/**
 * 节次行高布局表：支持第 5 节午休整周无排课时压缩至 `0.70x` 行高，让首屏多露出下午与晚间课程；
 * 左侧时间轴、网格横线、当前时间线、课程块、空白格点击与预选加号块均共享同一前缀和表，保证逐像素对齐。
 */
internal class WeekGridRowMetrics(
    val maxNodes: Int,
    val baseNodeHeightDp: Dp,
    val baseNodeHeightPx: Float,
    val compressNoonSlot: Boolean,
) {
    private val rowWeights = FloatArray(maxNodes) { idx ->
        if (compressNoonSlot && idx == NOON_NODE_INDEX) NOON_COMPRESS_FACTOR else 1f
    }
    private val nodeTopsPx = FloatArray(maxNodes + 1)
    private val nodeTopsDp = FloatArray(maxNodes + 1)

    init {
        var accPx = 0f
        var accDp = 0f
        for (i in 0 until maxNodes) {
            nodeTopsPx[i] = accPx
            nodeTopsDp[i] = accDp
            accPx += baseNodeHeightPx * rowWeights[i]
            accDp += baseNodeHeightDp.value * rowWeights[i]
        }
        nodeTopsPx[maxNodes] = accPx
        nodeTopsDp[maxNodes] = accDp
    }

    val totalHeightDp: Dp get() = nodeTopsDp[maxNodes].dp

    fun rowTopPx(zeroBasedIndex: Int): Float = nodeTopsPx[zeroBasedIndex.coerceIn(0, maxNodes)]

    fun rowHeightPx(zeroBasedIndex: Int): Float {
        val i = zeroBasedIndex.coerceIn(0, (maxNodes - 1).coerceAtLeast(0))
        return (nodeTopsPx[i + 1] - nodeTopsPx[i]).coerceAtLeast(1f)
    }

    fun spanTopDp(startNode1Based: Int): Dp =
        nodeTopsDp[(startNode1Based - 1).coerceIn(0, maxNodes)].dp

    fun spanHeightDp(startNode1Based: Int, spanNodes: Int): Dp {
        val s = (startNode1Based - 1).coerceIn(0, maxNodes)
        val e = (s + spanNodes).coerceIn(s, maxNodes)
        return (nodeTopsDp[e] - nodeTopsDp[s]).dp
    }

    fun spanTopPx(startNode1Based: Int): Float =
        nodeTopsPx[(startNode1Based - 1).coerceIn(0, maxNodes)]

    fun spanBottomPx(startNode1Based: Int, spanNodes: Int): Float {
        val s = (startNode1Based - 1).coerceIn(0, maxNodes)
        val e = (s + spanNodes).coerceIn(s, maxNodes)
        return nodeTopsPx[e]
    }

    fun continuousRowToPx(continuousRow: Float): Float {
        if (maxNodes <= 0) return 0f
        val clamped = continuousRow.coerceIn(0f, maxNodes.toFloat())
        val idx = clamped.toInt().coerceIn(0, maxNodes - 1)
        val frac = (clamped - idx).coerceIn(0f, 1f)
        return nodeTopsPx[idx] + frac * (nodeTopsPx[idx + 1] - nodeTopsPx[idx])
    }

    fun yPxToNode1Based(yPx: Float): Int {
        if (maxNodes <= 0) return 1
        for (i in 0 until maxNodes) {
            if (yPx < nodeTopsPx[i + 1]) return i + 1
        }
        return maxNodes
    }

    companion object {
        const val NOON_NODE_INDEX = 4
        const val NOON_COMPRESS_FACTOR = 0.70f
    }
}
