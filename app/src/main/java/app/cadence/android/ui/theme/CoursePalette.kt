package app.cadence.android.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp

/**
 * Linen Cobalt 课程卡专属 16 色莫兰迪/柔和纸感色板。
 *
 * 设计约束：
 * - 摒弃高饱和荧光纯色块，让课程网格在 Linen 纸面背景上保持柔和秩序感；
 * - 每种课程主色 [seedHex] 自动派生浅/暗两套高对比渲染表面：
 *   - 浅色模式：低饱和浅底 + 柔和边框 + 同色系深墨文字 + 高识别度左侧/顶部色条；
 *   - 暗夜模式：深灰融合底色 + 细腻亮边框 + 明亮易读的同色系浅文字，避免黑夜刺眼。
 * - 同时支持用户自定义的任意 HEX 色值无缝走同一套派生算法。
 */
@Immutable
data class CourseCardVisualStyle(
    val seedHex: String,
    val container: Color,
    val border: Color,
    val accentBar: Color,
    val titleColor: Color,
    val subtitleColor: Color,
)

object LinenCoursePalette {

    /** 内置 16 种与 Linen Cobalt 和谐共处的莫兰迪/低饱和课程种子色 */
    val presetHexColors: List<String> = listOf(
        "#4E6AF0", // 钴蓝 Cobalt Mist
        "#3B82F6", // 晴空 Cerulean
        "#0EA5A4", // 青瓷 Teal Slate
        "#10936F", // 松针 Pine
        "#4F8A5B", // 鼠尾草 Sage
        "#7A9A3E", // 橄榄 Olive
        "#C48A2B", // 琥珀 Ochre
        "#D47248", // 陶土 Terracotta
        "#CF5C60", // 珊瑚砖 Coral Brick
        "#C85A82", // 蔷薇 Rose
        "#9A63B8", // 丁香 Lilac
        "#7467D8", // 鸢尾 Iris
        "#5279B5", // 丹宁 Denim
        "#488FA8", // 雾蓝 Fjord
        "#9E7B64", // 暖咖 Taupe
        "#6B788E", // 岩灰 Slate
    )

    /** 新建课程自动轮换取色 */
    fun pickNextColorHex(existingCount: Int): String {
        val index = existingCount.floorMod(presetHexColors.size)
        return presetHexColors[index]
    }

    /** 将课程 HEX 种子色解析为适配浅/暗模式与透明度的课程卡片视觉令牌 */
    fun resolveCardStyle(
        colorHex: String,
        isDark: Boolean,
        cardAlpha: Float = 0.94f,
    ): CourseCardVisualStyle {
        val seed = parseHexColorOrDefault(colorHex)
        val clampedAlpha = cardAlpha.coerceIn(0.30f, 1.0f)

        return if (isDark) {
            val darkSurfaceBase = Color(0xFF1A1D24)
            val container = lerp(darkSurfaceBase, seed, 0.24f).copy(alpha = clampedAlpha)
            val border = lerp(Color(0xFF2E3340), seed, 0.48f).copy(alpha = (clampedAlpha * 0.85f).coerceAtMost(1f))
            val accentBar = lerp(seed, Color.White, 0.22f)
            val titleColor = lerp(seed, Color(0xFFF5F7FA), 0.72f)
            val subtitleColor = lerp(seed, Color(0xFFB5BECE), 0.62f)
            CourseCardVisualStyle(
                seedHex = colorHex,
                container = container,
                border = border,
                accentBar = accentBar,
                titleColor = titleColor,
                subtitleColor = subtitleColor,
            )
        } else {
            val lightSurfaceBase = Color(0xFFFFFFFF)
            val container = lerp(lightSurfaceBase, seed, 0.14f).copy(alpha = clampedAlpha)
            val border = lerp(lightSurfaceBase, seed, 0.34f).copy(alpha = (clampedAlpha * 0.90f).coerceAtMost(1f))
            val accentBar = seed
            val titleColor = lerp(seed, Color(0xFF0F1115), 0.56f)
            val subtitleColor = lerp(seed, Color(0xFF475060), 0.58f)
            CourseCardVisualStyle(
                seedHex = colorHex,
                container = container,
                border = border,
                accentBar = accentBar,
                titleColor = titleColor,
                subtitleColor = subtitleColor,
            )
        }
    }

    /** 非本周课程统一降噪样式：中性灰底 + 虚线描边，透明度支持按 [nonCurrentAlpha] 微调 */
    fun resolveNonCurrentWeekStyle(
        colors: LinenCobaltColors,
        cardAlpha: Float = 0.90f,
        nonCurrentAlpha: Float = 0.50f,
    ): CourseCardVisualStyle {
        val ratio = nonCurrentAlpha.coerceIn(0.25f, 0.80f)
        val bgAlpha = (cardAlpha * (ratio + 0.06f)).coerceIn(0.20f, 0.85f)
        val borderColor = if (colors.isDark) {
            colors.tertiary.copy(alpha = (ratio + 0.14f).coerceIn(0.32f, 0.82f))
        } else {
            colors.secondary.copy(alpha = (ratio * 0.72f).coerceIn(0.22f, 0.62f))
        }
        return CourseCardVisualStyle(
            seedHex = "",
            container = colors.well.copy(alpha = bgAlpha),
            border = borderColor,
            accentBar = colors.tertiary.copy(alpha = 0.45f),
            titleColor = colors.ink,
            subtitleColor = colors.secondary,
        )
    }

    fun parseHexColorOrDefault(
        hex: String,
        fallback: Color = Color(0xFF4E6AF0),
    ): Color {
        val cleaned = hex.trim().removePrefix("#")
        val parsed = runCatching {
            when (cleaned.length) {
                6 -> (0xFF000000L or cleaned.toLong(16)).toInt()
                8 -> cleaned.toLong(16).toInt()
                else -> null
            }
        }.getOrNull()
        return if (parsed != null) Color(parsed) else fallback
    }

    private fun Int.floorMod(mod: Int): Int = ((this % mod) + mod) % mod
}
