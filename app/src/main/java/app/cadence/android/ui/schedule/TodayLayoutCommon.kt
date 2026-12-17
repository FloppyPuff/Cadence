package app.cadence.android.ui.schedule

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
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
import app.cadence.android.ui.theme.CONTINUOUS_CORNER_MIN_RADIUS_DP
import app.cadence.android.ui.theme.ContinuousRoundedCornerShape
import app.cadence.android.ui.theme.DisplayFontFamily
import app.cadence.android.ui.theme.LinenCobaltRadius
import app.cadence.android.ui.theme.LinenCobaltStroke
import app.cadence.android.ui.theme.LinenCobaltTypography
import app.cadence.android.ui.theme.LinenUiFont
import app.cadence.android.ui.theme.LocalLinenColors
import app.cadence.android.ui.theme.buildContinuousRoundedRectPath
import java.time.LocalDate
import kotlin.math.floor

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

/** 7 日周历条：两套版式统一为无卡片极简条 + 连续移动的顶部光柱与柔和选中底。 */
@Composable
internal fun TodayWeekStrip(
    weekDates: List<LocalDate>,
    selectedDate: LocalDate,
    today: LocalDate,
    hasCourseDates: Set<LocalDate>,
    onSelect: (LocalDate) -> Unit,
    pagerState: PagerState? = null,
) {
    val colors = LocalLinenColors.current
    val haptics = LocalLinenHaptics.current
    val selectedIndex = weekDates.indexOf(selectedDate).coerceAtLeast(0)
    val weekStartEpochDay = weekDates.firstOrNull()?.toEpochDay() ?: 0L
    val todayEpochDay = today.toEpochDay()
    // 选中日期光柱与日 Pager 共用同一连续滚动进度：逐帧仅在绘制阶段读取 pagerState 与缓存路径，零重组、零逐帧分配
    val highlightModifier = Modifier.drawWithCache {
        val spacingPx = TodayWeekStripSpacing.toPx()
        val cellWidth = ((size.width - spacingPx * 6f).coerceAtLeast(1f)) / 7f
        val cellHeight = size.height
        val cellCornerPx = TodayDateCellRadius.toPx()
        val cellPath = Path()
        buildContinuousRoundedRectPath(
            outPath = cellPath,
            width = cellWidth,
            height = cellHeight,
            topLeftRadius = cellCornerPx,
            topRightRadius = cellCornerPx,
            bottomRightRadius = cellCornerPx,
            bottomLeftRadius = cellCornerPx,
            minSmoothRadiusPx = CONTINUOUS_CORNER_MIN_RADIUS_DP.dp.toPx(),
        )
        val capHeight = 3.dp.toPx()
        val capInset = 4.dp.toPx()
        val capWidth = (cellWidth - capInset * 2f).coerceAtLeast(0f)
        val weekStartToTodayPx = (todayEpochDay - weekStartEpochDay).toFloat()
        val hasPager = pagerState != null && weekDates.isNotEmpty()
        onDrawBehind {
            val column = if (hasPager) {
                val virtualPage = pagerState.currentPage + pagerState.currentPageOffsetFraction
                val daysFromToday = virtualPage - DAY_PAGER_CENTER
                val candidate = daysFromToday + weekStartToTodayPx
                if (candidate >= -1f && candidate <= 7f) candidate else Float.NaN
            } else {
                selectedIndex.toFloat()
            }
            if (!column.isNaN()) {
                val left = column * (cellWidth + spacingPx)
                if (left + cellWidth > 0f && left < size.width) {
                    translate(left = left, top = 0f) {
                        clipPath(cellPath) {
                            drawRect(
                                brush = colors.lavenderMistBrush,
                                topLeft = Offset.Zero,
                                size = Size(cellWidth, cellHeight),
                            )
                        }
                        drawRoundRect(
                            color = colors.lavenderPeak,
                            topLeft = Offset(capInset, 0f),
                            size = Size(capWidth, capHeight),
                            cornerRadius = CornerRadius(capHeight / 2f, capHeight / 2f),
                        )
                    }
                }
            }
        }
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 8.dp, bottom = 12.dp)
            .then(highlightModifier),
        horizontalArrangement = Arrangement.spacedBy(TodayWeekStripSpacing),
    ) {
        weekDates.forEach { date ->
            val selected = date == selectedDate
            val isTodayCell = date == today
            val hasCourse = date in hasCourseDates
            val interaction = remember(date) { MutableInteractionSource() }
            val contentColor = when {
                selected -> colors.ink
                isTodayCell -> colors.lavenderPeak
                else -> colors.ink
            }
            val weekdayColor = when {
                selected -> colors.lavenderPeak
                isTodayCell -> colors.lavenderPeak
                else -> colors.tertiary
            }
            val dotColor = if (selected || isTodayCell) colors.lavenderPeak else colors.tertiary.copy(alpha = 0.65f)
            Column(
                modifier = Modifier
                    .weight(1f)
                    .linenPressScale(interaction, pressedScale = 0.97f)
                    .clickable(
                        interactionSource = interaction,
                        indication = null,
                        role = Role.RadioButton,
                    ) {
                        if (!selected) {
                            haptics.tick()
                            onSelect(date)
                        }
                    }
                    .padding(vertical = 7.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    text = WeekRangeFormatter.dayOfWeekShortLabel(date.dayOfWeek.value),
                    color = weekdayColor,
                    fontFamily = LinenUiFont,
                    fontSize = 10.sp,
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                    maxLines = 1,
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = date.dayOfMonth.toString(),
                    color = contentColor,
                    fontFamily = DisplayFontFamily,
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.Bold,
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
        append("调休安排 · 按 ")
        append("${replacedFrom.monthValue}月${replacedFrom.dayOfMonth}日(")
        append(WeekRangeFormatter.dayOfWeekFullLabel(replacedFrom.dayOfWeek.value))
        append(") 课表上课")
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
    val subtitle = when (dayRelation) {
        TodayDayRelation.TODAY -> "自由安排今天的时间"
        TodayDayRelation.PAST -> "当日无排课记录"
        TodayDayRelation.FUTURE -> "暂无排课安排"
    }
    TodayMessageCard(
        icon = CadenceLineIcons.CalendarCheck,
        title = "当天无课",
        subtitle = subtitle,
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
                text = "共 $courseCount 个时段",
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
                text = firstCourse.room.ifBlank { "地点待定" },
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
