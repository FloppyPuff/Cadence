package app.cadence.android.ui.schedule

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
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
import app.cadence.android.ui.theme.LocalLinenColors
import app.cadence.android.ui.theme.rememberReducedMotion
import java.time.LocalTime

private data class BentoBlock(
    val startFraction: Float,
    val widthFraction: Float,
    val color: Color,
)

private const val SPECTRUM_START_MINUTES = 8 * 60
private const val SPECTRUM_END_MINUTES = 21 * 60
private const val SPECTRUM_SPAN_MINUTES = SPECTRUM_END_MINUTES - SPECTRUM_START_MINUTES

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
    val effectiveSpeed = rememberEffectiveMotionSpeed()
    val reducedMotion = rememberReducedMotion()
    val minutes = nowTime.hour * 60 + nowTime.minute
    val targetColor = when {
        minutes < 11 * 60 -> colors.warning.copy(alpha = if (colors.isDark) 0.10f else 0.16f)
        minutes < 17 * 60 -> colors.secondary.copy(alpha = if (colors.isDark) 0.05f else 0.035f)
        else -> colors.cobalt.copy(alpha = if (colors.isDark) 0.14f else 0.10f)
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
    isToday: Boolean,
    uiCourses: List<TodayCourseUi>,
    nowTime: LocalTime,
    sourceTag: String,
    viewportClipProvider: () -> Rect?,
    onOpenCourseDetail: (CourseConflictGroup, String) -> Unit,
    onRequestCourseMenu: (CourseConflictGroup, String, String) -> Unit,
) {
    val colors = LocalLinenColors.current
    val haptics = LocalLinenHaptics.current
    val labAccent = remember(colors.isDark, colors.success, colors.secondary) {
        lerp(colors.success, colors.secondary, 0.55f)
    }
    val labCardTint = remember(colors.card, labAccent, colors.isDark) {
        lerp(colors.card, labAccent, if (colors.isDark) 0.08f else 0.05f)
    }
    val labSoft = labAccent.copy(alpha = if (colors.isDark) 0.16f else 0.13f)
    val now: LocalTime? = if (isToday) nowTime else null
    val totalPeriods = remember(uiCourses) { uiCourses.sumOf { it.periods } }
    val labCount = remember(uiCourses) { uiCourses.count { it.isLab } }

    val blocks = remember(uiCourses, colors.lavenderPeak, labAccent) {
        uiCourses.mapNotNull { course ->
            val start = course.start ?: return@mapNotNull null
            val end = course.end ?: return@mapNotNull null
            val startMinutes = (start.hour * 60 + start.minute)
                .coerceIn(SPECTRUM_START_MINUTES, SPECTRUM_END_MINUTES)
            val endMinutes = (end.hour * 60 + end.minute)
                .coerceIn(SPECTRUM_START_MINUTES, SPECTRUM_END_MINUTES)
            if (endMinutes <= startMinutes) return@mapNotNull null
            BentoBlock(
                startFraction = (startMinutes - SPECTRUM_START_MINUTES).toFloat() / SPECTRUM_SPAN_MINUTES,
                widthFraction = (endMinutes - startMinutes).toFloat() / SPECTRUM_SPAN_MINUTES,
                color = if (course.isLab) labAccent else colors.lavenderPeak,
            )
        }
    }
    val nowMinutes = nowTime.hour * 60 + nowTime.minute
    val needleFraction = if (
        isToday && nowMinutes in SPECTRUM_START_MINUTES..SPECTRUM_END_MINUTES
    ) {
        (nowMinutes - SPECTRUM_START_MINUTES).toFloat() / SPECTRUM_SPAN_MINUTES
    } else {
        null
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
                text = "今日节奏光谱",
                color = colors.secondary,
                style = LinenCobaltTypography.caption.copy(
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                ),
                modifier = Modifier.weight(1f),
            )
            BentoLegendDot(color = colors.lavenderPeak, label = "理论")
            Spacer(Modifier.width(12.dp))
            BentoLegendDot(color = labAccent, label = "实验")
        }
        Spacer(Modifier.height(12.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(22.dp)
                .drawBehind {
                    val trackHeight = 16.dp.toPx()
                    val trackTop = (size.height - trackHeight) / 2f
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
                            // 紫雾/柔和渐变填充 + 顶部 2dp 细亮线
                            drawRoundRect(
                                brush = Brush.verticalGradient(
                                    colorStops = arrayOf(
                                        0f to block.color.copy(alpha = if (colors.isDark) 0.42f else 0.36f),
                                        0.7f to block.color.copy(alpha = if (colors.isDark) 0.14f else 0.14f),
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
                                size = Size(blockWidth, 2.dp.toPx()),
                                cornerRadius = CornerRadius(1.dp.toPx(), 1.dp.toPx()),
                            )
                        }
                    }
                    if (needleFraction != null) {
                        val x = size.width * needleFraction
                        drawLine(
                            color = colors.lavenderPeak,
                            start = Offset(x, 0f),
                            end = Offset(x, size.height),
                            strokeWidth = 2.dp.toPx(),
                            cap = StrokeCap.Round,
                        )
                        drawCircle(
                            color = colors.lavenderPeak,
                            radius = 2.5.dp.toPx(),
                            center = Offset(x, 2.5.dp.toPx()),
                        )
                    }
                },
        )
        Spacer(Modifier.height(4.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            listOf("08:00", "12:00", "16:00", "21:00").forEach { label ->
                Text(
                    text = label,
                    color = colors.tertiary,
                    style = LinenCobaltTypography.monoSmall.copy(fontSize = 9.5.sp),
                    maxLines = 1,
                )
            }
        }
        Spacer(Modifier.height(16.dp))
        Row(modifier = Modifier.fillMaxWidth()) {
            BentoMetric(value = uiCourses.size.toString(), label = "今日堂数", modifier = Modifier.weight(1f))
            BentoMetric(value = totalPeriods.toString(), label = "总课时", modifier = Modifier.weight(1f))
            BentoMetric(value = labCount.toString(), label = "实验课程", modifier = Modifier.weight(1f))
        }
    }

    Spacer(Modifier.height(14.dp))

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        uiCourses.forEach { course ->
            TodayBentoCourseCard(
                course = course,
                phase = course.phase(now, isToday),
                labAccent = labAccent,
                labCardTint = labCardTint,
                labSoft = labSoft,
                sourceTag = sourceTag,
                viewportClipProvider = viewportClipProvider,
                onClick = { openDetail(course) },
                onLongClick = { requestMenu(course) },
            )
        }
    }
}

@Composable
private fun BentoLegendDot(
    color: Color,
    label: String,
) {
    val colors = LocalLinenColors.current
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(RoundedCornerShape(2.dp))
                .background(color),
        )
        Spacer(Modifier.width(4.dp))
        Text(
            text = label,
            color = colors.tertiary,
            style = LinenCobaltTypography.caption.copy(fontSize = 10.sp),
            maxLines = 1,
        )
    }
}

@Composable
private fun BentoMetric(
    value: String,
    label: String,
    modifier: Modifier = Modifier,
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
                fontSize = 14.sp,
                lineHeight = 18.sp,
                fontWeight = FontWeight.Bold,
            ),
            maxLines = 1,
        )
        Spacer(Modifier.height(2.dp))
        Text(
            text = label,
            color = colors.tertiary,
            style = LinenCobaltTypography.caption.copy(fontSize = 10.sp),
            maxLines = 1,
        )
    }
}

@Composable
private fun TodayBentoCourseCard(
    course: TodayCourseUi,
    phase: TodayCoursePhase,
    labAccent: Color,
    labCardTint: Color,
    labSoft: Color,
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
    val cardAlpha by animateFloatAsState(
        targetValue = if (isDone && !isMenuFocused) 0.55f else 1f,
        animationSpec = if (reducedMotion) snap() else tween(durationMillis = 160),
        label = "bentoCourseCardAlpha",
    )
    val isLab = course.isLab
    val cardBg = if (isLab) labCardTint else colors.card
    // 已完成卡片整体以 0.55f 合成在 paper 上，锚点底色同步按真实视觉合成色对齐，避免落位亮暗跳变
    val anchorSurfaceColor = if (isDone) lerp(colors.paper, cardBg, 0.55f) else cardBg
    val blockColor = if (isLab) labAccent else colors.lavenderPeak
    val trackColor = if (isLab) labAccent else colors.lavenderPeak
    val borderColor = if (isOngoing) colors.lavenderPeak else colors.hairline
    val borderWidth = if (isOngoing) 0.9.dp else LinenCobaltStroke.hairline
    val chipShape = RoundedCornerShape(8.dp)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .motionAnchor(
                key = anchorKey,
                cornerRadiusDp = 20f,
                surfaceColor = anchorSurfaceColor,
                accentColor = Color.Transparent,
                viewportClipProvider = viewportClipProvider,
                respectBottomOccludingBar = true,
            )
            .motionPressScale(suppressPressed = isMenuFocused)
            .graphicsLayer { alpha = cardAlpha }
            .linenBentoCardSurface(
                shape = TodayCourseShape,
                backgroundColor = cardBg,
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
                if (isLab) {
                    drawLine(
                        color = trackColor,
                        start = Offset(x, top),
                        end = Offset(x, bottom),
                        strokeWidth = 2.5.dp.toPx(),
                        pathEffect = PathEffect.dashPathEffect(
                            floatArrayOf(3.dp.toPx(), 3.dp.toPx()),
                        ),
                    )
                } else {
                    drawRoundRect(
                        color = trackColor,
                        topLeft = Offset(x - 1.5.dp.toPx(), top),
                        size = Size(3.dp.toPx(), bottom - top),
                        cornerRadius = CornerRadius(1.5.dp.toPx(), 1.5.dp.toPx()),
                    )
                }
            }
            .padding(start = 16.dp, end = 14.dp, top = 13.dp, bottom = 13.dp),
    ) {
        Row(verticalAlignment = Alignment.Top) {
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
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (isDone) {
                        Icon(
                            imageVector = CadenceLineIcons.Check,
                            contentDescription = null,
                            tint = colors.tertiary,
                            modifier = Modifier.size(11.dp),
                        )
                        Spacer(Modifier.width(4.dp))
                    }
                    if (isOngoing) {
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .background(colors.lavenderPeak, CircleShape),
                        )
                        Spacer(Modifier.width(5.dp))
                    }
                    Text(
                        text = course.name,
                        color = colors.ink,
                        style = LinenCobaltTypography.cardTitle.copy(fontSize = 15.sp),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = course.sectionShort,
                        color = colors.tertiary,
                        style = LinenCobaltTypography.monoSmall.copy(fontSize = 10.sp),
                        maxLines = 1,
                    )
                    Spacer(Modifier.width(4.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                        repeat(course.periods.coerceAtMost(8)) {
                            Box(
                                modifier = Modifier
                                    .width(3.dp)
                                    .height(9.dp)
                                    .background(blockColor, RoundedCornerShape(1.dp)),
                            )
                        }
                    }
                }
                Spacer(Modifier.height(9.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (course.room.isNotBlank()) {
                        Row(
                            modifier = Modifier
                                .clip(chipShape)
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
                    if (isLab) {
                        Spacer(Modifier.width(6.dp))
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(labSoft)
                                .padding(horizontal = 6.dp, vertical = 3.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(4.dp)
                                    .background(labAccent, CircleShape),
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = "实验",
                                color = labAccent,
                                style = LinenCobaltTypography.caption.copy(
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Medium,
                                ),
                                maxLines = 1,
                            )
                        }
                    }
                }
            }
        }
    }
}
