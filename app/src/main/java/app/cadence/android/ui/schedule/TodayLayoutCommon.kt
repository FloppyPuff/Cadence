package app.cadence.android.ui.schedule

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.DragInteraction
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.cadence.android.domain.model.DayScheduleResult
import app.cadence.android.domain.util.WeekRangeFormatter
import app.cadence.android.ui.components.CadenceLineIcons
import app.cadence.android.ui.components.LinenPebbleTone
import app.cadence.android.ui.components.LinenTopBarIconButton
import app.cadence.android.ui.components.linenBentoCardSurface
import app.cadence.android.ui.components.linenPebbleAnchorColor
import app.cadence.android.ui.components.linenPressScale
import app.cadence.android.ui.haptics.LocalLinenHaptics
import app.cadence.android.ui.motion.motionAnchor
import app.cadence.android.ui.motion.rememberEffectiveMotionSpeed
import app.cadence.android.ui.theme.CONTINUOUS_CORNER_MIN_RADIUS_DP
import app.cadence.android.ui.theme.CadenceMotion
import app.cadence.android.ui.theme.ContinuousRoundedCornerShape
import app.cadence.android.ui.theme.DisplayFontFamily
import app.cadence.android.ui.theme.LinenCobaltRadius
import app.cadence.android.ui.theme.LinenCobaltTypography
import app.cadence.android.ui.theme.LinenUiFont
import app.cadence.android.ui.theme.LocalLinenColors
import app.cadence.android.ui.theme.animateCadenceColorAsState
import app.cadence.android.ui.theme.buildContinuousRoundedRectPath
import app.cadence.android.ui.theme.rememberReducedMotion
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import java.time.LocalDate
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.roundToInt
import kotlin.math.tanh

internal val TodayHeroShape = ContinuousRoundedCornerShape(26.dp)
internal val TodayBentoShape = ContinuousRoundedCornerShape(24.dp)
internal val TodayCourseShape = ContinuousRoundedCornerShape(20.dp)
private val TodayDateCellRadius = 14.dp
private val TodayWeekStripSpacing = 2.dp

internal data class TodayHeaderDateDisplay(
    val date: LocalDate,
    val weekNumber: Int,
    val weekText: String?,
    val totalWeeks: Int,
)

/** 「下个有课日」空态预告投影。 */
internal data class TodayNextClassDayPreview(
    val date: LocalDate,
    val firstCourse: TodayCourseUi,
    val courseCount: Int,
)

/** 方案 B/C 共用的紧凑页头：统一单行日期标题 + 周次胶囊 + 右上角添加按钮。 */
@Composable
internal fun TodayPageHeader(
    pageDate: LocalDate,
    weekText: String?,
    weekNumber: Int,
    totalWeeks: Int,
    canAdd: Boolean,
    addAnchorKey: String,
    viewportClipProvider: (() -> Rect?)?,
    onAdd: () -> Unit,
    pagerState: PagerState? = null,
    dateDisplayProvider: ((Int) -> TodayHeaderDateDisplay)? = null,
) {
    val staticDisplay = TodayHeaderDateDisplay(
        date = pageDate,
        weekNumber = weekNumber,
        weekText = weekText,
        totalWeeks = totalWeeks,
    )
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 10.dp, bottom = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (pagerState != null && dateDisplayProvider != null) {
            TodayAnimatedDateArea(
                pagerState = pagerState,
                displayProvider = dateDisplayProvider,
                modifier = Modifier.weight(1f),
            )
        } else {
            TodayDateBlock(
                display = staticDisplay,
                modifier = Modifier.weight(1f),
            )
        }
        Spacer(Modifier.width(10.dp))
        if (canAdd) {
            TodayHeaderAddButton(
                anchorKey = addAnchorKey,
                viewportClipProvider = viewportClipProvider,
                onClick = onAdd,
            )
        }
    }
}

/**
 * 页头日期块内容：按当前日 Pager 的连续滚动位置横向跟手平移。
 * 平移量直接读取 pagerState 的当前页与页内偏移，与下方内容页保持同一动画节奏；
 * `basePage` 仅在跨过整页边界时变化，逐帧只更新 graphicsLayer 平移，不触发页头重组。
 */
@Composable
private fun TodayAnimatedDateArea(
    pagerState: PagerState,
    displayProvider: (Int) -> TodayHeaderDateDisplay,
    modifier: Modifier = Modifier,
) {
    val basePage by remember(pagerState) {
        derivedStateOf {
            floor(pagerState.currentPage + pagerState.currentPageOffsetFraction).toInt()
        }
    }
    val baseDisplay = displayProvider(basePage)
    val nextDisplay = displayProvider(basePage + 1)
    Box(modifier = modifier.clipToBounds()) {
        TodayDateBlock(
            display = baseDisplay,
            modifier = Modifier
                .fillMaxWidth()
                .graphicsLayer {
                    val fraction = pagerPageFraction(pagerState, basePage)
                    translationX = -fraction * size.width
                },
        )
        TodayDateBlock(
            display = nextDisplay,
            modifier = Modifier
                .fillMaxWidth()
                .graphicsLayer {
                    val fraction = pagerPageFraction(pagerState, basePage)
                    translationX = (1f - fraction) * size.width
                },
        )
    }
}

private fun pagerPageFraction(pagerState: PagerState, basePage: Int): Float {
    val continuous = pagerState.currentPage + pagerState.currentPageOffsetFraction
    return (continuous - basePage).coerceIn(0f, 1f)
}

@Composable
private fun TodayDateBlock(
    display: TodayHeaderDateDisplay,
    modifier: Modifier = Modifier,
) {
    val colors = LocalLinenColors.current
    val dateLabel = remember(display.date) {
        "${display.date.monthValue}月${display.date.dayOfMonth}日 " +
            WeekRangeFormatter.dayOfWeekFullLabel(display.date.dayOfWeek.value)
    }
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            modifier = Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = dateLabel,
                color = colors.ink,
                style = LinenCobaltTypography.sectionHead.copy(
                    fontSize = 20.sp,
                    lineHeight = 26.sp,
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false),
            )
            if (display.weekText != null) {
                Spacer(Modifier.width(8.dp))
                Row(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(colors.cobaltSoft)
                        .padding(horizontal = 8.dp, vertical = 3.dp),
                ) {
                    Text(
                        text = display.weekText,
                        color = colors.cobalt,
                        style = LinenCobaltTypography.countPill.copy(
                            fontSize = 10.5.sp,
                            lineHeight = 14.sp,
                        ),
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

/**
 * 今日页头「+ 添加课程」：
 * `motionAnchor` 必须挂在 Jelly 按压形变之外，保证容器从 38dp 正圆按钮的真实静止槽位起飞；
 * 监听滚动视口，按钮滚出可视区时由引擎自动降级为原位微缩淡出。
 */
@Composable
private fun TodayHeaderAddButton(
    anchorKey: String,
    viewportClipProvider: (() -> Rect?)?,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .size(42.dp)
            .motionAnchor(
                key = anchorKey,
                cornerRadiusDp = 21f,
                surfaceColor = linenPebbleAnchorColor(LinenPebbleTone.SECONDARY),
                viewportClipProvider = viewportClipProvider,
                respectBottomOccludingBar = true,
            ),
    ) {
        LinenTopBarIconButton(
            icon = CadenceLineIcons.Plus,
            contentDescription = "添加课程",
            onClick = onClick,
            buttonSize = 42.dp,
            iconSize = 20.dp,
        )
    }
}

/**
 * 7 日周历条：
 * - 支持直接点按或指尖在 `一～日` 上左右跟手拖选切换日期（边界软弹、跨格轻触感、隔离外层 Tab 误滑）；
 * - 非手势拖拽态与下方 `dayPagerState` 共用连续进度（120Hz 零重组）；
 * - 今日日期采用与课表页同源的 `24dp` 实心/轻环圆形徽章。
 */
@Composable
internal fun TodayWeekStrip(
    weekDates: List<LocalDate>,
    selectedDate: LocalDate,
    today: LocalDate,
    hasCourseDates: Set<LocalDate>,
    onSelect: (LocalDate) -> Unit,
    pagerState: PagerState? = null,
) {
    if (weekDates.isEmpty()) return
    val colors = LocalLinenColors.current
    val haptics = LocalLinenHaptics.current
    val scope = rememberCoroutineScope()
    val effectiveSpeed = rememberEffectiveMotionSpeed()
    val reducedMotion = rememberReducedMotion()
    val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val count = weekDates.size
    val maxIndex = (count - 1).coerceAtLeast(0)
    val selectedIndex = weekDates.indexOf(selectedDate).coerceIn(0, maxIndex)
    val weekStartEpochDay = weekDates.first().toEpochDay()
    val todayEpochDay = today.toEpochDay()
    val pillFillColor = colors.lavenderSoft
    val pillBorderColor = colors.cobaltRest

    val latestWeekDates by rememberUpdatedState(weekDates)
    val latestSelectedIndex by rememberUpdatedState(selectedIndex)
    val latestOnSelect by rememberUpdatedState(onSelect)
    val latestHaptics by rememberUpdatedState(haptics)

    var isStripDragging by remember { mutableStateOf(false) }
    var isSettlingFromStrip by remember { mutableStateOf(false) }
    var dragColumnValue by remember { mutableFloatStateOf(selectedIndex.toFloat()) }
    var dragPreviewIndex by remember { mutableIntStateOf(selectedIndex) }
    val settleColumn = remember { Animatable(selectedIndex.toFloat()) }
    val capsuleScale = remember { Animatable(1f) }
    val settleJob = remember { arrayOfNulls<Job>(1) }
    val scaleJob = remember { arrayOfNulls<Job>(1) }
    val settleSpring = remember(effectiveSpeed) {
        CadenceMotion.spatialSpring(CadenceMotion.Spatial.Compact, effectiveSpeed)
    }
    val pressSpring = remember(effectiveSpeed) {
        CadenceMotion.interactivePressDown(effectiveSpeed)
    }
    val releaseSpring = remember(effectiveSpeed) {
        CadenceMotion.interactiveRelease(effectiveSpeed)
    }

    // 切到新的一周时复位拖拽落位状态，交还给 pagerState 追踪
    LaunchedEffect(weekStartEpochDay) {
        settleJob[0]?.cancel()
        isStripDragging = false
        isSettlingFromStrip = false
        settleColumn.snapTo(selectedIndex.toFloat())
        dragColumnValue = selectedIndex.toFloat()
        dragPreviewIndex = selectedIndex
    }

    // 下方日程 Pager 收到用户主动拖拽时，立即中断顶部周历条落位弹簧并交还跟手控制权
    LaunchedEffect(pagerState) {
        val state = pagerState ?: return@LaunchedEffect
        state.interactionSource.interactions.collect { interaction ->
            if (interaction is DragInteraction.Start) {
                settleJob[0]?.cancel()
                isSettlingFromStrip = false
            }
        }
    }

    fun currentVisualColumn(): Float {
        if (isStripDragging) return dragColumnValue
        if (isSettlingFromStrip) return settleColumn.value
        if (pagerState != null) {
            val virtualPage = pagerState.currentPage + pagerState.currentPageOffsetFraction
            val daysFromToday = virtualPage - DAY_PAGER_CENTER
            val candidate = daysFromToday + (todayEpochDay - weekStartEpochDay).toFloat()
            if (candidate in -0.5f..(maxIndex + 0.5f)) return candidate
        }
        return latestSelectedIndex.toFloat()
    }

    fun startStripSettle(
        startColumn: Float,
        targetIndex: Int,
        initialVelocity: Float,
        completedCleanly: Boolean,
        targetDayPage: Int?,
    ) {
        settleJob[0]?.cancel()
        settleJob[0] = scope.launch(start = CoroutineStart.UNDISPATCHED) {
            settleColumn.snapTo(startColumn)
            if (reducedMotion) {
                settleColumn.snapTo(targetIndex.toFloat())
            } else {
                settleColumn.animateTo(
                    targetValue = targetIndex.toFloat(),
                    animationSpec = settleSpring,
                    initialVelocity = if (completedCleanly) initialVelocity else 0f,
                )
            }
            if (completedCleanly && pagerState != null && targetDayPage != null) {
                // 等待下方日 Pager 同步落位到目标页后再交还绘制源，杜绝大跨度拖选松手回跳
                withTimeoutOrNull(800L) {
                    snapshotFlow {
                        pagerState.settledPage == targetDayPage && !pagerState.isScrollInProgress
                    }.first { it }
                }
            }
            isSettlingFromStrip = false
        }
    }

    val gestureModifier = Modifier.pointerInput(count, weekStartEpochDay, isRtl, effectiveSpeed, reducedMotion) {
        if (count <= 1) return@pointerInput
        val touchSlop = viewConfiguration.touchSlop
        val spacingPx = TodayWeekStripSpacing.toPx()
        val maxOverscrollPx = 7.dp.toPx()
        val rtlSign = if (isRtl) -1f else 1f

        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false)
            val pointerId = down.id
            val cellWidth = ((size.width - spacingPx * (count - 1)).coerceAtLeast(1f)) / count
            val stridePx = (cellWidth + spacingPx).coerceAtLeast(1f)
            val maxOverscrollSlots = maxOverscrollPx / stridePx
            val velocityTracker = VelocityTracker()
            velocityTracker.addPosition(down.uptimeMillis, down.position)

            var dragging = false
            var completedCleanly = false
            var cancelledByScroll = false
            var dragStartX = down.position.x
            var dragStartColumn = latestSelectedIndex.toFloat()
            var lastVisualColumn = dragStartColumn
            var lastPreviewIndex = latestSelectedIndex

            try {
                while (true) {
                    val event = awaitPointerEvent()
                    if (event.changes.count { it.pressed } > 1) {
                        cancelledByScroll = true
                        break
                    }
                    val change = event.changes.firstOrNull { it.id == pointerId } ?: break
                    velocityTracker.addPosition(change.uptimeMillis, change.position)
                    if (!change.pressed) {
                        completedCleanly = true
                        if (dragging) change.consume()
                        break
                    }
                    val dx = change.position.x - down.position.x
                    val dy = change.position.y - down.position.y
                    if (!dragging) {
                        if (abs(dy) > touchSlop && abs(dy) > abs(dx)) {
                            cancelledByScroll = true
                            break
                        }
                        if (abs(dx) > touchSlop && abs(dx) >= abs(dy)) {
                            dragging = true
                            settleJob[0]?.cancel()
                            isSettlingFromStrip = false

                            val rawDownCol = floor(down.position.x / stridePx).coerceIn(0f, maxIndex.toFloat())
                            val logicalDownCol = if (isRtl) maxIndex - rawDownCol else rawDownCol
                            val liveCol = currentVisualColumn().coerceIn(0f, maxIndex.toFloat())
                            // 按在当前高亮格附近时从当前格无跳变起步；按在其他日期上拖动时胶囊直接跟到指尖
                            dragStartColumn = if (abs(logicalDownCol - liveCol) <= 0.75f) liveCol else logicalDownCol
                            dragStartX = change.position.x
                            lastVisualColumn = dragStartColumn
                            lastPreviewIndex = dragStartColumn.roundToInt().coerceIn(0, maxIndex)
                            dragColumnValue = dragStartColumn
                            dragPreviewIndex = lastPreviewIndex
                            isStripDragging = true
                            if (!reducedMotion) {
                                scaleJob[0]?.cancel()
                                scaleJob[0] = scope.launch(start = CoroutineStart.UNDISPATCHED) {
                                    capsuleScale.animateTo(1.035f, pressSpring)
                                }
                            }
                            change.consume()
                        }
                    }
                    if (dragging) {
                        change.consume()
                        val deltaSlots = (change.position.x - dragStartX) / stridePx * rtlSign
                        val rawCol = dragStartColumn + deltaSlots
                        val maxF = maxIndex.toFloat()
                        val visualCol = when {
                            rawCol < 0f -> -(maxOverscrollSlots * tanh(-rawCol / maxOverscrollSlots))
                            rawCol > maxF -> maxF + maxOverscrollSlots * tanh((rawCol - maxF) / maxOverscrollSlots)
                            else -> rawCol
                        }
                        lastVisualColumn = visualCol
                        dragColumnValue = visualCol

                        val previewIdx = visualCol.roundToInt().coerceIn(0, maxIndex)
                        if (previewIdx != lastPreviewIndex) {
                            lastPreviewIndex = previewIdx
                            dragPreviewIndex = previewIdx
                            latestHaptics.segmentTick()
                        }
                    }
                }
            } finally {
                if (dragging) {
                    val vxPx = runCatching { velocityTracker.calculateVelocity().x }.getOrDefault(0f)
                    val normalizedVelocity = (vxPx / stridePx * rtlSign).coerceIn(-12f, 12f)
                    val targetIndex = if (completedCleanly) {
                        (lastVisualColumn + normalizedVelocity * 0.10f)
                            .roundToInt()
                            .coerceIn(0, maxIndex)
                    } else {
                        latestSelectedIndex.coerceIn(0, maxIndex)
                    }
                    if (completedCleanly && targetIndex != lastPreviewIndex) {
                        latestHaptics.segmentTick()
                    }
                    dragPreviewIndex = targetIndex
                    isSettlingFromStrip = true
                    isStripDragging = false
                    val targetDate = latestWeekDates.getOrNull(targetIndex)
                    val targetDayPage = targetDate?.let {
                        (DAY_PAGER_CENTER + (it.toEpochDay() - todayEpochDay).toInt())
                            .coerceIn(0, DAY_PAGER_COUNT - 1)
                    }
                    if (completedCleanly && targetIndex != latestSelectedIndex && targetDate != null) {
                        latestOnSelect(targetDate)
                    }
                    startStripSettle(
                        startColumn = lastVisualColumn,
                        targetIndex = targetIndex,
                        initialVelocity = normalizedVelocity,
                        completedCleanly = completedCleanly,
                        targetDayPage = targetDayPage,
                    )
                } else if (completedCleanly && !cancelledByScroll) {
                    val rawTapIdx = floor(down.position.x / stridePx).toInt().coerceIn(0, maxIndex)
                    val logicalTapIdx = if (isRtl) maxIndex - rawTapIdx else rawTapIdx
                    if (logicalTapIdx != latestSelectedIndex) {
                        latestHaptics.tick()
                        latestWeekDates.getOrNull(logicalTapIdx)?.let { latestOnSelect(it) }
                    }
                }
                scaleJob[0]?.cancel()
                scaleJob[0] = scope.launch(start = CoroutineStart.UNDISPATCHED) {
                    if (reducedMotion) {
                        capsuleScale.snapTo(1f)
                    } else {
                        capsuleScale.animateTo(1f, releaseSpring)
                    }
                }
            }
        }
    }

    // 选中日期胶囊：拖拽期读 dragColumnValue，落位期读 settleColumn，静止/翻日态读 pagerState（全程零重组、零逐帧分配）
    val highlightModifier = Modifier.drawWithCache {
        val spacingPx = TodayWeekStripSpacing.toPx()
        val cellWidth = ((size.width - spacingPx * (count - 1)).coerceAtLeast(1f)) / count
        val cellHeight = size.height
        val strokeWidthPx = 1.dp.toPx()
        val halfStroke = strokeWidthPx / 2f
        val cellCornerPx = TodayDateCellRadius.toPx()
        val fillPath = Path()
        buildContinuousRoundedRectPath(
            outPath = fillPath,
            width = cellWidth,
            height = cellHeight,
            topLeftRadius = cellCornerPx,
            topRightRadius = cellCornerPx,
            bottomRightRadius = cellCornerPx,
            bottomLeftRadius = cellCornerPx,
            minSmoothRadiusPx = CONTINUOUS_CORNER_MIN_RADIUS_DP.dp.toPx(),
        )
        val strokePath = Path()
        buildContinuousRoundedRectPath(
            outPath = strokePath,
            width = (cellWidth - strokeWidthPx).coerceAtLeast(1f),
            height = (cellHeight - strokeWidthPx).coerceAtLeast(1f),
            topLeftRadius = (cellCornerPx - halfStroke).coerceAtLeast(0f),
            topRightRadius = (cellCornerPx - halfStroke).coerceAtLeast(0f),
            bottomRightRadius = (cellCornerPx - halfStroke).coerceAtLeast(0f),
            bottomLeftRadius = (cellCornerPx - halfStroke).coerceAtLeast(0f),
            minSmoothRadiusPx = CONTINUOUS_CORNER_MIN_RADIUS_DP.dp.toPx(),
        )
        val strokeStyle = Stroke(width = strokeWidthPx)
        val weekStartToTodayPx = (todayEpochDay - weekStartEpochDay).toFloat()
        val hasPager = pagerState != null
        onDrawBehind {
            val column = when {
                isStripDragging -> dragColumnValue
                isSettlingFromStrip -> settleColumn.value
                hasPager -> {
                    val virtualPage = pagerState.currentPage + pagerState.currentPageOffsetFraction
                    val daysFromToday = virtualPage - DAY_PAGER_CENTER
                    val candidate = daysFromToday + weekStartToTodayPx
                    if (candidate >= -1f && candidate <= count.toFloat()) candidate else Float.NaN
                }
                else -> selectedIndex.toFloat()
            }
            if (!column.isNaN()) {
                val visualCol = if (isRtl) maxIndex - column else column
                val left = visualCol * (cellWidth + spacingPx)
                if (left + cellWidth > 0f && left < size.width) {
                    val s = capsuleScale.value
                    translate(left = left, top = 0f) {
                        scale(scale = s, pivot = androidx.compose.ui.geometry.Offset(cellWidth / 2f, cellHeight / 2f)) {
                            drawPath(path = fillPath, color = pillFillColor)
                            translate(left = halfStroke, top = halfStroke) {
                                drawPath(path = strokePath, color = pillBorderColor, style = strokeStyle)
                            }
                        }
                    }
                }
            }
        }
    }

    val activeHighlightIndex = if (isStripDragging || isSettlingFromStrip) dragPreviewIndex else selectedIndex

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 8.dp, bottom = 12.dp)
            .then(highlightModifier)
            .then(gestureModifier),
        horizontalArrangement = Arrangement.spacedBy(TodayWeekStripSpacing),
    ) {
        weekDates.forEachIndexed { index, date ->
            val selected = index == activeHighlightIndex
            val isTodayCell = date == today
            val hasCourse = date in hasCourseDates
            val weekdayColor by animateCadenceColorAsState(
                targetValue = when {
                    selected -> colors.cardActionAccentFg
                    isTodayCell -> colors.lavenderPeak
                    else -> colors.tertiary
                },
                label = "weekStripWeekdayColor",
            )
            val dateTextColor by animateCadenceColorAsState(
                targetValue = when {
                    isTodayCell && selected -> colors.onCobalt
                    isTodayCell -> colors.lavenderPeak
                    selected -> colors.cardActionAccentFg
                    else -> colors.ink
                },
                label = "weekStripDateColor",
            )
            val dotColor by animateCadenceColorAsState(
                targetValue = if (selected || isTodayCell) colors.lavenderPeak else colors.tertiary.copy(alpha = 0.55f),
                label = "weekStripDotColor",
            )
            val todayBadgeBg by animateCadenceColorAsState(
                targetValue = if (selected) colors.lavenderPeak else colors.lavenderSoft,
                label = "weekStripTodayBg",
            )

            Column(
                modifier = Modifier
                    .weight(1f)
                    .semantics {
                        role = Role.RadioButton
                        this.selected = selected
                        onClick {
                            if (!selected) {
                                latestHaptics.tick()
                                latestOnSelect(date)
                            }
                            true
                        }
                    }
                    .padding(top = 6.dp, bottom = 7.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    text = WeekRangeFormatter.dayOfWeekShortLabel(date.dayOfWeek.value),
                    color = weekdayColor,
                    fontFamily = LinenUiFont,
                    fontSize = 10.sp,
                    fontWeight = if (selected || isTodayCell) FontWeight.SemiBold else FontWeight.Medium,
                    maxLines = 1,
                )
                Spacer(Modifier.height(3.dp))
                Box(
                    modifier = Modifier
                        .size(24.dp)
                        .then(
                            if (isTodayCell) {
                                Modifier
                                    .background(todayBadgeBg, CircleShape)
                                    .then(
                                        if (!selected) {
                                            Modifier.border(0.75.dp, colors.cobaltRest, CircleShape)
                                        } else {
                                            Modifier
                                        },
                                    )
                            } else {
                                Modifier
                            },
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = date.dayOfMonth.toString(),
                        color = dateTextColor,
                        fontFamily = DisplayFontFamily,
                        fontSize = 13.sp,
                        fontWeight = if (selected || isTodayCell) FontWeight.Bold else FontWeight.SemiBold,
                        style = LinenCobaltTypography.countPill,
                        maxLines = 1,
                    )
                }
                Spacer(Modifier.height(4.dp))
                Box(
                    modifier = Modifier.size(4.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    if (hasCourse) {
                        Box(
                            Modifier
                                .size(3.5.dp)
                                .background(dotColor, CircleShape),
                        )
                    }
                }
            }
        }
    }
}

/** 调休替换横幅（两套版式共用，保留原调休信息）。 */
@Composable
internal fun TodaySwapBanner(dayResult: DayScheduleResult) {
    val colors = LocalLinenColors.current
    val replacedFrom = dayResult.replacedFromDate ?: return
    val replacedText = buildString {
        append("调休 · 按 ")
        append("${replacedFrom.monthValue}月${replacedFrom.dayOfMonth}日(")
        append(WeekRangeFormatter.dayOfWeekFullLabel(replacedFrom.dayOfWeek.value))
        append(") 上课")
        dayResult.swapReason?.let { append(" · $it") }
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 14.dp)
            .background(colors.well, LinenCobaltRadius.BannerShape)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = CadenceLineIcons.Info,
            contentDescription = null,
            tint = colors.secondary,
            modifier = Modifier.size(16.dp),
        )
        Spacer(Modifier.width(8.dp))
        Text(
            text = replacedText,
            color = colors.secondary,
            style = LinenCobaltTypography.rowSub,
        )
    }
}

@Composable
internal fun TodayDayOffCard(
    isToday: Boolean,
    reason: String?,
) {
    TodayMessageCard(
        icon = CadenceLineIcons.Weekend,
        title = if (isToday) "今日放假" else "当天放假",
        subtitle = reason?.takeIf { it.isNotBlank() },
    )
}

@Composable
internal fun TodayEmptyCard(dayRelation: TodayDayRelation) {
    TodayMessageCard(
        icon = CadenceLineIcons.CalendarCheck,
        title = if (dayRelation == TodayDayRelation.TODAY) "今日无课" else "当天无课",
        subtitle = null,
    )
}

/** 「下个有课日 / 明日预告」共用的轻量预告区块。 */
@Composable
internal fun TodayNextClassPreviewSection(
    label: String,
    date: LocalDate,
    firstCourse: TodayCourseUi,
    courseCount: Int,
    onJumpToDate: (LocalDate) -> Unit,
) {
    val colors = LocalLinenColors.current
    val haptics = LocalLinenHaptics.current
    val actionInteraction = remember { MutableInteractionSource() }
    val cardInteraction = remember { MutableInteractionSource() }
    val dateLabel = remember(date) {
        "${WeekRangeFormatter.dayOfWeekFullLabel(date.dayOfWeek.value)} " +
            "${date.monthValue}/${date.dayOfMonth}"
    }
    val earlyEight = firstCourse.start?.let { start ->
        start.hour < 8 || (start.hour == 8 && start.minute <= 30)
    } == true
    val previewPillText = buildString {
        append("首节 ${firstCourse.startClock ?: "--:--"}")
        if (earlyEight) append(" · 有早八")
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 2.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = "$label · $dateLabel",
            color = colors.secondary,
            style = LinenCobaltTypography.rowSub.copy(fontWeight = FontWeight.SemiBold),
            modifier = Modifier.weight(1f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Row(
            modifier = Modifier
                .linenPressScale(actionInteraction, pressedScale = 0.985f)
                .clickable(
                    interactionSource = actionInteraction,
                    indication = null,
                    role = Role.Button,
                ) {
                    haptics.tick()
                    onJumpToDate(date)
                }
                .padding(horizontal = 2.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "共 $courseCount 节",
                color = colors.secondary,
                style = LinenCobaltTypography.caption,
                maxLines = 1,
            )
            Icon(
                imageVector = CadenceLineIcons.ChevronRight,
                contentDescription = null,
                tint = colors.tertiary,
                modifier = Modifier.size(14.dp),
            )
        }
    }
    Spacer(Modifier.height(8.dp))
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .linenPressScale(cardInteraction, pressedScale = 0.985f)
            .linenBentoCardSurface(
                shape = TodayCourseShape,
                elevation = 12.dp,
            )
            .clickable(
                interactionSource = cardInteraction,
                indication = null,
                role = Role.Button,
            ) {
                haptics.tick()
                onJumpToDate(date)
            }
            .padding(16.dp),
    ) {
        Row(
            modifier = Modifier
                .clip(CircleShape)
                .background(colors.cobaltSoft)
                .padding(horizontal = 10.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = CadenceLineIcons.AlarmClock,
                contentDescription = null,
                tint = colors.cobalt,
                modifier = Modifier.size(12.dp),
            )
            Spacer(Modifier.width(5.dp))
            Text(
                text = previewPillText,
                color = colors.cobalt,
                style = LinenCobaltTypography.caption.copy(
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                ),
                maxLines = 1,
            )
        }
        Spacer(Modifier.height(10.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = firstCourse.name,
                color = colors.ink,
                style = LinenCobaltTypography.cardTitle.copy(
                    fontSize = 15.sp,
                    lineHeight = 20.sp,
                    fontWeight = FontWeight.Bold,
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = firstCourse.room.ifBlank { "未填教室" },
                color = colors.secondary,
                style = LinenCobaltTypography.rowSub.copy(
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.Medium,
                ),
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun TodayMessageCard(
    icon: ImageVector,
    title: String,
    subtitle: String?,
) {
    val colors = LocalLinenColors.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .linenBentoCardSurface(
                shape = TodayBentoShape,
                elevation = 14.dp,
            )
            .padding(horizontal = 20.dp, vertical = 30.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier
                .size(44.dp)
                .clip(ContinuousRoundedCornerShape(14.dp))
                .background(colors.well),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = colors.secondary,
                modifier = Modifier.size(20.dp),
            )
        }
        Spacer(Modifier.height(12.dp))
        Text(
            text = title,
            color = colors.ink,
            style = LinenCobaltTypography.cardTitle.copy(
                fontSize = 16.sp,
                lineHeight = 22.sp,
                fontWeight = FontWeight.Bold,
            ),
            textAlign = TextAlign.Center,
        )
        if (!subtitle.isNullOrBlank()) {
            Spacer(Modifier.height(4.dp))
            Text(
                text = subtitle,
                color = colors.secondary,
                style = LinenCobaltTypography.rowSub.copy(fontSize = 12.5.sp),
                textAlign = TextAlign.Center,
            )
        }
    }
}
