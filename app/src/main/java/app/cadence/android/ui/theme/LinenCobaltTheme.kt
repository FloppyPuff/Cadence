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
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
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
 * Linen Cobalt 全局主题容器。
 *
 * 内置四项核心保障：
 * 1. `LocalLinenColors` / `LocalDarkTheme`：保持纸面层级与 `cobalt` / `cobaltFill` 令牌分离；
 * 2. `useDynamicColor`（Android 12+）：开启时仅提取系统莫奈强调色替换 `cobalt` 族群，保留纸感层次；
 * 3. `LocalOverscrollFactory provides null`：关闭系统全屏 Stretch FBO 离屏越界拉伸（120Hz 省约 1.7ms/帧）；
 * 4. `LocalLinenHaptics` + `LocalReducedMotion`：全局触感与无障碍减弱动态效果自动响应。
 */
@Composable
fun LinenCobaltTheme(
    themeMode: LinenThemeMode = LinenThemeMode.SYSTEM,
    useDynamicColor: Boolean = false,
    hapticsEnabled: Boolean = true,
    motionSpeed: MotionSpeedPreset = MotionSpeedPreset.SMOOTH,
    content: @Composable () -> Unit,
) {
    val dark = resolveDarkTheme(themeMode)
    val baseColors = if (dark) DarkLinenCobaltColors else LightLinenCobaltColors
    val context = LocalContext.current

    val colors = if (useDynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        val dynamicScheme = if (dark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        val accentText = dynamicScheme.primary
        val accentFill = if (dark) dynamicScheme.primaryContainer else dynamicScheme.primary
        val onAccentFill = if (dark) dynamicScheme.onPrimaryContainer else dynamicScheme.onPrimary
        val dynamicTonalBg = if (dark) {
            accentText.copy(alpha = 0.16f)
        } else {
            lerp(Color.White, accentText, 0.10f)
        }
        baseColors.copy(
            cobalt = accentText,
            cobaltFill = accentFill,
            cobaltSoft = accentText.copy(alpha = if (dark) 0.16f else 0.09f),
            cobaltRest = accentFill.copy(alpha = if (dark) 0.34f else 0.24f),
            onCobalt = onAccentFill,
            primaryGradientTop = lerp(accentFill, Color.White, if (dark) 0.05f else 0.04f),
            primaryGradientBottom = lerp(accentFill, Color.Black, if (dark) 0.04f else 0.04f),
            tonalAccentBg = dynamicTonalBg,
            tonalAccentFg = accentText,
            tonalAccentTop = dynamicTonalBg,
            tonalAccentBottom = dynamicTonalBg,
            tonalAccentBorder = if (dark) Color.Transparent else accentText.copy(alpha = 0.08f),
            tabCapsuleRimTop = if (dark) accentText.copy(alpha = 0.30f) else Color(0xBFFFFFFF),
            tabCapsuleRimBottom = if (dark) Color(0x0AFFFFFF) else accentFill.copy(alpha = 0.14f),
            tabCapsuleGlow = accentText.copy(alpha = if (dark) 0.22f else 0.14f),
            tabCapsuleTop = lerp(if (dark) baseColors.card else Color.White, accentText, if (dark) 0.24f else 0.10f),
            tabCapsuleBottom = lerp(if (dark) baseColors.card else Color.White, accentText, if (dark) 0.16f else 0.17f),
            tabSelectedFg = accentText,
        )
    } else {
        baseColors
    }

    val reducedMotion = observeReducedMotionState()
    val haptics = rememberLinenHapticController(enabled = hapticsEnabled)

    val colorScheme = if (dark) {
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

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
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
            colorScheme = colorScheme,
            typography = LinenMaterialTypography,
            content = content,
        )
    }
}
