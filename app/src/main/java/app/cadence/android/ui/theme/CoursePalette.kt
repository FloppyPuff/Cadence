package app.cadence.android.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp

/**
 * 周课表低饱和矿物 6 色课程色盘（彻底解决深色模式下暖色发泥发浑问题）：
 * 1. 雾霾蓝（#3B6FD4）
 * 2. 鼠尾草绿（#2E855E）
 * 3. 暖琥珀（#C87A19）
 * 4. 枯玫瑰（#C94D65）
 * 5. 烟灰紫（#725AC1）
 * 6. 青石蓝（#277F8C）
 *
 * 历史课程中保存的旧 16 色种子会自动映射到对应色相的矿物色族，保证老数据无感升级且零发泥。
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

private data class MineralColorSpec(
    val seedHex: String,
    val lightBg: Color,
    val lightBar: Color,
    val lightTitle: Color,
    val darkBg: Color,
    val darkBar: Color,
    val darkTitle: Color,
)

object LinenCoursePalette {

    private val mineralFogBlue = MineralColorSpec(
        seedHex = "#3B6FD4",
        lightBg = Color(0xFFEDF3FB),
        lightBar = Color(0xFF3B6FD4),
        lightTitle = Color(0xFF1E3A6E),
        darkBg = Color(0xFF1E2836),
        darkBar = Color(0xFF6FA0F5),
        darkTitle = Color(0xFFD6E4FA),
    )
    private val mineralSageGreen = MineralColorSpec(
        seedHex = "#2E855E",
        lightBg = Color(0xFFECF6F0),
        lightBar = Color(0xFF2E855E),
        lightTitle = Color(0xFF194733),
        darkBg = Color(0xFF1C2A24),
        darkBar = Color(0xFF5AC092),
        darkTitle = Color(0xFFD2EFE1),
    )
    private val mineralWarmAmber = MineralColorSpec(
        seedHex = "#C87A19",
        lightBg = Color(0xFFFDF4E7),
        lightBar = Color(0xFFC87A19),
        lightTitle = Color(0xFF6E3F08),
        darkBg = Color(0xFF2E251B),
        darkBar = Color(0xFFE8A64B),
        darkTitle = Color(0xFFF7E4C8),
    )
    private val mineralDustyRose = MineralColorSpec(
        seedHex = "#C94D65",
        lightBg = Color(0xFFFBF0F2),
        lightBar = Color(0xFFC94D65),
        lightTitle = Color(0xFF6E2231),
        darkBg = Color(0xFF2F1F24),
        darkBar = Color(0xFFE87C91),
        darkTitle = Color(0xFFF8D8DF),
    )
    private val mineralSmokyPurple = MineralColorSpec(
        seedHex = "#725AC1",
        lightBg = Color(0xFFF3F0FA),
        lightBar = Color(0xFF725AC1),
        lightTitle = Color(0xFF3B2B6E),
        darkBg = Color(0xFF252132),
        darkBar = Color(0xFFA28DF0),
        darkTitle = Color(0xFFE3DCFA),
    )
    private val mineralTealStone = MineralColorSpec(
        seedHex = "#277F8C",
        lightBg = Color(0xFFEBF6F7),
        lightBar = Color(0xFF277F8C),
        lightTitle = Color(0xFF15454D),
        darkBg = Color(0xFF1B2A2D),
        darkBar = Color(0xFF57B8C4),
        darkTitle = Color(0xFFD2EFF3),
    )

    private val mineralSpecs: List<MineralColorSpec> = listOf(
        mineralFogBlue,
        mineralSageGreen,
        mineralWarmAmber,
        mineralDustyRose,
        mineralSmokyPurple,
        mineralTealStone,
    )

    /** 6 色低饱和矿物课程种子色（用于自动轮换与课程编辑器色板） */
    val presetHexColors: List<String> = mineralSpecs.map { it.seedHex }

    /** 精确与历史种子色到 6 色矿物规范的映射表 */
    private val hexToMineralSpec: Map<String, MineralColorSpec> = mapOf(
        // 新 6 色精确匹配
        "#3B6FD4" to mineralFogBlue,
        "#2E855E" to mineralSageGreen,
        "#C87A19" to mineralWarmAmber,
        "#C94D65" to mineralDustyRose,
        "#725AC1" to mineralSmokyPurple,
        "#277F8C" to mineralTealStone,
        // 兼容历史默认 16 色莫兰迪种子（自动升级为无发泥的矿物色族）
        "#4E6AF0" to mineralFogBlue,
        "#5E6AD2" to mineralFogBlue,
        "#3B82F6" to mineralFogBlue,
        "#5279B5" to mineralFogBlue,
        "#10936F" to mineralSageGreen,
        "#4F8A5B" to mineralSageGreen,
        "#7A9A3E" to mineralSageGreen,
        "#C48A2B" to mineralWarmAmber,
        "#D47248" to mineralWarmAmber,
        "#9E7B64" to mineralWarmAmber,
        "#CF5C60" to mineralDustyRose,
        "#C85A82" to mineralDustyRose,
        "#9A63B8" to mineralSmokyPurple,
        "#7467D8" to mineralSmokyPurple,
        "#0EA5A4" to mineralTealStone,
        "#488FA8" to mineralTealStone,
        "#6B788E" to mineralTealStone,
    )

    /** 新建课程自动轮换取色（严格按 6 色矿物盘轮换） */
    fun pickNextColorHex(existingCount: Int): String {
        val index = existingCount.floorMod(presetHexColors.size)
        return presetHexColors[index]
    }

    /** 将课程 HEX 种子色解析为适配浅/暗模式与透明度的矿物课程块令牌 */
    fun resolveCardStyle(
        colorHex: String,
        isDark: Boolean,
        cardAlpha: Float = 0.94f,
    ): CourseCardVisualStyle {
        val normalizedKey = "#" + colorHex.trim().removePrefix("#").uppercase()
        val clampedAlpha = cardAlpha.coerceIn(0.30f, 1.0f)
        val matched = hexToMineralSpec[normalizedKey]

        if (matched != null) {
            return if (isDark) {
                CourseCardVisualStyle(
                    seedHex = colorHex,
                    container = matched.darkBg.copy(alpha = clampedAlpha),
                    border = matched.darkBar.copy(alpha = (0.22f * clampedAlpha).coerceIn(0.12f, 0.26f)),
                    accentBar = matched.darkBar,
                    titleColor = matched.darkTitle,
                    subtitleColor = matched.darkTitle.copy(alpha = 0.72f),
                )
            } else {
                CourseCardVisualStyle(
                    seedHex = colorHex,
                    container = matched.lightBg.copy(alpha = clampedAlpha),
                    border = matched.lightBar.copy(alpha = (0.22f * clampedAlpha).coerceIn(0.12f, 0.26f)),
                    accentBar = matched.lightBar,
                    titleColor = matched.lightTitle,
                    subtitleColor = matched.lightTitle.copy(alpha = 0.74f),
                )
            }
        }

        // 用户手动输入的自定义 HEX：采用同样低眩光、防发泥的明度收敛算法
        val seed = parseHexColorOrDefault(colorHex)
        return if (isDark) {
            val darkBase = Color(0xFF1B1D20)
            val container = lerp(darkBase, seed, 0.16f).copy(alpha = clampedAlpha)
            val accentBar = lerp(seed, Color(0xFFE6E8EE), 0.28f)
            val titleColor = lerp(seed, Color(0xFFE8ECF2), 0.76f)
            CourseCardVisualStyle(
                seedHex = colorHex,
                container = container,
                border = accentBar.copy(alpha = (0.22f * clampedAlpha).coerceIn(0.12f, 0.26f)),
                accentBar = accentBar,
                titleColor = titleColor,
                subtitleColor = titleColor.copy(alpha = 0.72f),
            )
        } else {
            val lightBase = Color(0xFFFFFFFF)
            val container = lerp(lightBase, seed, 0.10f).copy(alpha = clampedAlpha)
            val titleColor = lerp(seed, Color(0xFF141820), 0.56f)
            CourseCardVisualStyle(
                seedHex = colorHex,
                container = container,
                border = seed.copy(alpha = (0.22f * clampedAlpha).coerceIn(0.12f, 0.26f)),
                accentBar = seed,
                titleColor = titleColor,
                subtitleColor = titleColor.copy(alpha = 0.74f),
            )
        }
    }

    /** 非本周课程极低对比度弱化样式：极淡细虚线（35%–45%）+ inkMuted 文字 */
    fun resolveNonCurrentWeekStyle(
        colors: LinenCobaltColors,
        cardAlpha: Float = 0.90f,
        nonCurrentAlpha: Float = 0.50f,
    ): CourseCardVisualStyle {
        val ratio = nonCurrentAlpha.coerceIn(0.25f, 0.80f)
        val bgAlpha = (cardAlpha * (ratio * 0.72f)).coerceIn(0.18f, 0.65f)
        val dashAlpha = (0.35f + (ratio - 0.25f) * 0.18f).coerceIn(0.35f, 0.45f)
        val borderColor = colors.tertiary.copy(alpha = dashAlpha)
        return CourseCardVisualStyle(
            seedHex = "",
            container = colors.well.copy(alpha = bgAlpha),
            border = borderColor,
            accentBar = colors.tertiary.copy(alpha = 0.35f),
            titleColor = colors.tertiary,
            subtitleColor = colors.tertiary.copy(alpha = 0.85f),
        )
    }

    fun parseHexColorOrDefault(
        hex: String,
        fallback: Color = Color(0xFF3B6FD4),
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
