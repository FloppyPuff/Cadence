package app.cadence.android.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.cadence.android.ui.theme.LinenCobaltColors
import app.cadence.android.ui.theme.LocalLinenColors

/**
 * Linen Cobalt 顶光实体卵石材质：
 * - 深色：以主题 `card` / `dockSurface` 为基底做柔和纵向微渐变，叠加「顶边微亮、两侧渐隐、底边近乎消失」的
 *   `0.75dp` 渐变内描边；
 * - 浅色（对称映射）：以 `card` 为顶、向 `well` 收敛的柔白微渐变，叠加「顶白底灰」极细渐变边，
 *   不使用任何硬朗灰线框，也不写死单一主题色值，保证三套配色（暖纸 / 极简墨灰 / 鼠尾草）都不穿帮。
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

/** 卵石渐变的上下两段底色；三套主题全部由 Token 派生，未写死单主题色值。 */
private data class PebbleFill(
    val top: Color,
    val bottom: Color,
)

private fun pebbleFill(colors: LinenCobaltColors, tone: LinenPebbleTone): PebbleFill {
    val base = colors.card
    val deep = colors.tabBarSurfaceTop
    return if (colors.isDark) {
        when (tone) {
            LinenPebbleTone.SECONDARY -> PebbleFill(
                top = lerp(base, Color.White, 0.05f),
                bottom = lerp(base, Color.Black, 0.035f),
            )
            LinenPebbleTone.CARD_SECONDARY -> PebbleFill(
                top = lerp(base, Color.White, 0.05f),
                bottom = lerp(base, Color.Black, 0.035f),
            )
            LinenPebbleTone.ELEVATED -> PebbleFill(
                top = lerp(deep, Color.White, 0.07f),
                bottom = lerp(deep, Color.Black, 0.05f),
            )
            LinenPebbleTone.ACCENT -> PebbleFill(
                top = lerp(base, colors.cobalt, 0.14f),
                bottom = lerp(base, colors.cobalt, 0.07f),
            )
            LinenPebbleTone.DANGER -> PebbleFill(
                top = lerp(base, colors.danger, 0.11f),
                bottom = lerp(base, colors.danger, 0.055f),
            )
            LinenPebbleTone.HIGH_CONTRAST -> PebbleFill(
                top = lerp(colors.invertedBg, Color.White, 0.45f),
                bottom = lerp(colors.invertedBg, Color.Black, 0.01f),
            )
        }
    } else {
        when (tone) {
            LinenPebbleTone.SECONDARY -> PebbleFill(
                top = base,
                bottom = lerp(base, colors.well, 0.65f),
            )
            LinenPebbleTone.CARD_SECONDARY -> PebbleFill(
                top = Color(0xFFF4F4F7),
                bottom = Color(0xFFECECF0),
            )
            LinenPebbleTone.ELEVATED -> PebbleFill(
                top = base,
                bottom = lerp(base, colors.well, 0.55f),
            )
            LinenPebbleTone.ACCENT -> PebbleFill(
                top = lerp(base, colors.cobalt, 0.07f),
                bottom = lerp(base, colors.cobalt, 0.035f),
            )
            LinenPebbleTone.DANGER -> PebbleFill(
                top = lerp(base, colors.danger, 0.075f),
                bottom = lerp(base, colors.danger, 0.04f),
            )
            LinenPebbleTone.HIGH_CONTRAST -> PebbleFill(
                // 浅色模式维持品牌实心 CTA 语义，仅补极轻顶亮底柔渐变
                top = lerp(colors.cobaltFill, Color.White, 0.06f),
                bottom = lerp(colors.cobaltFill, Color.Black, 0.04f),
            )
        }
    }
}

private fun pebbleBorder(colors: LinenCobaltColors, tone: LinenPebbleTone): Brush = when {
    tone == LinenPebbleTone.CARD_SECONDARY && !colors.isDark -> Brush.verticalGradient(
        0f to Color.Black.copy(alpha = 0.04f),
        1f to Color.Black.copy(alpha = 0.10f),
    )
    tone == LinenPebbleTone.DANGER -> Brush.verticalGradient(
        0f to colors.danger.copy(alpha = if (colors.isDark) 0.24f else 0.22f),
        1f to colors.danger.copy(alpha = if (colors.isDark) 0.05f else 0.06f),
    )
    tone == LinenPebbleTone.HIGH_CONTRAST -> Brush.verticalGradient(
        0f to Color.White.copy(alpha = if (colors.isDark) 0.32f else 0.16f),
        1f to Color.White.copy(alpha = if (colors.isDark) 0.04f else 0.02f),
    )
    colors.isDark -> Brush.verticalGradient(
        0f to Color.White.copy(alpha = 0.16f),
        0.45f to Color.White.copy(alpha = 0.05f),
        1f to Color.White.copy(alpha = 0.015f),
    )
    else -> Brush.verticalGradient(
        0f to Color.White.copy(alpha = 0.80f),
        0.45f to Color.White.copy(alpha = 0.40f),
        1f to Color.Black.copy(alpha = 0.08f),
    )
}

@Composable
fun Modifier.linenPebbleSurface(
    shape: Shape,
    tone: LinenPebbleTone = LinenPebbleTone.SECONDARY,
    borderWidth: Dp = 0.75.dp,
): Modifier {
    val colors = LocalLinenColors.current
    val fill = pebbleFill(colors, tone)
    return this
        .background(Brush.verticalGradient(listOf(fill.top, fill.bottom)), shape)
        .border(borderWidth, pebbleBorder(colors, tone), shape)
}

/** 供 motionAnchor.surfaceColor 使用的实体基色（取渐变中段，确保起飞/落位底色插值无缝）。 */
@Composable
fun linenPebbleAnchorColor(tone: LinenPebbleTone = LinenPebbleTone.SECONDARY): Color {
    val colors = LocalLinenColors.current
    val fill = pebbleFill(colors, tone)
    return lerp(fill.top, fill.bottom, 0.5f)
}
