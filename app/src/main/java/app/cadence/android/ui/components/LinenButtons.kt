package app.cadence.android.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.dropShadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.shadow.Shadow
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import app.cadence.android.ui.haptics.LocalLinenHaptics
import app.cadence.android.ui.theme.LinenCobaltRadius
import app.cadence.android.ui.theme.LinenCobaltTypography
import app.cadence.android.ui.theme.LocalLinenColors

/**
 * 柔和按压微压暗遮罩：在组件内容之上绘制极轻的暗色叠加层，
 * 替代默认过重的深灰 Ripple 波纹，所有配色均来自主题令牌。
 */
@Composable
fun Modifier.linenPressDim(
    interactionSource: InteractionSource,
    enabled: Boolean = true,
    maxAlphaMultiplier: Float = 1f,
): Modifier {
    if (!enabled) return this
    val colors = LocalLinenColors.current
    val isPressed by interactionSource.collectIsPressedAsState()
    val overlayAlphaState = animateFloatAsState(
        targetValue = if (isPressed) (colors.pressOverlayAlpha * maxAlphaMultiplier).coerceIn(0f, 0.35f) else 0f,
        animationSpec = tween(durationMillis = if (isPressed) 55 else 160),
        label = "linenPressDim",
    )
    return this.drawWithContent {
        drawContent()
        val a = overlayAlphaState.value
        if (a > 0.002f) {
            drawRect(colors.pressOverlayColor.copy(alpha = a))
        }
    }
}

/**
 * 一级主按钮（柔和纵向微渐变 + 1dp 顶部受光内描边 + 同色系柔光投影 + 弹性按压与触感）。
 */
@Composable
fun LinenPrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    leadingIcon: ImageVector? = null,
    enabled: Boolean = true,
    hapticOnClick: Boolean = true,
) {
    val colors = LocalLinenColors.current
    val haptics = LocalLinenHaptics.current
    val interaction = remember { MutableInteractionSource() }
    val shape = LinenCobaltRadius.FieldShape

    val backgroundBrush: Brush = if (enabled) {
        Brush.verticalGradient(
            colors = listOf(colors.primaryGradientTop, colors.primaryGradientBottom),
        )
    } else {
        SolidColor(colors.well)
    }
    val rimBrush: Brush = if (enabled) {
        Brush.verticalGradient(
            colors = listOf(colors.primaryRimTop, colors.primaryRimBottom),
        )
    } else {
        SolidColor(colors.hairline.copy(alpha = 0.7f))
    }
    val fg = if (enabled) colors.onCobalt else colors.tertiary

    val glowModifier = if (enabled) {
        Modifier.dropShadow(
            shape = shape,
            shadow = Shadow(
                radius = 16.dp,
                color = colors.primaryGlowColor,
                offset = DpOffset(0.dp, 6.dp),
                alpha = colors.primaryGlowAlpha,
            ),
        )
    } else {
        Modifier
    }

    Row(
        modifier = modifier
            .defaultMinSize(minHeight = 46.dp)
            .linenPressScale(interaction, pressedScale = 0.96f, enabled = enabled)
            .then(glowModifier)
            .clip(shape)
            .background(backgroundBrush)
            .border(1.dp, rimBrush, shape)
            .linenPressDim(interaction, enabled = enabled, maxAlphaMultiplier = 1.15f)
            .clickable(
                interactionSource = interaction,
                indication = null,
                enabled = enabled,
                role = Role.Button,
            ) {
                if (hapticOnClick) haptics.click()
                onClick()
            }
            .padding(horizontal = 18.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (leadingIcon != null) {
            Icon(
                imageVector = leadingIcon,
                contentDescription = null,
                tint = fg,
                modifier = Modifier.size(18.dp),
            )
            Spacer(Modifier.width(7.dp))
        }
        Text(
            text = text,
            color = fg,
            style = LinenCobaltTypography.action,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/**
 * 二级操作按钮（中性珠光微渐变 / 危险樱粉微渐变 + 0.8dp 清晰描边 + 轻实体投影 + 弹性按压）。
 */
@Composable
fun LinenSecondaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    leadingIcon: ImageVector? = null,
    isDanger: Boolean = false,
    enabled: Boolean = true,
    hapticOnClick: Boolean = true,
) {
    val colors = LocalLinenColors.current
    val haptics = LocalLinenHaptics.current
    val interaction = remember { MutableInteractionSource() }
    val shape = LinenCobaltRadius.FieldShape

    val backgroundBrush: Brush = when {
        !enabled -> SolidColor(colors.well)
        isDanger -> Brush.verticalGradient(listOf(colors.dangerBtnTop, colors.dangerBtnBottom))
        else -> Brush.verticalGradient(listOf(colors.neutralBtnTop, colors.neutralBtnBottom))
    }
    val borderColor: Color = when {
        !enabled -> colors.hairline.copy(alpha = 0.6f)
        isDanger -> colors.dangerBtnBorder
        else -> colors.neutralBtnBorder
    }
    val fg: Color = when {
        !enabled -> colors.tertiary
        isDanger -> colors.danger
        else -> colors.text
    }
    val shadowModifier = if (enabled) {
        Modifier.dropShadow(
            shape = shape,
            shadow = Shadow(
                radius = 8.dp,
                color = colors.neutralBtnShadowColor,
                offset = DpOffset(0.dp, 2.dp),
                alpha = colors.neutralBtnShadowAlpha,
            ),
        )
    } else {
        Modifier
    }

    Row(
        modifier = modifier
            .defaultMinSize(minHeight = 46.dp)
            .linenPressScale(interaction, pressedScale = 0.96f, enabled = enabled)
            .then(shadowModifier)
            .clip(shape)
            .background(backgroundBrush)
            .border(0.8.dp, borderColor, shape)
            .linenPressDim(interaction, enabled = enabled)
            .clickable(
                interactionSource = interaction,
                indication = null,
                enabled = enabled,
                role = Role.Button,
            ) {
                if (hapticOnClick) haptics.click()
                onClick()
            }
            .padding(horizontal = 16.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (leadingIcon != null) {
            Icon(
                imageVector = leadingIcon,
                contentDescription = null,
                tint = fg,
                modifier = Modifier.size(17.dp),
            )
            Spacer(Modifier.width(6.dp))
        }
        Text(
            text = text,
            color = fg,
            style = LinenCobaltTypography.action,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/**
 * 顶栏冰蓝通透胶囊按钮（如「新建」「添加」）：
 * - 极浅冰蓝纵向微渐变 + 0.8dp 半透明亮蓝描边 + 矢量 `+` 图标（解决 ASCII `+` 与中文基线错位）；
 * - 在深色模式下自动切换为沉稳深蓝通透材质，无刺眼白边。
 */
@Composable
fun LinenTopBarTonalButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    leadingIcon: ImageVector? = Icons.Rounded.Add,
    hapticOnClick: Boolean = true,
) {
    val colors = LocalLinenColors.current
    val haptics = LocalLinenHaptics.current
    val interaction = remember { MutableInteractionSource() }
    val bgBrush = Brush.verticalGradient(
        colors = listOf(colors.tonalAccentTop, colors.tonalAccentBottom),
    )

    Row(
        modifier = modifier
            .defaultMinSize(minHeight = 36.dp)
            .linenPressScale(interaction, pressedScale = 0.96f)
            .dropShadow(
                shape = CircleShape,
                shadow = Shadow(
                    radius = 8.dp,
                    color = colors.primaryGlowColor,
                    offset = DpOffset(0.dp, 2.dp),
                    alpha = if (colors.isDark) 0.16f else 0.10f,
                ),
            )
            .clip(CircleShape)
            .background(bgBrush)
            .border(0.8.dp, colors.tonalAccentBorder, CircleShape)
            .linenPressDim(interaction)
            .clickable(
                interactionSource = interaction,
                indication = null,
                role = Role.Button,
            ) {
                if (hapticOnClick) haptics.click()
                onClick()
            }
            .padding(
                start = if (leadingIcon != null) 11.dp else 14.dp,
                end = 14.dp,
                top = 7.dp,
                bottom = 7.dp,
            ),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (leadingIcon != null) {
            Icon(
                imageVector = leadingIcon,
                contentDescription = null,
                tint = colors.cobalt,
                modifier = Modifier.size(16.dp),
            )
            Spacer(Modifier.width(4.dp))
        }
        Text(
            text = text,
            color = colors.cobalt,
            style = LinenCobaltTypography.action,
            maxLines = 1,
        )
    }
}

enum class LinenCardActionTone {
    NEUTRAL,
    ACCENT,
    DANGER,
}

private val CardActionShape = RoundedCornerShape(10.dp)

/**
 * 卡片内轻实体二级操作按钮（如「复制」「编辑」「删除」「设为当前」）：
 * - 采用 `10.dp` 轻圆角微立体按键，与无边框胶囊状态标签（`当前使用` / `1 个`）形成清晰层次区分；
 * - 中性态珠光微渐变 + 冷灰描边 + 轻投影；危险态樱粉微渐变 + 浅红描边；强调态冰蓝微渐变 + 亮蓝描边。
 */
@Composable
fun LinenCardActionButton(
    label: String,
    icon: ImageVector? = null,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tone: LinenCardActionTone = LinenCardActionTone.NEUTRAL,
    hapticOnClick: Boolean = true,
) {
    val colors = LocalLinenColors.current
    val haptics = LocalLinenHaptics.current
    val interaction = remember { MutableInteractionSource() }

    val bgBrush = when (tone) {
        LinenCardActionTone.NEUTRAL -> Brush.verticalGradient(listOf(colors.neutralBtnTop, colors.neutralBtnBottom))
        LinenCardActionTone.ACCENT -> Brush.verticalGradient(listOf(colors.tonalAccentTop, colors.tonalAccentBottom))
        LinenCardActionTone.DANGER -> Brush.verticalGradient(listOf(colors.dangerBtnTop, colors.dangerBtnBottom))
    }
    val borderColor = when (tone) {
        LinenCardActionTone.NEUTRAL -> colors.neutralBtnBorder
        LinenCardActionTone.ACCENT -> colors.tonalAccentBorder
        LinenCardActionTone.DANGER -> colors.dangerBtnBorder
    }
    val fgColor = when (tone) {
        LinenCardActionTone.NEUTRAL -> colors.text
        LinenCardActionTone.ACCENT -> colors.cobalt
        LinenCardActionTone.DANGER -> colors.danger
    }

    Row(
        modifier = modifier
            .defaultMinSize(minHeight = 32.dp)
            .linenPressScale(interaction, pressedScale = 0.96f)
            .dropShadow(
                shape = CardActionShape,
                shadow = Shadow(
                    radius = 6.dp,
                    color = colors.neutralBtnShadowColor,
                    offset = DpOffset(0.dp, 1.5.dp),
                    alpha = colors.neutralBtnShadowAlpha,
                ),
            )
            .clip(CardActionShape)
            .background(bgBrush)
            .border(0.8.dp, borderColor, CardActionShape)
            .linenPressDim(interaction)
            .clickable(
                interactionSource = interaction,
                indication = null,
                role = Role.Button,
            ) {
                if (hapticOnClick) haptics.click()
                onClick()
            }
            .padding(
                start = if (icon != null) 9.dp else 11.dp,
                end = 11.dp,
                top = 6.dp,
                bottom = 6.dp,
            ),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = fgColor,
                modifier = Modifier.size(14.5.dp),
            )
            Spacer(Modifier.width(4.5.dp))
        }
        Text(
            text = label,
            color = fgColor,
            style = LinenCobaltTypography.caption.copy(fontWeight = FontWeight.SemiBold),
            maxLines = 1,
        )
    }
}
