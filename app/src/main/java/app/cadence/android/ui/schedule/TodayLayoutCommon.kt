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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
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
import app.cadence.android.ui.components.LinenGroupedCard
import app.cadence.android.ui.components.LinenPebbleTone
import app.cadence.android.ui.components.LinenPrimaryButton
import app.cadence.android.ui.components.LinenPrimaryButtonStyle
import app.cadence.android.ui.components.LinenTopBarIconButton
import app.cadence.android.ui.components.linenBentoCardSurface
import app.cadence.android.ui.components.linenPebbleAnchorColor
import app.cadence.android.ui.components.linenPressScale
import app.cadence.android.ui.haptics.LocalLinenHaptics
import app.cadence.android.ui.motion.motionAnchor
import app.cadence.android.ui.motion.motionPressScale
import app.cadence.android.ui.theme.DisplayFontFamily
import app.cadence.android.ui.theme.LinenCobaltRadius
import app.cadence.android.ui.theme.LinenCobaltStroke
import app.cadence.android.ui.theme.LinenCobaltTypography
import app.cadence.android.ui.theme.LinenUiFont
import app.cadence.android.ui.theme.LocalLinenColors
import java.time.LocalDate

internal val TodayHeroShape = RoundedCornerShape(26.dp)
internal val TodayBentoShape = RoundedCornerShape(24.dp)
internal val TodayCourseShape = RoundedCornerShape(20.dp)

/** 方案 B/C 共用的紧凑页头：日期标题 + 周次胶囊/英文周次眉标 + 右上角添加按钮。 */
@Composable
internal fun TodayPageHeader(
    style: TodayLayoutStyle,
    pageDate: LocalDate,
    weekText: String?,
    weekNumber: Int,
    totalWeeks: Int,
    canAdd: Boolean,
    addAnchorKey: String,
    viewportClipProvider: () -> Rect?,
    onAdd: () -> Unit,
) {
    val colors = LocalLinenColors.current
    val dateLabel = remember(pageDate) {
        "${pageDate.monthValue}月${pageDate.dayOfMonth}日 " +
            WeekRangeFormatter.dayOfWeekFullLabel(pageDate.dayOfWeek.value)
    }
    when (style) {
        TodayLayoutStyle.CHRONOS -> Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 10.dp, bottom = 10.dp),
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
                        fontSize = 18.sp,
                        lineHeight = 24.sp,
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                if (weekText != null) {
                    Spacer(Modifier.width(8.dp))
                    Row(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(colors.cobaltSoft)
                            .padding(horizontal = 8.dp, vertical = 3.dp),
                    ) {
                        Text(
                            text = weekText,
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
            Spacer(Modifier.width(10.dp))
            if (canAdd) {
                TodayHeaderAddButton(
                    anchorKey = addAnchorKey,
                    viewportClipProvider = viewportClipProvider,
                    onClick = onAdd,
                )
            }
        }

        TodayLayoutStyle.BENTO -> Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 10.dp, bottom = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val englishDay = pageDate.dayOfWeek.name.take(3)
            val eyebrow = when {
                weekNumber in 1..totalWeeks -> "WEEK $weekNumber · $englishDay"
                weekText != null -> "$weekText · $englishDay"
                else -> englishDay
            }
            // 左侧两行标题整体成组，右侧圆形添加钮与其垂直居中，避免只对齐日期行造成偏上
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = eyebrow,
                    color = colors.secondary,
                    style = LinenCobaltTypography.countPill.copy(
                        fontSize = 11.sp,
                        lineHeight = 15.sp,
                        letterSpacing = 0.8.sp,
                    ),
                    maxLines = 1,
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = dateLabel,
                    color = colors.ink,
                    style = LinenCobaltTypography.sectionHead.copy(
                        fontSize = 20.sp,
                        lineHeight = 26.sp,
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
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
}

/**
 * 今日页头「+ 添加课程」：
 * `motionAnchor` 必须挂在 Jelly 按压形变之外，保证容器从 38dp 正圆按钮的真实静止槽位起飞；
 * 监听滚动视口，按钮滚出可视区时由引擎自动降级为原位微缩淡出。
 */
@Composable
private fun TodayHeaderAddButton(
    anchorKey: String,
    viewportClipProvider: () -> Rect?,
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
            )
            .motionPressScale(),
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

/** 7 日周历条：B 为分组卡片 + 选中整格实心；C 为无卡片极简条 + 选中墨色实心。 */
@Composable
internal fun TodayWeekStrip(
    style: TodayLayoutStyle,
    weekDates: List<LocalDate>,
    selectedDate: LocalDate,
    today: LocalDate,
    hasCourseDates: Set<LocalDate>,
    onSelect: (LocalDate) -> Unit,
) {
    val colors = LocalLinenColors.current
    val haptics = LocalLinenHaptics.current
    when (style) {
        TodayLayoutStyle.CHRONOS -> LinenGroupedCard(
            modifier = Modifier.padding(bottom = 16.dp),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(6.dp),
                horizontalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                weekDates.forEach { date ->
                    val selected = date == selectedDate
                    val isTodayCell = date == today
                    val hasCourse = date in hasCourseDates
                    val interaction = remember(date) { MutableInteractionSource() }
                    val cellShape = RoundedCornerShape(14.dp)
                    val weekdayColor = when {
                        selected -> colors.lavenderPeak
                        isTodayCell -> colors.lavenderPeak
                        else -> colors.tertiary
                    }
                    val numberColor = when {
                        selected -> colors.ink
                        isTodayCell -> colors.lavenderPeak
                        else -> colors.ink
                    }
                    val dotColor = if (selected || isTodayCell) colors.lavenderPeak else colors.tertiary.copy(alpha = 0.65f)
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .linenPressScale(interaction, pressedScale = 0.97f)
                            .clip(cellShape)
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
                            .drawBehind {
                                if (selected) {
                                    // 标志性「顶部亮紫 cap + 向下消融紫雾」光柱
                                    drawRect(brush = colors.lavenderMistBrush)
                                    val capH = 3.dp.toPx()
                                    val capInset = 4.dp.toPx()
                                    val capW = (size.width - capInset * 2f).coerceAtLeast(0f)
                                    drawRoundRect(
                                        color = colors.lavenderPeak,
                                        topLeft = Offset(capInset, 0f),
                                        size = Size(capW, capH),
                                        cornerRadius = CornerRadius(capH / 2f, capH / 2f),
                                    )
                                }
                            }
                            .padding(vertical = 8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text(
                            text = WeekRangeFormatter.dayOfWeekShortLabel(date.dayOfWeek.value),
                            color = weekdayColor,
                            fontFamily = LinenUiFont,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                        )
                        Spacer(Modifier.height(3.dp))
                        Text(
                            text = date.dayOfMonth.toString(),
                            color = numberColor,
                            fontFamily = DisplayFontFamily,
                            fontSize = 13.sp,
                            fontWeight = if (selected || isTodayCell) FontWeight.Bold else FontWeight.SemiBold,
                            style = LinenCobaltTypography.countPill,
                            maxLines = 1,
                        )
                        Spacer(Modifier.height(4.dp))
                        Box(
                            modifier = Modifier.size(4.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            if (hasCourse) {
                                Box(Modifier.size(3.5.dp).background(dotColor, CircleShape))
                            }
                        }
                    }
                }
            }
        }

        TodayLayoutStyle.BENTO -> Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 8.dp, bottom = 14.dp),
            horizontalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            weekDates.forEach { date ->
                val selected = date == selectedDate
                val isTodayCell = date == today
                val hasCourse = date in hasCourseDates
                val interaction = remember(date) { MutableInteractionSource() }
                val cellShape = RoundedCornerShape(14.dp)
                val contentColor = when {
                    selected -> colors.ink
                    isTodayCell -> colors.lavenderPeak
                    else -> colors.ink
                }
                val weekdayColor = when {
                    selected -> colors.lavenderPeak
                    isTodayCell -> colors.lavenderPeak.copy(alpha = 0.85f)
                    else -> colors.tertiary
                }
                val dotColor = if (selected || isTodayCell) colors.lavenderPeak else colors.tertiary.copy(alpha = 0.65f)
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .linenPressScale(interaction, pressedScale = 0.97f)
                        .clip(cellShape)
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
                        .drawBehind {
                            if (selected) {
                                // 标志性「顶部 3dp 亮紫 cap + 向下消融紫雾」光柱
                                drawRect(brush = colors.lavenderMistBrush)
                                val capH = 3.dp.toPx()
                                val capInset = 4.dp.toPx()
                                val capW = (size.width - capInset * 2f).coerceAtLeast(0f)
                                drawRoundRect(
                                    color = colors.lavenderPeak,
                                    topLeft = Offset(capInset, 0f),
                                    size = Size(capW, capH),
                                    cornerRadius = CornerRadius(capH / 2f, capH / 2f),
                                )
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
        title = if (isToday) "今日放假休息" else "当天放假休息",
        subtitle = reason ?: "按调休安排，今天没有课程",
        onAdd = null,
    )
}

@Composable
internal fun TodayEmptyCard(
    style: TodayLayoutStyle,
    isToday: Boolean,
    addAnchorKey: String,
    viewportClipProvider: () -> Rect?,
    onAdd: () -> Unit,
) {
    val colors = LocalLinenColors.current
    val title = when {
        style == TodayLayoutStyle.CHRONOS && isToday -> "今天没有安排课程"
        style == TodayLayoutStyle.BENTO && isToday -> "今日光谱全空"
        else -> "当天暂无课程"
    }
    val subtitle = when {
        style == TodayLayoutStyle.CHRONOS && isToday -> "享受自由支配的一天吧"
        style == TodayLayoutStyle.BENTO && isToday -> "没有任何课程安排"
        else -> "切换日期看看其他安排"
    }
    TodayMessageCard(
        icon = CadenceLineIcons.CalendarCheck,
        title = title,
        subtitle = subtitle,
        addAnchorKey = addAnchorKey,
        viewportClipProvider = viewportClipProvider,
        onAdd = onAdd,
    )
}

@Composable
private fun TodayMessageCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onAdd: (() -> Unit)?,
    addAnchorKey: String? = null,
    viewportClipProvider: (() -> Rect?)? = null,
) {
    val colors = LocalLinenColors.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .linenBentoCardSurface(
                shape = TodayBentoShape,
                elevation = 14.dp,
            )
            .padding(horizontal = 24.dp, vertical = 28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = colors.secondary,
            modifier = Modifier.size(24.dp),
        )
        Spacer(Modifier.height(10.dp))
        Text(
            text = title,
            color = colors.ink,
            style = LinenCobaltTypography.cardTitle,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = subtitle,
            color = colors.secondary,
            style = LinenCobaltTypography.rowSub,
            textAlign = TextAlign.Center,
        )
        if (onAdd != null) {
            Spacer(Modifier.height(16.dp))
            val buttonAnchor = if (addAnchorKey != null) {
                Modifier
                    .motionAnchor(
                        key = addAnchorKey,
                        cornerRadiusDp = 21f,
                        surfaceColor = linenPebbleAnchorColor(LinenPebbleTone.HIGH_CONTRAST),
                        accentColor = Color.Transparent,
                        viewportClipProvider = viewportClipProvider,
                        respectBottomOccludingBar = true,
                    )
                    .motionPressScale()
            } else {
                Modifier
            }
            Box(modifier = buttonAnchor) {
                LinenPrimaryButton(
                    text = "添加课程",
                    leadingIcon = CadenceLineIcons.PlusBold,
                    style = LinenPrimaryButtonStyle.PILL,
                    pebbleTone = LinenPebbleTone.HIGH_CONTRAST,
                    onClick = onAdd,
                )
            }
        }
    }
}
