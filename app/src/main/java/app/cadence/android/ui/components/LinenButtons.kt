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
import androidx.compose.ui.unit.sp
import app.cadence.android.ui.theme.LinenCobaltTypography
import app.cadence.android.ui.theme.LocalLinenColors

enum class LinenPrimaryButtonStyle {
    /** 通栏宽主按钮 / 弹窗底栏主按钮：48dp 高，14dp 圆角 */
    WIDE,
    /** 独立居中主按钮（如「+ 添加课程」「添加第一条调休」）：44dp 高，全圆角胶囊 */
    PILL,
}

private val WideButtonShape = RoundedCornerShape(14.dp)

/**
 * 一级主按钮（去浊减法极简旗舰质感）：
 * - 沉稳凝练的 3%–4% 纵向微过渡 + 0.5dp 顶部微光细边 + 极轻中性接触阴影（完全去除大范围亮蓝外发光）；
 * - 保留 [JellyInteractive] 果冻跟手形变、按压微光反馈与触感反馈联动。
 */
@Composable
fun LinenPrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    leadingIcon: ImageVector? = null,
    style: LinenPrimaryButtonStyle = LinenPrimaryButtonStyle.WIDE,
    enabled: Boolean = true,
    hapticOnClick: Boolean = true,
) {
    val colors = LocalLinenColors.current
    val isPill = style == LinenPrimaryButtonStyle.PILL
    val shape = if (isPill) CircleShape else WideButtonShape
    val minHeight = if (isPill) 44.dp else 48.dp
    val contentPadding = if (isPill) {
        PaddingValues(horizontal = 24.dp, vertical = 10.dp)
    } else {
        PaddingValues(horizontal = 20.dp, vertical = 12.dp)
    }
    val iconSize = if (isPill) 16.dp else 18.dp
    val iconGap = if (isPill) 6.dp else 7.dp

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
                        radius = 4.dp,
                        color = colors.primaryContactShadowColor,
                        offset = DpOffset(0.dp, 2.dp),
                        alpha = colors.primaryContactShadowAlpha,
                    ),
                )
            } else {
                Modifier
            },
        )
        .clip(shape)
        .background(backgroundBrush)
        .border(0.5.dp, rimBrush, shape)

    JellyInteractive(
        spec = JellyTouchSpec.WideButton,
        shape = shape,
        luminousOverlayColor = colors.primaryLuminousOverlay,
        luminousRimColor = colors.primaryRimTop,
        onClick = onClick,
        modifier = modifier.defaultMinSize(minHeight = minHeight),
        surfaceModifier = surfaceModifier,
        contentPadding = contentPadding,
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
                    modifier = Modifier.size(iconSize),
                )
                Spacer(Modifier.width(iconGap))
            }
            Text(
                text = text,
                color = fg,
                style = LinenCobaltTypography.action.copy(
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/**
 * 二级操作按钮（与宽主按钮成对用于弹窗与底栏，48dp 高 + 14dp 圆角，完全零阴影）：
 * - 中性态：纯净纯色底 + 0.5dp 锐利发丝冷灰边；
 * - 危险态：纯净极浅樱粉底（深色 14% 柔红透底），无边框、无阴影。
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
    val shape = WideButtonShape

    val bgColor: Color = when {
        !enabled -> colors.well
        isDanger -> colors.dangerBtnBg
        else -> colors.neutralBtnBg
    }
    val borderColor: Color = when {
        !enabled -> colors.hairline.copy(alpha = 0.6f)
        isDanger -> Color.Transparent
        else -> colors.neutralBtnBorder
    }
    val fg: Color = when {
        !enabled -> colors.tertiary
        isDanger -> colors.dangerBtnFg
        else -> colors.text
    }

    val surfaceModifier = Modifier
        .clip(shape)
        .background(bgColor)
        .then(
            if (borderColor != Color.Transparent) {
                Modifier.border(0.5.dp, borderColor, shape)
            } else {
                Modifier
            },
        )

    JellyInteractive(
        spec = JellyTouchSpec.WideButton,
        shape = shape,
        luminousOverlayColor = colors.surfaceLuminousOverlay,
        luminousRimColor = colors.surfaceLuminousRim,
        onClick = onClick,
        modifier = modifier.defaultMinSize(minHeight = 48.dp),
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
                    modifier = Modifier.size(17.dp),
                )
                Spacer(Modifier.width(6.dp))
            }
            Text(
                text = text,
                color = fg,
                style = LinenCobaltTypography.action.copy(
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Medium,
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/**
 * 顶栏轻主色胶囊按钮（如「+ 新建」「+ 添加」）：
 * - 全圆角胶囊，36dp 高，零阴影；
 * - 浅色采用纯净冰蓝底 + 0.5dp 8% 极淡发丝边；深色采用 16% 透底无边框；
 * - 保留果冻跟手形变与触感反馈。
 */
@Composable
fun LinenTopBarTonalButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    leadingIcon: ImageVector? = CadenceLineIcons.Plus,
    hapticOnClick: Boolean = true,
) {
    val colors = LocalLinenColors.current

    val surfaceModifier = Modifier
        .clip(CircleShape)
        .background(colors.tonalAccentBg)
        .then(
            if (colors.tonalAccentBorder != Color.Transparent) {
                Modifier.border(0.5.dp, colors.tonalAccentBorder, CircleShape)
            } else {
                Modifier
            },
        )

    JellyInteractive(
        spec = JellyTouchSpec.TopBarCapsule,
        shape = CircleShape,
        luminousOverlayColor = colors.surfaceLuminousOverlay,
        luminousRimColor = colors.surfaceLuminousRim,
        onClick = onClick,
        modifier = modifier.defaultMinSize(minHeight = 36.dp),
        surfaceModifier = surfaceModifier,
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 7.dp),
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
                    tint = colors.tonalAccentFg,
                    modifier = Modifier.size(15.dp),
                )
                Spacer(Modifier.width(5.dp))
            }
            Text(
                text = text,
                color = colors.tonalAccentFg,
                style = LinenCobaltTypography.action.copy(
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.SemiBold,
                ),
                maxLines = 1,
            )
        }
    }
}

/**
 * 卡片内轻主色胶囊按钮（如「桌面小组件」的「+ 添加」）：
 * - 与 [LinenCardActionButton] 完全同源的 34dp 高度与全圆角胶囊比例，零阴影；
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

    val surfaceModifier = Modifier
        .clip(CircleShape)
        .background(colors.tonalAccentBg)
        .then(
            if (colors.tonalAccentBorder != Color.Transparent) {
                Modifier.border(0.5.dp, colors.tonalAccentBorder, CircleShape)
            } else {
                Modifier
            },
        )

    JellyInteractive(
        spec = if (scrollSafe) JellyTouchSpec.CardAction else JellyTouchSpec.TopBarCapsule,
        shape = CircleShape,
        luminousOverlayColor = colors.surfaceLuminousOverlay,
        luminousRimColor = colors.surfaceLuminousRim,
        onClick = onClick,
        modifier = modifier.defaultMinSize(minHeight = 34.dp),
        surfaceModifier = surfaceModifier,
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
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
                    tint = colors.tonalAccentFg,
                    modifier = Modifier.size(15.dp),
                )
                Spacer(Modifier.width(5.dp))
            }
            Text(
                text = text,
                color = colors.tonalAccentFg,
                style = LinenCobaltTypography.action.copy(
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.SemiBold,
                ),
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

/**
 * 卡片内胶囊操作按钮（如「复制」「编辑」「删除」「设为当前」「样式 · 100%」）：
 * - 全部统一全圆角胶囊 `CircleShape` + 34dp 高 + 零阴影；
 * - NEUTRAL：纯净浅灰/深透底 + 0.5dp 发丝边；
 * - ACCENT：纯净冰蓝/深透主色底 + 浅色极淡 0.5dp 边（深色无边）；
 * - DANGER：纯净极浅樱粉底（深色 14% 柔红透底），无边框、无阴影；
 * - 接入滚动安全型 `JellyTouchSpec.CardAction`，内嵌滚动列表绝不劫持上下滑动。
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

    val bgColor = when (tone) {
        LinenCardActionTone.NEUTRAL -> colors.neutralBtnBg
        LinenCardActionTone.ACCENT -> colors.tonalAccentBg
        LinenCardActionTone.DANGER -> colors.dangerBtnBg
    }
    val borderColor = when (tone) {
        LinenCardActionTone.NEUTRAL -> colors.neutralBtnBorder
        LinenCardActionTone.ACCENT -> colors.tonalAccentBorder
        LinenCardActionTone.DANGER -> Color.Transparent
    }
    val fgColor = when (tone) {
        LinenCardActionTone.NEUTRAL -> colors.text
        LinenCardActionTone.ACCENT -> colors.tonalAccentFg
        LinenCardActionTone.DANGER -> colors.dangerBtnFg
    }
    val labelWeight = if (tone == LinenCardActionTone.ACCENT) FontWeight.SemiBold else FontWeight.Medium

    val surfaceModifier = Modifier
        .clip(CircleShape)
        .background(bgColor)
        .then(
            if (borderColor != Color.Transparent) {
                Modifier.border(0.5.dp, borderColor, CircleShape)
            } else {
                Modifier
            },
        )

    JellyInteractive(
        spec = JellyTouchSpec.CardAction,
        shape = CircleShape,
        luminousOverlayColor = colors.surfaceLuminousOverlay,
        luminousRimColor = colors.surfaceLuminousRim,
        onClick = onClick,
        modifier = modifier.defaultMinSize(minHeight = 34.dp),
        surfaceModifier = surfaceModifier,
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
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
                    modifier = Modifier.size(15.dp),
                )
                Spacer(Modifier.width(5.dp))
            }
            Text(
                text = label,
                color = fgColor,
                style = LinenCobaltTypography.action.copy(
                    fontSize = 13.5.sp,
                    fontWeight = labelWeight,
                ),
                maxLines = 1,
            )
        }
    }
}
