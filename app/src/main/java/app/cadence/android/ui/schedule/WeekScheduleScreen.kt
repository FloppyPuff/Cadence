package app.cadence.android.ui.schedule

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.dropShadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.shadow.Shadow
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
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
import app.cadence.android.ui.components.CadenceLineIcons
import app.cadence.android.ui.components.CourseGridCard
import app.cadence.android.ui.components.JellyInteractive
import app.cadence.android.ui.components.JellyTouchSpec
import app.cadence.android.ui.components.LinenTopBarIconButton
import app.cadence.android.ui.components.linenEdgeArrivalHaptics
import app.cadence.android.ui.components.linenPressScale
import app.cadence.android.ui.haptics.LocalLinenHaptics
import app.cadence.android.ui.theme.DisplayFontFamily
import app.cadence.android.ui.theme.LinenCobaltSpacing
import app.cadence.android.ui.theme.LinenCobaltTypography
import app.cadence.android.ui.theme.LinenMotion
import app.cadence.android.ui.theme.LinenUiFont
import app.cadence.android.ui.theme.LocalLinenColors
import app.cadence.android.ui.theme.rememberReducedMotion
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalTime

private val TIME_AXIS_WIDTH_FULL = 42.dp
private val TIME_AXIS_WIDTH_COMPACT = 26.dp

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
    onOpenCourseDetail: (CourseConflictGroup) -> Unit,
    onSwitchScheduleHint: () -> Unit,
) {
    val colors = LocalLinenColors.current
    val haptics = LocalLinenHaptics.current
    val reducedMotion = rememberReducedMotion()
    val scope = rememberCoroutineScope()

    if (schedule == null) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(colors.paper),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = "正在加载课表…",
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

    // 切换不同课表时自动对齐到该课表当前周
    LaunchedEffect(schedule.id, totalWeeks) {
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

    // 每 60 秒刷新当前时钟，驱动今日列当前时间进度线自动移动
    var nowTime by remember { mutableStateOf(LocalTime.now()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(60_000L)
            nowTime = LocalTime.now()
        }
    }

    var showWeekPicker by remember { mutableStateOf(false) }

    val hasCustomBg = !schedule.appearance.backgroundUri.isNullOrBlank()
    val chromeBgColor = if (hasCustomBg) colors.paper.copy(alpha = 0.88f) else colors.paper
    val topHairline = colors.hairline.copy(alpha = 0.72f)
    val today = remember { LocalDate.now() }
    val slotMap = remember(timeSlots) { timeSlots.associateBy { it.nodeIndex } }
    val currentTimeLineRow = remember(nowTime, timeSlots, schedule.maxNodesPerDay) {
        CourseCardFormatter.computeCurrentTimeLineRow(
            now = nowTime,
            timeSlots = timeSlots,
            maxNodes = schedule.maxNodesPerDay.coerceAtLeast(1),
        )
    }
    // 按周缓存已构建的网格数据（引用相等 key，课表/外观变更时必定刷新且来回翻周零重复计算）
    val weekGridCache = remember(schedule, courses, swaps, today, buildWeekGrid) {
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
    val stableOnCourseGroupTap = remember(haptics, onOpenCourseDetail) {
        { group: CourseConflictGroup ->
            haptics.click()
            onOpenCourseDetail(group)
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.paper),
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
                onOpenWeekPicker = { showWeekPicker = true },
                onJumpToTodayTab = onJumpToTodayTab,
                onAddCourseClick = { onAddCourse(null, null, null) },
                onSwitchScheduleHint = onSwitchScheduleHint,
            )

            // 周视图水平翻页器：预加载相邻 1 周（beyondViewportPageCount = 1），滑动首帧 0ms 构树延迟
            HorizontalPager(
                state = pagerState,
                beyondViewportPageCount = 1,
                key = { page -> page + 1 },
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
            ) { page ->
                val weekNum = page + 1
                val weekGrid = remember(weekGridCache, weekNum) {
                    weekGridCache.get(weekNum)
                }
                WeekGridPage(
                    schedule = schedule,
                    weekGrid = weekGrid,
                    slotMap = slotMap,
                    currentTimeLineRow = currentTimeLineRow,
                    hasCustomBg = hasCustomBg,
                    onEmptyCellConfirmAdd = stableOnEmptyCellConfirmAdd,
                    onCourseGroupTap = stableOnCourseGroupTap,
                )
            }
        }

        // 独立「回到本周」悬浮胶囊：隔离 pagerState 读取，避免翻周带动整个课表树重组
        BackToCurrentWeekFab(
            pagerState = pagerState,
            realCurrentWeek = realCurrentWeek,
            totalWeeks = totalWeeks,
            reducedMotion = reducedMotion,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .navigationBarsPadding()
                .padding(end = LinenCobaltSpacing.margin, bottom = 84.dp),
        )
    }

    if (showWeekPicker) {
        WeekPickerBottomSheet(
            totalWeeks = totalWeeks,
            selectedWeek = pagerState.currentPage + 1,
            currentWeekInfo = currentWeekInfo,
            onSelectWeek = { targetWeek ->
                scope.launch {
                    pagerState.animateScrollToPage((targetWeek - 1).coerceIn(0, totalWeeks - 1))
                }
            },
            onBackToCurrentWeek = {
                scope.launch {
                    pagerState.animateScrollToPage((realCurrentWeek - 1).coerceIn(0, totalWeeks - 1))
                }
            },
            onDismiss = { showWeekPicker = false },
        )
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
    onOpenWeekPicker: () -> Unit,
    onJumpToTodayTab: () -> Unit,
    onAddCourseClick: () -> Unit,
    onSwitchScheduleHint: () -> Unit,
) {
    val colors = LocalLinenColors.current
    val haptics = LocalLinenHaptics.current
    val displayedWeek by remember(pagerState) {
        derivedStateOf { pagerState.targetPage + 1 }
    }
    val subtitle = when {
        displayedWeek != realCurrentWeek -> "$scheduleName · 非本周"
        currentWeekInfo?.phase == TermPhase.NOT_STARTED -> "未开学 · 距开学 ${currentWeekInfo.daysUntilStart} 天"
        currentWeekInfo?.phase == TermPhase.ENDED -> "$scheduleName · 已结课"
        else -> scheduleName
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .zIndex(4f)
            .drawBehind {
                drawRect(chromeBgColor)
                val lineH = 0.5.dp.toPx()
                drawRect(
                    color = topHairline,
                    topLeft = Offset(0f, size.height - lineH),
                    size = Size(size.width, lineH),
                )
            }
            .statusBarsPadding()
            .padding(horizontal = LinenCobaltSpacing.margin, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val weekInteraction = remember { MutableInteractionSource() }
        Column(
            modifier = Modifier
                .weight(1f)
                .linenPressScale(weekInteraction, pressedScale = 0.97f)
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
                    text = "第 $displayedWeek 周",
                    color = colors.ink,
                    style = LinenCobaltTypography.sectionHead,
                    maxLines = 1,
                )
                Spacer(Modifier.width(2.dp))
                Icon(
                    imageVector = Icons.Rounded.KeyboardArrowDown,
                    contentDescription = "选择周次",
                    tint = colors.secondary,
                    modifier = Modifier.size(18.dp),
                )
            }
            Text(
                text = subtitle,
                color = colors.secondary,
                style = LinenCobaltTypography.rowSub,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }

        // 右侧三枚圆钮统一 1.75dp 圆头线性图标 + 微立体白底
        LinenTopBarIconButton(
            icon = CadenceLineIcons.CalendarToday,
            contentDescription = "切换今日视图",
            isAccent = false,
            onClick = onJumpToTodayTab,
        )
        Spacer(Modifier.width(6.dp))
        LinenTopBarIconButton(
            icon = CadenceLineIcons.Plus,
            contentDescription = "添加课程",
            isAccent = false,
            onClick = onAddCourseClick,
        )
        Spacer(Modifier.width(6.dp))
        LinenTopBarIconButton(
            icon = CadenceLineIcons.ArrowsSwap,
            contentDescription = "切换课表",
            isAccent = false,
            onClick = onSwitchScheduleHint,
        )
    }
}

@Composable
private fun BackToCurrentWeekFab(
    pagerState: PagerState,
    realCurrentWeek: Int,
    totalWeeks: Int,
    reducedMotion: Boolean,
    modifier: Modifier = Modifier,
) {
    val colors = LocalLinenColors.current
    val scope = rememberCoroutineScope()
    val isViewingOtherWeek by remember(pagerState, realCurrentWeek) {
        derivedStateOf { (pagerState.targetPage + 1) != realCurrentWeek }
    }
    val fabEnter = if (reducedMotion) {
        fadeIn(tween(LinenMotion.REDUCED_MOTION_FADE_MS))
    } else {
        fadeIn(tween(200, easing = LinenMotion.EmphasizedEasing)) +
            scaleIn(tween(240, easing = LinenMotion.EmphasizedEasing), initialScale = 0.88f) +
            slideInVertically(tween(240, easing = LinenMotion.EmphasizedEasing)) { it / 3 }
    }
    val fabExit = if (reducedMotion) {
        fadeOut(tween(LinenMotion.REDUCED_MOTION_FADE_MS))
    } else {
        fadeOut(tween(160, easing = LinenMotion.EmphasizedEasing)) +
            scaleOut(tween(180, easing = LinenMotion.EmphasizedEasing), targetScale = 0.90f) +
            slideOutVertically(tween(180, easing = LinenMotion.EmphasizedEasing)) { it / 4 }
    }

    AnimatedVisibility(
        visible = isViewingOtherWeek,
        enter = fabEnter,
        exit = fabExit,
        modifier = modifier,
    ) {
        val backWeekBgBrush = remember(colors.primaryGradientTop, colors.primaryGradientBottom) {
            Brush.verticalGradient(listOf(colors.primaryGradientTop, colors.primaryGradientBottom))
        }
        val backWeekRimBrush = remember(colors.primaryRimTop, colors.primaryRimBottom) {
            Brush.verticalGradient(listOf(colors.primaryRimTop, colors.primaryRimBottom))
        }
        val backWeekSurface = Modifier
            .dropShadow(
                shape = CircleShape,
                shadow = Shadow(
                    radius = 10.dp,
                    color = colors.floatingShadowColor,
                    offset = DpOffset(0.dp, 4.dp),
                    alpha = colors.floatingShadowAlpha,
                ),
            )
            .clip(CircleShape)
            .background(backWeekBgBrush)
            .border(0.5.dp, backWeekRimBrush, CircleShape)

        JellyInteractive(
            spec = JellyTouchSpec.TopBarCapsule,
            shape = CircleShape,
            luminousOverlayColor = colors.primaryLuminousOverlay,
            luminousRimColor = colors.primaryRimTop,
            onClick = {
                scope.launch {
                    pagerState.animateScrollToPage((realCurrentWeek - 1).coerceIn(0, totalWeeks - 1))
                }
            },
            modifier = Modifier.defaultMinSize(minHeight = 40.dp),
            surfaceModifier = backWeekSurface,
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 9.dp),
            hapticOnPress = true,
            hapticOnClick = true,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = CadenceLineIcons.Refresh,
                    contentDescription = null,
                    tint = colors.onCobalt,
                    modifier = Modifier.size(16.dp),
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = "回到本周",
                    color = colors.onCobalt,
                    style = LinenCobaltTypography.action,
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
private fun WeekGridPage(
    schedule: ScheduleTableEntity,
    weekGrid: WeekGridData,
    slotMap: Map<Int, TimeSlotEntity>,
    currentTimeLineRow: Float?,
    hasCustomBg: Boolean,
    onEmptyCellConfirmAdd: (dayOfWeek: Int, startNode: Int, span: Int) -> Unit,
    onCourseGroupTap: (CourseConflictGroup) -> Unit,
) {
    val colors = LocalLinenColors.current
    val haptics = LocalLinenHaptics.current
    val reducedMotion = rememberReducedMotion()
    val scrollState = rememberScrollState()
    var pendingSlot by remember(schedule.id, weekGrid.weekNumber, weekGrid.columns.size) {
        mutableStateOf<PendingAddSlot?>(null)
    }
    val maxNodes = schedule.maxNodesPerDay.coerceAtLeast(1)
    val nodeHeightDp = schedule.appearance.nodeHeightDp.coerceIn(40, 96).dp
    val showTimeAxisTimes = schedule.appearance.showTimeAxisTimes
    val timeAxisWidth = if (showTimeAxisTimes) TIME_AXIS_WIDTH_FULL else TIME_AXIS_WIDTH_COMPACT
    val totalGridHeight = nodeHeightDp * maxNodes
    val headerBgColor = if (hasCustomBg) colors.paper.copy(alpha = 0.86f) else colors.paper
    val axisBgColor = if (hasCustomBg) colors.paper.copy(alpha = 0.68f) else colors.paper.copy(alpha = 0f)
    val headerHairline = colors.hairline.copy(alpha = 0.72f)
    val todayColIndex = remember(weekGrid.columns) { weekGrid.columns.indexOfFirst { it.isToday } }

    Column(modifier = Modifier.fillMaxSize()) {
        // 固定星期与日期表头
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .drawBehind {
                    drawRect(headerBgColor)
                    val lineH = 0.5.dp.toPx()
                    drawRect(
                        color = headerHairline,
                        topLeft = Offset(0f, size.height - lineH),
                        size = Size(size.width, lineH),
                    )
                }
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
                val secondaryColor = if (col.isToday) colors.cobalt else colors.secondary

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 2.dp, vertical = 2.dp),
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
                    Spacer(Modifier.height(2.dp))
                    // 当天日期增加 24dp 主蓝色圆形底托 + 白色加粗等宽数字
                    Box(
                        modifier = Modifier
                            .size(24.dp)
                            .then(
                                if (col.isToday) {
                                    Modifier.background(colors.cobaltFill, CircleShape)
                                } else {
                                    Modifier
                                },
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = col.date.dayOfMonth.toString(),
                            color = if (col.isToday) colors.onCobalt else colors.ink,
                            style = LinenCobaltTypography.chartLabel.copy(
                                fontSize = 12.sp,
                                fontWeight = if (col.isToday) FontWeight.Bold else FontWeight.Medium,
                            ),
                            maxLines = 1,
                        )
                    }
                }
            }
        }

        // 可滚动节次网格
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .linenEdgeArrivalHaptics(scrollState)
                .verticalScroll(scrollState),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(totalGridHeight)
                    .padding(end = 4.dp),
            ) {
                // 左侧节次与时间轴（关闭「节数栏显示时间」后缩至 26dp，横向多留 16dp 给课程卡片）
                Column(
                    modifier = Modifier
                        .width(timeAxisWidth)
                        .fillMaxHeight()
                        .drawBehind {
                            if (hasCustomBg) {
                                drawRect(axisBgColor)
                            }
                        },
                ) {
                    for (nodeIndex in 1..maxNodes) {
                        val slot = slotMap[nodeIndex]
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(nodeHeightDp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center,
                        ) {
                            Text(
                                text = nodeIndex.toString(),
                                color = colors.ink,
                                fontFamily = DisplayFontFamily,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                style = LinenCobaltTypography.monoSmall,
                                maxLines = 1,
                            )
                            if (showTimeAxisTimes && slot != null) {
                                Text(
                                    text = slot.startTime,
                                    color = colors.tertiary,
                                    fontFamily = DisplayFontFamily,
                                    fontSize = 9.sp,
                                    lineHeight = 11.sp,
                                    style = LinenCobaltTypography.monoSmall,
                                    maxLines = 1,
                                )
                                Text(
                                    text = slot.endTime,
                                    color = colors.tertiary.copy(alpha = 0.78f),
                                    fontFamily = DisplayFontFamily,
                                    fontSize = 8.5.sp,
                                    lineHeight = 10.sp,
                                    style = LinenCobaltTypography.monoSmall,
                                    maxLines = 1,
                                )
                            }
                        }
                    }
                }

                // 右侧课程网格主体（单次 drawBehind 绘网格线 + 单次 tap 检测空位 + 顶层当前时间线）
                val colCount = weekGrid.columns.size.coerceAtLeast(1)
                val showGridLines = schedule.appearance.showGridLines
                val gridLineColor = colors.hairline.copy(alpha = if (colors.isDark) 0.45f else 0.65f)
                val todayColumnTint = colors.cobalt.copy(alpha = if (colors.isDark) 0.045f else 0.032f)
                val density = LocalDensity.current
                val nodeHeightPx = with(density) { nodeHeightDp.toPx() }

                BoxWithConstraints(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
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
                                    val y = row * nodeHeightPx
                                    drawLine(
                                        color = gridLineColor,
                                        start = Offset(0f, y),
                                        end = Offset(size.width, y),
                                        strokeWidth = stroke,
                                    )
                                }
                                for (c in 1 until colCount) {
                                    val x = c * colW
                                    drawLine(
                                        color = gridLineColor.copy(alpha = gridLineColor.alpha * 0.7f),
                                        start = Offset(x, 0f),
                                        end = Offset(x, size.height),
                                        strokeWidth = stroke,
                                    )
                                }
                            }
                        }
                        .pointerInput(weekGrid.columns, nodeHeightPx, maxNodes) {
                            detectTapGestures { offset ->
                                val colW = size.width.toFloat() / colCount
                                val tappedCol = (offset.x / colW).toInt().coerceIn(0, colCount - 1)
                                val tappedNode = (offset.y / nodeHeightPx).toInt().coerceIn(0, maxNodes - 1) + 1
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
                ) {
                    val colWidthDp = maxWidth / colCount
                    val cornerDp = schedule.appearance.cardCornerRadiusDp.coerceIn(4, 16).dp
                    val cardAlpha = schedule.appearance.cardAlpha
                    val fontSizeSp = schedule.appearance.fontSizeSp.coerceIn(9, 16)
                    val showTeacher = schedule.appearance.showTeacherOnCard
                    val showLocation = schedule.appearance.showLocationOnCard
                    val showNote = schedule.appearance.showNoteOnCard
                    val centerText = schedule.appearance.centerCardText
                    val nonCurrentAlpha = schedule.appearance.nonCurrentWeekAlpha

                    weekGrid.columns.forEachIndexed { colIndex, column ->
                        val colOffsetX = colWidthDp * colIndex
                        column.conflictGroups.forEach { group ->
                            val primary = group.primary
                            val clampedStart = primary.startNode.coerceIn(1, maxNodes)
                            val clampedEnd = primary.endNode.coerceIn(clampedStart, maxNodes)
                            val spanNodes = (clampedEnd - clampedStart + 1).coerceAtLeast(1)
                            val topOffsetY = nodeHeightDp * (clampedStart - 1)
                            val blockHeight = nodeHeightDp * spanNodes
                            val showConflictBadge = group.hasConflict && (
                                primary.isCurrentWeek || group.allItems.map { it.course.id }.distinct().size > 1
                            )

                            CourseGridCard(
                                title = primary.course.name,
                                room = primary.node.room,
                                teacher = primary.node.teacher,
                                note = primary.course.note,
                                colorHex = primary.course.colorHex,
                                isCurrentWeek = primary.isCurrentWeek,
                                cardCornerRadius = cornerDp,
                                cardAlpha = cardAlpha,
                                fontSizeSp = fontSizeSp,
                                showTeacher = showTeacher,
                                cardHeightDp = blockHeight,
                                showLocation = showLocation,
                                showNote = showNote,
                                centerText = centerText,
                                nonCurrentWeekAlpha = nonCurrentAlpha,
                                conflictBadgeCount = if (showConflictBadge) group.conflictCount else 0,
                                onClick = {
                                    pendingSlot = null
                                    onCourseGroupTap(group)
                                },
                                modifier = Modifier
                                    .offset {
                                        IntOffset(
                                            x = colOffsetX.roundToPx(),
                                            y = topOffsetY.roundToPx(),
                                        )
                                    }
                                    .size(width = colWidthDp, height = blockHeight)
                                    .padding(horizontal = 2.dp, vertical = 2.dp),
                            )
                        }
                    }

                    // 当前时间进度线：贯穿全周的极淡参考虚线 + 今日列高亮主色实线与左侧 5dp 圆点
                    if (todayColIndex in 0 until colCount && currentTimeLineRow != null) {
                        val indicatorColor = if (colors.isDark) colors.cobalt else colors.cobaltFill
                        val guideDashColor = indicatorColor.copy(alpha = if (colors.isDark) 0.14f else 0.12f)
                        val haloColor = colors.paper.copy(alpha = if (colors.isDark) 0.78f else 0.85f)
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            val colW = size.width / colCount
                            val startX = todayColIndex * colW
                            val endX = startX + colW
                            val y = (currentTimeLineRow * nodeHeightPx).coerceIn(2.dp.toPx(), size.height - 2.dp.toPx())
                            val dotRadius = 2.5.dp.toPx()
                            val dotX = startX + dotRadius + 1.dp.toPx()

                            // 1. 贯穿整周的极淡横向参考虚线（避免今日单列短线被误看作卡片底边）
                            drawLine(
                                color = guideDashColor,
                                start = Offset(0f, y),
                                end = Offset(size.width, y),
                                strokeWidth = 1.dp.toPx(),
                                pathEffect = PathEffect.dashPathEffect(
                                    floatArrayOf(4.dp.toPx(), 3.dp.toPx()),
                                    0f,
                                ),
                            )

                            // 2. 今日列高亮实线 + 柔和底衬 + 左侧 5dp 圆点
                            drawLine(
                                color = haloColor,
                                start = Offset(dotX, y),
                                end = Offset(endX - 1.dp.toPx(), y),
                                strokeWidth = 3.dp.toPx(),
                                cap = StrokeCap.Round,
                            )
                            drawCircle(
                                color = haloColor,
                                radius = dotRadius + 1.dp.toPx(),
                                center = Offset(dotX, y),
                            )
                            drawLine(
                                color = indicatorColor,
                                start = Offset(dotX, y),
                                end = Offset(endX - 1.dp.toPx(), y),
                                strokeWidth = 1.5.dp.toPx(),
                                cap = StrokeCap.Round,
                            )
                            drawCircle(
                                color = indicatorColor,
                                radius = dotRadius,
                                center = Offset(dotX, y),
                            )
                        }
                    }

                    // 空白格预选加号格（第一次点击浮现 + 旁侧 ↑/↓ 连堂节数微调，再次点击加号进入新建课程）
                    val activePending = pendingSlot
                    if (activePending != null && activePending.colIndex in 0 until colCount) {
                        val slotTopY = nodeHeightDp * (activePending.startNode - 1)
                        val targetSlotHeight = nodeHeightDp * activePending.span
                        val animatedSlotHeight by animateDpAsState(
                            targetValue = targetSlotHeight,
                            animationSpec = if (reducedMotion) {
                                tween(0)
                            } else {
                                tween(180, easing = LinenMotion.EmphasizedEasing)
                            },
                            label = "pendingSlotHeight",
                        )
                        val slotShape = RoundedCornerShape(cornerDp)
                        val slotInteraction = remember { MutableInteractionSource() }
                        val slotBgBrush = Brush.verticalGradient(
                            listOf(colors.primaryGradientTop, colors.primaryGradientBottom),
                        )
                        val slotRimBrush = Brush.verticalGradient(
                            listOf(colors.primaryRimTop, colors.primaryRimBottom),
                        )

                        Box(
                            modifier = Modifier
                                .zIndex(6f)
                                .offset {
                                    IntOffset(
                                        x = (colWidthDp * activePending.colIndex).roundToPx(),
                                        y = slotTopY.roundToPx(),
                                    )
                                }
                                .size(width = colWidthDp, height = animatedSlotHeight)
                                .padding(horizontal = 2.dp, vertical = 2.dp)
                                .dropShadow(
                                    shape = slotShape,
                                    shadow = Shadow(
                                        radius = 12.dp,
                                        color = colors.primaryGlowColor,
                                        offset = DpOffset(0.dp, 3.dp),
                                        alpha = colors.primaryGlowAlpha,
                                    ),
                                )
                                .linenPressScale(slotInteraction, pressedScale = 0.94f)
                                .clip(slotShape)
                                .background(slotBgBrush)
                                .border(1.dp, slotRimBrush, slotShape)
                                .clickable(
                                    interactionSource = slotInteraction,
                                    indication = null,
                                    role = Role.Button,
                                ) {
                                    haptics.click()
                                    val confirmed = activePending
                                    pendingSlot = null
                                    onEmptyCellConfirmAdd(confirmed.dayOfWeek, confirmed.startNode, confirmed.span)
                                },
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = CadenceLineIcons.Plus,
                                contentDescription = "再次点击添加课程",
                                tint = colors.onCobalt,
                                modifier = Modifier.size(22.dp),
                            )
                        }

                        // 旁侧 ↑/↓ 节数微调竖胶囊（最右列自动贴左侧，其余列贴右侧防越界）
                        val stepperW = 28.dp
                        val stepperH = 58.dp
                        val placeOnLeft = activePending.colIndex >= colCount - 1 && colCount > 1
                        val stepperX = if (placeOnLeft) {
                            (colWidthDp * activePending.colIndex - stepperW - 4.dp).coerceAtLeast(2.dp)
                        } else {
                            colWidthDp * (activePending.colIndex + 1) + 4.dp
                        }
                        val stepperY = (slotTopY + (animatedSlotHeight - stepperH) / 2f)
                            .coerceIn(2.dp, (totalGridHeight - stepperH - 2.dp).coerceAtLeast(2.dp))
                        val canShrink = activePending.span > 1
                        val canExpand = activePending.startNode + activePending.span - 1 < maxNodes
                        val stepperBg = Brush.verticalGradient(
                            listOf(colors.floatingSurfaceTop, colors.floatingSurfaceBottom),
                        )
                        val stepperRim = Brush.verticalGradient(
                            listOf(colors.floatingRimTop, colors.floatingRimBottom),
                        )

                        Column(
                            modifier = Modifier
                                .zIndex(7f)
                                .offset {
                                    IntOffset(
                                        x = stepperX.roundToPx(),
                                        y = stepperY.roundToPx(),
                                    )
                                }
                                .size(width = stepperW, height = stepperH)
                                .dropShadow(
                                    shape = CircleShape,
                                    shadow = Shadow(
                                        radius = 10.dp,
                                        color = colors.floatingShadowColor,
                                        offset = DpOffset(0.dp, 3.dp),
                                        alpha = colors.floatingShadowAlpha,
                                    ),
                                )
                                .clip(CircleShape)
                                .background(stepperBg)
                                .border(0.8.dp, stepperRim, CircleShape),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.SpaceEvenly,
                        ) {
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxWidth()
                                    .clickable(enabled = canShrink, role = Role.Button) {
                                        haptics.tick()
                                        pendingSlot = activePending.copy(
                                            span = (activePending.span - 1).coerceAtLeast(1),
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
                                    .clickable(enabled = canExpand, role = Role.Button) {
                                        haptics.tick()
                                        pendingSlot = activePending.copy(
                                            span = (activePending.span + 1).coerceAtMost(maxNodes - activePending.startNode + 1),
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

            // 底部安全留白（悬浮导航栏 54dp + 上下间距 20dp + 呼吸空间 24dp + 系统导航栏 inset），保证 10-12 节不被遮挡
            Spacer(Modifier.navigationBarsPadding().height(98.dp))
        }
    }
}
