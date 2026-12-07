package app.cadence.android.ui.schedule

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.Today
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.zIndex
import androidx.compose.ui.draw.dropShadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.shadow.Shadow
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.cadence.android.data.local.db.entity.CourseWithNodes
import app.cadence.android.data.local.db.entity.ScheduleSwapEntity
import app.cadence.android.data.local.db.entity.ScheduleTableEntity
import app.cadence.android.data.local.db.entity.TimeSlotEntity
import app.cadence.android.domain.model.CourseConflictGroup
import app.cadence.android.domain.model.CurrentWeekInfo
import app.cadence.android.domain.model.TermPhase
import app.cadence.android.domain.usecase.BuildWeekGridUseCase
import app.cadence.android.domain.usecase.WeekGridData
import app.cadence.android.domain.util.WeekRangeFormatter
import app.cadence.android.ui.appearance.ScheduleBackgroundLayer
import app.cadence.android.ui.components.LinenTopBarIconButton
import app.cadence.android.ui.components.linenEdgeArrivalHaptics
import app.cadence.android.ui.components.linenPressScale
import app.cadence.android.ui.haptics.LocalLinenHaptics
import app.cadence.android.ui.theme.DisplayFontFamily
import app.cadence.android.ui.theme.LinenCobaltSpacing
import app.cadence.android.ui.theme.LinenCobaltTypography
import app.cadence.android.ui.theme.LinenCoursePalette
import app.cadence.android.ui.theme.LinenMotion
import app.cadence.android.ui.theme.LinenUiFont
import app.cadence.android.ui.theme.LocalLinenColors
import app.cadence.android.ui.theme.rememberReducedMotion
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch
import java.time.LocalDate
import kotlin.math.roundToInt

private val TIME_AXIS_WIDTH = 42.dp

@Composable
fun WeekScheduleScreen(
    schedule: ScheduleTableEntity?,
    timeSlots: List<TimeSlotEntity>,
    courses: List<CourseWithNodes>,
    swaps: List<ScheduleSwapEntity>,
    currentWeekInfo: CurrentWeekInfo?,
    buildWeekGrid: BuildWeekGridUseCase,
    onJumpToTodayTab: () -> Unit,
    onAddCourse: (prefillDayOfWeek: Int?, prefillStartNode: Int?) -> Unit,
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

    val displayedWeek = pagerState.currentPage + 1
    var showWeekPicker by remember { mutableStateOf(false) }

    val subtitle = when {
        displayedWeek != realCurrentWeek -> "${schedule.name} · 非本周"
        currentWeekInfo?.phase == TermPhase.NOT_STARTED -> "未开学 · 距开学 ${currentWeekInfo.daysUntilStart} 天"
        currentWeekInfo?.phase == TermPhase.ENDED -> "${schedule.name} · 已结课"
        else -> schedule.name
    }
    val hasCustomBg = !schedule.appearance.backgroundUri.isNullOrBlank()
    val chromeBgColor = if (hasCustomBg) colors.paper.copy(alpha = 0.88f) else colors.paper
    val topHairline = colors.hairline.copy(alpha = 0.72f)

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
        // 紧凑纯色顶栏：.drawBehind 置于 .statusBarsPadding() 之前覆盖状态栏防透字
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
                        showWeekPicker = true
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

            LinenTopBarIconButton(
                icon = Icons.Rounded.Today,
                contentDescription = "切换今日视图",
                onClick = onJumpToTodayTab,
            )
            Spacer(Modifier.width(6.dp))
            LinenTopBarIconButton(
                icon = Icons.Rounded.Add,
                contentDescription = "添加课程",
                isAccent = true,
                onClick = { onAddCourse(null, null) },
            )
            Spacer(Modifier.width(6.dp))
            LinenTopBarIconButton(
                icon = Icons.Rounded.SwapHoriz,
                contentDescription = "切换课表",
                onClick = onSwitchScheduleHint,
            )
        }

        // 周视图水平翻页器（beyondViewportPageCount = 0 保障 120Hz 零额外离屏开销）
        val today = remember { LocalDate.now() }
        val slotMap = remember(timeSlots) { timeSlots.associateBy { it.nodeIndex } }

        HorizontalPager(
            state = pagerState,
            beyondViewportPageCount = 0,
            key = { page -> page + 1 },
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
        ) { page ->
            val weekNum = page + 1
            val weekGrid = remember(schedule, courses, swaps, weekNum, today) {
                buildWeekGrid(
                    schedule = schedule,
                    coursesWithNodes = courses,
                    swaps = swaps,
                    weekNumber = weekNum,
                    today = today,
                )
            }
            WeekGridPage(
                schedule = schedule,
                weekGrid = weekGrid,
                slotMap = slotMap,
                hasCustomBg = hasCustomBg,
                onEmptyCellTap = { dayOfWeek, nodeIndex ->
                    haptics.tick()
                    onAddCourse(dayOfWeek, nodeIndex)
                },
                onCourseGroupTap = { group ->
                    haptics.click()
                    onOpenCourseDetail(group)
                },
            )
        }
        }

        // 右下角「回到本周」钴蓝悬浮微胶囊（仅在非本周出现，位于底栏正上方靠右避免重叠）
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
            visible = displayedWeek != realCurrentWeek,
            enter = fabEnter,
            exit = fabExit,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .navigationBarsPadding()
                .padding(end = LinenCobaltSpacing.margin, bottom = 84.dp),
        ) {
            val backToWeekInteraction = remember { MutableInteractionSource() }
            Row(
                modifier = Modifier
                    .dropShadow(
                        shape = CircleShape,
                        shadow = Shadow(
                            radius = 12.dp,
                            color = if (colors.isDark) Color.Black else colors.cobaltFill,
                            offset = DpOffset(0.dp, 4.dp),
                            alpha = if (colors.isDark) 0.42f else 0.28f,
                        ),
                    )
                    .linenPressScale(backToWeekInteraction, pressedScale = 0.94f)
                    .height(40.dp)
                    .background(colors.cobaltFill, CircleShape)
                    .clickable(
                        interactionSource = backToWeekInteraction,
                        indication = null,
                        role = Role.Button,
                    ) {
                        haptics.click()
                        scope.launch {
                            pagerState.animateScrollToPage((realCurrentWeek - 1).coerceIn(0, totalWeeks - 1))
                        }
                    }
                    .padding(horizontal = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = Icons.Rounded.Replay,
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

    if (showWeekPicker) {
        WeekPickerBottomSheet(
            totalWeeks = totalWeeks,
            selectedWeek = displayedWeek,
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
private fun WeekGridPage(
    schedule: ScheduleTableEntity,
    weekGrid: WeekGridData,
    slotMap: Map<Int, TimeSlotEntity>,
    hasCustomBg: Boolean,
    onEmptyCellTap: (dayOfWeek: Int, startNode: Int) -> Unit,
    onCourseGroupTap: (CourseConflictGroup) -> Unit,
) {
    val colors = LocalLinenColors.current
    val scrollState = rememberScrollState()
    val maxNodes = schedule.maxNodesPerDay.coerceAtLeast(1)
    val nodeHeightDp = schedule.appearance.nodeHeightDp.coerceIn(40, 96).dp
    val totalGridHeight = nodeHeightDp * maxNodes
    val headerBgColor = if (hasCustomBg) colors.paper.copy(alpha = 0.86f) else colors.paper
    val axisBgColor = if (hasCustomBg) colors.paper.copy(alpha = 0.68f) else colors.paper.copy(alpha = 0f)
    val headerHairline = colors.hairline.copy(alpha = 0.72f)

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
                modifier = Modifier.width(TIME_AXIS_WIDTH),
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
                val primaryColor = if (col.isToday) colors.cobalt else colors.ink
                val secondaryColor = if (col.isToday) colors.cobalt else colors.secondary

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
                    Spacer(Modifier.height(1.dp))
                    Text(
                        text = col.date.dayOfMonth.toString(),
                        color = primaryColor,
                        style = LinenCobaltTypography.chartLabel.copy(
                            fontSize = 12.sp,
                            fontWeight = if (col.isToday) FontWeight.Bold else FontWeight.Medium,
                        ),
                        maxLines = 1,
                    )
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
                // 左侧节次与时间轴（自定义背景图时附轻度半透底色保障数字对比度）
                Column(
                    modifier = Modifier
                        .width(TIME_AXIS_WIDTH)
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
                            if (slot != null) {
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

                // 右侧课程网格主体（单次 drawBehind 绘网格线 + 单次 tap 检测空位）
                val colCount = weekGrid.columns.size.coerceAtLeast(1)
                val showGridLines = schedule.appearance.showGridLines
                val gridLineColor = colors.hairline.copy(alpha = if (colors.isDark) 0.45f else 0.65f)
                val density = LocalDensity.current
                val nodeHeightPx = with(density) { nodeHeightDp.toPx() }

                BoxWithConstraints(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .drawBehind {
                            val colW = size.width / colCount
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
                                onEmptyCellTap(dayOfWeek, tappedNode)
                            }
                        },
                ) {
                    val colWidthDp = maxWidth / colCount
                    val cornerDp = schedule.appearance.cardCornerRadiusDp.coerceIn(4, 16).dp
                    val cardAlpha = schedule.appearance.cardAlpha
                    val fontSizeSp = schedule.appearance.fontSizeSp.coerceIn(9, 16)
                    val showTeacher = schedule.appearance.showTeacherOnCard

                    weekGrid.columns.forEachIndexed { colIndex, column ->
                        val colOffsetX = colWidthDp * colIndex
                        column.conflictGroups.forEach { group ->
                            val primary = group.primary
                            val clampedStart = primary.startNode.coerceIn(1, maxNodes)
                            val clampedEnd = primary.endNode.coerceIn(clampedStart, maxNodes)
                            val spanNodes = (clampedEnd - clampedStart + 1).coerceAtLeast(1)
                            val topOffsetY = nodeHeightDp * (clampedStart - 1)
                            val blockHeight = nodeHeightDp * spanNodes

                            WeekCourseCard(
                                group = group,
                                cardCornerRadius = cornerDp,
                                cardAlpha = cardAlpha,
                                fontSizeSp = fontSizeSp,
                                showTeacher = showTeacher,
                                onClick = { onCourseGroupTap(group) },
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
                }
            }

            // 底部安全留白：保证 11-12 节滚出悬浮底栏上方不被遮挡
            Spacer(Modifier.navigationBarsPadding().height(108.dp))
        }
    }
}

@Composable
private fun WeekCourseCard(
    group: CourseConflictGroup,
    cardCornerRadius: Dp,
    cardAlpha: Float,
    fontSizeSp: Int,
    showTeacher: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalLinenColors.current
    val interaction = remember { MutableInteractionSource() }
    val primary = group.primary
    val style = if (primary.isCurrentWeek) {
        LinenCoursePalette.resolveCardStyle(
            colorHex = primary.course.colorHex,
            isDark = colors.isDark,
            cardAlpha = cardAlpha,
        )
    } else {
        LinenCoursePalette.resolveNonCurrentWeekStyle(
            colors = colors,
            cardAlpha = cardAlpha,
        )
    }
    val shape = RoundedCornerShape(cardCornerRadius)
    val displayTitle = if (primary.isCurrentWeek) {
        primary.course.name
    } else {
        "[非本周]${primary.course.name}"
    }

    // 严禁在滚动网格卡片使用 dropShadow/shadow：采用 1.dp 细边框 + 左侧 2.5.dp 强调色条
    Box(
        modifier = modifier
            .linenPressScale(interaction, pressedScale = 0.95f)
            .background(style.container, shape)
            .border(1.dp, style.border, shape)
            .drawBehind {
                val barWidth = 2.5.dp.toPx()
                val leftInset = 2.5.dp.toPx()
                val vInset = 5.dp.toPx().coerceAtMost(size.height * 0.18f)
                val barH = (size.height - vInset * 2f).coerceAtLeast(4.dp.toPx())
                drawRoundRect(
                    color = style.accentBar,
                    topLeft = Offset(leftInset, (size.height - barH) / 2f),
                    size = Size(barWidth, barH),
                    cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f),
                )
            }
            .clickable(
                interactionSource = interaction,
                indication = null,
                role = Role.Button,
                onClick = onClick,
            )
            .padding(start = 7.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            Text(
                text = displayTitle,
                color = style.titleColor,
                fontFamily = LinenUiFont,
                fontSize = fontSizeSp.sp,
                lineHeight = (fontSizeSp + 3).sp,
                fontWeight = if (primary.isCurrentWeek) FontWeight.SemiBold else FontWeight.Medium,
                maxLines = if (primary.node.step <= 1) 2 else 4,
                overflow = TextOverflow.Ellipsis,
            )
            if (primary.node.room.isNotBlank()) {
                Spacer(Modifier.height(2.dp))
                Text(
                    text = "@${primary.node.room}",
                    color = style.subtitleColor,
                    fontFamily = LinenUiFont,
                    fontSize = (fontSizeSp - 2).coerceAtLeast(9).sp,
                    lineHeight = (fontSizeSp + 1).coerceAtLeast(11).sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (showTeacher && primary.node.teacher.isNotBlank() && primary.node.step >= 2) {
                Spacer(Modifier.height(1.dp))
                Text(
                    text = primary.node.teacher,
                    color = style.subtitleColor.copy(alpha = 0.85f),
                    fontFamily = LinenUiFont,
                    fontSize = (fontSizeSp - 2).coerceAtLeast(9).sp,
                    lineHeight = (fontSizeSp + 1).coerceAtLeast(11).sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        val showConflictBadge = group.hasConflict && (
            primary.isCurrentWeek || group.allItems.map { it.course.id }.distinct().size > 1
        )
        if (showConflictBadge) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .background(
                        color = if (primary.isCurrentWeek) colors.cobaltFill else colors.secondary,
                        shape = CircleShape,
                    )
                    .padding(horizontal = 4.5.dp, vertical = 1.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "+${group.conflictCount}",
                    color = colors.onCobalt,
                    fontFamily = DisplayFontFamily,
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Bold,
                    lineHeight = 11.sp,
                    maxLines = 1,
                )
            }
        }
    }
}
