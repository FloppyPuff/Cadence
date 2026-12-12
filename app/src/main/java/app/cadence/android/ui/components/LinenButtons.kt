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
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.cadence.android.ui.theme.LinenCobaltRadius
import app.cadence.android.ui.theme.LinenCobaltStroke
import app.cadence.android.ui.theme.LinenCobaltTypography
import app.cadence.android.ui.theme.LocalLinenColors

enum class LinenPrimaryButtonStyle {
    /** 通栏宽主按钮 / 弹窗底栏主按钮：48dp 高，全圆角胶囊 */
    WIDE,
    /** 独立居中主按钮（如「添加课程」「添加第一条调休」）：42dp 高，全圆角胶囊 */
    PILL,
}

enum class LinenPrimaryButtonTone {
    /** 品牌点缀：`cobaltFill` 底 + `onCobalt` 字（默认） */
    ACCENT,
    /** 反色墨底：`invertedBg` 底 + `invertedInk` 字（详情页底部常驻 CTA） */
    INK,
}

/**
 * 一级主按钮（Primary CTA — 纯平零阴影）：
 * - 全站统一为全圆角胶囊：通栏 48dp、独立紧凑 42dp，杜绝矩形黑块与胶囊语言割裂；
 * - 默认纯 `accent` (`cobaltFill`) 底 + 柔白字 (`onCobalt`)；传 [pebbleTone] 时改为顶光实体卵石材质
 *   （如今日页空态 `+ 添加课程` 的高反差浅色渐变）；
 * - 按压时切入轻量 `0.985f` 弹簧微缩与极克制压暗反馈，配合触感反馈。
 */
@Composable
fun LinenPrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    leadingIcon: ImageVector? = null,
    style: LinenPrimaryButtonStyle = LinenPrimaryButtonStyle.WIDE,
    tone: LinenPrimaryButtonTone = LinenPrimaryButtonTone.ACCENT,
    enabled: Boolean = true,
    hapticOnClick: Boolean = true,
    pebbleTone: LinenPebbleTone? = null,
) {
    val colors = LocalLinenColors.current
    val isCompact = style == LinenPrimaryButtonStyle.PILL
    val shape = LinenCobaltRadius.PillShape
    val minHeight = if (isCompact) 42.dp else 48.dp
    val contentPadding = if (isCompact) {
        PaddingValues(horizontal = 20.dp, vertical = 10.dp)
    } else {
        PaddingValues(horizontal = 22.dp, vertical = 12.dp)
    }
    val iconSize = if (isCompact) 16.dp else 17.dp
    val iconGap = 6.dp

    val bgColor = when {
        !enabled -> colors.well
        tone == LinenPrimaryButtonTone.INK -> colors.invertedBg
        else -> colors.cobaltFill
    }
    val borderColor = if (enabled) Color.Transparent else colors.hairline
    val fg = when {
        !enabled -> colors.tertiary
        pebbleTone == LinenPebbleTone.HIGH_CONTRAST && colors.isDark -> colors.invertedInk
        tone == LinenPrimaryButtonTone.INK -> colors.invertedInk
        else -> colors.onCobalt
    }
    val pressOverlay = if (tone == LinenPrimaryButtonTone.INK) {
        if (colors.isDark) Color(0x14000000) else Color(0x1FFFFFFF)
    } else {
        colors.primaryLuminousOverlay
    }

    val surfaceModifier = if (pebbleTone != null && enabled) {
        Modifier.linenPebbleSurface(shape = shape, tone = pebbleTone)
    } else {
        Modifier
            .clip(shape)
            .background(bgColor)
            .then(
                if (borderColor != Color.Transparent) {
                    Modifier.border(LinenCobaltStroke.control, borderColor, shape)
                } else {
                    Modifier
                },
            )
    }

    JellyInteractive(
        spec = JellyTouchSpec.WideButton,
        shape = shape,
        luminousOverlayColor = pressOverlay,
        luminousRimColor = Color.Unspecified,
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
                    fontSize = 14.5.sp,
                    fontWeight = FontWeight.Medium,
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/**
 * 二级操作按钮 / 危险操作按钮（零阴影、同高 44dp、全圆角胶囊）：
 * - 统一改用顶光实体卵石材质：次级 `SECONDARY`（深色柔灰微渐变 / 浅色柔白微渐变 + 顶亮底隐渐变边）；
 * - 危险态：低饱和暗红实体填充（`DANGER`）+ 极细顶光微红渐变边，不再使用四周均等红框。
 * - 圆角与通栏主 CTA 统一为 `PillShape`，仅以 44dp 高度与柔光层级保持次级权重。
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
    val shape = LinenCobaltRadius.PillShape

    val fg: Color = when {
        !enabled -> colors.tertiary
        isDanger -> colors.danger
        else -> colors.ink
    }
    val pressRim = if (isDanger) {
        colors.danger.copy(alpha = 0.22f)
    } else {
        Color.White.copy(alpha = if (colors.isDark) 0.10f else 0.35f)
    }

    val surfaceModifier = if (enabled) {
        Modifier.linenPebbleSurface(
            shape = shape,
            tone = if (isDanger) LinenPebbleTone.DANGER else LinenPebbleTone.SECONDARY,
        )
    } else {
        Modifier
            .clip(shape)
            .background(colors.well)
            .border(LinenCobaltStroke.control, colors.hairline, shape)
    }

    JellyInteractive(
        spec = JellyTouchSpec.WideButton,
        shape = shape,
        luminousOverlayColor = if (isDanger) colors.danger.copy(alpha = 0.08f) else colors.bgPressed.copy(alpha = 0.7f),
        luminousRimColor = pressRim,
        onClick = onClick,
        modifier = modifier.defaultMinSize(minHeight = 44.dp),
        surfaceModifier = surfaceModifier,
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 11.dp),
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
                    modifier = Modifier.size(16.dp),
                )
                Spacer(Modifier.width(6.dp))
            }
            Text(
                text = text,
                color = fg,
                style = LinenCobaltTypography.action.copy(
                    fontSize = 14.5.sp,
                    fontWeight = FontWeight.Medium,
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/**
 * 顶栏右侧「新增 / 次级工具」操作胶囊（如「+ 新建」「恢复默认」— Tonal Outlined Pill）：
 * - 默认 `NEUTRAL` 浅灰底 + `0.75dp` 细描边，与实心主操作胶囊明确分层；
 * - 全圆角胶囊、统一 `35dp` 高，完全零阴影，与 `26–28dp` 纯展示状态标签明确分层。
 */
@Composable
fun LinenTopBarTonalButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    leadingIcon: ImageVector? = CadenceLineIcons.Plus,
    tone: LinenCardActionTone = LinenCardActionTone.NEUTRAL,
    hapticOnClick: Boolean = true,
) {
    val colors = LocalLinenColors.current
    val shape = LinenCobaltRadius.PillShape
    val fg = when (tone) {
        LinenCardActionTone.ACCENT -> colors.cobalt
        LinenCardActionTone.NEUTRAL -> colors.ink
        LinenCardActionTone.DANGER -> colors.danger
    }
    val overlay = when (tone) {
        LinenCardActionTone.ACCENT -> colors.cobalt.copy(alpha = 0.08f)
        LinenCardActionTone.NEUTRAL -> colors.bgPressed.copy(alpha = 0.7f)
        LinenCardActionTone.DANGER -> colors.danger.copy(alpha = 0.10f)
    }
    val rim = when (tone) {
        LinenCardActionTone.ACCENT -> colors.cobalt.copy(alpha = 0.36f)
        LinenCardActionTone.NEUTRAL -> Color.White.copy(alpha = if (colors.isDark) 0.10f else 0.35f)
        LinenCardActionTone.DANGER -> colors.danger.copy(alpha = 0.22f)
    }

    val surfaceModifier = Modifier.linenPebbleSurface(
        shape = shape,
        tone = when (tone) {
            LinenCardActionTone.ACCENT -> LinenPebbleTone.ACCENT
            LinenCardActionTone.NEUTRAL -> LinenPebbleTone.SECONDARY
            LinenCardActionTone.DANGER -> LinenPebbleTone.DANGER
        },
    )

    JellyInteractive(
        spec = JellyTouchSpec.TopBarCapsule,
        shape = shape,
        luminousOverlayColor = overlay,
        luminousRimColor = rim,
        onClick = onClick,
        modifier = modifier.defaultMinSize(minHeight = 35.dp),
        surfaceModifier = surfaceModifier,
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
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
                    modifier = Modifier.size(16.dp),
                )
                Spacer(Modifier.width(5.dp))
            }
            Text(
                text = text,
                color = fg,
                style = LinenCobaltTypography.action.copy(
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.Medium,
                ),
                maxLines = 1,
            )
        }
    }
}

/**
 * 顶栏右侧「强确认 / 提交」主操作胶囊（如「保存」「应用」— Filled Primary Pill）：
 * - 实心 `cobaltFill` 底 + `onCobalt` 字，与 [LinenTopBarTonalButton] 同 `35dp` 高、同内边距 / 字号 / 按压弹性；
 * - 仅以填充色区分主次层级，禁用渐变、阴影与外发光。
 */
@Composable
fun LinenTopBarPrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    hapticOnClick: Boolean = true,
) {
    val colors = LocalLinenColors.current
    val shape = LinenCobaltRadius.PillShape
    val bg = if (enabled) colors.cobaltFill else colors.well
    val fg = if (enabled) colors.onCobalt else colors.tertiary

    val surfaceModifier = Modifier
        .clip(shape)
        .background(bg)
        .then(
            if (enabled) {
                Modifier
            } else {
                Modifier.border(LinenCobaltStroke.control, colors.hairline, shape)
            },
        )

    JellyInteractive(
        spec = JellyTouchSpec.TopBarCapsule,
        shape = shape,
        luminousOverlayColor = if (enabled) colors.primaryLuminousOverlay else Color.Transparent,
        luminousRimColor = Color.Unspecified,
        onClick = onClick,
        modifier = modifier.defaultMinSize(minHeight = 35.dp),
        surfaceModifier = surfaceModifier,
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
        enabled = enabled,
        hapticOnPress = hapticOnClick,
        hapticOnClick = hapticOnClick,
    ) {
        Text(
            text = text,
            color = fg,
            style = LinenCobaltTypography.action.copy(
                fontSize = 13.5.sp,
                fontWeight = FontWeight.Medium,
            ),
            maxLines = 1,
        )
    }
}

/**
 * 卡片内轻点缀扁平胶囊按钮（如「桌面小组件」的「+ 添加」）：
 * - 与 [LinenCardActionButton] 同高（`34dp`）、同全圆角胶囊、同 `0.75dp` 细描边，零阴影。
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
    val shape = LinenCobaltRadius.PillShape
    // 深色保持品牌点缀语言；浅色下位于纯白卡内，改用中性浅灰卵石避免顶边融底
    val pebbleTone = if (colors.isDark) LinenPebbleTone.ACCENT else LinenPebbleTone.CARD_SECONDARY
    val fg = if (colors.isDark) colors.cobalt else colors.ink

    val surfaceModifier = Modifier.linenPebbleSurface(
        shape = shape,
        tone = pebbleTone,
    )

    JellyInteractive(
        spec = if (scrollSafe) JellyTouchSpec.CardAction else JellyTouchSpec.TopBarCapsule,
        shape = shape,
        luminousOverlayColor = if (colors.isDark) {
            colors.cobalt.copy(alpha = 0.08f)
        } else {
            colors.bgPressed.copy(alpha = 0.60f)
        },
        luminousRimColor = if (colors.isDark) {
            colors.cobalt.copy(alpha = 0.36f)
        } else {
            Color.Black.copy(alpha = 0.10f)
        },
        onClick = onClick,
        modifier = modifier.defaultMinSize(minHeight = 34.dp),
        surfaceModifier = surfaceModifier,
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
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
                    modifier = Modifier.size(14.5.dp),
                )
                Spacer(Modifier.width(5.dp))
            }
            Text(
                text = text,
                color = fg,
                style = LinenCobaltTypography.action.copy(
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium,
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
 * - 统一全圆角胶囊 + `34dp` 高 + 完全零阴影；
 * - 顶光实体卵石材质：NEUTRAL（次要）柔灰 / ACCENT（点缀）柔和品牌填充 / DANGER（危险）低饱和暗红实体填充，
 *   统一使用 0.75dp 顶亮底隐渐变边，去掉四周均等实线框。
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
    val shape = LinenCobaltRadius.PillShape

    val fgColor = when (tone) {
        LinenCardActionTone.NEUTRAL -> colors.ink
        LinenCardActionTone.ACCENT -> colors.cobalt
        LinenCardActionTone.DANGER -> colors.danger
    }
    val pressOverlay = when (tone) {
        LinenCardActionTone.NEUTRAL -> colors.bgPressed.copy(alpha = 0.7f)
        LinenCardActionTone.ACCENT -> colors.cobalt.copy(alpha = 0.08f)
        LinenCardActionTone.DANGER -> colors.danger.copy(alpha = 0.08f)
    }
    val pressRim = when (tone) {
        LinenCardActionTone.NEUTRAL -> Color.White.copy(alpha = if (colors.isDark) 0.10f else 0.35f)
        LinenCardActionTone.ACCENT -> colors.cobalt.copy(alpha = 0.30f)
        LinenCardActionTone.DANGER -> colors.danger.copy(alpha = 0.22f)
    }

    val surfaceModifier = Modifier.linenPebbleSurface(
        shape = shape,
        tone = when (tone) {
            LinenCardActionTone.NEUTRAL -> LinenPebbleTone.CARD_SECONDARY
            LinenCardActionTone.ACCENT -> LinenPebbleTone.ACCENT
            LinenCardActionTone.DANGER -> LinenPebbleTone.DANGER
        },
    )

    JellyInteractive(
        spec = JellyTouchSpec.CardAction,
        shape = shape,
        luminousOverlayColor = pressOverlay,
        luminousRimColor = pressRim,
        onClick = onClick,
        modifier = modifier.defaultMinSize(minHeight = 34.dp),
        surfaceModifier = surfaceModifier,
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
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
                Spacer(Modifier.width(5.dp))
            }
            Text(
                text = label,
                color = fgColor,
                style = LinenCobaltTypography.action.copy(
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium,
                ),
                maxLines = 1,
            )
        }
    }
}
