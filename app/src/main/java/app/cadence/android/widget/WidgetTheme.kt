package app.cadence.android.widget

import android.content.Context
import android.content.res.Configuration
import android.os.Build
import androidx.annotation.DrawableRes
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.glance.color.ColorProvider as DayNightColorProvider
import androidx.glance.unit.ColorProvider
import app.cadence.android.R
import app.cadence.android.ui.theme.LinenColorScheme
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
    val isChristmas: Boolean = false,
)

data class WidgetCourseColors(
    val barColor: Color,
    val cardBackground: Color,
    val titleColor: Color,
    val subtitleColor: Color,
)

/**
 * 日间 / 夜间双色票：
 * - 通过 Glance `DayNightColorProvider` 输出颜色，在 Android 12+ 由 RemoteViews 原生 day/night 色值
 *   跟随系统切换，无需依赖应用进程存活或广播唤醒；
 * - 显式浅色 / 极夜深色模式下 day 与 night 完全相等，自动退化为固定色，不随系统变化。
 */
@Immutable
data class WidgetPalettePair(
    val day: ResolvedWidgetPalette,
    val night: ResolvedWidgetPalette,
) {
    val followsSystemTheme: Boolean get() = day != night
    val edgeDrawableRes: Int get() = day.edgeDrawableRes

    /** 2×2 内卡片边缘资源：与外壳描边同源切换浅/暗/自动/玻璃 */
    val innerCardEdgeDrawableRes: Int
        get() = when (day.edgeDrawableRes) {
            R.drawable.widget_edge_auto -> R.drawable.widget_inner_card_auto
            R.drawable.widget_edge_glass -> R.drawable.widget_inner_card_glass
            R.drawable.widget_edge_dark -> R.drawable.widget_inner_card_dark
            else -> R.drawable.widget_inner_card_light
        }

    fun color(selector: (ResolvedWidgetPalette) -> Color): ColorProvider =
        if (day == night) {
            ColorProvider(selector(day))
        } else {
            DayNightColorProvider(day = selector(day), night = selector(night))
        }

    val background: ColorProvider get() = color { it.background }
    val border: ColorProvider get() = color { it.border }
    val textPrimary: ColorProvider get() = color { it.textPrimary }
    val textSecondary: ColorProvider get() = color { it.textSecondary }
    val divider: ColorProvider get() = color { it.divider }
    val pillBackground: ColorProvider get() = color { it.pillBackground }
    val accent: ColorProvider get() = color { it.accent }
    val accentSoft: ColorProvider get() = color { it.accentSoft }
    val onAccent: ColorProvider get() = color { it.onAccent }
    val todayColumnBg: ColorProvider get() = color { it.todayColumnBg }
    val success: ColorProvider get() = color { it.success }
    val successSoft: ColorProvider get() = color { it.successSoft }
    val swapAccent: ColorProvider get() = color { it.swapAccent }
    val swapSoft: ColorProvider get() = color { it.swapSoft }
}

@Immutable
data class WidgetCourseColorsPair(
    val day: WidgetCourseColors,
    val night: WidgetCourseColors,
) {
    private fun color(selector: (WidgetCourseColors) -> Color): ColorProvider =
        if (day == night) {
            ColorProvider(selector(day))
        } else {
            DayNightColorProvider(day = selector(day), night = selector(night))
        }

    val barColor: ColorProvider get() = color { it.barColor }
    val cardBackground: ColorProvider get() = color { it.cardBackground }
    val titleColor: ColorProvider get() = color { it.titleColor }
    val subtitleColor: ColorProvider get() = color { it.subtitleColor }
}

object WidgetThemeResolver {

    fun resolve(
        context: Context,
        config: WidgetInstanceConfig,
        forceDarkOverride: Boolean? = null,
        appColorScheme: LinenColorScheme = LinenColorScheme.SOFT_BENTO,
    ): ResolvedWidgetPalette {
        val systemDark = forceDarkOverride ?: (
            (context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
                Configuration.UI_MODE_NIGHT_YES
            )
        return resolveForSystemDark(context, config, systemDark, appColorScheme)
    }

    /** 解析日间 / 夜间双色票，供 Glance 组件用 `DayNightColorProvider` 自动跟随系统深浅切换 */
    fun resolvePair(
        context: Context,
        config: WidgetInstanceConfig,
        appColorScheme: LinenColorScheme = LinenColorScheme.SOFT_BENTO,
    ): WidgetPalettePair {
        val day = resolveForSystemDark(context, config, systemDark = false, appColorScheme = appColorScheme)
        val night = resolveForSystemDark(context, config, systemDark = true, appColorScheme = appColorScheme)
        return WidgetPalettePair(day = day, night = night)
    }

    private fun resolveForSystemDark(
        context: Context,
        config: WidgetInstanceConfig,
        systemDark: Boolean,
        appColorScheme: LinenColorScheme,
    ): ResolvedWidgetPalette {
        val isChristmasMode = config.themeMode == WidgetThemeMode.CHRISTMAS ||
            (config.themeMode == WidgetThemeMode.FOLLOW_SYSTEM && appColorScheme == LinenColorScheme.CHRISTMAS)

        val useDarkBase = when (config.themeMode) {
            WidgetThemeMode.PAPER_LIGHT -> false
            WidgetThemeMode.OBSIDIAN_DARK -> true
            WidgetThemeMode.MATERIAL_YOU -> systemDark
            WidgetThemeMode.CUSTOM_ALPHA -> systemDark
            WidgetThemeMode.FOLLOW_SYSTEM -> systemDark
            WidgetThemeMode.CHRISTMAS -> systemDark
        }

        val effectiveAlpha = config.backgroundAlpha.coerceIn(0f, 1f)

        val (rawBg, rawAccent, rawAccentSoft) = when {
            isChristmasMode -> {
                if (useDarkBase) {
                    Triple(Color(0xFF111815), Color(0xFFEA7180), Color(0x33EA7180))
                } else {
                    Triple(Color(0xFFF7F4EE), Color(0xFFC03A4B), Color(0x22C03A4B))
                }
            }
            config.themeMode == WidgetThemeMode.PAPER_LIGHT -> Triple(
                Color(0xFFFAF9F6),
                Color(0xFF3B5BFD),
                Color(0x223B5BFD),
            )
            config.themeMode == WidgetThemeMode.OBSIDIAN_DARK -> Triple(
                Color(0xFF18181B),
                Color(0xFF8BA2FF),
                Color(0x338BA2FF),
            )
            config.themeMode == WidgetThemeMode.MATERIAL_YOU -> {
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
            else -> {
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
        val systemAdaptiveMode = when (config.themeMode) {
            WidgetThemeMode.FOLLOW_SYSTEM,
            WidgetThemeMode.CUSTOM_ALPHA,
            WidgetThemeMode.MATERIAL_YOU,
            WidgetThemeMode.CHRISTMAS,
            -> true
            WidgetThemeMode.PAPER_LIGHT,
            WidgetThemeMode.OBSIDIAN_DARK,
            -> false
        }
        val edgeDrawableRes = when {
            isTranslucent -> R.drawable.widget_edge_glass
            systemAdaptiveMode && config.textColorMode == WidgetTextColorMode.AUTO ->
                R.drawable.widget_edge_auto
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
            success = when {
                isChristmasMode && lightTextEffective -> Color(0xFF52B788)
                isChristmasMode -> Color(0xFF2A6F55)
                lightTextEffective -> Color(0xFF34D399)
                else -> Color(0xFF059669)
            },
            successSoft = when {
                isChristmasMode && lightTextEffective -> Color(0x3352B788)
                isChristmasMode -> Color(0x222A6F55)
                lightTextEffective -> Color(0x3334D399)
                else -> Color(0x22059669)
            },
            swapAccent = if (lightTextEffective) Color(0xFFFDBA74) else Color(0xFFEA580C),
            swapSoft = if (lightTextEffective) Color(0x36FB923C) else Color(0x24EA580C),
            isChristmas = isChristmasMode,
        )
    }

    /** 双色票版课程列表配色（日/夜各自按 palette.isDark 计算，并交由 DayNightColorProvider 自动切换） */
    fun resolveListCourseColors(
        colorHex: String,
        palette: WidgetPalettePair,
        isInProgress: Boolean,
        isFinished: Boolean,
    ): WidgetCourseColorsPair = WidgetCourseColorsPair(
        day = resolveListCourseColors(colorHex, palette.day, isInProgress, isFinished),
        night = resolveListCourseColors(colorHex, palette.night, isInProgress, isFinished),
    )

    /**
     * 列表类小组件（2×2、4×2、双列）：左侧色条 + 10%/16% 莫兰迪柔底，绝不铺满高饱和纯色。
     */
    fun resolveListCourseColors(
        colorHex: String,
        palette: ResolvedWidgetPalette,
        isInProgress: Boolean,
        isFinished: Boolean,
    ): WidgetCourseColors {
        val seed = if (palette.isChristmas) {
            LinenCoursePalette.resolveCardStyle(
                colorHex = colorHex,
                isDark = palette.isDark,
                scheme = LinenColorScheme.CHRISTMAS,
            ).accentBar
        } else {
            LinenCoursePalette.parseHexColorOrDefault(colorHex)
        }
        val bar = if (palette.isDark && !palette.isChristmas) lerp(seed, Color.White, 0.22f) else seed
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

    /** 双色票版整周网格配色 */
    fun resolveGridCourseColors(
        colorHex: String,
        palette: WidgetPalettePair,
        isCurrentWeek: Boolean,
    ): WidgetCourseColorsPair = WidgetCourseColorsPair(
        day = resolveGridCourseColors(colorHex, palette.day, isCurrentWeek),
        night = resolveGridCourseColors(colorHex, palette.night, isCurrentWeek),
    )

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
        val seed = if (palette.isChristmas) {
            LinenCoursePalette.resolveCardStyle(
                colorHex = colorHex,
                isDark = palette.isDark,
                scheme = LinenColorScheme.CHRISTMAS,
            ).accentBar
        } else {
            LinenCoursePalette.parseHexColorOrDefault(colorHex)
        }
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
