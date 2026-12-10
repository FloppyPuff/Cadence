package app.cadence.android.ui.theme

import android.app.Activity
import android.graphics.drawable.ColorDrawable
import android.os.Build
import androidx.compose.foundation.LocalOverscrollFactory
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import app.cadence.android.ui.haptics.LocalLinenHaptics
import app.cadence.android.ui.haptics.rememberLinenHapticController
import app.cadence.android.ui.motion.LocalMotionSpeedPreset
import app.cadence.android.ui.motion.MotionSpeedPreset

enum class LinenThemeMode {
    SYSTEM,
    LIGHT,
    DARK,
}

private val LinenMaterialTypography = Typography(
    displayLarge = LinenCobaltTypography.heroFigure,
    headlineLarge = LinenCobaltTypography.largeTitle,
    headlineMedium = LinenCobaltTypography.sectionHead,
    titleLarge = LinenCobaltTypography.cardTitle,
    titleMedium = LinenCobaltTypography.optionTitle,
    bodyLarge = LinenCobaltTypography.rowLabel,
    bodyMedium = LinenCobaltTypography.body,
    labelLarge = LinenCobaltTypography.action,
    labelMedium = LinenCobaltTypography.countPill,
    labelSmall = LinenCobaltTypography.caption,
)

@Composable
fun resolveDarkTheme(themeMode: LinenThemeMode): Boolean {
    val systemDark = isSystemInDarkTheme()
    return when (themeMode) {
        LinenThemeMode.SYSTEM -> systemDark
        LinenThemeMode.LIGHT -> false
        LinenThemeMode.DARK -> true
    }
}

/**
 * Cadence 全局主题容器：
 * 1. 支持三套内置双主题配色预设（暖纸刊物 / 极简墨灰 / 鼠尾草绿）；
 * 2. 开启 `useDynamicColor`（Android 12+）时**仅覆盖 `accent` 与派生 `accentTint` / `onAccent` Token**，
 *    严格保留所选预设的中性画布、灰阶色温、文字与超细边框；
 * 3. `LocalOverscrollFactory provides null` 保持 120Hz 零 Stretch FBO 开销；
 * 4. 联动全局触感反馈与动画速度档位。
 */
@Composable
fun LinenCobaltTheme(
    themeMode: LinenThemeMode = LinenThemeMode.SYSTEM,
    colorScheme: LinenColorScheme = LinenColorScheme.WARM_PAPER,
    useDynamicColor: Boolean = false,
    hapticsEnabled: Boolean = true,
    motionSpeed: MotionSpeedPreset = MotionSpeedPreset.SMOOTH,
    content: @Composable () -> Unit,
) {
    val dark = resolveDarkTheme(themeMode)
    val baseColors = resolveLinenColors(scheme = colorScheme, isDark = dark)
    val context = LocalContext.current

    val colors = remember(dark, colorScheme, useDynamicColor, context) {
        if (useDynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val dynamicScheme = if (dark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
            val accent = dynamicScheme.primary
            val softAlpha = if (dark) 0.16f else 0.12f
            val borderAlpha = if (dark) 0.26f else 0.22f
            val onAccent = if (accent.luminance() > 0.45f) {
                if (dark) baseColors.paper else Color(0xFF18181B)
            } else if (dark) {
                Color(0xFFF2F4F8)
            } else {
                Color(0xFFFFFFFF)
            }
            val tonalBg = accent.copy(alpha = softAlpha)
            val tonalBorder = accent.copy(alpha = borderAlpha)
            val tabCapsuleRim = accent.copy(alpha = 0.18f)
            baseColors.copy(
                cobalt = accent,
                cobaltFill = accent,
                cobaltSoft = tonalBg,
                cobaltRest = tonalBorder,
                onCobalt = onAccent,
                primaryGradientTop = accent,
                primaryGradientBottom = accent,
                tonalAccentBg = tonalBg,
                tonalAccentFg = accent,
                tonalAccentTop = tonalBg,
                tonalAccentBottom = tonalBg,
                tonalAccentBorder = tonalBorder,
                tabCapsuleTop = tonalBg,
                tabCapsuleBottom = tonalBg,
                tabCapsuleRimTop = tabCapsuleRim,
                tabCapsuleRimBottom = tabCapsuleRim,
                tabSelectedFg = accent,
            )
        } else {
            baseColors
        }
    }

    val reducedMotion = observeReducedMotionState()
    val haptics = rememberLinenHapticController(enabled = hapticsEnabled)

    val materialColorScheme = remember(dark, colors) {
        if (dark) {
            darkColorScheme(
                primary = colors.cobalt,
                onPrimary = colors.onCobalt,
                background = colors.paper,
                onBackground = colors.ink,
                surface = colors.card,
                onSurface = colors.ink,
                surfaceVariant = colors.well,
                onSurfaceVariant = colors.secondary,
                outline = colors.hairline,
                error = colors.danger,
            )
        } else {
            lightColorScheme(
                primary = colors.cobalt,
                onPrimary = colors.onCobalt,
                background = colors.paper,
                onBackground = colors.ink,
                surface = colors.card,
                onSurface = colors.ink,
                surfaceVariant = colors.well,
                onSurfaceVariant = colors.secondary,
                outline = colors.hairline,
                error = colors.danger,
            )
        }
    }

    val view = LocalView.current
    if (!view.isInEditMode) {
        LaunchedEffect(view, dark, colors.paper) {
            val window = (view.context as? Activity)?.window ?: return@LaunchedEffect
            WindowCompat.getInsetsController(window, view).apply {
                isAppearanceLightStatusBars = !dark
                isAppearanceLightNavigationBars = !dark
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                window.isNavigationBarContrastEnforced = false
            }
            window.setBackgroundDrawable(ColorDrawable(colors.paper.toArgb()))
        }
    }

    CompositionLocalProvider(
        LocalLinenColors provides colors,
        LocalDarkTheme provides dark,
        LocalReducedMotion provides reducedMotion,
        LocalMotionSpeedPreset provides motionSpeed,
        LocalLinenHaptics provides haptics,
        LocalOverscrollFactory provides null,
    ) {
        MaterialTheme(
            colorScheme = materialColorScheme,
            typography = LinenMaterialTypography,
            content = content,
        )
    }
}
