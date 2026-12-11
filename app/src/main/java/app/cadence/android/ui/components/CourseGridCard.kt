package app.cadence.android.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.foundation.IndicationNodeFactory
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.node.DelegatableNode
import androidx.compose.ui.node.DrawModifierNode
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
import app.cadence.android.ui.theme.DisplayFontFamily
import app.cadence.android.ui.theme.LinenCobaltTypography
import app.cadence.android.ui.theme.LinenCoursePalette
import app.cadence.android.ui.theme.LinenMotion
import app.cadence.android.ui.theme.LinenUiFont
import app.cadence.android.ui.theme.LocalLinenColors
import app.cadence.android.ui.theme.rememberReducedMotion
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

private val ConflictBadgeTextStyle = LinenCobaltTypography.monoSmall.copy(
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
private val BalancedCourseTitleStyle = TextStyle(lineBreak = LineBreak.Heading)

/**
 * 零空闲分配按压缩放 Indication（供课表卡片、今日时间轴卡片、周历日期格共用）：
 * - 静态展示与滑动期间零 `Animatable`、零 `MutableState`、零 `graphicsLayer` 离屏层；
 * - 仅在用户真实按压时按需懒初始化弹簧缩放并局部重绘。
 */
data class CadencePressScaleIndication(
    private val pressedScale: Float = 0.95f,
) : IndicationNodeFactory {
    override fun create(interactionSource: InteractionSource): DelegatableNode =
        CardPressScaleNode(interactionSource, pressedScale)
}

private val DefaultCourseCardPressIndication = CadencePressScaleIndication(0.985f)

private class CardPressScaleNode(
    private val interactionSource: InteractionSource,
    private val pressedScale: Float,
) : Modifier.Node(), DrawModifierNode {
    private var scaleAnim: Animatable<Float, AnimationVector1D>? = null
    private var animateJob: Job? = null
    private var currentScale: Float = 1f

    override fun onAttach() {
        coroutineScope.launch {
            var pressCount = 0
            interactionSource.interactions.collect { interaction ->
                when (interaction) {
                    is PressInteraction.Press -> pressCount++
                    is PressInteraction.Release, is PressInteraction.Cancel -> {
                        pressCount = (pressCount - 1).coerceAtLeast(0)
                    }
                }
                val target = if (pressCount > 0) pressedScale else 1f
                if (target != currentScale || scaleAnim != null) {
                    val anim = scaleAnim ?: Animatable(1f).also { scaleAnim = it }
                    animateJob?.cancel()
                    animateJob = coroutineScope.launch {
                        anim.animateTo(target, LinenMotion.PressSpring) {
                            currentScale = value
                            invalidateDraw()
                        }
                    }
                }
            }
        }
    }

    override fun ContentDrawScope.draw() {
        val s = currentScale
        if (s == 1f) {
            drawContent()
        } else {
            scale(s, s) {
                this@draw.drawContent()
            }
        }
    }
}

/**
 * 课表网格与「外观与主题」实时预览共用的统一课程卡片组件（120Hz 零离屏精修版）：
 * - 非本周课程使用低饱和灰底 + `1.dp` 虚线圆角描边 + 可调透明度（直接合入文本色，零 `graphicsLayer` 离屏合成层）；
 * - 虚线 `PathEffect` / `Stroke` 在 `drawWithCache` 内按尺寸缓存，零逐帧 JNI 对象分配；
 * - 按压缩放使用零空闲分配的 [CardPressScaleIndication]，翻周零协程风暴、零 `BoxWithConstraints` 子组合。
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
    resolvedStyle: app.cadence.android.ui.theme.CourseCardVisualStyle? = null,
    onClick: (() -> Unit)? = null,
) {
    val colors = LocalLinenColors.current
    val reducedMotion = rememberReducedMotion()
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
    val shape = sharedShape ?: remember(cardCornerRadius) { RoundedCornerShape(cardCornerRadius) }
    val compactRoom = remember(room) { CourseCardFormatter.formatRoomCompact(room) }
    val formattedTeacher = remember(teacher) { CourseCardFormatter.formatTeachers(teacher) }
    val cleanNote = remember(note) { CourseNoteFormatter.cleanNote(note) }
    val showConflictBadge = conflictBadgeCount > 0
    val contentAlpha = if (isCurrentWeek) {
        1f
    } else {
        (clampedNonCurrent + 0.12f).coerceIn(0.45f, 0.85f)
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

    // 外边距(1.5dp*2) + 内边距(4dp*2) = 11dp，直接算出精确内容高度，零 Subcomposition
    val contentHeightDp = (cardHeightDp.value - 11f).coerceAtLeast(16f)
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
    ) {
        CourseCardFormatter.computeCardLayoutPolicy(
            contentHeightDp = contentHeightDp,
            fontSizeSp = fontSizeSp,
            hasRoom = showLocation && compactRoom.isNotEmpty(),
            hasTeacher = showTeacher && formattedTeacher.isNotEmpty(),
            isCurrentWeek = isCurrentWeek,
            hasConflictBadge = showConflictBadge,
            hasNote = showNote && cleanNote.isNotEmpty(),
        )
    }
    val textAlign = if (centerText) TextAlign.Center else TextAlign.Start

    // 严禁在滚动网格卡片使用 dropShadow/shadow，确保 120Hz 零离屏开销
    Box(
        modifier = modifier
            .then(
                if (onClick != null) {
                    Modifier.clickable(
                        interactionSource = null,
                        indication = if (reducedMotion) null else DefaultCourseCardPressIndication,
                        role = Role.Button,
                        onClick = onClick,
                    )
                } else {
                    Modifier
                },
            )
            .background(style.container, shape)
            .then(
                if (isCurrentWeek) {
                    Modifier.border(0.5.dp, style.border, shape)
                } else {
                    Modifier
                },
            )
            .drawWithCache {
                if (isCurrentWeek) {
                    // Cron 经典样式：左侧 1.75dp 柔和实色强调条（贴合圆角内侧，为 7 列窄卡释放单行 4 汉字空间）
                    val barWidth = 1.75.dp.toPx()
                    val leftInset = 0.75.dp.toPx()
                    val vInsetDp = CourseCardFormatter.computeAccentBarVerticalInsetDp(
                        cardHeightDp = size.height.toDp().value,
                        cornerRadiusDp = cardCornerRadius.value,
                    ).coerceAtMost(4f)
                    val vInset = vInsetDp.dp.toPx()
                    val barH = (size.height - vInset * 2f).coerceAtLeast(4.dp.toPx())
                    val barTopLeft = Offset(leftInset, (size.height - barH) / 2f)
                    val barSize = Size(barWidth, barH)
                    val barRadius = CornerRadius(barWidth / 2f, barWidth / 2f)
                    val accentColor = style.accentBar
                    onDrawBehind {
                        drawRoundRect(
                            color = accentColor,
                            topLeft = barTopLeft,
                            size = barSize,
                            cornerRadius = barRadius,
                        )
                    }
                } else {
                    // 非本周极低对比度 0.65dp 细虚线框
                    val strokePx = 0.65.dp.toPx()
                    val half = strokePx / 2f
                    val cornerPx = (cardCornerRadius.toPx() - half).coerceAtLeast(0f)
                    val topLeft = Offset(half, half)
                    val rectSize = Size(
                        (size.width - strokePx).coerceAtLeast(0f),
                        (size.height - strokePx).coerceAtLeast(0f),
                    )
                    val cornerRadius = CornerRadius(cornerPx, cornerPx)
                    val dashStroke = Stroke(
                        width = strokePx,
                        pathEffect = PathEffect.dashPathEffect(
                            floatArrayOf(3.dp.toPx(), 2.5.dp.toPx()),
                            0f,
                        ),
                    )
                    val borderColor = style.border
                    onDrawBehind {
                        drawRoundRect(
                            color = borderColor,
                            topLeft = topLeft,
                            size = rectSize,
                            cornerRadius = cornerRadius,
                            style = dashStroke,
                        )
                    }
                }
            }
            .padding(
                // 7 列窄卡：左侧色条与文字之间留 1.5dp 呼吸（比上一版 +0.5dp），
                // 右侧相应收至 1dp；当前周实景的总内容宽度保持不变，避免「文献检索」被挤成两行。
                start = when {
                    compactPadding && isCurrentWeek -> 4.dp
                    compactPadding -> 1.5.dp
                    isCurrentWeek -> 4.dp
                    else -> 2.dp
                },
                end = 1.dp,
                top = if (compactPadding) 3.dp else 4.dp,
                bottom = if (compactPadding) 3.dp else 4.dp,
            ),
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            horizontalAlignment = if (centerText) Alignment.CenterHorizontally else Alignment.Start,
            verticalArrangement = if (centerText) Arrangement.Center else Arrangement.Top,
        ) {
            Text(
                text = title,
                color = titleColor,
                style = BalancedCourseTitleStyle,
                fontFamily = LinenUiFont,
                fontSize = (policy.titleFontSizeSp - 1.0f).coerceAtLeast(9.0f).sp,
                lineHeight = (policy.titleLineHeightSp - 1.0f).coerceAtLeast(11.5f).sp,
                letterSpacing = (-0.4).sp,
                fontWeight = if (isCurrentWeek) FontWeight.SemiBold else FontWeight.Medium,
                textAlign = textAlign,
                maxLines = policy.titleMaxLines,
                overflow = TextOverflow.Ellipsis,
            )
            if (policy.showRoom) {
                Spacer(Modifier.height(3.dp))
                // 7 列实景与预览共用：常见 5–6 字符教室号（如「北2A217」）强制单行，
                // 窄卡内按 0.25sp 步进自动缩字，不再被拆成「北 / 2A217」；超长教室名仍允许两行。
                val singleLineRoom = compactRoom.length <= 6
                val roomAutoSize = if (singleLineRoom) {
                    remember(policy.roomFontSizeSp) {
                        TextAutoSize.StepBased(
                            minFontSize = 8.sp,
                            maxFontSize = policy.roomFontSizeSp.sp,
                            stepSize = 0.25.sp,
                        )
                    }
                } else {
                    null
                }
                Text(
                    text = compactRoom,
                    color = subtitleColor,
                    fontFamily = LinenUiFont,
                    fontSize = policy.roomFontSizeSp.sp,
                    lineHeight = policy.roomLineHeightSp.sp,
                    letterSpacing = (-0.15).sp,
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
                    color = subtitleColor,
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
