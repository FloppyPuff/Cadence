package app.cadence.android.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.cadence.android.ui.theme.LinenCobaltColors
import app.cadence.android.ui.theme.LinenCobaltRadius
import app.cadence.android.ui.theme.LinenCobaltStroke
import app.cadence.android.ui.theme.LocalLinenColors
import app.cadence.android.ui.theme.shadowCompatibleShape

/** 标识当前处于卡片/弹窗内部表面，用于让次级按钮自动切换为浅灰实体态防白底融白。 */
val LocalOnCardSurface = compositionLocalOf { false }

internal val ObsidianTopLightBorderBrush: Brush = Brush.verticalGradient(
    0f to Color.White.copy(alpha = 0.16f),
    0.45f to Color.White.copy(alpha = 0.03f),
    1f to Color.Transparent,
)

private val DarkCardTopHairlineBrush: Brush = Brush.verticalGradient(
    0f to Color.White.copy(alpha = 0.06f),
    0.35f to Color.Transparent,
    1f to Color.Transparent,
)
private val DarkFloatingTopLightBrush: Brush = Brush.verticalGradient(
    0f to Color.White.copy(alpha = 0.09f),
    0.45f to Color.Transparent,
    1f to Color.Transparent,
)
private val DarkElevatedTopLightBrush: Brush = Brush.verticalGradient(
    0f to Color.White.copy(alpha = 0.07f),
    0.45f to Color.Transparent,
    1f to Color.Transparent,
)

/**
 * Linen Cobalt 统一明暗实体浮岛材质：
 * - 深色模式：冷夜幕炭灰微渐变 + 极克制顶部微光，卡片内操作胶囊全面无框；
 * - 浅色模式：纯白悬浮岛 + 冷调弥散投影，卡片内操作胶囊全面无框。
 */
enum class LinenPebbleTone {
    /** 常规次级控件：顶栏圆钮、胶囊按钮、卡片操作按钮。 */
    SECONDARY,

    /**
     * 纯白卡片内部的中性次级控件（如课表管理「编辑」、小组件「样式 · 100%」/「添加」）：
     * 仅浅色模式改用中性浅灰填充 + 中性灰渐变边，避免白卡片内顶边融底；深色模式与 [SECONDARY] 完全一致。
     */
    CARD_SECONDARY,

    /** 浮层抬升态：底部悬浮 Dock、回到今日 / 回到本周悬浮胶囊。 */
    ELEVATED,

    /** 品牌强调的柔和实心胶囊。 */
    ACCENT,

    /** 低饱和暗红实体危险胶囊（取消四周均等红框）。 */
    DANGER,

    /** 主视觉高反差浅色（深色模式）/ 深色墨丸（浅色模式）。 */
    HIGH_CONTRAST,
}

/** 浮岛与胶囊的上下两段底色（100% 由当前配色 Token 驱动）。 */
private data class PebbleFill(
    val top: Color,
    val bottom: Color,
)

private fun pebbleFill(colors: LinenCobaltColors, tone: LinenPebbleTone): PebbleFill = when (tone) {
    LinenPebbleTone.SECONDARY -> PebbleFill(
        top = colors.floatingIslandTop,
        bottom = colors.floatingIslandBottom,
    )
    LinenPebbleTone.CARD_SECONDARY -> PebbleFill(
        top = colors.cardActionNeutralBg,
        bottom = colors.cardActionNeutralBg,
    )
    LinenPebbleTone.ELEVATED -> PebbleFill(
        top = colors.elevatedIslandTop,
        bottom = colors.elevatedIslandBottom,
    )
    LinenPebbleTone.ACCENT -> PebbleFill(
        top = colors.cardActionAccentBg,
        bottom = colors.cardActionAccentBg,
    )
    LinenPebbleTone.DANGER -> PebbleFill(
        top = colors.dangerSoft,
        bottom = colors.dangerSoft,
    )
    LinenPebbleTone.HIGH_CONTRAST -> PebbleFill(
        top = colors.anchorGradTop,
        bottom = colors.anchorGradBottom,
    )
}

private fun pebbleBorder(colors: LinenCobaltColors, tone: LinenPebbleTone): Brush? = when {
    // 卡片内三阶操作胶囊（中性 / 强调 / 危险）明暗双模式全面无硬框
    tone == LinenPebbleTone.CARD_SECONDARY -> null
    tone == LinenPebbleTone.ACCENT -> null
    tone == LinenPebbleTone.DANGER -> null
    tone == LinenPebbleTone.HIGH_CONTRAST && colors.isDark -> null
    tone == LinenPebbleTone.HIGH_CONTRAST -> Brush.verticalGradient(
        0f to Color.White.copy(alpha = 0.14f),
        1f to Color.White.copy(alpha = 0.0f),
    )
    tone == LinenPebbleTone.ELEVATED && colors.isDark -> DarkElevatedTopLightBrush
    colors.isDark -> DarkFloatingTopLightBrush
    else -> null
}

/**
 * 曜石黑核心锚点顶光表面（浅色模式主 CTA / 焦点 Hero 卡 / 激活胶囊同源材质）：
 * 纵向微渐变填充 `#232329 → #121216` + `0.75.dp` 顶部极细柔光描边，均匀克制无局部光斑。
 */
@Composable
fun Modifier.linenObsidianSheenSurface(
    shape: Shape,
    backgroundColor: Color = LocalLinenColors.current.obsidian,
    elevation: Dp = 0.dp,
): Modifier {
    val colors = LocalLinenColors.current
    val fillBrush = Brush.verticalGradient(listOf(colors.anchorGradTop, colors.anchorGradBottom))
    val shadowShape = shape.shadowCompatibleShape()
    val base = if (elevation > 0.dp) {
        this.shadow(
            elevation = elevation,
            shape = shadowShape,
            clip = false,
            ambientColor = colors.obsidian.copy(alpha = 0.12f),
            spotColor = colors.obsidian.copy(alpha = 0.16f),
        )
    } else {
        this
    }
    return base
        .clip(shape)
        .background(fillBrush, shape)
        .border(0.75.dp, ObsidianTopLightBorderBrush, shape)
}

/**
 * 深色模式防眩光珍珠白核心锚点表面（镜像浅色曜石黑，100% 读 Token）。
 */
@Composable
fun Modifier.linenPearlAnchorSurface(
    shape: Shape,
    elevation: Dp = 0.dp,
): Modifier {
    val colors = LocalLinenColors.current
    val fillBrush = Brush.verticalGradient(listOf(colors.anchorGradTop, colors.anchorGradBottom))
    val shadowShape = shape.shadowCompatibleShape()
    val base = if (elevation > 0.dp) {
        this.shadow(
            elevation = elevation,
            shape = shadowShape,
            clip = false,
            ambientColor = Color.Black.copy(alpha = 0.26f),
            spotColor = Color.Black.copy(alpha = 0.34f),
        )
    } else {
        this
    }
    return base
        .clip(shape)
        .background(fillBrush, shape)
}

/**
 * 悬浮卡片表面（100% 读当前配色 Token）：
 * - 柔光雾紫浅色：纯白浮卡 + 宽幅冷调弥散阴影；
 * - 极简黑白浅色：无阴影浅灰卡（`lightCardHasShadow = false`），干净贴合纯白画布；
 * - 深色模式：去四周明显实线框 + 轻暗调投影 + 极淡 `0.5dp` 顶部微光。
 */
@Composable
fun Modifier.linenBentoCardSurface(
    shape: Shape = LinenCobaltRadius.CardShape,
    backgroundColor: Color = LocalLinenColors.current.card,
    elevation: Dp = 14.dp,
    darkBorderWidth: Dp = 0.5.dp,
    darkBorderColor: Color = Color.Transparent,
    clipContent: Boolean = true,
): Modifier {
    val colors = LocalLinenColors.current
    val shadowShape = shape.shadowCompatibleShape()
    val withShadow = when {
        !colors.isDark && colors.lightCardHasShadow && elevation > 0.dp -> this.shadow(
            elevation = elevation,
            shape = shadowShape,
            clip = false,
            ambientColor = colors.shadowTint.copy(alpha = 0.06f),
            spotColor = colors.shadowTint.copy(alpha = 0.07f),
        )
        colors.isDark && elevation > 0.dp -> this.shadow(
            elevation = (elevation * 0.72f).coerceAtMost(10.dp),
            shape = shadowShape,
            clip = false,
            ambientColor = Color.Black.copy(alpha = 0.24f),
            spotColor = Color.Black.copy(alpha = 0.30f),
        )
        else -> this
    }
    val filled = if (clipContent) {
        withShadow.clip(shape).background(backgroundColor)
    } else {
        withShadow.background(backgroundColor, shape)
    }
    return if (colors.isDark && darkBorderWidth > 0.dp) {
        if (darkBorderColor != Color.Transparent) {
            filled.border(darkBorderWidth, darkBorderColor, shape)
        } else {
            filled.border(darkBorderWidth, DarkCardTopHairlineBrush, shape)
        }
    } else {
        filled
    }
}

@Composable
fun Modifier.linenPebbleSurface(
    shape: Shape,
    tone: LinenPebbleTone = LinenPebbleTone.SECONDARY,
    borderWidth: Dp = 0.75.dp,
): Modifier {
    val colors = LocalLinenColors.current
    val shadowShape = shape.shadowCompatibleShape()
    if (!colors.isDark) {
        val lightIslandBorder = colors.floatingIslandLightBorder
        return when (tone) {
            LinenPebbleTone.SECONDARY -> this
                .then(
                    if (colors.lightCardHasShadow) {
                        Modifier.shadow(
                            elevation = 10.dp,
                            shape = shadowShape,
                            clip = false,
                            ambientColor = colors.shadowTint.copy(alpha = 0.09f),
                            spotColor = colors.shadowTint.copy(alpha = 0.13f),
                        )
                    } else {
                        Modifier
                    },
                )
                .background(colors.floatingIslandTop, shape)
                .then(
                    if (lightIslandBorder != Color.Transparent) {
                        Modifier.border(0.65.dp, lightIslandBorder, shape)
                    } else {
                        Modifier
                    },
                )
            LinenPebbleTone.ELEVATED -> this
                .shadow(
                    elevation = 12.dp,
                    shape = shadowShape,
                    clip = false,
                    ambientColor = colors.shadowTint.copy(alpha = 0.10f),
                    spotColor = colors.shadowTint.copy(alpha = 0.14f),
                )
                .background(colors.elevatedIslandTop, shape)
                .then(
                    if (lightIslandBorder != Color.Transparent) {
                        Modifier.border(0.65.dp, lightIslandBorder, shape)
                    } else {
                        Modifier
                    },
                )
            LinenPebbleTone.HIGH_CONTRAST -> this.linenObsidianSheenSurface(
                shape = shape,
                backgroundColor = colors.obsidian,
                elevation = 10.dp,
            )
            else -> {
                val fill = pebbleFill(colors, tone)
                val border = pebbleBorder(colors, tone)
                this
                    .background(Brush.verticalGradient(listOf(fill.top, fill.bottom)), shape)
                    .then(
                        if (border != null) Modifier.border(borderWidth, border, shape) else Modifier,
                    )
            }
        }
    }
    if (tone == LinenPebbleTone.HIGH_CONTRAST) {
        return this.linenPearlAnchorSurface(shape = shape, elevation = 8.dp)
    }
    val fill = pebbleFill(colors, tone)
    val border = pebbleBorder(colors, tone)
    val resolvedDarkBorderWidth = when (tone) {
        LinenPebbleTone.SECONDARY, LinenPebbleTone.ELEVATED -> 0.5.dp
        else -> borderWidth
    }
    return this
        .background(Brush.verticalGradient(listOf(fill.top, fill.bottom)), shape)
        .then(
            if (border != null) Modifier.border(resolvedDarkBorderWidth, border, shape) else Modifier,
        )
}

/** 供 motionAnchor.surfaceColor 使用的实体基色（100% 跟随当前配色 Token，确保起飞/落位零色差）。 */
@Composable
fun linenPebbleAnchorColor(tone: LinenPebbleTone = LinenPebbleTone.SECONDARY): Color {
    val colors = LocalLinenColors.current
    return when (tone) {
        LinenPebbleTone.SECONDARY -> colors.floatingIslandAnchor
        LinenPebbleTone.HIGH_CONTRAST -> colors.invertedBg
        else -> {
            val fill = pebbleFill(colors, tone)
            lerp(fill.top, fill.bottom, 0.5f)
        }
    }
}
