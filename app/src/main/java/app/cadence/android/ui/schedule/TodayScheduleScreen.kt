package app.cadence.android.ui.schedule

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.EventAvailable
import androidx.compose.material.icons.rounded.Weekend
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.dropShadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.shadow.Shadow
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.cadence.android.data.local.db.entity.CourseWithNodes
import app.cadence.android.data.local.db.entity.ScheduleSwapEntity
import app.cadence.android.data.local.db.entity.ScheduleTableEntity
import app.cadence.android.data.local.db.entity.TimeSlotEntity
import app.cadence.android.domain.model.CourseConflictGroup
import app.cadence.android.domain.model.DayCourseItem
import app.cadence.android.domain.model.DayScheduleResult
import app.cadence.android.domain.usecase.GetDayCoursesUseCase
import app.cadence.android.domain.util.CourseCardFormatter
import app.cadence.android.domain.util.WeekRangeFormatter
import app.cadence.android.ui.components.CadenceLineIcons
import app.cadence.android.ui.components.CadenceNavIcons
import app.cadence.android.ui.components.CadencePressScaleIndication
import app.cadence.android.ui.components.JellyInteractive
import app.cadence.android.ui.components.JellyTouchSpec
import app.cadence.android.ui.components.LinenGroupedCard
import app.cadence.android.ui.components.LinenPill
import app.cadence.android.ui.components.LinenPillTone
import app.cadence.android.ui.components.LinenPrimaryButton
import app.cadence.android.ui.components.LinenPrimaryButtonStyle
import app.cadence.android.ui.components.LinenRuledSectionHead
import app.cadence.android.ui.components.LinenStatusBadge
import app.cadence.android.ui.components.linenEdgeArrivalHaptics
import app.cadence.android.ui.components.linenPressScale
import app.cadence.android.ui.haptics.LocalLinenHaptics
import app.cadence.android.ui.motion.BindMotionPagerDismiss
import app.cadence.android.ui.motion.BindMotionScrollDismiss
import app.cadence.android.ui.motion.LocalMotionAnchorRegistry
import app.cadence.android.ui.motion.LocalMotionSilentScroll
import app.cadence.android.ui.motion.LocalMotionTabIndex
import app.cadence.android.ui.motion.SharedMotionKeys
import app.cadence.android.ui.motion.motionAnchor
import app.cadence.android.ui.theme.DisplayFontFamily
import app.cadence.android.ui.theme.LinenCobaltRadius
import app.cadence.android.ui.theme.LinenCobaltSpacing
import app.cadence.android.ui.theme.LinenCobaltTypography
import app.cadence.android.ui.theme.LinenCoursePalette
import app.cadence.android.ui.theme.LinenMotion
import app.cadence.android.ui.theme.LinenUiFont
import app.cadence.android.ui.theme.LocalLinenColors
import app.cadence.android.ui.theme.rememberReducedMotion
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch
import java.time.DayOfWeek
import java.time.Duration
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.time.temporal.TemporalAdjusters
import java.util.Locale
import kotlin.math.abs
import kotlin.math.absoluteValue

private const val DAY_PAGER_CENTER = 365
private const val DAY_PAGER_COUNT = 731

private val StripCellPressIndication = CadencePressScaleIndication(0.92f)
private val TimelineCardPressIndication = CadencePressScaleIndication(0.98f)

/**
 * 按引用相等（`===`）比较的单日课表结果缓存，避免直接使用 `MutableMap` 作为 Compose `remember` 键时
 * 两个空 Map 判等为 `true` 导致冷启动从 `schedule == null` 变为已加载后页面不刷新的问题。
 */
private class DayResultCache(
    val schedule: ScheduleTableEntity?,
    private val courses: List<CourseWithNodes>,
    private val swaps: List<ScheduleSwapEntity>,
    private val getDayCourses: GetDayCoursesUseCase,
) {
    private val cache = HashMap<LocalDate, DayScheduleResult>()

    fun get(date: LocalDate): DayScheduleResult? {
        val s = schedule ?: return null
        return cache.getOrPut(date) {
            getDayCourses(
                schedule = s,
                coursesWithNodes = courses,
                swaps = swaps,
                targetDate = date,
                includeNonCurrentWeek = false,
            )
        }
    }
}

@Composable
fun TodayScheduleScreen(
    schedule: ScheduleTableEntity?,
    timeSlots: List<TimeSlotEntity>,
    courses: List<CourseWithNodes>,
    swaps: List<ScheduleSwapEntity>,
    getDayCourses: GetDayCoursesUseCase,
    onJumpToScheduleTab: () -> Unit,
    onAddCourse: (prefillDayOfWeek: Int?, prefillStartNode: Int?) -> Unit,
    onOpenCourseDetail: (CourseConflictGroup, sourceTag: String) -> Unit,
) {
    val colors = LocalLinenColors.current
    val haptics = LocalLinenHaptics.current
    val reducedMotion = rememberReducedMotion()
    val scope = rememberCoroutineScope()
    val today = remember { LocalDate.now() }

    // 方案 B：Apple 日历风 HorizontalPager 跟手手势翻日（支持前后各 365 天，相邻 1 天预加载保 120Hz 丝滑）
    val dayPagerState = rememberPagerState(
        initialPage = DAY_PAGER_CENTER,
        pageCount = { DAY_PAGER_COUNT },
    )
    // 日 Pager 弹簧尾段点击：先对齐到 currentPage 再起飞，保证起飞跟手且收起返回精准落位
    BindMotionPagerDismiss(dayPagerState)
    val openDetailWithSettledDay: (CourseConflictGroup, String) -> Unit = remember(
        onOpenCourseDetail,
        dayPagerState,
        scope,
    ) {
        { group, sourceTag ->
            val needsSnap = dayPagerState.currentPage == dayPagerState.targetPage &&
                dayPagerState.currentPageOffsetFraction.absoluteValue > 0.001f
            if (needsSnap) {
                scope.launch {
                    dayPagerState.scrollToPage(dayPagerState.currentPage)
                    withFrameNanos { }
                    onOpenCourseDetail(group, sourceTag)
                }
            } else {
                onOpenCourseDetail(group, sourceTag)
            }
        }
    }
    var lastProgrammaticPage by remember { mutableIntStateOf(-1) }


    // 手势翻日落位轻触感（避免与点击周历条的程序跳转重复震动）
    LaunchedEffect(dayPagerState) {
        snapshotFlow { dayPagerState.settledPage }
            .distinctUntilChanged()
            .drop(1)
            .collect { settled ->
                if (settled == lastProgrammaticPage) {
                    lastProgrammaticPage = -1
                } else {
                    lastProgrammaticPage = -1
                    haptics.tick()
                }
            }
    }

    fun jumpToDate(targetDate: LocalDate) {
        val offsetDays = ChronoUnit.DAYS.between(today, targetDate).toInt()
        val targetPage = (DAY_PAGER_CENTER + offsetDays).coerceIn(0, DAY_PAGER_COUNT - 1)
        if (dayPagerState.currentPage == targetPage && dayPagerState.targetPage == targetPage) return
        lastProgrammaticPage = targetPage
        scope.launch {
            val delta = targetPage - dayPagerState.currentPage
            when {
                reducedMotion -> dayPagerState.scrollToPage(targetPage)
                abs(delta) <= 6 -> dayPagerState.animateScrollToPage(
                    page = targetPage,
                    animationSpec = tween(durationMillis = 250, easing = LinenMotion.EmphasizedEasing),
                )
                else -> {
                    // 跨周或大跨度回到今日：先静默落到相邻 1 页再顺滑滑入目标页，避免连滚几十页
                    val prePage = (targetPage - if (delta > 0) 1 else -1).coerceIn(0, DAY_PAGER_COUNT - 1)
                    dayPagerState.scrollToPage(prePage)
                    dayPagerState.animateScrollToPage(
                        page = targetPage,
                        animationSpec = tween(durationMillis = 230, easing = LinenMotion.EmphasizedEasing),
                    )
                }
            }
        }
    }

    // 每 30 秒刷新一次当前时钟，用于「正在上课」与倒计时指示器
    var nowTime by remember { mutableStateOf(LocalTime.now()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(30_000L)
            nowTime = LocalTime.now()
        }
    }

    // 按日期缓存单日查询结果（引用相等 key，冷启动数据就绪或课表变更时必定刷新）
    val dayResultCache = remember(schedule, courses, swaps, getDayCourses) {
        DayResultCache(
            schedule = schedule,
            courses = courses,
            swaps = swaps,
            getDayCourses = getDayCourses,
        )
    }

    val slotMap = remember(timeSlots) { timeSlots.associateBy { it.nodeIndex } }


    val topFadeBrush = remember(colors.paper) {
        Brush.verticalGradient(
            colorStops = arrayOf(
                0.0f to colors.paper,
                0.28f to colors.paper,
                1.0f to colors.paper.copy(alpha = 0f),
            ),
        )
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.paper),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding(),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            TodayHeader(
                dayPagerState = dayPagerState,
                today = today,
                dayResultCache = dayResultCache,
                jumpToDate = ::jumpToDate,
            )

            // 下方全区域跟手滑动日程 Pager + 顶部柔和渐隐遮罩
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
            ) {
                HorizontalPager(
                    state = dayPagerState,
                    beyondViewportPageCount = 1,
                    key = { page -> page },
                    modifier = Modifier.fillMaxSize(),
                ) { page ->
                    val pageDate = remember(today, page) {
                        today.plusDays((page - DAY_PAGER_CENTER).toLong())
                    }
                    val pageResult = remember(dayResultCache, pageDate) {
                        dayResultCache.get(pageDate)
                    }
                    DaySchedulePageContent(
                        pageDate = pageDate,
                        isToday = pageDate == today,
                        dayResult = pageResult,
                        slotMap = slotMap,
                        nowTime = nowTime,
                        dayPagerState = dayPagerState,
                        page = page,
                        onAddCourse = onAddCourse,
                        onOpenCourseDetail = openDetailWithSettledDay,
                        modifier = Modifier.fillMaxSize(),
                    )
                }

                // 顶部 16dp 渐隐过渡遮罩，使日程卡片上滑穿过周历条底边时柔和淡出
                Spacer(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .fillMaxWidth()
                        .height(16.dp)
                        .background(topFadeBrush),
                )
            }
        }

        TodayCornerFab(
            dayPagerState = dayPagerState,
            today = today,
            jumpToDate = ::jumpToDate,
            onJumpToScheduleTab = onJumpToScheduleTab,
            modifier = Modifier.align(Alignment.BottomEnd),
        )
    }
}

@Composable
private fun TodayHeader(
    dayPagerState: PagerState,
    today: LocalDate,
    dayResultCache: DayResultCache,
    jumpToDate: (LocalDate) -> Unit,
) {
    val colors = LocalLinenColors.current
    val haptics = LocalLinenHaptics.current
    val reducedMotion = rememberReducedMotion()
    val schedule = dayResultCache.schedule
    // 跟随 targetPage 即时联动顶部日期、周次标签与周历条选中态
    val selectedDate by remember(today) {
        derivedStateOf {
            today.plusDays((dayPagerState.targetPage - DAY_PAGER_CENTER).toLong())
        }
    }
    val selectedDayResult = remember(dayResultCache, selectedDate) {
        dayResultCache.get(selectedDate)
    }
    val dateFormatter = remember { DateTimeFormatter.ofPattern("M月d日 EEEE", Locale.CHINA) }
    val selectedDateLabel = remember(selectedDate) { selectedDate.format(dateFormatter) }
    val weekStartMonday = remember(selectedDate) {
        selectedDate.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
    }
    val weekDates = remember(weekStartMonday) { (0L..6L).map { weekStartMonday.plusDays(it) } }
    val weekHasCourseMap = remember(dayResultCache, weekDates) {
        if (dayResultCache.schedule == null) {
            emptyMap()
        } else {
            weekDates.associateWith { date ->
                val res = dayResultCache.get(date)
                res != null && !res.isDayOff && res.courses.isNotEmpty()
            }
        }
    }
    val isViewingToday = selectedDate == today

    val weekPillText = when {
        selectedDayResult == null -> null
        selectedDayResult.weekNumber <= 0 -> "未开学"
        schedule != null && selectedDayResult.weekNumber > schedule.totalWeeks -> "已结课"
        else -> "第 ${selectedDayResult.weekNumber} 周"
    }
            // 顶部固定区：标题 + 日期副标题 + 7 日周历条（下方日程滑动时始终稳固吸顶）
            Column(
                modifier = Modifier
                    .widthIn(max = 560.dp)
                    .fillMaxWidth()
                    .padding(horizontal = LinenCobaltSpacing.margin),
            ) {
                Text(
                    text = "今日",
                    color = colors.ink,
                    style = LinenCobaltTypography.largeTitle,
                    maxLines = 1,
                    modifier = Modifier.padding(top = 16.dp, bottom = 14.dp),
                )

                LinenRuledSectionHead(
                    title = selectedDateLabel,
                    countText = weekPillText,
                    urgentPill = isViewingToday,
                )

                // 横向 7 日日期切换条（跨周带方向感知微横滑 + 真实排课 4dp 圆点）
                LinenGroupedCard {
                    Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 12.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            DateStripNavButton(
                                icon = Icons.Rounded.ChevronLeft,
                                contentDescription = "上一周",
                                onClick = {
                                    haptics.tick()
                                    jumpToDate(selectedDate.minusWeeks(1))
                                },
                            )
                            AnimatedContent(
                                targetState = weekStartMonday,
                                transitionSpec = {
                                    if (reducedMotion) {
                                        fadeIn(tween(LinenMotion.REDUCED_MOTION_FADE_MS)) togetherWith
                                            fadeOut(tween(LinenMotion.REDUCED_MOTION_FADE_MS))
                                    } else {
                                        val forward = targetState.isAfter(initialState)
                                        val enterSlide = slideInHorizontally(
                                            animationSpec = tween(220, easing = LinenMotion.EmphasizedEasing),
                                        ) { if (forward) it / 4 else -it / 4 } + fadeIn(tween(180))
                                        val exitSlide = slideOutHorizontally(
                                            animationSpec = tween(180, easing = LinenMotion.EmphasizedEasing),
                                        ) { if (forward) -it / 4 else it / 4 } + fadeOut(tween(130))
                                        enterSlide togetherWith exitSlide
                                    }
                                },
                                label = "todayWeekStrip",
                                modifier = Modifier.weight(1f),
                            ) { monday ->
                                val stripDates = remember(monday) { (0L..6L).map { monday.plusDays(it) } }
                                val stripHasCourse = remember(dayResultCache, stripDates) {
                                    if (dayResultCache.schedule == null) {
                                        emptyMap()
                                    } else if (monday == weekStartMonday) {
                                        weekHasCourseMap
                                    } else {
                                        stripDates.associateWith { date ->
                                            val res = dayResultCache.get(date)
                                            res != null && !res.isDayOff && res.courses.isNotEmpty()
                                        }
                                    }
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    stripDates.forEach { date ->
                                        val isSelected = date == selectedDate
                                        val isTodayCell = date == today
                                        val hasCourse = stripHasCourse[date] == true
                                        val interaction = remember(date) { MutableInteractionSource() }
                                        val animMs = if (reducedMotion) LinenMotion.REDUCED_MOTION_FADE_MS else 180
                                        val bg by animateColorAsState(
                                            targetValue = when {
                                                isSelected -> colors.cobaltFill
                                                isTodayCell -> colors.cobaltSoft
                                                else -> colors.card
                                            },
                                            animationSpec = tween(animMs, easing = LinenMotion.EmphasizedEasing),
                                            label = "dayCellBg",
                                        )
                                        val dayLabelColor by animateColorAsState(
                                            targetValue = when {
                                                isSelected -> colors.onCobalt.copy(alpha = 0.85f)
                                                isTodayCell -> colors.cobalt
                                                else -> colors.secondary
                                            },
                                            animationSpec = tween(animMs, easing = LinenMotion.EmphasizedEasing),
                                            label = "dayCellLabel",
                                        )
                                        val numColor by animateColorAsState(
                                            targetValue = when {
                                                isSelected -> colors.onCobalt
                                                isTodayCell -> colors.cobalt
                                                else -> colors.ink
                                            },
                                            animationSpec = tween(animMs, easing = LinenMotion.EmphasizedEasing),
                                            label = "dayCellNum",
                                        )
                                        val dotColor = if (isSelected) {
                                            colors.onCobalt.copy(alpha = 0.85f)
                                        } else {
                                            colors.cobalt.copy(alpha = if (colors.isDark) 0.85f else 0.78f)
                                        }

                                        Column(
                                            modifier = Modifier
                                                .weight(1f)
                                                .clickable(
                                                    interactionSource = interaction,
                                                    indication = if (reducedMotion) null else StripCellPressIndication,
                                                    role = Role.RadioButton,
                                                ) {
                                                    if (!isSelected) {
                                                        haptics.tick()
                                                        jumpToDate(date)
                                                    }
                                                }
                                                .background(bg, RoundedCornerShape(11.dp))
                                                .padding(vertical = 7.dp),
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                        ) {
                                            Text(
                                                text = WeekRangeFormatter.dayOfWeekShortLabel(date.dayOfWeek.value),
                                                color = dayLabelColor,
                                                fontFamily = LinenUiFont,
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.Medium,
                                                maxLines = 1,
                                            )
                                            Spacer(Modifier.height(3.dp))
                                            Text(
                                                text = date.dayOfMonth.toString(),
                                                color = numColor,
                                                fontFamily = DisplayFontFamily,
                                                fontSize = 13.5.sp,
                                                fontWeight = if (isSelected || isTodayCell) FontWeight.Bold else FontWeight.Medium,
                                                style = LinenCobaltTypography.countPill,
                                                maxLines = 1,
                                            )
                                            Spacer(Modifier.height(4.dp))
                                            Box(
                                                modifier = Modifier.size(4.dp),
                                                contentAlignment = Alignment.Center,
                                            ) {
                                                if (hasCourse) {
                                                    Box(
                                                        modifier = Modifier
                                                            .size(4.dp)
                                                            .background(dotColor, CircleShape),
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                            DateStripNavButton(
                                icon = Icons.Rounded.ChevronRight,
                                contentDescription = "下一周",
                                onClick = {
                                    haptics.tick()
                                    jumpToDate(selectedDate.plusWeeks(1))
                                },
                            )
                        }
                    }
                }
            }
}

@Composable
private fun TodayCornerFab(
    dayPagerState: PagerState,
    today: LocalDate,
    jumpToDate: (LocalDate) -> Unit,
    onJumpToScheduleTab: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalLinenColors.current
    val reducedMotion = rememberReducedMotion()
    val isViewingToday by remember(dayPagerState, today) {
        derivedStateOf { dayPagerState.targetPage == DAY_PAGER_CENTER }
    }
        val fabIsAccent = !isViewingToday
        val fabBgBrush = if (fabIsAccent) {
            SolidColor(colors.tonalAccentBg)
        } else {
            Brush.verticalGradient(listOf(colors.floatingSurfaceTop, colors.floatingSurfaceBottom))
        }
        val fabRimBrush = if (fabIsAccent) {
            SolidColor(colors.tonalAccentBorder)
        } else {
            Brush.verticalGradient(listOf(colors.floatingRimTop, colors.floatingRimBottom))
        }
        val fabFg = if (fabIsAccent) colors.tonalAccentFg else colors.ink
        val fabSurfaceModifier = Modifier
            .dropShadow(
                shape = CircleShape,
                shadow = Shadow(
                    radius = 12.dp,
                    color = colors.floatingShadowColor,
                    offset = DpOffset(0.dp, 4.dp),
                    alpha = colors.floatingShadowAlpha,
                ),
            )
            .clip(CircleShape)
            .background(fabBgBrush)
            .then(
                if (!fabIsAccent || colors.tonalAccentBorder != Color.Transparent) {
                    Modifier.border(if (fabIsAccent) 0.5.dp else 0.8.dp, fabRimBrush, CircleShape)
                } else {
                    Modifier
                },
            )

        Box(
            modifier = modifier
                .navigationBarsPadding()
                .padding(end = LinenCobaltSpacing.margin, bottom = 84.dp),
        ) {
            JellyInteractive(
                spec = JellyTouchSpec.TopBarCapsule,
                shape = CircleShape,
                luminousOverlayColor = colors.surfaceLuminousOverlay,
                luminousRimColor = colors.surfaceLuminousRim,
                onClick = {
                    if (isViewingToday) {
                        onJumpToScheduleTab()
                    } else {
                        jumpToDate(today)
                    }
                },
                modifier = Modifier.defaultMinSize(minHeight = 40.dp),
                surfaceModifier = fabSurfaceModifier,
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 9.dp),
                hapticOnPress = true,
                hapticOnClick = true,
            ) {
                AnimatedContent(
                    targetState = isViewingToday,
                    transitionSpec = {
                        val dur = if (reducedMotion) LinenMotion.REDUCED_MOTION_FADE_MS else 180
                        fadeIn(tween(dur)) togetherWith fadeOut(tween(dur / 2))
                    },
                    label = "todayCornerFab",
                ) { atToday ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = if (atToday) CadenceNavIcons.ScheduleOutline else CadenceLineIcons.CalendarToday,
                            contentDescription = null,
                            tint = fabFg,
                            modifier = Modifier.size(17.dp),
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = if (atToday) "查看课表" else "回到今日",
                            color = fabFg,
                            style = LinenCobaltTypography.action,
                            maxLines = 1,
                        )
                    }
                }
            }
        }
}

@Composable
private fun DaySchedulePageContent(
    pageDate: LocalDate,
    isToday: Boolean,
    dayResult: DayScheduleResult?,
    slotMap: Map<Int, TimeSlotEntity>,
    nowTime: LocalTime,
    dayPagerState: PagerState,
    page: Int,
    onAddCourse: (prefillDayOfWeek: Int?, prefillStartNode: Int?) -> Unit,
    onOpenCourseDetail: (CourseConflictGroup, sourceTag: String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalLinenColors.current
    val haptics = LocalLinenHaptics.current
    val scrollState = rememberScrollState()
    // 收起期开始纵向滚动：立即清场，交还真实滚动列表，杜绝原位空洞与跨行快照
    BindMotionScrollDismiss(scrollState)
    // 幕后静默滚动通道：仅当前可见日页响应，预加载的相邻日即使注册也绝不误滚
    val silentScrollTargets = LocalMotionSilentScroll.current
    val motionTab = LocalMotionTabIndex.current
    DisposableEffect(silentScrollTargets, scrollState, dayPagerState, page) {
        silentScrollTargets.register(motionTab, scrollState, scrollState) {
            page == dayPagerState.currentPage
        }
        onDispose { silentScrollTargets.unregister(motionTab, scrollState) }
    }
    val anchorRegistry = LocalMotionAnchorRegistry.current
    val listViewportHolder = remember { arrayOfNulls<Rect>(1) }
    val listViewportCoordsHolder = remember { arrayOfNulls<LayoutCoordinates>(1) }
    // 实时视口：优先读取最新 LayoutCoordinates（仅在无景深缩放态被调用），回退到静止缓存
    val listViewportProvider = remember {
        {
            listViewportCoordsHolder[0]?.takeIf { it.isAttached }?.boundsInRoot()
                ?: listViewportHolder[0]
        }
    }

    Column(
        modifier = modifier
            .onGloballyPositioned { coords ->
                if (coords.isAttached) {
                    listViewportCoordsHolder[0] = coords
                    if (anchorRegistry?.isUpdatesFrozen != true) {
                        listViewportHolder[0] = coords.boundsInRoot()
                    }
                }
            }
            .linenEdgeArrivalHaptics(scrollState)
            .verticalScroll(scrollState)
            .padding(top = 18.dp, start = LinenCobaltSpacing.margin, end = LinenCobaltSpacing.margin),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Column(modifier = Modifier.widthIn(max = 560.dp).fillMaxWidth()) {
            // 调休替换横幅
            val replacedFrom = dayResult?.replacedFromDate
            if (replacedFrom != null) {
                val replacedText = buildString {
                    append("调休安排 · 按 ")
                    append("${replacedFrom.monthValue}月${replacedFrom.dayOfMonth}日(")
                    append(WeekRangeFormatter.dayOfWeekFullLabel(replacedFrom.dayOfWeek.value))
                    append(") 课表上课")
                    dayResult.swapReason?.let { append(" · $it") }
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(colors.cobaltSoft, LinenCobaltRadius.FieldShape)
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                ) {
                    Text(
                        text = replacedText,
                        color = colors.cobalt,
                        style = LinenCobaltTypography.rowSub.copy(fontWeight = FontWeight.Medium),
                    )
                }
                Spacer(Modifier.height(14.dp))
            }

            // 课程日程流
            when {
                dayResult == null -> Unit

                dayResult.isDayOff -> {
                    LinenGroupedCard {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 20.dp, vertical = 28.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(44.dp)
                                    .background(colors.cobaltSoft, CircleShape),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Weekend,
                                    contentDescription = null,
                                    tint = colors.cobalt,
                                    modifier = Modifier.size(22.dp),
                                )
                            }
                            Spacer(Modifier.height(12.dp))
                            Text(
                                text = "今日放假休息",
                                color = colors.ink,
                                style = LinenCobaltTypography.cardTitle,
                            )
                            dayResult.swapReason?.let { reason ->
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = reason,
                                    color = colors.secondary,
                                    style = LinenCobaltTypography.body,
                                )
                            }
                        }
                    }
                }

                dayResult.courses.isEmpty() -> {
                    LinenGroupedCard(clipContent = false) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 20.dp, vertical = 28.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(44.dp)
                                    .background(colors.well, CircleShape),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.EventAvailable,
                                    contentDescription = null,
                                    tint = colors.secondary,
                                    modifier = Modifier.size(22.dp),
                                )
                            }
                            Spacer(Modifier.height(12.dp))
                            Text(
                                text = if (isToday) "今天没有课程安排" else "当天暂无课程",
                                color = colors.ink,
                                style = LinenCobaltTypography.cardTitle,
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = "趁空闲整理笔记，或点击下方添加临时课程",
                                color = colors.secondary,
                                style = LinenCobaltTypography.rowSub,
                            )
                            Spacer(Modifier.height(16.dp))
                            Box(
                                modifier = if (isToday) {
                                    Modifier.motionAnchor(
                                        key = SharedMotionKeys.createAction("today_empty_add"),
                                        cornerRadiusDp = 22f,
                                        surfaceColor = colors.primaryGradientTop,
                                        accentColor = colors.cobaltFill,
                                    )
                                } else {
                                    Modifier
                                },
                            ) {
                                LinenPrimaryButton(
                                    text = "添加课程",
                                    leadingIcon = CadenceLineIcons.PlusBold,
                                    style = LinenPrimaryButtonStyle.PILL,
                                    onClick = { onAddCourse(pageDate.dayOfWeek.value, 1) },
                                )
                            }
                        }
                    }
                }

                else -> {
                    val sortedCourses = remember(dayResult.courses) {
                        dayResult.courses.sortedWith(
                            compareBy<DayCourseItem> { it.startNode }.thenBy { it.node.id },
                        )
                    }
                    LinenRuledSectionHead(
                        title = "课程时间轴",
                        countText = "${sortedCourses.size} 节时段",
                        trailingContent = {
                            Box(
                                modifier = Modifier
                                    .size(28.dp)
                                    .background(colors.cobaltSoft, CircleShape)
                                    .clickable(role = Role.Button) {
                                        haptics.click()
                                        onAddCourse(pageDate.dayOfWeek.value, null)
                                    },
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Add,
                                    contentDescription = "添加课程",
                                    tint = colors.cobalt,
                                    modifier = Modifier.size(16.dp),
                                )
                            }
                        },
                    )

                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        val todaySourceTag = "today_$pageDate"
                        var highlightedNext = false
                        sortedCourses.forEach { item ->
                            val startClock = slotMap[item.startNode]?.startTime
                            val endClock = slotMap[item.endNode]?.endTime
                            val status = if (isToday) {
                                computeLiveCourseStatus(
                                    startClock = startClock,
                                    endClock = endClock,
                                    now = nowTime,
                                    allowUpcomingBadge = !highlightedNext,
                                ).also { st ->
                                    if (st is LiveCourseStatus.Upcoming) highlightedNext = true
                                }
                            } else {
                                LiveCourseStatus.None
                            }

                            DayTimelineCard(
                                item = item,
                                anchorKey = SharedMotionKeys.courseCard(
                                    source = todaySourceTag,
                                    courseId = item.course.id,
                                    dayOfWeek = item.node.dayOfWeek,
                                    startSection = item.startNode,
                                ),
                                viewportClipProvider = listViewportProvider,
                                startClock = startClock,
                                endClock = endClock,
                                liveStatus = status,
                                onClick = {
                                    haptics.click()
                                    onOpenCourseDetail(
                                        CourseConflictGroup(
                                            primary = item,
                                            allItems = listOf(item),
                                            spanStartNode = item.startNode,
                                            spanEndNode = item.endNode,
                                        ),
                                        todaySourceTag,
                                    )
                                },
                            )
                        }
                    }
                }
            }
        }

        Spacer(Modifier.navigationBarsPadding().height(132.dp))
    }
}

private sealed interface LiveCourseStatus {
    data object None : LiveCourseStatus
    data object Finished : LiveCourseStatus
    data class Ongoing(val remainingMinutes: Long) : LiveCourseStatus
    data class Upcoming(val minutesUntilStart: Long) : LiveCourseStatus
}

private fun computeLiveCourseStatus(
    startClock: String?,
    endClock: String?,
    now: LocalTime,
    allowUpcomingBadge: Boolean,
): LiveCourseStatus {
    val start = startClock?.let { runCatching { LocalTime.parse(it) }.getOrNull() } ?: return LiveCourseStatus.None
    val end = endClock?.let { runCatching { LocalTime.parse(it) }.getOrNull() } ?: return LiveCourseStatus.None
    return when {
        !now.isBefore(start) && !now.isAfter(end) -> {
            val remaining = Duration.between(now, end).toMinutes().coerceAtLeast(1L)
            LiveCourseStatus.Ongoing(remaining)
        }
        now.isAfter(end) -> LiveCourseStatus.Finished
        allowUpcomingBadge -> {
            val until = Duration.between(now, start).toMinutes().coerceAtLeast(1L)
            LiveCourseStatus.Upcoming(until)
        }
        else -> LiveCourseStatus.None
    }
}

@Composable
private fun DayTimelineCard(
    item: DayCourseItem,
    anchorKey: String,
    viewportClipProvider: () -> Rect?,
    startClock: String?,
    endClock: String?,
    liveStatus: LiveCourseStatus,
    onClick: () -> Unit,
) {
    val colors = LocalLinenColors.current
    val interaction = remember { MutableInteractionSource() }
    val cardStyle = remember(item.course.colorHex, colors.isDark) {
        LinenCoursePalette.resolveCardStyle(item.course.colorHex, colors.isDark)
    }
    val isFinished = liveStatus is LiveCourseStatus.Finished
    val nodeText = if (item.startNode == item.endNode) {
        "第${item.startNode}节"
    } else {
        "${item.startNode}-${item.endNode}节"
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .motionAnchor(
                key = anchorKey,
                cornerRadiusDp = 16f,
                surfaceColor = colors.card,
                // 「今日」时间轴卡片为纯白/深灰实体底板 + 左侧 3dp 竖条，绝不向整张底板叠加强调色（消除落地 1 帧闪蓝/绿）
                accentColor = Color.Transparent,
                viewportClipProvider = viewportClipProvider,
                respectBottomOccludingBar = true,
            )
            .clickable(
                interactionSource = interaction,
                indication = TimelineCardPressIndication,
                role = Role.Button,
                onClick = onClick,
            )
            .background(colors.card, LinenCobaltRadius.CardShape)
            .border(
                width = if (colors.isDark) 1.dp else 0.75.dp,
                color = if (liveStatus is LiveCourseStatus.Ongoing) colors.success.copy(alpha = 0.45f) else colors.hairline,
                shape = LinenCobaltRadius.CardShape,
            )
            .drawBehind {
                val barW = 3.dp.toPx()
                val left = 6.dp.toPx()
                val vInset = 12.dp.toPx()
                val barH = (size.height - vInset * 2f).coerceAtLeast(16.dp.toPx())
                drawRoundRect(
                    color = if (isFinished) colors.tertiary.copy(alpha = 0.45f) else cardStyle.accentBar,
                    topLeft = Offset(left, (size.height - barH) / 2f),
                    size = Size(barW, barH),
                    cornerRadius = CornerRadius(barW / 2f, barW / 2f),
                )
            }
            .padding(start = 18.dp, end = 16.dp, top = 14.dp, bottom = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // 左侧时间列
        Column(
            modifier = Modifier.width(56.dp),
            horizontalAlignment = Alignment.Start,
        ) {
            Text(
                text = startClock ?: "--:--",
                color = if (isFinished) colors.tertiary else colors.ink,
                fontFamily = DisplayFontFamily,
                fontSize = 14.5.sp,
                fontWeight = FontWeight.Bold,
                style = LinenCobaltTypography.countPill,
                maxLines = 1,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = endClock ?: "--:--",
                color = colors.tertiary,
                fontFamily = DisplayFontFamily,
                fontSize = 12.sp,
                style = LinenCobaltTypography.monoSmall,
                maxLines = 1,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = nodeText,
                color = colors.secondary,
                fontFamily = DisplayFontFamily,
                fontSize = 11.sp,
                style = LinenCobaltTypography.monoSmall,
                maxLines = 1,
            )
        }

        Spacer(Modifier.width(12.dp))

        // 右侧课程内容
        Column(modifier = Modifier.weight(1f)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = item.course.name,
                    color = if (isFinished) colors.secondary else colors.ink,
                    style = LinenCobaltTypography.cardTitle,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                when (liveStatus) {
                    is LiveCourseStatus.Ongoing -> {
                        Spacer(Modifier.width(8.dp))
                        LinenStatusBadge(
                            text = "上课中 · 剩${liveStatus.remainingMinutes}分",
                            isSuccess = true,
                        )
                    }
                    is LiveCourseStatus.Upcoming -> {
                        Spacer(Modifier.width(8.dp))
                        val mins = liveStatus.minutesUntilStart
                        val countdown = if (mins >= 60) {
                            "${mins / 60}小时${mins % 60}分后"
                        } else {
                            "${mins}分钟后"
                        }
                        LinenPill(text = countdown, tone = LinenPillTone.COBALT)
                    }
                    is LiveCourseStatus.Finished -> {
                        Spacer(Modifier.width(8.dp))
                        LinenPill(text = "已结束", tone = LinenPillTone.NEUTRAL)
                    }
                    LiveCourseStatus.None -> Unit
                }
            }

            Spacer(Modifier.height(6.dp))

            val compactRoom = remember(item.node.room) { CourseCardFormatter.formatRoomCompact(item.node.room) }
            val formattedTeacher = remember(item.node.teacher) { CourseCardFormatter.formatTeachers(item.node.teacher) }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                if (compactRoom.isNotEmpty()) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = CadenceLineIcons.LocationPin,
                            contentDescription = null,
                            tint = colors.secondary,
                            modifier = Modifier.size(14.5.dp),
                        )
                        Spacer(Modifier.width(3.5.dp))
                        Text(
                            text = compactRoom,
                            color = colors.secondary,
                            style = LinenCobaltTypography.rowSub,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                if (formattedTeacher.isNotEmpty()) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = CadenceLineIcons.Person,
                            contentDescription = null,
                            tint = colors.secondary,
                            modifier = Modifier.size(14.5.dp),
                        )
                        Spacer(Modifier.width(3.5.dp))
                        Text(
                            text = formattedTeacher,
                            color = colors.secondary,
                            style = LinenCobaltTypography.rowSub,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DateStripNavButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
) {
    val colors = LocalLinenColors.current
    Box(
        modifier = Modifier
            .size(30.dp)
            .clickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = colors.secondary,
            modifier = Modifier.size(20.dp),
        )
    }
}
