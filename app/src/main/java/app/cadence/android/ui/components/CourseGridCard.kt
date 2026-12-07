package app.cadence.android.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.cadence.android.domain.util.CourseCardFormatter
import app.cadence.android.ui.theme.DisplayFontFamily
import app.cadence.android.ui.theme.LinenCobaltTypography
import app.cadence.android.ui.theme.LinenCoursePalette
import app.cadence.android.ui.theme.LinenUiFont
import app.cadence.android.ui.theme.LocalLinenColors

/**
 * 课表网格与「外观与主题」实时预览共用的统一课程卡片组件：
 * - 非本周课程彻底移除 `[非本周]` 文本前缀，改以低饱和灰底 + `1.dp` 虚线圆角描边 + 可调透明度区分；
 * - 直接接收外部精确 [cardHeightDp] 计算排版策略，**零 `BoxWithConstraints` 子组合开销**，保障 120Hz 翻周丝滑不掉帧。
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
    note: String = "",
    showLocation: Boolean = true,
    showNote: Boolean = false,
    centerText: Boolean = false,
    nonCurrentWeekAlpha: Float = 0.50f,
    conflictBadgeCount: Int = 0,
    onClick: (() -> Unit)? = null,
) {
    val colors = LocalLinenColors.current
    val interaction = remember { MutableInteractionSource() }
    val clampedNonCurrent = nonCurrentWeekAlpha.coerceIn(0.25f, 0.80f)
    val style = remember(colorHex, isCurrentWeek, colors.isDark, cardAlpha, clampedNonCurrent, colors.well) {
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
    val shape = remember(cardCornerRadius) { RoundedCornerShape(cardCornerRadius) }
    val compactRoom = remember(room) { CourseCardFormatter.formatRoomCompact(room) }
    val formattedTeacher = remember(teacher) { CourseCardFormatter.formatTeachers(teacher) }
    val cleanNote = remember(note) { note.trim() }
    val showConflictBadge = conflictBadgeCount > 0
    val contentAlpha = if (isCurrentWeek) {
        1f
    } else if (colors.isDark) {
        (clampedNonCurrent + 0.08f).coerceIn(0.32f, 0.88f)
    } else {
        clampedNonCurrent
    }
    // 外边距(2dp*2) + 内边距(4.5dp*2) = 13dp，直接算出精确内容高度，零 Subcomposition
    val contentHeightDp = (cardHeightDp.value - 13f).coerceAtLeast(16f)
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
                    Modifier.linenPressScale(interaction, pressedScale = 0.95f)
                } else {
                    Modifier
                },
            )
            .background(style.container, shape)
            .then(
                if (isCurrentWeek) {
                    Modifier.border(1.dp, style.border, shape)
                } else {
                    Modifier
                },
            )
            .drawBehind {
                if (isCurrentWeek) {
                    val barWidth = 2.5.dp.toPx()
                    val leftInset = 2.5.dp.toPx()
                    val vInsetDp = CourseCardFormatter.computeAccentBarVerticalInsetDp(
                        cardHeightDp = size.height.toDp().value,
                        cornerRadiusDp = cardCornerRadius.value,
                    )
                    val vInset = vInsetDp.dp.toPx()
                    val barH = (size.height - vInset * 2f).coerceAtLeast(4.dp.toPx())
                    drawRoundRect(
                        color = style.accentBar,
                        topLeft = Offset(leftInset, (size.height - barH) / 2f),
                        size = Size(barWidth, barH),
                        cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f),
                    )
                } else {
                    val strokePx = 1.dp.toPx()
                    val half = strokePx / 2f
                    val cornerPx = (cardCornerRadius.toPx() - half).coerceAtLeast(0f)
                    drawRoundRect(
                        color = style.border,
                        topLeft = Offset(half, half),
                        size = Size(
                            (size.width - strokePx).coerceAtLeast(0f),
                            (size.height - strokePx).coerceAtLeast(0f),
                        ),
                        cornerRadius = CornerRadius(cornerPx, cornerPx),
                        style = Stroke(
                            width = strokePx,
                            pathEffect = PathEffect.dashPathEffect(
                                floatArrayOf(4.dp.toPx(), 3.dp.toPx()),
                                0f,
                            ),
                        ),
                    )
                }
            }
            .then(
                if (onClick != null) {
                    Modifier.clickable(
                        interactionSource = interaction,
                        indication = null,
                        role = Role.Button,
                        onClick = onClick,
                    )
                } else {
                    Modifier
                },
            )
            .padding(
                start = if (isCurrentWeek) 7.5.dp else 5.5.dp,
                end = 4.5.dp,
                top = 4.5.dp,
                bottom = 4.5.dp,
            ),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .then(if (contentAlpha < 0.999f) Modifier.graphicsLayer { alpha = contentAlpha } else Modifier),
            horizontalAlignment = if (centerText) Alignment.CenterHorizontally else Alignment.Start,
            verticalArrangement = if (centerText) Arrangement.Center else Arrangement.Top,
        ) {
            Text(
                text = title,
                color = style.titleColor,
                fontFamily = LinenUiFont,
                fontSize = policy.titleFontSizeSp.sp,
                lineHeight = policy.titleLineHeightSp.sp,
                fontWeight = if (isCurrentWeek) FontWeight.SemiBold else FontWeight.Medium,
                textAlign = textAlign,
                maxLines = policy.titleMaxLines,
                overflow = TextOverflow.Ellipsis,
            )
            if (policy.showRoom) {
                Spacer(Modifier.height(3.dp))
                Text(
                    text = compactRoom,
                    color = style.subtitleColor,
                    fontFamily = LinenUiFont,
                    fontSize = policy.roomFontSizeSp.sp,
                    lineHeight = policy.roomLineHeightSp.sp,
                    fontWeight = FontWeight.Medium,
                    textAlign = textAlign,
                    maxLines = policy.roomMaxLines,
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
                    color = style.titleColor.copy(alpha = 0.55f),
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
                    color = style.subtitleColor.copy(alpha = 0.78f),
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
                    color = style.subtitleColor,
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
                    fontFamily = DisplayFontFamily,
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Bold,
                    lineHeight = 11.sp,
                    style = LinenCobaltTypography.monoSmall.copy(
                        fontSize = 9.sp,
                        lineHeight = 11.sp,
                        fontWeight = FontWeight.Bold,
                    ),
                    maxLines = 1,
                )
            }
        }
    }
}
