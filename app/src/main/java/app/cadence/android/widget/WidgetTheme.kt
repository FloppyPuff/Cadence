package app.cadence.android.widget

import android.content.Context
import android.content.res.Configuration
import android.os.Build
import androidx.annotation.DrawableRes
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import app.cadence.android.R
import app.cadence.android.ui.theme.LinenCoursePalette

/**
 * 融合 Linen Cobalt 色板与 `WIDGET_SPEC.md` / HTML 稿 4 套材质的小组件解析色票。
 */
data class ResolvedWidgetPalette(
    val isDark: Boolean,
    val background: Color,
    val border: Color,
    @param:DrawableRes val edgeDrawableRes: Int,
    val textPrimary: Color,
    val textSecondary: Color,
    val divider: Color,
    val pillBackground: Color,
    val accent: Color,
    val accentSoft: Color,
    val onAccent: Color,
    val todayColumnBg: Color,
    val success: Color,
    val successSoft: Color,
    val swapAccent: Color,
    val swapSoft: Color,
)

data class WidgetCourseColors(
    val barColor: Color,
    val cardBackground: Color,
    val titleColor: Color,
    val subtitleColor: Color,
)

object WidgetThemeResolver {

    fun resolve(
        context: Context,
        config: WidgetInstanceConfig,
        forceDarkOverride: Boolean? = null,
    ): ResolvedWidgetPalette {
        val systemDark = forceDarkOverride ?: (
            (context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
                Configuration.UI_MODE_NIGHT_YES
            )

        val useDarkBase = when (config.themeMode) {
            WidgetThemeMode.PAPER_LIGHT -> false
            WidgetThemeMode.OBSIDIAN_DARK -> true
            WidgetThemeMode.MATERIAL_YOU -> systemDark
            WidgetThemeMode.CUSTOM_ALPHA -> systemDark
            WidgetThemeMode.FOLLOW_SYSTEM -> systemDark
        }

        val effectiveAlpha = config.backgroundAlpha.coerceIn(0f, 1f)

        val (rawBg, rawAccent, rawAccentSoft) = when (config.themeMode) {
            WidgetThemeMode.PAPER_LIGHT -> Triple(
                Color(0xFFFAF9F6),
                Color(0xFF3B5BFD),
                Color(0x223B5BFD),
            )
            WidgetThemeMode.OBSIDIAN_DARK -> Triple(
                Color(0xFF18181B),
                Color(0xFF8BA2FF),
                Color(0x338BA2FF),
            )
            WidgetThemeMode.MATERIAL_YOU -> {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    val bgInt = context.getColor(
                        if (systemDark) android.R.color.system_neutral1_900 else android.R.color.system_neutral1_50,
                    )
                    val accInt = context.getColor(
                        if (systemDark) android.R.color.system_accent1_200 else android.R.color.system_accent1_600,
                    )
                    val acc = Color(accInt)
                    Triple(Color(bgInt), acc, acc.copy(alpha = if (systemDark) 0.24f else 0.14f))
                } else {
                    if (systemDark) {
                        Triple(Color(0xFF18181B), Color(0xFF8BA2FF), Color(0x338BA2FF))
                    } else {
                        Triple(Color(0xFFFAF9F6), Color(0xFF3B5BFD), Color(0x223B5BFD))
                    }
                }
            }
            WidgetThemeMode.FOLLOW_SYSTEM, WidgetThemeMode.CUSTOM_ALPHA -> {
                if (useDarkBase) {
                    Triple(Color(0xFF18181B), Color(0xFF8BA2FF), Color(0x338BA2FF))
                } else {
                    Triple(Color(0xFFFAF9F6), Color(0xFF3B5BFD), Color(0x223B5BFD))
                }
            }
        }

        val forceLightText = config.textColorMode == WidgetTextColorMode.FORCE_LIGHT
        val forceDarkText = config.textColorMode == WidgetTextColorMode.FORCE_DARK
        val lightTextEffective = when {
            forceLightText -> true
            forceDarkText -> false
            else -> useDarkBase
        }

        val isTranslucent = effectiveAlpha < 0.90f
        val textPrimary = if (lightTextEffective) Color(0xFFF4F4F5) else Color(0xFF18181B)
        val textSecondary = if (lightTextEffective) Color(0xFFA1A1AA) else Color(0xFF71717A)
        val divider = if (lightTextEffective) Color(0x18FFFFFF) else Color(0x1418181B)
        val border = when {
            isTranslucent -> Color(0x28FFFFFF)
            lightTextEffective -> Color(0x1CFFFFFF)
            else -> Color(0x1218181B)
        }
        val edgeDrawableRes = when {
            isTranslucent -> R.drawable.widget_edge_glass
            lightTextEffective -> R.drawable.widget_edge_dark
            else -> R.drawable.widget_edge_light
        }
        val pillBg = if (lightTextEffective) Color(0x17FFFFFF) else Color(0x0F18181B)
        val todayColBg = rawAccent.copy(alpha = if (lightTextEffective) 0.09f else 0.055f)

        return ResolvedWidgetPalette(
            isDark = lightTextEffective,
            background = rawBg.copy(alpha = effectiveAlpha),
            border = border,
            edgeDrawableRes = edgeDrawableRes,
            textPrimary = textPrimary,
            textSecondary = textSecondary,
            divider = divider,
            pillBackground = pillBg,
            accent = rawAccent,
            accentSoft = rawAccentSoft,
            onAccent = Color.White,
            todayColumnBg = todayColBg,
            success = if (lightTextEffective) Color(0xFF34D399) else Color(0xFF059669),
            successSoft = if (lightTextEffective) Color(0x3334D399) else Color(0x22059669),
            swapAccent = if (lightTextEffective) Color(0xFFFDBA74) else Color(0xFFEA580C),
            swapSoft = if (lightTextEffective) Color(0x36FB923C) else Color(0x24EA580C),
        )
    }

    /**
     * 列表类小组件（2×2、4×2、双列）：左侧色条 + 10%/16% 莫兰迪柔底，绝不铺满高饱和纯色。
     */
    fun resolveListCourseColors(
        colorHex: String,
        palette: ResolvedWidgetPalette,
        isInProgress: Boolean,
        isFinished: Boolean,
    ): WidgetCourseColors {
        val seed = LinenCoursePalette.parseHexColorOrDefault(colorHex)
        val bar = if (palette.isDark) lerp(seed, Color.White, 0.22f) else seed
        if (isFinished) {
            return WidgetCourseColors(
                barColor = bar.copy(alpha = 0.55f),
                cardBackground = if (palette.isDark) Color(0x12FFFFFF) else Color(0x0A000000),
                titleColor = palette.textPrimary.copy(alpha = 0.55f),
                subtitleColor = palette.textSecondary.copy(alpha = 0.55f),
            )
        }
        val tintAlpha = when {
            isInProgress && palette.isDark -> 0.24f
            isInProgress -> 0.16f
            palette.isDark -> 0.16f
            else -> 0.10f
        }
        return WidgetCourseColors(
            barColor = bar,
            cardBackground = seed.copy(alpha = tintAlpha),
            titleColor = palette.textPrimary,
            subtitleColor = palette.textSecondary,
        )
    }

    /**
     * 4×4 整周网格色块：低饱和浅/暗双套色块 + 同色系高对比文字。
     */
    fun resolveGridCourseColors(
        colorHex: String,
        palette: ResolvedWidgetPalette,
        isCurrentWeek: Boolean,
    ): WidgetCourseColors {
        if (!isCurrentWeek) {
            return WidgetCourseColors(
                barColor = palette.textSecondary.copy(alpha = 0.40f),
                cardBackground = if (palette.isDark) Color(0x12FFFFFF) else Color(0x0B18181B),
                titleColor = palette.textSecondary.copy(alpha = 0.70f),
                subtitleColor = palette.textSecondary.copy(alpha = 0.56f),
            )
        }
        val seed = LinenCoursePalette.parseHexColorOrDefault(colorHex)
        return if (palette.isDark) {
            WidgetCourseColors(
                barColor = lerp(seed, Color.White, 0.24f),
                cardBackground = seed.copy(alpha = 0.28f),
                titleColor = lerp(seed, Color(0xFFF5F7FA), 0.72f),
                subtitleColor = lerp(seed, Color(0xFFC5CDDC), 0.60f),
            )
        } else {
            WidgetCourseColors(
                barColor = seed,
                cardBackground = seed.copy(alpha = 0.18f),
                titleColor = lerp(seed, Color(0xFF0F1115), 0.56f),
                subtitleColor = lerp(seed, Color(0xFF475060), 0.58f),
            )
        }
    }
}
