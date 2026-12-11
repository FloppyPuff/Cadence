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
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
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
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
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
import app.cadence.android.ui.components.CadenceLineIcons
import app.cadence.android.ui.components.JellyInteractive
import app.cadence.android.ui.components.JellyTouchSpec
import app.cadence.android.ui.components.LinenBottomDockContentSpacer
import app.cadence.android.ui.components.LinenBottomDockScrim
import app.cadence.android.ui.components.linenEdgeArrivalHaptics
import app.cadence.android.ui.haptics.LocalLinenHaptics
import app.cadence.android.ui.motion.BindMotionPagerDismiss
import app.cadence.android.ui.motion.BindMotionScrollDismiss
import app.cadence.android.ui.motion.LocalMotionAnchorRegistry
import app.cadence.android.ui.motion.LocalMotionSilentScroll
import app.cadence.android.ui.motion.LocalMotionTabIndex
import app.cadence.android.ui.theme.LinenCobaltSpacing
import app.cadence.android.ui.theme.LinenCobaltTypography
import app.cadence.android.ui.theme.LinenMotion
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

private const val DAY_PAGER_CENTER = 365
private const val DAY_PAGER_COUNT = 731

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
 * - 保留跟手翻日 HorizontalPager、共享容器展开锚点、右下角双态悬浮钮与底部渐隐遮罩；
 * - 页头与 7 日周历条随每日内容一起滚动，由两套版式各自呈现；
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
    onAddCourse: (prefillDayOfWeek: Int?, prefillStartNode: Int?) -> Unit,
    onOpenCourseDetail: (CourseConflictGroup, sourceTag: String) -> Unit,
) {
    val colors = LocalLinenColors.current
    val haptics = LocalLinenHaptics.current
    val reducedMotion = rememberReducedMotion()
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

    // 程序化翻日动画的 Job 句柄：任意新触摸按下即取消，保证动画可被手势立刻打断
    val jumpJobHolder = remember { arrayOfNulls<Job>(1) }
    val stableJumpToDate: (LocalDate) -> Unit = remember(today, dayPagerState, scope, reducedMotion) {
        { targetDate ->
            val offsetDays = ChronoUnit.DAYS.between(today, targetDate).toInt()
            val targetPage = (DAY_PAGER_CENTER + offsetDays).coerceIn(0, DAY_PAGER_COUNT - 1)
            if (!(dayPagerState.currentPage == targetPage && dayPagerState.targetPage == targetPage)) {
                lastProgrammaticPage = targetPage
                jumpJobHolder[0]?.cancel()
                jumpJobHolder[0] = scope.launch {
                    val delta = targetPage - dayPagerState.currentPage
                    when {
                        reducedMotion -> dayPagerState.scrollToPage(targetPage)
                        abs(delta) <= 6 -> dayPagerState.animateScrollToPage(
                            page = targetPage,
                            animationSpec = tween(durationMillis = 250, easing = LinenMotion.EmphasizedEasing),
                        )
                        else -> {
                            // 跨周或大跨度回到今日：先静默落到相邻 1 页再顺滑滑入目标页，避免连滚几十页
                            val prePage = (targetPage - if (delta > 0) 1 else -1)
                                .coerceIn(0, DAY_PAGER_COUNT - 1)
                            dayPagerState.scrollToPage(prePage)
                            dayPagerState.animateScrollToPage(
                                page = targetPage,
                                animationSpec = tween(durationMillis = 230, easing = LinenMotion.EmphasizedEasing),
                            )
                        }
                    }
                }
            }
        }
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

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.paper),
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
                .statusBarsPadding()
                .pointerInput(Unit) {
                    awaitEachGesture {
                        // 只取消程序化翻日动画，不消费事件：后续拖拽继续交给 Pager / 页面滚动
                        awaitFirstDown(requireUnconsumed = false)
                        jumpJobHolder[0]?.cancel()
                    }
                },
        ) { page ->
            val pageDate = remember(today, page) {
                today.plusDays((page - DAY_PAGER_CENTER).toLong())
            }
            val pageResult = remember(dayResultCache, pageDate) {
                dayResultCache.get(pageDate)
            }
            val isTodayPage = pageDate == today
            DaySchedulePageContent(
                pageDate = pageDate,
                isToday = isTodayPage,
                dayResult = pageResult,
                slotMap = slotMap,
                nowTime = if (isTodayPage) nowTime else LocalTime.MIN,
                today = today,
                layoutStyle = layoutStyle,
                dayResultCache = dayResultCache,
                dayPagerState = dayPagerState,
                page = page,
                onAddCourse = onAddCourse,
                onOpenCourseDetail = openDetailWithSettledDay,
                onJumpToDate = stableJumpToDate,
                modifier = Modifier.fillMaxSize(),
            )
        }

        // 底部纯画布色渐隐遮罩严格绘制在「查看课表 / 回到今日」悬浮按钮之下
        LinenBottomDockScrim(modifier = Modifier.align(Alignment.BottomCenter))

        TodayCornerFab(
            dayPagerState = dayPagerState,
            today = today,
            jumpToDate = stableJumpToDate,
            modifier = Modifier.align(Alignment.BottomEnd),
        )
    }
}

/**
 * 非今日页的「回到今日」悬浮胶囊。
 *
 * 今日页不再提供「查看课表」入口：底部 Tab 栏已可直达课表，避免重复的黑色悬浮按钮。
 * 仅在浏览其他日期时出现；按下滑动区域不遮挡页面，切回今日后随动画一起退场。
 */
@Composable
private fun TodayCornerFab(
    dayPagerState: PagerState,
    today: LocalDate,
    jumpToDate: (LocalDate) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalLinenColors.current
    val reducedMotion = rememberReducedMotion()
    val isViewingOtherDay by remember(dayPagerState, today) {
        derivedStateOf { dayPagerState.targetPage != DAY_PAGER_CENTER }
    }
    val fabShape = CircleShape
    val fabFg = colors.invertedInk
    val fabSurfaceModifier = Modifier
        .clip(fabShape)
        .background(colors.invertedBg)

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
        visible = isViewingOtherDay,
        enter = fabEnter,
        exit = fabExit,
        modifier = modifier
            .navigationBarsPadding()
            .padding(
                end = LinenCobaltSpacing.margin,
                bottom = LinenCobaltSpacing.bottomNavHeight +
                    LinenCobaltSpacing.floatingDockBottomMargin + 14.dp,
            ),
    ) {
        JellyInteractive(
            spec = JellyTouchSpec.TopBarCapsule,
            shape = fabShape,
            luminousOverlayColor = if (colors.isDark) Color(0x14000000) else Color(0x1FFFFFFF),
            luminousRimColor = Color.Unspecified,
            onClick = { jumpToDate(today) },
            modifier = Modifier.defaultMinSize(minHeight = 42.dp),
            surfaceModifier = fabSurfaceModifier,
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
            hapticOnPress = true,
            hapticOnClick = true,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = CadenceLineIcons.CalendarToday,
                    contentDescription = null,
                    tint = fabFg,
                    modifier = Modifier.size(16.dp),
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = "回到今日",
                    color = fabFg,
                    style = LinenCobaltTypography.action.copy(fontWeight = FontWeight.Medium),
                    maxLines = 1,
                )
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
    today: LocalDate,
    layoutStyle: TodayLayoutStyle,
    dayResultCache: DayResultCache,
    dayPagerState: PagerState,
    page: Int,
    onAddCourse: (prefillDayOfWeek: Int?, prefillStartNode: Int?) -> Unit,
    onOpenCourseDetail: (CourseConflictGroup, sourceTag: String) -> Unit,
    onJumpToDate: (LocalDate) -> Unit,
    modifier: Modifier = Modifier,
) {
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

    val weekStartMonday = remember(pageDate) {
        pageDate.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
    }
    val weekDates = remember(weekStartMonday) { (0L..6L).map { weekStartMonday.plusDays(it) } }
    val weekHasCourseDates = remember(dayResultCache, weekDates) {
        if (dayResultCache.schedule == null) {
            emptySet()
        } else {
            weekDates.filter { date ->
                val result = dayResultCache.get(date)
                result != null && !result.isDayOff && result.courses.isNotEmpty()
            }.toSet()
        }
    }
    val totalWeeks = dayResultCache.schedule?.totalWeeks ?: 0
    val weekNumber = dayResult?.weekNumber ?: 0
    val weekText = when {
        dayResult == null -> null
        dayResult.weekNumber <= 0 -> "未开学"
        totalWeeks > 0 && dayResult.weekNumber > totalWeeks -> "已结课"
        else -> "第 ${dayResult.weekNumber} 周"
    }
    val canAdd = dayResultCache.schedule != null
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
        Column(modifier = Modifier.widthIn(max = 560.dp).fillMaxWidth()) {
            TodayPageHeader(
                style = layoutStyle,
                pageDate = pageDate,
                weekText = weekText,
                weekNumber = weekNumber,
                totalWeeks = totalWeeks,
                canAdd = canAdd,
                onAdd = { onAddCourse(pageDate.dayOfWeek.value, null) },
            )

            TodayWeekStrip(
                style = layoutStyle,
                weekDates = weekDates,
                selectedDate = pageDate,
                today = today,
                hasCourseDates = weekHasCourseDates,
                onSelect = onJumpToDate,
            )

            if (dayResult == null) {
                // 冷启动首帧未就绪：保留页头与周历条，内容区自然留白
            } else {
                TodaySwapBanner(dayResult)
                when {
                    dayResult.isDayOff -> TodayDayOffCard(
                        isToday = isToday,
                        reason = dayResult.swapReason,
                    )

                    todayCourses.isEmpty() -> TodayEmptyCard(
                        style = layoutStyle,
                        isToday = isToday,
                        onAdd = { onAddCourse(pageDate.dayOfWeek.value, 1) },
                    )

                    layoutStyle == TodayLayoutStyle.CHRONOS -> TodayChronosBody(
                        pageDate = pageDate,
                        isToday = isToday,
                        uiCourses = todayCourses,
                        nowTime = nowTime,
                        sourceTag = sourceTag,
                        viewportClipProvider = listViewportProvider,
                        tomorrowDate = tomorrowDate,
                        tomorrowCourses = tomorrowCourses,
                        onOpenCourseDetail = onOpenCourseDetail,
                        onJumpToDate = onJumpToDate,
                    )

                    else -> TodayBentoBody(
                        isToday = isToday,
                        uiCourses = todayCourses,
                        nowTime = nowTime,
                        sourceTag = sourceTag,
                        viewportClipProvider = listViewportProvider,
                        onOpenCourseDetail = onOpenCourseDetail,
                    )
                }
            }
        }

        LinenBottomDockContentSpacer()
    }
}
