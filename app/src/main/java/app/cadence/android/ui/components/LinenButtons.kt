package app.cadence.android.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.dropShadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.shadow.Shadow
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import app.cadence.android.ui.theme.LinenCobaltRadius
import app.cadence.android.ui.theme.LinenCobaltTypography
import app.cadence.android.ui.theme.LocalLinenColors

/**
 * 一级主按钮：
 * - 柔和纵向微渐变 + 1dp 顶部受光内描边 + 同色系柔光投影；
 * - 接入 [JellyInteractive] 液态果冻磁吸位移与面积守恒形变，按压微胀至 1.02f 并叠加青蓝透亮发光层；
 * - 背景承接 100% 果冻形变，前景图标与文字仅跟手平移 + 轻柔等比微胀，保持边缘锐利。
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

    val surfaceModifier = Modifier
        .then(
            if (enabled) {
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
            },
        )
        .clip(shape)
        .background(backgroundBrush)
        .border(1.dp, rimBrush, shape)

    JellyInteractive(
        spec = JellyTouchSpec.WideButton,
        shape = shape,
        luminousOverlayColor = colors.primaryLuminousOverlay,
        luminousRimColor = colors.primaryRimTop,
        onClick = onClick,
        modifier = modifier.defaultMinSize(minHeight = 46.dp),
        surfaceModifier = surfaceModifier,
        contentPadding = PaddingValues(horizontal = 18.dp, vertical = 12.dp),
        enabled = enabled,
        hapticOnPress = hapticOnClick,
        hapticOnClick = hapticOnClick,
    ) {
        Row(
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
}

/**
 * 二级操作按钮（中性珠光微渐变 / 危险樱粉微渐变 + 0.8dp 清晰描边 + 轻实体投影 + 液态果冻按压提亮）。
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

    val surfaceModifier = Modifier
        .then(
            if (enabled) {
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
            },
        )
        .clip(shape)
        .background(backgroundBrush)
        .border(0.8.dp, borderColor, shape)

    JellyInteractive(
        spec = JellyTouchSpec.WideButton,
        shape = shape,
        luminousOverlayColor = colors.surfaceLuminousOverlay,
        luminousRimColor = colors.surfaceLuminousRim,
        onClick = onClick,
        modifier = modifier.defaultMinSize(minHeight = 46.dp),
        surfaceModifier = surfaceModifier,
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        enabled = enabled,
        hapticOnPress = hapticOnClick,
        hapticOnClick = hapticOnClick,
    ) {
        Row(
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
}

/**
 * 顶栏冰蓝通透胶囊按钮（如「新建」「添加」）：
 * - 极浅冰蓝纵向微渐变 + 0.8dp 半透明亮蓝描边 + 矢量 `+` 图标；
 * - 接入 5dp 磁吸位移与 7% 温和果冻形变（独立顶栏不受滚动限制）。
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
    val bgBrush = Brush.verticalGradient(
        colors = listOf(colors.tonalAccentTop, colors.tonalAccentBottom),
    )

    val surfaceModifier = Modifier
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

    JellyInteractive(
        spec = JellyTouchSpec.TopBarCapsule,
        shape = CircleShape,
        luminousOverlayColor = colors.surfaceLuminousOverlay,
        luminousRimColor = colors.surfaceLuminousRim,
        onClick = onClick,
        modifier = modifier.defaultMinSize(minHeight = 36.dp),
        surfaceModifier = surfaceModifier,
        contentPadding = PaddingValues(
            start = if (leadingIcon != null) 11.dp else 14.dp,
            end = 14.dp,
            top = 7.dp,
            bottom = 7.dp,
        ),
        hapticOnPress = hapticOnClick,
        hapticOnClick = hapticOnClick,
    ) {
        Row(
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
}

/**
 * 紧凑型浅冰蓝通透微立体胶囊按钮（用于「桌面小组件」的 `+ 添加` 与「今日」页的 `回到今日`）：
 * - 复用冰蓝微渐变 + 0.8dp 亮蓝描边 + 轻度果冻跟手物理与触感联动；
 * - 默认启用滚动安全型 `JellyTouchSpec.CardAction`，嵌入滚动列表不拦截上下滑动。
 */
@Composable
fun LinenCompactTonalButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    leadingIcon: ImageVector? = null,
    scrollSafe: Boolean = true,
    hapticOnClick: Boolean = true,
) {
    val colors = LocalLinenColors.current
    val bgBrush = Brush.verticalGradient(
        colors = listOf(colors.tonalAccentTop, colors.tonalAccentBottom),
    )

    val surfaceModifier = Modifier
        .dropShadow(
            shape = CircleShape,
            shadow = Shadow(
                radius = 6.dp,
                color = colors.primaryGlowColor,
                offset = DpOffset(0.dp, 1.5.dp),
                alpha = if (colors.isDark) 0.16f else 0.10f,
            ),
        )
        .clip(CircleShape)
        .background(bgBrush)
        .border(0.8.dp, colors.tonalAccentBorder, CircleShape)

    JellyInteractive(
        spec = if (scrollSafe) JellyTouchSpec.CardAction else JellyTouchSpec.TopBarCapsule,
        shape = CircleShape,
        luminousOverlayColor = colors.surfaceLuminousOverlay,
        luminousRimColor = colors.surfaceLuminousRim,
        onClick = onClick,
        modifier = modifier.defaultMinSize(minHeight = 30.dp),
        surfaceModifier = surfaceModifier,
        contentPadding = PaddingValues(
            start = if (leadingIcon != null) 9.dp else 11.dp,
            end = 11.dp,
            top = 5.dp,
            bottom = 5.dp,
        ),
        hapticOnPress = hapticOnClick,
        hapticOnClick = hapticOnClick,
    ) {
        Row(
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (leadingIcon != null) {
                Icon(
                    imageVector = leadingIcon,
                    contentDescription = null,
                    tint = colors.cobalt,
                    modifier = Modifier.size(13.5.dp),
                )
                Spacer(Modifier.width(3.5.dp))
            }
            Text(
                text = text,
                color = colors.cobalt,
                style = LinenCobaltTypography.caption.copy(fontWeight = FontWeight.SemiBold),
                maxLines = 1,
            )
        }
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
 * - 10dp 轻圆角微立体按键，与无边框状态标签彻底区分；
 * - 接入滚动安全型 `JellyTouchSpec.CardAction`，内嵌于滚动列表时绝不劫持上下滑动。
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

    val surfaceModifier = Modifier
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

    JellyInteractive(
        spec = JellyTouchSpec.CardAction,
        shape = CardActionShape,
        luminousOverlayColor = colors.surfaceLuminousOverlay,
        luminousRimColor = colors.surfaceLuminousRim,
        onClick = onClick,
        modifier = modifier.defaultMinSize(minHeight = 32.dp),
        surfaceModifier = surfaceModifier,
        contentPadding = PaddingValues(
            start = if (icon != null) 9.dp else 11.dp,
            end = 11.dp,
            top = 6.dp,
            bottom = 6.dp,
        ),
        hapticOnPress = hapticOnClick,
        hapticOnClick = hapticOnClick,
    ) {
        Row(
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
}
