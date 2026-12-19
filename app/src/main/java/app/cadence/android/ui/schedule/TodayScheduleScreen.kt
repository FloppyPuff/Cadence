package app.cadence.android.ui.schedule

import android.os.Build
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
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
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import app.cadence.android.data.local.db.entity.CourseWithNodes
import app.cadence.android.data.local.db.entity.ScheduleSwapEntity
import app.cadence.android.data.local.db.entity.ScheduleTableEntity
import app.cadence.android.data.local.db.entity.TimeSlotEntity
import app.cadence.android.domain.model.CourseConflictGroup
import app.cadence.android.domain.model.DayScheduleResult
import app.cadence.android.domain.usecase.GetDayCoursesUseCase
import app.cadence.android.ui.components.CadenceGlassPreset
import app.cadence.android.ui.components.CadenceLineIcons
import app.cadence.android.ui.components.LinenBottomDockContentSpacer
import app.cadence.android.ui.components.LinenBottomDockScrim
import app.cadence.android.ui.components.LinenFloatingReturnCapsule
import app.cadence.android.ui.components.LocalGlassBackdrop
import app.cadence.android.ui.components.LocalGlassBlurEnabled
import app.cadence.android.ui.components.LocalMainGlassScrollTracker
import app.cadence.android.ui.components.cadenceGlassSource
import app.cadence.android.ui.components.cadenceGlassSurface
import app.cadence.android.ui.components.linenEdgeArrivalHaptics
import app.cadence.android.ui.components.rememberCadenceGlassBackdropState
import app.cadence.android.ui.haptics.LocalLinenHaptics
import app.cadence.android.ui.motion.BindMotionPagerDismiss
import app.cadence.android.ui.motion.BindMotionScrollDismiss
import app.cadence.android.ui.motion.LocalMotionAnchorRegistry
import app.cadence.android.ui.motion.LocalMotionSilentScroll
import app.cadence.android.ui.motion.LocalMotionTabIndex
import app.cadence.android.ui.motion.SharedMotionKeys
import app.cadence.android.ui.motion.rememberEffectiveMotionSpeed
import app.cadence.android.ui.theme.CadenceMotion
import app.cadence.android.ui.theme.LinenCobaltSpacing
import app.cadence.android.ui.theme.LocalLinenColors
import app.cadence.android.ui.theme.rememberReducedMotion
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import java.time.temporal.ChronoUnit
import java.time.temporal.TemporalAdjusters
import kotlin.math.abs
import kotlin.math.absoluteValue

internal const val DAY_PAGER_CENTER = 365
internal const val DAY_PAGER_COUNT = 731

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
    private val cache = object : LinkedHashMap<LocalDate, DayScheduleResult>(16, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<LocalDate, DayScheduleResult>?): Boolean {
            return size > 42
        }
    }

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

/**
 * 「今日」页容器：按 [layoutStyle] 在「时空折叠（B）」与「晨昏 Bento（C）」之间切换。
 * - 顶部日期块与 7 日周历条固定吸附在内容之上，不随 HorizontalPager 横向滚动或纵向滚动；
 * - 仅日期块下方的当日日程区域参与跟手翻日、纵向滚动、共享容器展开锚点与底部遮罩；
 * - 仅在前台 RESUMED 态每 30 秒刷新时钟，后台零唤醒。
 */
@Composable
fun TodayScheduleScreen(
    schedule: ScheduleTableEntity?,
    timeSlots: List<TimeSlotEntity>,
    courses: List<CourseWithNodes>,
    swaps: List<ScheduleSwapEntity>,
    getDayCourses: GetDayCoursesUseCase,
    layoutStyle: TodayLayoutStyle,
    requestedDate: LocalDate? = null,
    onRequestedDateConsumed: () -> Unit = {},
    onAddCourse: (prefillDayOfWeek: Int?, prefillStartNode: Int?, anchorKey: String?) -> Unit,
    onOpenCourseDetail: (CourseConflictGroup, sourceTag: String) -> Unit,
    onRequestCourseMenu: (CourseConflictGroup, sourceTag: String, anchorKey: String) -> Unit,
) {
    val colors = LocalLinenColors.current
    val haptics = LocalLinenHaptics.current
    val reducedMotion = rememberReducedMotion()
    val effectiveMotionSpeed = rememberEffectiveMotionSpeed()
    val surfaceSpring = remember(effectiveMotionSpeed) {
        CadenceMotion.spatialSpring(CadenceMotion.Spatial.Surface, effectiveMotionSpeed)
    }
    val scope = rememberCoroutineScope()
    val lifecycleOwner = LocalLifecycleOwner.current
    var today by remember { mutableStateOf(LocalDate.now()) }

    // 跟手翻日 Pager（前后各 365 天，相邻 1 天预加载保 120Hz 丝滑）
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
    // 固定在顶部的日期块所展示的页码：手势翻日待落位后再原地刷新，程序化跳转则立即跟随目标
    var headerPage by remember { mutableIntStateOf(DAY_PAGER_CENTER) }

    // 手势翻日落位轻触感（避免与点击周历条的程序跳转重复震动）
    LaunchedEffect(dayPagerState) {
        snapshotFlow { dayPagerState.settledPage }
            .distinctUntilChanged()
            .drop(1)
            .collect { settled ->
                headerPage = settled
                if (settled == lastProgrammaticPage) {
                    lastProgrammaticPage = -1
                } else {
                    lastProgrammaticPage = -1
                    haptics.tick()
                }
            }
    }

    // 程序化翻日动画的 Job 句柄：任意新触摸按下即取消，保证动画可被手势立刻打断
    val jumpJobHolder = remember { arrayOfNulls<Job>(1) }
    val stableJumpToDate: (LocalDate) -> Unit = remember(
        today,
        dayPagerState,
        scope,
        reducedMotion,
        surfaceSpring,
    ) {
        { targetDate ->
            val offsetDays = ChronoUnit.DAYS.between(today, targetDate).toInt()
            val targetPage = (DAY_PAGER_CENTER + offsetDays).coerceIn(0, DAY_PAGER_COUNT - 1)
            if (!(dayPagerState.currentPage == targetPage && dayPagerState.targetPage == targetPage)) {
                lastProgrammaticPage = targetPage
                headerPage = targetPage
                jumpJobHolder[0]?.cancel()
                jumpJobHolder[0] = scope.launch {
                    val delta = targetPage - dayPagerState.currentPage
                    when {
                        reducedMotion -> dayPagerState.scrollToPage(targetPage)
                        abs(delta) <= 6 -> dayPagerState.animateScrollToPage(
                            page = targetPage,
                            animationSpec = surfaceSpring,
                        )
                        else -> {
                            // 跨周或大跨度回到今日：先静默落到相邻 1 页再顺滑滑入目标页，避免连滚几十页
                            val prePage = (targetPage - if (delta > 0) 1 else -1)
                                .coerceIn(0, DAY_PAGER_COUNT - 1)
                            dayPagerState.scrollToPage(prePage)
                            dayPagerState.animateScrollToPage(
                                page = targetPage,
                                animationSpec = surfaceSpring,
                            )
                        }
                    }
                }
            }
        }
    }

    // 来自小组件 / 通知的深链：底层立即定位到目标日期（详情全屏覆盖期间无需播放跳日动画），
    // 返回后停留在该日期的今日页，并确保卡片锚点在最终位置完成注册以支持无缝容器收起。
    LaunchedEffect(requestedDate) {
        val target = requestedDate ?: return@LaunchedEffect
        val offsetDays = ChronoUnit.DAYS.between(today, target).toInt()
        val targetPage = (DAY_PAGER_CENTER + offsetDays).coerceIn(0, DAY_PAGER_COUNT - 1)
        jumpJobHolder[0]?.cancel()
        lastProgrammaticPage = targetPage
        headerPage = targetPage
        dayPagerState.scrollToPage(targetPage)
        onRequestedDateConsumed()
    }

    // 仅在前台 RESUMED 态每 30 秒刷新当前时钟与跨午夜日期，后台零唤醒
    var nowTime by remember { mutableStateOf(LocalTime.now()) }
    LaunchedEffect(lifecycleOwner) {
        lifecycleOwner.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            while (true) {
                nowTime = LocalTime.now()
                val currentDate = LocalDate.now()
                if (currentDate != today) today = currentDate
                delay(30_000L)
            }
        }
    }

    // 首帧仅构建今日页，首帧后开启相邻 1 日预加载
    var innerPreloadPages by remember { mutableIntStateOf(0) }
    LaunchedEffect(Unit) {
        withFrameNanos { }
        innerPreloadPages = 1
    }

    // 按日期缓存单日查询结果（引用相等封装壳，仅在日历结构相关字段变更时重建）
    val dayResultCache = remember(
        schedule?.id,
        schedule?.startDate,
        schedule?.totalWeeks,
        schedule?.firstDayOfWeek,
        courses,
        swaps,
        getDayCourses,
    ) {
        DayResultCache(
            schedule = schedule,
            courses = courses,
            swaps = swaps,
            getDayCourses = getDayCourses,
        )
    }

    val slotMap = remember(timeSlots) { timeSlots.associateBy { it.nodeIndex } }

    // 固定日期块数据源：跟随当前落位日（程序化跳转即时跟随目标），与下方 HorizontalPager 解耦
    val headerDate = remember(today, headerPage) {
        today.plusDays((headerPage - DAY_PAGER_CENTER).toLong())
    }
    val headerDayResult = remember(dayResultCache, headerDate) {
        dayResultCache.get(headerDate)
    }
    val headerWeekStartMonday = remember(headerDate) {
        headerDate.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
    }
    val headerWeekDates = remember(headerWeekStartMonday) {
        (0L..6L).map { headerWeekStartMonday.plusDays(it) }
    }
    val headerWeekHasCourseDates = remember(dayResultCache, headerWeekDates) {
        if (dayResultCache.schedule == null) {
            emptySet()
        } else {
            headerWeekDates.filter { date ->
                val result = dayResultCache.get(date)
                result != null && !result.isDayOff && result.courses.isNotEmpty()
            }.toSet()
        }
    }
    val totalWeeks = dayResultCache.schedule?.totalWeeks ?: 0
    val headerWeekNumber = headerDayResult?.weekNumber ?: 0
    val headerWeekText = when {
        headerDayResult == null -> null
        headerDayResult.weekNumber <= 0 -> "未开学"
        totalWeeks > 0 && headerDayResult.weekNumber > totalWeeks -> "已结课"
        else -> "第 ${headerDayResult.weekNumber} 周"
    }
    val canAdd = dayResultCache.schedule != null
    val headerTopbarAddKey = remember(headerDate) { SharedMotionKeys.todayTopbarAdd(headerDate) }
    // 日期动画块按 Pager 页码实时取对应日期与周次元信息（供左右跟手切换时两页日期同时渲染）
    val headerDateDisplayProvider: (Int) -> TodayHeaderDateDisplay = remember(dayResultCache, today) {
        { page ->
            val safePage = page.coerceIn(0, DAY_PAGER_COUNT - 1)
            val date = today.plusDays((safePage - DAY_PAGER_CENTER).toLong())
            val result = dayResultCache.get(date)
            val totalWeeksForDate = dayResultCache.schedule?.totalWeeks ?: 0
            val weekNumberForDate = result?.weekNumber ?: 0
            TodayHeaderDateDisplay(
                date = date,
                weekNumber = weekNumberForDate,
                weekText = when {
                    result == null -> null
                    result.weekNumber <= 0 -> "未开学"
                    totalWeeksForDate > 0 && result.weekNumber > totalWeeksForDate -> "已结课"
                    else -> "第 ${result.weekNumber} 周"
                },
                totalWeeks = totalWeeksForDate,
            )
        }
    }

    val snowBackdropActive = app.cadence.android.ui.components.LocalChristmasSnowBackdropActive.current
    val todayBackdrop = rememberCadenceGlassBackdropState()
    val activeDayScrollState = remember { mutableStateOf<ScrollState?>(null) }
    val mainGlassScrollTracker = LocalMainGlassScrollTracker.current
    todayBackdrop.invalidationProvider = {
        val scrollVal = activeDayScrollState.value?.value ?: 0
        val pagerFrac = (dayPagerState.currentPageOffsetFraction * 2048f).toInt()
        (dayPagerState.currentPage shl 16) xor (scrollVal shl 3) xor pagerFrac
    }
    todayBackdrop.activeScrollProvider = {
        activeDayScrollState.value?.isScrollInProgress == true || dayPagerState.isScrollInProgress
    }
    val glassBlurActive = LocalGlassBlurEnabled.current &&
        !reducedMotion &&
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
    val density = LocalDensity.current
    val statusBarTopPx = WindowInsets.statusBars.getTop(density)
    val initialHeaderPx = remember(density, statusBarTopPx) {
        statusBarTopPx + with(density) { 124.dp.roundToPx() }
    }
    var headerHeightPx by remember { mutableIntStateOf(initialHeaderPx) }
    val headerHeightDp = with(density) { headerHeightPx.toDp() }
    val headerHairline = if (colors.isDark) {
        Color.White.copy(alpha = 0.06f)
    } else {
        colors.shadowTint.copy(alpha = 0.06f)
    }
    val headerGlassAlphaProvider = remember(activeDayScrollState, density) {
        {
            val fadeSpanPx = with(density) { 18.dp.toPx() }.coerceAtLeast(1f)
            val scrollVal = activeDayScrollState.value?.value ?: 0
            (scrollVal / fadeSpanPx).coerceIn(0f, 1f)
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(if (snowBackdropActive) Color.Transparent else colors.paper),
    ) {
        // 兄弟 1：内容滚动源（含晨昏微光与翻日 Pager），供顶部玻璃日期栏与右下角「回到今日」胶囊实时采样
        Box(
            modifier = Modifier
                .fillMaxSize()
                .cadenceGlassSource(todayBackdrop),
        ) {
            // C 版式专属晨昏微光：固定绘制在页面顶部的内容层之下，不随日程滚动
            if (layoutStyle == TodayLayoutStyle.BENTO) {
                TodayAmbientGlow(
                    nowTime = nowTime,
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .fillMaxWidth()
                        .height(280.dp),
                )
            }

            HorizontalPager(
                state = dayPagerState,
                beyondViewportPageCount = innerPreloadPages,
                key = { page -> page },
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(Unit) {
                        awaitEachGesture {
                            // 只取消程序化翻日动画，不消费事件：后续拖拽继续交给 Pager / 页面滚动
                            awaitFirstDown(requireUnconsumed = false)
                            jumpJobHolder[0]?.cancel()
                            headerPage = dayPagerState.settledPage
                        }
                    },
            ) { page ->
                val pageDate = remember(today, page) {
                    today.plusDays((page - DAY_PAGER_CENTER).toLong())
                }
                val pageResult = remember(dayResultCache, pageDate) {
                    dayResultCache.get(pageDate)
                }
                val dayRelation = remember(pageDate, today) {
                    todayDayRelation(pageDate, today)
                }
                val isTodayPage = dayRelation == TodayDayRelation.TODAY
                DaySchedulePageContent(
                    pageDate = pageDate,
                    isToday = isTodayPage,
                    dayRelation = dayRelation,
                    dayResult = pageResult,
                    slotMap = slotMap,
                    nowTime = if (isTodayPage) nowTime else LocalTime.MIN,
                    layoutStyle = layoutStyle,
                    dayResultCache = dayResultCache,
                    dayPagerState = dayPagerState,
                    page = page,
                    topContentPadding = headerHeightDp,
                    topViewportInsetPx = headerHeightPx,
                    onActiveScrollState = { state ->
                        activeDayScrollState.value = state
                        mainGlassScrollTracker?.register(0, state)
                    },
                    onOpenCourseDetail = openDetailWithSettledDay,
                    onRequestCourseMenu = onRequestCourseMenu,
                    onJumpToDate = stableJumpToDate,
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }

        // 兄弟 2：固定顶部日期与周历玻璃栏（实时模糊下方滚动的课程卡，状态栏无缝延展）
        Column(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .zIndex(3f)
                .fillMaxWidth()
                .onSizeChanged { headerHeightPx = it.height }
                .then(
                    if (glassBlurActive) {
                        Modifier
                            .cadenceGlassSurface(
                                shape = RectangleShape,
                                preset = CadenceGlassPreset.TOP_BAR,
                                backdrop = todayBackdrop,
                                activeAlphaProvider = headerGlassAlphaProvider,
                            )
                            .drawBehind {
                                val a = headerGlassAlphaProvider()
                                if (a > 0.01f) {
                                    val lineH = 0.5.dp.toPx()
                                    drawRect(
                                        color = headerHairline.copy(alpha = headerHairline.alpha * a),
                                        topLeft = Offset(0f, size.height - lineH),
                                        size = Size(size.width, lineH),
                                    )
                                }
                            }
                    } else {
                        Modifier.background(if (snowBackdropActive) Color.Transparent else colors.paper)
                    },
                )
                .statusBarsPadding()
                .padding(horizontal = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Column(modifier = Modifier.widthIn(max = 560.dp).fillMaxWidth()) {
                TodayPageHeader(
                    pageDate = headerDate,
                    weekText = headerWeekText,
                    weekNumber = headerWeekNumber,
                    totalWeeks = totalWeeks,
                    canAdd = canAdd,
                    addAnchorKey = headerTopbarAddKey,
                    viewportClipProvider = null,
                    onAdd = { onAddCourse(headerDate.dayOfWeek.value, null, headerTopbarAddKey) },
                    pagerState = dayPagerState,
                    dateDisplayProvider = headerDateDisplayProvider,
                )

                TodayWeekStrip(
                    weekDates = headerWeekDates,
                    selectedDate = headerDate,
                    today = today,
                    hasCourseDates = headerWeekHasCourseDates,
                    onSelect = stableJumpToDate,
                    pagerState = dayPagerState,
                )
            }
        }

        // 底部纯画布色渐隐遮罩严格绘制在「回到今日」悬浮按钮之下
        LinenBottomDockScrim(modifier = Modifier.align(Alignment.BottomCenter))

        CompositionLocalProvider(LocalGlassBackdrop provides todayBackdrop) {
            TodayCornerFab(
                dayPagerState = dayPagerState,
                today = today,
                jumpToDate = stableJumpToDate,
                modifier = Modifier.align(Alignment.BottomEnd),
            )
        }
    }
}

/**
 * 非今日页的「回到今日」悬浮胶囊。
 *
 * 今日页不再提供「查看课表」入口：底部 Tab 栏已可直达课表，避免重复的黑色悬浮按钮。
 * 仅在浏览其他日期时出现；视觉与出入场与周视图「回到本周」共用
 * [app.cadence.android.ui.components.LinenFloatingReturnCapsule]。
 */
@Composable
private fun TodayCornerFab(
    dayPagerState: PagerState,
    today: LocalDate,
    jumpToDate: (LocalDate) -> Unit,
    modifier: Modifier = Modifier,
) {
    val isViewingOtherDay by remember(dayPagerState, today) {
        derivedStateOf { dayPagerState.targetPage != DAY_PAGER_CENTER }
    }
    LinenFloatingReturnCapsule(
        visible = isViewingOtherDay,
        text = "回到今日",
        icon = CadenceLineIcons.CalendarToday,
        onClick = { jumpToDate(today) },
        modifier = modifier
            .navigationBarsPadding()
            .padding(
                end = LinenCobaltSpacing.margin,
                bottom = LinenCobaltSpacing.bottomNavHeight +
                    LinenCobaltSpacing.floatingDockBottomMargin + 14.dp,
            ),
    )
}

@Composable
private fun DaySchedulePageContent(
    pageDate: LocalDate,
    isToday: Boolean,
    dayRelation: TodayDayRelation,
    dayResult: DayScheduleResult?,
    slotMap: Map<Int, TimeSlotEntity>,
    nowTime: LocalTime,
    layoutStyle: TodayLayoutStyle,
    dayResultCache: DayResultCache,
    dayPagerState: PagerState,
    page: Int,
    topContentPadding: Dp,
    topViewportInsetPx: Int,
    onActiveScrollState: (ScrollState) -> Unit,
    onOpenCourseDetail: (CourseConflictGroup, sourceTag: String) -> Unit,
    onRequestCourseMenu: (CourseConflictGroup, sourceTag: String, anchorKey: String) -> Unit,
    onJumpToDate: (LocalDate) -> Unit,
    modifier: Modifier = Modifier,
) {
    val scrollState = rememberScrollState()
    LaunchedEffect(dayPagerState.currentPage == page, scrollState) {
        if (dayPagerState.currentPage == page) {
            onActiveScrollState(scrollState)
        }
    }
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
    val topInsetPxHolder = remember { intArrayOf(topViewportInsetPx) }
    topInsetPxHolder[0] = topViewportInsetPx
    // 实时视口：扣除顶部玻璃日期栏高度，避免容器过渡卡片上沿穿透标题栏
    val listViewportProvider = remember {
        {
            val raw = listViewportCoordsHolder[0]?.takeIf { it.isAttached }?.boundsInRoot()
                ?: listViewportHolder[0]
            raw?.let { rect ->
                val clippedTop = (rect.top + topInsetPxHolder[0]).coerceAtMost(rect.bottom)
                rect.copy(top = clippedTop)
            }
        }
    }

    val sourceTag = "today_$pageDate"

    val todayCourses = remember(dayResult, slotMap) {
        buildTodayCourses(dayResult?.courses.orEmpty(), slotMap)
    }
    val tomorrowDate = remember(pageDate) { pageDate.plusDays(1) }
    val tomorrowCourses = remember(dayResultCache, tomorrowDate, slotMap) {
        val result = dayResultCache.get(tomorrowDate)
        if (result == null || result.isDayOff) {
            emptyList()
        } else {
            buildTodayCourses(result.courses, slotMap)
        }
    }
    val isCoursesEmpty = dayResult != null && !dayResult.isDayOff && todayCourses.isEmpty()
    val nextClassDayPreview = remember(dayResultCache, pageDate, slotMap, isCoursesEmpty) {
        if (!isCoursesEmpty) {
            null
        } else {
            var cursor = pageDate.plusDays(1)
            var found: TodayNextClassDayPreview? = null
            for (offset in 1..14) {
                val result = dayResultCache.get(cursor)
                if (result != null && !result.isDayOff && result.courses.isNotEmpty()) {
                    val built = buildTodayCourses(result.courses, slotMap)
                    val first = built.firstOrNull()
                    if (first != null) {
                        found = TodayNextClassDayPreview(
                            date = cursor,
                            firstCourse = first,
                            courseCount = built.size,
                        )
                        break
                    }
                }
                cursor = cursor.plusDays(1)
            }
            found
        }
    }

    val effectiveSpeed = rememberEffectiveMotionSpeed()
    val reducedMotion = rememberReducedMotion()
    val contentModeKey = when {
        dayResult == null -> "loading"
        dayResult.isDayOff -> "day_off"
        todayCourses.isEmpty() -> "empty"
        layoutStyle == TodayLayoutStyle.CHRONOS -> "chronos"
        else -> "bento"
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
            .padding(horizontal = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Spacer(Modifier.height(topContentPadding))
        Column(modifier = Modifier.widthIn(max = 560.dp).fillMaxWidth()) {
            AnimatedContent(
                targetState = contentModeKey,
                transitionSpec = {
                    if (reducedMotion) {
                        fadeIn(tween(CadenceMotion.REDUCED_MOTION_FADE_MS)) togetherWith
                            fadeOut(tween(CadenceMotion.REDUCED_MOTION_FADE_MS))
                    } else {
                        fadeIn(
                            CadenceMotion.Effects.enterSpec(effectiveSpeed, CadenceMotion.Spatial.Compact),
                        ) togetherWith fadeOut(
                            CadenceMotion.Effects.exitSpec(effectiveSpeed, CadenceMotion.Spatial.Compact),
                        )
                    }
                },
                label = "todayDayModeTransition",
            ) { mode ->
                Column(modifier = Modifier.fillMaxWidth()) {
                    if (mode == "loading" || dayResult == null) {
                        // 冷启动首帧未就绪：日期块已固定在上方，内容区自然留白
                    } else {
                        TodaySwapBanner(dayResult)
                        when (mode) {
                            "day_off" -> TodayDayOffCard(
                                isToday = isToday,
                                reason = dayResult.swapReason,
                            )

                            "empty" -> {
                                TodayEmptyCard(dayRelation = dayRelation)
                                val preview = nextClassDayPreview
                                if (preview != null) {
                                    Spacer(Modifier.height(16.dp))
                                    TodayNextClassPreviewSection(
                                        label = "下个有课日",
                                        date = preview.date,
                                        firstCourse = preview.firstCourse,
                                        courseCount = preview.courseCount,
                                        onJumpToDate = onJumpToDate,
                                    )
                                }
                            }

                            "chronos" -> TodayChronosBody(
                                pageDate = pageDate,
                                dayRelation = dayRelation,
                                uiCourses = todayCourses,
                                nowTime = nowTime,
                                sourceTag = sourceTag,
                                viewportClipProvider = listViewportProvider,
                                tomorrowDate = tomorrowDate,
                                tomorrowCourses = tomorrowCourses,
                                onOpenCourseDetail = onOpenCourseDetail,
                                onRequestCourseMenu = onRequestCourseMenu,
                                onJumpToDate = onJumpToDate,
                            )

                            else -> TodayBentoBody(
                                dayRelation = dayRelation,
                                uiCourses = todayCourses,
                                nowTime = nowTime,
                                sourceTag = sourceTag,
                                viewportClipProvider = listViewportProvider,
                                onOpenCourseDetail = onOpenCourseDetail,
                                onRequestCourseMenu = onRequestCourseMenu,
                            )
                        }
                    }
                }
            }
        }

        LinenBottomDockContentSpacer()
    }
}
