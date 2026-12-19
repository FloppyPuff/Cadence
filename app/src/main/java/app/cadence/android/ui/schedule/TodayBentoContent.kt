package app.cadence.android.ui.schedule

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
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
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.cadence.android.domain.model.CourseConflictGroup
import app.cadence.android.ui.components.CadenceLineIcons
import app.cadence.android.ui.components.linenBentoCardSurface
import app.cadence.android.ui.haptics.LocalLinenHaptics
import app.cadence.android.ui.motion.motionAnchor
import app.cadence.android.ui.motion.motionPressScale
import app.cadence.android.ui.theme.DisplayFontFamily
import app.cadence.android.ui.theme.LinenCobaltStroke
import app.cadence.android.ui.theme.LinenCobaltTypography
import app.cadence.android.ui.motion.rememberEffectiveMotionSpeed
import app.cadence.android.ui.theme.CadenceMotion
import app.cadence.android.ui.theme.LinenCoursePalette
import app.cadence.android.ui.theme.LocalLinenColors
import app.cadence.android.ui.theme.rememberReducedMotion
import java.time.LocalTime
import kotlin.math.roundToInt

private data class BentoBlock(
    val startFraction: Float,
    val widthFraction: Float,
    val color: Color,
)

private const val SPECTRUM_START_MINUTES = 8 * 60
private const val SPECTRUM_EXTENDED_THRESHOLD_MINUTES = 20 * 60
private const val SPECTRUM_DEFAULT_END_MINUTES = 20 * 60
private const val SPECTRUM_EXTENDED_END_MINUTES = 22 * 60

/**
 * 方案 C 的晨昏微光：按真实时段在页面顶部叠一层极淡的环境光，
 * 08:00–11:00 晨曦暖蜜、11:00–17:00 午后纸白、17:00 后暮色陶土。
 * 仅在 C 版式绘制，静态径向渐变，无实时模糊。
 */
@Composable
internal fun TodayAmbientGlow(
    nowTime: LocalTime,
    modifier: Modifier = Modifier,
) {
    val colors = LocalLinenColors.current
    val isChristmas = app.cadence.android.ui.theme.LocalColorScheme.current ==
        app.cadence.android.ui.theme.LinenColorScheme.CHRISTMAS
    val effectiveSpeed = rememberEffectiveMotionSpeed()
    val reducedMotion = rememberReducedMotion()
    val minutes = nowTime.hour * 60 + nowTime.minute
    val targetColor = if (isChristmas) {
        when {
            minutes < 17 * 60 -> Color(0xFFD6A24C).copy(alpha = if (colors.isDark) 0.12f else 0.14f)
            else -> colors.cobalt.copy(alpha = if (colors.isDark) 0.16f else 0.11f)
        }
    } else {
        when {
            minutes < 11 * 60 -> colors.warning.copy(alpha = if (colors.isDark) 0.10f else 0.16f)
            minutes < 17 * 60 -> colors.secondary.copy(alpha = if (colors.isDark) 0.05f else 0.035f)
            else -> colors.cobalt.copy(alpha = if (colors.isDark) 0.14f else 0.10f)
        }
    }
    val glowColor by animateColorAsState(
        targetValue = targetColor,
        animationSpec = if (reducedMotion) {
            snap()
        } else {
            CadenceMotion.Effects.colorTween(effectiveSpeed, baseMs = 700)
        },
        label = "todayAmbientGlow",
    )
    Box(
        modifier = modifier.drawBehind {
            if (glowColor.alpha <= 0.001f) return@drawBehind
            drawRect(
                brush = Brush.radialGradient(
                    colors = listOf(glowColor, glowColor.copy(alpha = 0f)),
                    center = Offset(size.width / 2f, 0f),
                    radius = size.height,
                ),
            )
        },
    )
}

/**
 * 方案 C「晨昏 Bento」主体：
 * - 顶部今日节奏光谱按真实时间比例绘制课程色块与当前时刻指针；
 * - 三枚微指标（堂数 / 总课时 / 实验课程）；
 * - 课程卡以实线/虚线左轨区分理论课与实验课，并用每节小竖条表达课时体量。
 */
@Composable
internal fun TodayBentoBody(
    dayRelation: TodayDayRelation,
    uiCourses: List<TodayCourseUi>,
    nowTime: LocalTime,
    sourceTag: String,
    viewportClipProvider: () -> Rect?,
    onOpenCourseDetail: (CourseConflictGroup, String) -> Unit,
    onRequestCourseMenu: (CourseConflictGroup, String, String) -> Unit,
) {
    val colors = LocalLinenColors.current
    val haptics = LocalLinenHaptics.current
    val isToday = dayRelation == TodayDayRelation.TODAY
    val labAccent = remember(colors.isDark, colors.success, colors.secondary) {
        lerp(colors.success, colors.secondary, 0.55f)
    }
    val phases = remember(uiCourses, nowTime, dayRelation) {
        uiCourses.map { course ->
            course.phaseFor(if (dayRelation == TodayDayRelation.TODAY) nowTime else null, dayRelation)
        }
    }
    val totalPeriods = remember(uiCourses) { uiCourses.sumOf { it.periods } }
    val labCount = remember(uiCourses) { uiCourses.count { it.isLab } }
    val theoryCount = uiCourses.size - labCount
    val remainingPeriods = remember(uiCourses, phases) {
        uiCourses.indices.sumOf { index ->
            if (phases[index] == TodayCoursePhase.DONE) 0 else uiCourses[index].periods
        }
    }

    // 默认严格使用 08:00–20:00 四小时等距刻度；仅当最晚课程确实晚于 20:00 才扩展到 22:00
    val maxEndMinutes = remember(uiCourses) {
        uiCourses.mapNotNull { course ->
            course.end?.let { it.hour * 60 + it.minute }
        }.maxOrNull() ?: (SPECTRUM_EXTENDED_THRESHOLD_MINUTES + 1)
    }
    val spectrumEndMinutes = if (maxEndMinutes > SPECTRUM_EXTENDED_THRESHOLD_MINUTES) {
        SPECTRUM_EXTENDED_END_MINUTES
    } else {
        SPECTRUM_DEFAULT_END_MINUTES
    }
    val spectrumSpanMinutes = spectrumEndMinutes - SPECTRUM_START_MINUTES
    val blocks = remember(uiCourses, colors.lavenderPeak, labAccent, spectrumEndMinutes) {
        uiCourses.mapNotNull { course ->
            val start = course.start ?: return@mapNotNull null
            val end = course.end ?: return@mapNotNull null
            val startMinutes = (start.hour * 60 + start.minute)
                .coerceIn(SPECTRUM_START_MINUTES, spectrumEndMinutes)
            val endMinutes = (end.hour * 60 + end.minute)
                .coerceIn(SPECTRUM_START_MINUTES, spectrumEndMinutes)
            if (endMinutes <= startMinutes) return@mapNotNull null
            BentoBlock(
                startFraction = (startMinutes - SPECTRUM_START_MINUTES).toFloat() / spectrumSpanMinutes,
                widthFraction = (endMinutes - startMinutes).toFloat() / spectrumSpanMinutes,
                color = if (course.isLab) labAccent else colors.lavenderPeak,
            )
        }
    }
    val nowMinutes = nowTime.hour * 60 + nowTime.minute
    val needleFraction = if (
        isToday && nowMinutes in SPECTRUM_START_MINUTES..spectrumEndMinutes
    ) {
        (nowMinutes - SPECTRUM_START_MINUTES).toFloat() / spectrumSpanMinutes
    } else {
        null
    }
    val nowTimeText = remember(nowTime) {
        "%02d:%02d".format(nowTime.hour, nowTime.minute)
    }
    val axisTicks = remember(spectrumEndMinutes) {
        val span = (spectrumEndMinutes - SPECTRUM_START_MINUTES).toFloat()
        if (spectrumEndMinutes == SPECTRUM_EXTENDED_END_MINUTES) {
            listOf(
                "08:00" to 0f,
                "12:00" to (4 * 60) / span,
                "16:00" to (8 * 60) / span,
                "20:00" to (12 * 60) / span,
                "22:00" to 1f,
            )
        } else {
            listOf(
                "08:00" to 0f,
                "12:00" to (4 * 60) / span,
                "16:00" to (8 * 60) / span,
                "20:00" to 1f,
            )
        }
    }

    val specTitle = "课程分布"
    val kpi1Label = "课程数"
    val kpi3Value: String
    val kpi3Label: String
    val kpi3Small: Boolean
    when (dayRelation) {
        TodayDayRelation.TODAY -> {
            if (remainingPeriods <= 0) {
                kpi3Label = "状态"
                kpi3Value = "已结束"
                kpi3Small = true
            } else {
                kpi3Label = "剩余课时"
                kpi3Value = remainingPeriods.toString()
                kpi3Small = false
            }
        }
        TodayDayRelation.PAST -> {
            kpi3Label = "状态"
            kpi3Value = "已结束"
            kpi3Small = true
        }
        TodayDayRelation.FUTURE -> {
            kpi3Label = "首节"
            kpi3Value = uiCourses.firstOrNull()?.startClock ?: "--:--"
            kpi3Small = true
        }
    }

    val openDetail: (TodayCourseUi) -> Unit = remember(onOpenCourseDetail, sourceTag, haptics) {
        { course ->
            haptics.click()
            onOpenCourseDetail(
                CourseConflictGroup(
                    primary = course.item,
                    allItems = listOf(course.item),
                    spanStartNode = course.startNode,
                    spanEndNode = course.endNode,
                ),
                sourceTag,
            )
        }
    }
    val requestMenu: (TodayCourseUi) -> Unit = remember(onRequestCourseMenu, sourceTag) {
        { course ->
            onRequestCourseMenu(
                CourseConflictGroup(
                    primary = course.item,
                    allItems = listOf(course.item),
                    spanStartNode = course.startNode,
                    spanEndNode = course.endNode,
                ),
                sourceTag,
                course.anchorKey(sourceTag),
            )
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .linenBentoCardSurface(
                shape = TodayBentoShape,
                elevation = 14.dp,
            )
            .padding(16.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = specTitle,
                color = colors.secondary,
                style = LinenCobaltTypography.caption.copy(
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                ),
                modifier = Modifier.weight(1f),
            )
            BentoLegendDot(color = colors.lavenderPeak, label = "理论", count = theoryCount)
            Spacer(Modifier.width(12.dp))
            BentoLegendDot(color = labAccent, label = "实验", count = labCount)
        }
        Spacer(Modifier.height(10.dp))
        Layout(
            modifier = Modifier
                .fillMaxWidth()
                .height(42.dp)
                .drawBehind {
                    val trackTop = 22.dp.toPx()
                    val trackHeight = 16.dp.toPx()
                    val trackRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx())
                    drawRoundRect(
                        color = colors.well,
                        topLeft = Offset(0f, trackTop),
                        size = Size(size.width, trackHeight),
                        cornerRadius = trackRadius,
                    )
                    blocks.forEach { block ->
                        val left = size.width * block.startFraction
                        val blockWidth = (size.width * block.widthFraction)
                            .coerceAtLeast(2.dp.toPx())
                            .coerceAtMost((size.width - left).coerceAtLeast(0f))
                        if (blockWidth > 0f) {
                            drawRoundRect(
                                brush = Brush.verticalGradient(
                                    colorStops = arrayOf(
                                        0f to block.color.copy(alpha = if (colors.isDark) 0.42f else 0.36f),
                                        0.7f to block.color.copy(alpha = 0.14f),
                                        1f to block.color.copy(alpha = 0.04f),
                                    ),
                                    startY = trackTop,
                                    endY = trackTop + trackHeight,
                                ),
                                topLeft = Offset(left, trackTop),
                                size = Size(blockWidth, trackHeight),
                                cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx()),
                            )
                            drawRoundRect(
                                color = block.color,
                                topLeft = Offset(left, trackTop),
                                size = Size(blockWidth, 2.5.dp.toPx()),
                                cornerRadius = CornerRadius(1.25.dp.toPx(), 1.25.dp.toPx()),
                            )
                        }
                    }
                    if (needleFraction != null) {
                        val x = size.width * needleFraction
                        drawLine(
                            color = colors.ink,
                            start = Offset(x, 21.dp.toPx()),
                            end = Offset(x, trackTop + trackHeight + 1.5.dp.toPx()),
                            strokeWidth = 1.5.dp.toPx(),
                            cap = StrokeCap.Round,
                        )
                        drawCircle(
                            color = colors.card,
                            radius = 5.dp.toPx(),
                            center = Offset(x, trackTop),
                        )
                        drawCircle(
                            color = colors.ink,
                            radius = 3.dp.toPx(),
                            center = Offset(x, trackTop),
                        )
                    }
                },
            content = {
                if (needleFraction != null) {
                    Text(
                        text = nowTimeText,
                        color = colors.paper,
                        style = LinenCobaltTypography.countPill.copy(
                            fontSize = 9.5.sp,
                            lineHeight = 12.sp,
                            fontWeight = FontWeight.Bold,
                        ),
                        maxLines = 1,
                        modifier = Modifier
                            .clip(RoundedCornerShape(5.dp))
                            .background(colors.ink)
                            .padding(horizontal = 5.dp, vertical = 1.5.dp),
                    )
                }
            },
        ) { measurables, constraints ->
            val width = constraints.maxWidth
            val height = constraints.maxHeight
            val placeable = measurables.firstOrNull()?.measure(Constraints())
            layout(width, height) {
                if (placeable != null && needleFraction != null) {
                    val centerX = width * needleFraction
                    val x = (centerX - placeable.width / 2f)
                        .roundToInt()
                        .coerceIn(0, (width - placeable.width).coerceAtLeast(0))
                    placeable.place(x, 0)
                }
            }
        }
        Spacer(Modifier.height(4.dp))
        SpectrumTimeAxis(ticks = axisTicks)
        Spacer(Modifier.height(14.dp))
        Row(modifier = Modifier.fillMaxWidth()) {
            BentoMetric(value = uiCourses.size.toString(), label = kpi1Label, modifier = Modifier.weight(1f))
            BentoMetric(value = totalPeriods.toString(), label = "总课时", modifier = Modifier.weight(1f))
            BentoMetric(
                value = kpi3Value,
                label = kpi3Label,
                smallText = kpi3Small,
                modifier = Modifier.weight(1f),
            )
        }
    }

    Spacer(Modifier.height(12.dp))

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        uiCourses.forEachIndexed { index, course ->
            TodayBentoCourseCard(
                course = course,
                phase = phases[index],
                labAccent = labAccent,
                sourceTag = sourceTag,
                viewportClipProvider = viewportClipProvider,
                onClick = { openDetail(course) },
                onLongClick = { requestMenu(course) },
            )
        }
    }
}

/** 线性时间刻度轴：按真实分钟比例定位首/中/末刻度，避免均分错位。 */
@Composable
private fun SpectrumTimeAxis(ticks: List<Pair<String, Float>>) {
    val colors = LocalLinenColors.current
    val style = LinenCobaltTypography.monoSmall.copy(fontSize = 9.5.sp)
    Layout(
        modifier = Modifier.fillMaxWidth(),
        content = {
            ticks.forEach { (label, _) ->
                Text(
                    text = label,
                    color = colors.tertiary,
                    style = style,
                    maxLines = 1,
                )
            }
        },
    ) { measurables, constraints ->
        val width = constraints.maxWidth
        val placeables = measurables.map { it.measure(Constraints()) }
        val height = placeables.maxOfOrNull { it.height } ?: 0
        layout(width, height) {
            placeables.forEachIndexed { index, placeable ->
                val fraction = ticks[index].second
                val x = when (index) {
                    0 -> 0
                    placeables.lastIndex -> (width - placeable.width).coerceAtLeast(0)
                    else -> (width * fraction - placeable.width / 2f)
                        .roundToInt()
                        .coerceIn(0, (width - placeable.width).coerceAtLeast(0))
                }
                placeable.place(
                    x = x,
                    y = ((height - placeable.height) / 2f).roundToInt().coerceAtLeast(0),
                )
            }
        }
    }
}

@Composable
private fun BentoLegendDot(
    color: Color,
    label: String,
    count: Int,
) {
    val colors = LocalLinenColors.current
    val dimmed = count == 0
    Row(
        modifier = Modifier.graphicsLayer { alpha = if (dimmed) 0.45f else 1f },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(7.dp)
                .clip(RoundedCornerShape(2.5.dp))
                .background(color),
        )
        Spacer(Modifier.width(4.dp))
        Text(
            text = "$label $count",
            color = colors.secondary,
            style = LinenCobaltTypography.caption.copy(fontSize = 10.5.sp),
            maxLines = 1,
        )
    }
}

@Composable
private fun BentoMetric(
    value: String,
    label: String,
    modifier: Modifier = Modifier,
    smallText: Boolean = false,
) {
    val colors = LocalLinenColors.current
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = value,
            color = colors.ink,
            style = LinenCobaltTypography.countPill.copy(
                fontSize = if (smallText) 14.sp else 17.sp,
                lineHeight = if (smallText) 20.sp else 22.sp,
                fontWeight = FontWeight.Bold,
            ),
            maxLines = 1,
        )
        Spacer(Modifier.height(3.dp))
        Text(
            text = label,
            color = colors.secondary,
            style = LinenCobaltTypography.caption.copy(fontSize = 11.sp),
            maxLines = 1,
        )
    }
}

@Composable
private fun TodayBentoCourseCard(
    course: TodayCourseUi,
    phase: TodayCoursePhase,
    labAccent: Color,
    sourceTag: String,
    viewportClipProvider: () -> Rect?,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
) {
    val colors = LocalLinenColors.current
    val interaction = remember { MutableInteractionSource() }
    val anchorKey = course.anchorKey(sourceTag)
    val isDone = phase == TodayCoursePhase.DONE
    val isOngoing = phase == TodayCoursePhase.ONGOING
    val isMenuFocused = LocalActiveContextMenuAnchorKey.current == anchorKey
    val reducedMotion = rememberReducedMotion()
    val contentAlpha by animateFloatAsState(
        targetValue = if (isDone && !isMenuFocused) 0.58f else 1f,
        animationSpec = if (reducedMotion) snap() else tween(durationMillis = 160),
        label = "bentoCourseContentAlpha",
    )
    val isLab = course.isLab
    val colorScheme = app.cadence.android.ui.theme.LocalColorScheme.current
    val courseStyle = remember(course.item.course.colorHex, colors.isDark, colorScheme) {
        LinenCoursePalette.resolveCardStyle(
            colorHex = course.item.course.colorHex,
            isDark = colors.isDark,
            cardAlpha = 1f,
            scheme = colorScheme,
        )
    }
    val courseAccent = courseStyle.accentBar
    val courseAccentText = remember(courseAccent, colors.ink, colors.isDark) {
        if (colors.isDark) courseAccent else lerp(courseAccent, colors.ink, 0.22f)
    }
    val borderColor = if (isOngoing) courseAccent else colors.hairline
    val borderWidth = if (isOngoing) 0.9.dp else LinenCobaltStroke.hairline

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .motionAnchor(
                key = anchorKey,
                cornerRadiusDp = 20f,
                surfaceColor = colors.card,
                accentColor = Color.Transparent,
                viewportClipProvider = viewportClipProvider,
                respectBottomOccludingBar = true,
            )
            .motionPressScale(suppressPressed = isMenuFocused)
            .linenBentoCardSurface(
                shape = TodayCourseShape,
                backgroundColor = colors.card,
                elevation = 12.dp,
                darkBorderWidth = borderWidth,
                darkBorderColor = borderColor,
            )
            .combinedClickable(
                interactionSource = interaction,
                indication = null,
                role = Role.Button,
                onClick = onClick,
                onLongClick = onLongClick,
            )
            .drawBehind {
                val x = 6.dp.toPx()
                val top = 12.dp.toPx()
                val bottom = size.height - 12.dp.toPx()
                if (bottom <= top) return@drawBehind
                drawRoundRect(
                    color = courseAccent,
                    topLeft = Offset(x - 1.5.dp.toPx(), top),
                    size = Size(3.dp.toPx(), bottom - top),
                    cornerRadius = CornerRadius(1.5.dp.toPx(), 1.5.dp.toPx()),
                )
            }
            .padding(start = 16.dp, end = 14.dp, top = 13.dp, bottom = 13.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .graphicsLayer { alpha = contentAlpha },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.width(44.dp)) {
                Text(
                    text = course.startClock ?: "--:--",
                    color = if (isDone) colors.tertiary else colors.ink,
                    fontFamily = DisplayFontFamily,
                    fontSize = 13.5.sp,
                    lineHeight = 17.sp,
                    fontWeight = FontWeight.Bold,
                    style = LinenCobaltTypography.countPill,
                    maxLines = 1,
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = course.endClock ?: "--:--",
                    color = colors.tertiary,
                    style = LinenCobaltTypography.monoSmall.copy(fontSize = 10.5.sp),
                    maxLines = 1,
                )
            }
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = course.name,
                        color = colors.ink,
                        style = LinenCobaltTypography.cardTitle.copy(
                            fontSize = 14.5.sp,
                            lineHeight = 20.sp,
                            fontWeight = FontWeight.SemiBold,
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    if (isOngoing) {
                        Spacer(Modifier.width(6.dp))
                        Row(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(
                                    courseAccent.copy(alpha = if (colors.isDark) 0.18f else 0.14f),
                                )
                                .padding(horizontal = 6.dp, vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(5.dp)
                                    .background(courseAccent, CircleShape),
                            )
                            Spacer(Modifier.width(3.dp))
                            Text(
                                text = "进行中",
                                color = courseAccentText,
                                style = LinenCobaltTypography.caption.copy(
                                    fontSize = 10.sp,
                                    lineHeight = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                ),
                                maxLines = 1,
                            )
                        }
                    }
                    if (isLab) {
                        Spacer(Modifier.width(6.dp))
                        Row(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(
                                    colors.success.copy(alpha = if (colors.isDark) 0.16f else 0.12f),
                                )
                                .padding(horizontal = 7.dp, vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "实验",
                                color = colors.success,
                                style = LinenCobaltTypography.caption.copy(
                                    fontSize = 10.sp,
                                    lineHeight = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                ),
                                maxLines = 1,
                            )
                        }
                    }
                }
                Spacer(Modifier.height(6.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (course.room.isNotBlank()) {
                        Row(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(colors.well)
                                .padding(horizontal = 7.dp, vertical = 3.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = CadenceLineIcons.LocationPin,
                                contentDescription = null,
                                tint = colors.secondary,
                                modifier = Modifier.size(11.dp),
                            )
                            Spacer(Modifier.width(3.dp))
                            Text(
                                text = course.room,
                                color = colors.ink,
                                style = LinenCobaltTypography.caption.copy(
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                ),
                                maxLines = 1,
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                    }
                    Text(
                        text = course.teacher.ifBlank { "—" },
                        color = colors.secondary,
                        style = LinenCobaltTypography.rowSub.copy(fontSize = 11.sp),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
            Spacer(Modifier.width(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = course.sectionShort,
                    color = colors.secondary,
                    style = LinenCobaltTypography.monoSmall.copy(
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.SemiBold,
                    ),
                    maxLines = 1,
                )
                Spacer(Modifier.width(5.dp))
                if (isDone) {
                    Icon(
                        imageVector = CadenceLineIcons.Check,
                        contentDescription = null,
                        tint = colors.secondary,
                        modifier = Modifier.size(13.dp),
                    )
                } else {
                    Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                        repeat(course.periods.coerceAtMost(8)) {
                            Box(
                                modifier = Modifier
                                    .width(3.dp)
                                    .height(10.dp)
                                    .background(courseAccent, RoundedCornerShape(1.dp)),
                            )
                        }
                    }
                }
            }
        }
    }
}
