package app.cadence.android.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.foundation.IndicationNodeFactory
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.clickable
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.node.CompositionLocalConsumerModifierNode
import androidx.compose.ui.node.DelegatableNode
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.node.currentValueOf
import androidx.compose.ui.node.invalidateDraw
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.cadence.android.domain.util.CourseCardFormatter
import app.cadence.android.domain.util.CourseNoteFormatter
import app.cadence.android.ui.motion.LocalMotionAnchorRegistry
import app.cadence.android.ui.motion.LocalMotionSpeedPreset
import app.cadence.android.ui.theme.CONTINUOUS_CORNER_MIN_RADIUS_DP
import app.cadence.android.ui.theme.CadenceMotion
import app.cadence.android.ui.theme.ContinuousRoundedCornerShape
import app.cadence.android.ui.theme.DisplayFontFamily
import app.cadence.android.ui.theme.LinenCobaltTypography
import app.cadence.android.ui.theme.LinenCoursePalette
import app.cadence.android.ui.theme.LinenUiFont
import app.cadence.android.ui.theme.LocalLinenColors
import app.cadence.android.ui.theme.LocalReducedMotion
import app.cadence.android.ui.theme.buildContinuousRoundedRectPath
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlin.math.sqrt

private val ConflictBadgeTextStyle: TextStyle
    @Composable
    @ReadOnlyComposable
    get() = LinenCobaltTypography.monoSmall.copy(
        fontFamily = DisplayFontFamily,
        fontSize = 9.sp,
        lineHeight = 11.sp,
        fontWeight = FontWeight.Bold,
    )

/**
 * 7 列窄卡课名均衡换行：`Heading` 档位使用 Balanced 策略 + 中文短语断行，
 * 让「文献检索」优先 2+2、「计算机体系结构」优先 4+3，避免末行只落单字。
 * 仅影响排版，不改变字号、行高与最大行数策略。
 */
private val BalancedCourseTitleStyle = TextStyle(
    lineBreak = LineBreak.Heading,
    fontFeatureSettings = "tnum",
)

/**
 * 课表网格与「外观与主题」实时预览共用的统一课程卡片组件（120Hz 零离屏精修版）：
 * - 非本周课程使用低饱和灰底 + `1.dp` 虚线圆角描边 + 可调透明度（直接合入文本色，零 `graphicsLayer` 离屏合成层）；
 * - 虚线 `PathEffect` / `Stroke` 在 `drawWithCache` 内按尺寸缓存，零逐帧 JNI 对象分配；
 * - 按压缩放统一由外层 `motionPressScale` 提供，翻周零协程风暴、零 `BoxWithConstraints` 子组合。
 */
@Composable
fun CourseGridCard(
    title: String,
    room: String,
    teacher: String,
    colorHex: String,
    isCurrentWeek: Boolean,
    cardCornerRadius: Dp,
    cardAlpha: Float,
    fontSizeSp: Int,
    showTeacher: Boolean,
    cardHeightDp: Dp,
    modifier: Modifier = Modifier,
    sharedShape: Shape? = null,
    note: String = "",
    showLocation: Boolean = true,
    showNote: Boolean = false,
    centerText: Boolean = false,
    nonCurrentWeekAlpha: Float = 0.50f,
    conflictBadgeCount: Int = 0,
    compactPadding: Boolean = false,
    spanNodes: Int = 0,
    resolvedStyle: app.cadence.android.ui.theme.CourseCardVisualStyle? = null,
    onClick: (() -> Unit)? = null,
    onLongClick: (() -> Unit)? = null,
) {
    val colors = LocalLinenColors.current
    val motionRegistry = LocalMotionAnchorRegistry.current
    val clampedNonCurrent = nonCurrentWeekAlpha.coerceIn(0.25f, 0.80f)
    val style = resolvedStyle ?: remember(colorHex, isCurrentWeek, colors.isDark, cardAlpha, clampedNonCurrent, colors.well) {
        if (isCurrentWeek) {
            LinenCoursePalette.resolveCardStyle(
                colorHex = colorHex,
                isDark = colors.isDark,
                cardAlpha = cardAlpha,
            )
        } else {
            LinenCoursePalette.resolveNonCurrentWeekStyle(
                colors = colors,
                cardAlpha = cardAlpha,
                nonCurrentAlpha = clampedNonCurrent,
            )
        }
    }
    val shape = sharedShape ?: remember(cardCornerRadius) { ContinuousRoundedCornerShape(cardCornerRadius) }
    val compactRoom = remember(room) { CourseCardFormatter.formatRoomCompact(room) }
    val formattedTeacher = remember(teacher) { CourseCardFormatter.formatTeachers(teacher) }
    val cleanNote = remember(note) { CourseNoteFormatter.cleanNote(note) }
    val showConflictBadge = conflictBadgeCount > 0
    val contentAlpha = if (isCurrentWeek) {
        1f
    } else {
        // 默认 nonCurrentWeekAlpha = 0.50f 时落在 0.44f（0.42f~0.46f），大幅降低非本周视觉噪音
        (clampedNonCurrent * 0.60f + 0.14f).coerceIn(0.28f, 0.62f)
    }
    // 直接将非本周淡化透明度合入文字前景色，避免为每张非本周卡片分配独立 graphicsLayer 离屏层
    val titleColor = if (contentAlpha >= 0.999f) {
        style.titleColor
    } else {
        style.titleColor.copy(alpha = style.titleColor.alpha * contentAlpha)
    }
    val subtitleColor = if (contentAlpha >= 0.999f) {
        style.subtitleColor
    } else {
        style.subtitleColor.copy(alpha = style.subtitleColor.alpha * contentAlpha)
    }
    val teacherColor = style.titleColor.copy(alpha = 0.62f * contentAlpha)
    val noteColor = style.subtitleColor.copy(alpha = 0.80f * contentAlpha)
    val nonCurrentBadgeColor = colors.tertiary.copy(alpha = (0.82f * contentAlpha).coerceIn(0.26f, 0.52f))

    // 外边距 + 内边距（主课表 1.5*2 + 5*2 = 13dp；缩略预览 2*2 + 3*2 = 10dp），精确算内容高度，零 Subcomposition
    val contentHeightDp = (cardHeightDp.value - if (compactPadding) 10f else 13f).coerceAtLeast(16f)
    val effectiveSpanNodes = if (spanNodes > 0) {
        spanNodes
    } else {
        when {
            cardHeightDp.value >= 145f -> 3
            cardHeightDp.value >= 82f -> 2
            else -> 1
        }
    }
    val policy = remember(
        contentHeightDp,
        fontSizeSp,
        showLocation,
        compactRoom.isNotEmpty(),
        showTeacher,
        formattedTeacher.isNotEmpty(),
        isCurrentWeek,
        showConflictBadge,
        showNote,
        cleanNote.isNotEmpty(),
        effectiveSpanNodes,
    ) {
        CourseCardFormatter.computeCardLayoutPolicy(
            contentHeightDp = contentHeightDp,
            fontSizeSp = fontSizeSp,
            hasRoom = showLocation && compactRoom.isNotEmpty(),
            hasTeacher = showTeacher && formattedTeacher.isNotEmpty(),
            isCurrentWeek = isCurrentWeek,
            hasConflictBadge = showConflictBadge,
            hasNote = showNote && cleanNote.isNotEmpty(),
            spanNodes = effectiveSpanNodes,
        )
    }
    val textAlign = if (centerText) TextAlign.Center else TextAlign.Start

    // 严禁在滚动网格卡片使用 dropShadow/shadow，确保 120Hz 零离屏开销
    Box(
        modifier = modifier
            .then(
                when {
                    onClick != null && onLongClick != null -> {
                        // 纯弹簧按压缩放反馈已由外层 motionPressScale 提供；显式关闭 indication，
                        // 杜绝 Material ripple / pressed state layer 被录进源快照或落位尾帧闪灰。
                        Modifier.combinedClickable(
                            interactionSource = null,
                            indication = null,
                            role = Role.Button,
                            onLongClick = onLongClick,
                            onClick = onClick,
                        )
                    }
                    onClick != null -> {
                        Modifier.clickable(
                            interactionSource = null,
                            indication = null,
                            role = Role.Button,
                            onClick = onClick,
                        )
                    }
                    else -> Modifier
                },
            )
            .drawWithCache {
                val cardOutline = shape.createOutline(size, layoutDirection, this)
                if (isCurrentWeek) {
                    // 零描边柔色块：仅保留课程色底板 + 极轻顶部柔光 + 左侧圆头强调色引导条
                    val barWidth = (if (compactPadding) 2.dp else 2.5.dp).toPx()
                    val leftInset = (if (compactPadding) 1.5.dp else 2.dp).toPx()
                    val baseVInset = (if (compactPadding) 4.dp else 7.dp).toPx()
                    // 引导条上下端点随卡片圆角自适应内收，确保大圆角下不会探出卡片曲线外侧
                    val cornerPx = cardCornerRadius.toPx().coerceAtLeast(0f)
                    val curveTopPx = if (leftInset < cornerPx) {
                        val dx = cornerPx - leftInset
                        cornerPx - sqrt((cornerPx * cornerPx - dx * dx).coerceAtLeast(0f))
                    } else {
                        0f
                    }
                    val desiredVInset = maxOf(baseVInset, curveTopPx + 2.dp.toPx())
                    val maxAllowedInset = ((size.height - 6.dp.toPx()).coerceAtLeast(0f)) / 2f
                    val vInset = desiredVInset.coerceAtMost(maxAllowedInset)
                    val barH = (size.height - vInset * 2f).coerceAtLeast(4.dp.toPx())
                    val barTopLeft = Offset(leftInset, (size.height - barH) / 2f)
                    val barSize = Size(barWidth, barH)
                    val barRadius = CornerRadius(barWidth / 2f, barWidth / 2f)
                    val accentColor = style.accentBar.copy(alpha = if (colors.isDark) 0.92f else 0.90f)
                    val sheenBrush = Brush.verticalGradient(
                        colorStops = arrayOf(
                            0f to Color.White.copy(alpha = if (colors.isDark) 0.055f else 0.30f),
                            0.42f to Color.White.copy(alpha = if (colors.isDark) 0.015f else 0.08f),
                            0.78f to Color.Transparent,
                            1f to Color.Transparent,
                        ),
                        startY = 0f,
                        endY = size.height,
                    )
                    onDrawBehind {
                        // 抓拍源快照时跳过卡片自身底板与顶部柔光，由外层容器统一负责底色插值与圆角裁切，
                        // 避免半透明色二次叠加深浅跳变与「卡片套卡片」双框；仅保留内容与左侧强调竖条。
                        if (motionRegistry?.isRecordingSourceContent != true) {
                            drawOutline(outline = cardOutline, color = style.container)
                            drawOutline(outline = cardOutline, brush = sheenBrush)
                        }
                        drawRoundRect(
                            color = accentColor,
                            topLeft = barTopLeft,
                            size = barSize,
                            cornerRadius = barRadius,
                        )
                    }
                } else {
                    // 非本周极低噪音 0.85dp 舒展虚线框（dash = 4dp, gap = 3.5dp）
                    val strokePx = 0.85.dp.toPx()
                    val half = strokePx / 2f
                    val cornerPx = (cardCornerRadius.toPx() - half).coerceAtLeast(0f)
                    val insetWidth = (size.width - strokePx).coerceAtLeast(0f)
                    val insetHeight = (size.height - strokePx).coerceAtLeast(0f)
                    val dashedBorderPath = Path()
                    buildContinuousRoundedRectPath(
                        outPath = dashedBorderPath,
                        width = insetWidth,
                        height = insetHeight,
                        topLeftRadius = cornerPx,
                        topRightRadius = cornerPx,
                        bottomRightRadius = cornerPx,
                        bottomLeftRadius = cornerPx,
                        left = half,
                        top = half,
                        minSmoothRadiusPx = CONTINUOUS_CORNER_MIN_RADIUS_DP.dp.toPx(),
                    )
                    val dashStroke = Stroke(
                        width = strokePx,
                        pathEffect = PathEffect.dashPathEffect(
                            floatArrayOf(4.dp.toPx(), 3.5.dp.toPx()),
                            0f,
                        ),
                    )
                    val borderColor = style.border
                    onDrawBehind {
                        if (motionRegistry?.isRecordingSourceContent != true) {
                            drawOutline(outline = cardOutline, color = style.container)
                            drawPath(
                                path = dashedBorderPath,
                                color = borderColor,
                                style = dashStroke,
                            )
                        }
                    }
                }
            }
            .padding(
                start = when {
                    compactPadding && isCurrentWeek -> 4.5.dp
                    compactPadding -> 1.5.dp
                    isCurrentWeek -> 6.dp
                    else -> 3.dp
                },
                end = when {
                    compactPadding -> 1.dp
                    isCurrentWeek -> 2.5.dp
                    else -> 3.dp
                },
                top = if (compactPadding) 3.dp else 5.dp,
                bottom = if (compactPadding) 3.dp else 5.dp,
            ),
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            horizontalAlignment = if (centerText) Alignment.CenterHorizontally else Alignment.Start,
            verticalArrangement = if (centerText) Arrangement.Center else Arrangement.Top,
        ) {
            val titleSizeSp = if (compactPadding) {
                (policy.titleFontSizeSp - 0.8f).coerceAtLeast(9.0f)
            } else {
                policy.titleFontSizeSp
            }
            val titleLineHSp = if (compactPadding) {
                (policy.titleLineHeightSp - 0.8f).coerceAtLeast(11.5f)
            } else {
                policy.titleLineHeightSp
            }
            Text(
                text = title,
                color = titleColor,
                style = BalancedCourseTitleStyle,
                fontFamily = DisplayFontFamily,
                fontSize = titleSizeSp.sp,
                lineHeight = titleLineHSp.sp,
                letterSpacing = if (compactPadding) (-0.35).sp else (-0.15).sp,
                fontWeight = if (isCurrentWeek) FontWeight.SemiBold else FontWeight.Medium,
                textAlign = textAlign,
                maxLines = policy.titleMaxLines,
                overflow = TextOverflow.Ellipsis,
            )
            if (policy.showRoom) {
                Spacer(Modifier.height(if (compactPadding) 2.5.dp else 3.5.dp))
                // 7 列实景与预览共用：常见 5–6 字符教室号（如「北2A217」「北3C403」）强制单行完整展示，
                // 基准 9.5sp + (-0.25sp) 字距，空间不足时平滑缩字至最小 7.5sp（常规 8sp+），绝不截成北2A2...
                val resolvedRoomSizeSp = if (compactPadding) {
                    (policy.roomFontSizeSp - 0.25f).coerceAtLeast(8.0f)
                } else {
                    policy.roomFontSizeSp
                }
                val resolvedRoomLineHSp = (resolvedRoomSizeSp * 1.22f).coerceAtLeast(10.0f)
                val singleLineRoom = compactRoom.length <= 6
                val roomAutoSize = if (singleLineRoom) {
                    remember(resolvedRoomSizeSp) {
                        TextAutoSize.StepBased(
                            minFontSize = 7.5.sp,
                            maxFontSize = resolvedRoomSizeSp.sp,
                            stepSize = 0.25.sp,
                        )
                    }
                } else {
                    null
                }
                Text(
                    text = compactRoom,
                    color = subtitleColor,
                    fontFamily = DisplayFontFamily,
                    fontSize = resolvedRoomSizeSp.sp,
                    lineHeight = resolvedRoomLineHSp.sp,
                    letterSpacing = (-0.25).sp,
                    fontWeight = FontWeight.Medium,
                    textAlign = textAlign,
                    maxLines = if (singleLineRoom) 1 else policy.roomMaxLines,
                    autoSize = roomAutoSize,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            val hasBottomGroup = policy.showTeacher || policy.showNote || policy.showNonCurrentBadge
            if (hasBottomGroup && !centerText) {
                Spacer(Modifier.weight(1f, fill = true))
            }
            if (policy.showTeacher) {
                Spacer(Modifier.height(2.dp))
                Text(
                    text = formattedTeacher,
                    color = teacherColor,
                    fontFamily = LinenUiFont,
                    fontSize = policy.teacherFontSizeSp.sp,
                    lineHeight = policy.teacherLineHeightSp.sp,
                    fontWeight = FontWeight.Normal,
                    textAlign = textAlign,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (policy.showNote) {
                Spacer(Modifier.height(2.dp))
                Text(
                    text = cleanNote,
                    color = noteColor,
                    fontFamily = LinenUiFont,
                    fontSize = policy.noteFontSizeSp.sp,
                    lineHeight = policy.noteLineHeightSp.sp,
                    fontWeight = FontWeight.Normal,
                    textAlign = textAlign,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (policy.showNonCurrentBadge) {
                Spacer(Modifier.height(2.dp))
                Text(
                    text = "非本周",
                    color = nonCurrentBadgeColor,
                    fontFamily = LinenUiFont,
                    fontSize = 9.sp,
                    lineHeight = 11.sp,
                    fontWeight = FontWeight.Medium,
                    textAlign = textAlign,
                    maxLines = 1,
                )
            }
        }

        if (showConflictBadge) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .background(
                        color = if (isCurrentWeek) colors.cobaltFill else colors.secondary,
                        shape = CircleShape,
                    )
                    .padding(horizontal = 4.5.dp, vertical = 1.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "+$conflictBadgeCount",
                    color = colors.onCobalt,
                    style = ConflictBadgeTextStyle,
                    maxLines = 1,
                )
            }
        }
    }
}
