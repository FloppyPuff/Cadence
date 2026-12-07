package app.cadence.android.ui.theme

import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.cadence.android.R

/**
 * Linen Cobalt 统一设计令牌（Single Source of Truth）
 *
 * 字体体系：
 * - [DisplayFontFamily] (SpaceGrotesk)：展示标题、周次/日期/节次等宽数字与品牌微标
 * - [LinenUiFont] (FontFamily.SansSerif)：系统默认无衬线中文与正文
 * - [LinenMonoFont] (FontFamily.Monospace)：HEX 色值、JSON/ICS 路径或等宽代码展示
 */
@OptIn(ExperimentalTextApi::class)
val DisplayFontFamily = FontFamily(
    Font(
        resId = R.font.space_grotesk,
        weight = FontWeight.Normal,
        variationSettings = FontVariation.Settings(FontVariation.weight(400)),
    ),
    Font(
        resId = R.font.space_grotesk,
        weight = FontWeight.Medium,
        variationSettings = FontVariation.Settings(FontVariation.weight(500)),
    ),
    Font(
        resId = R.font.space_grotesk,
        weight = FontWeight.SemiBold,
        variationSettings = FontVariation.Settings(FontVariation.weight(600)),
    ),
    Font(resId = R.font.space_grotesk_bold, weight = FontWeight.Bold),
)

val LinenUiFont: FontFamily = FontFamily.SansSerif
val LinenMonoFont: FontFamily = FontFamily.Monospace

@Immutable
data class LinenCobaltColors(
    val isDark: Boolean,
    val paper: Color,
    val card: Color,
    val drawer: Color,
    val floatingBar: Color,
    val well: Color,
    val hairline: Color,
    val ink: Color,
    val text: Color,
    val secondary: Color,
    val tertiary: Color,
    /** 文字、图标、链接、未填充描边与 Tab 选中态（严禁用于大面积白字实底按钮） */
    val cobalt: Color,
    /** 实底主按钮与开关选中轨道，固定配白字 [onCobalt] */
    val cobaltFill: Color,
    val cobaltSoft: Color,
    val cobaltRest: Color,
    val onCobalt: Color,
    val danger: Color,
    val dangerSoft: Color,
    val success: Color,
    val successSoft: Color,
    val warning: Color,
    val warningSoft: Color,
    // 极简锐利按钮表面与微光令牌（深浅色完整分离，去浊减法）
    val primaryGradientTop: Color,
    val primaryGradientBottom: Color,
    val primaryRimTop: Color,
    val primaryRimBottom: Color,
    val primaryGlowColor: Color,
    val primaryGlowAlpha: Float,
    val primaryContactShadowColor: Color,
    val primaryContactShadowAlpha: Float,
    val tonalAccentBg: Color,
    val tonalAccentFg: Color,
    val tonalAccentTop: Color,
    val tonalAccentBottom: Color,
    val tonalAccentBorder: Color,
    val neutralBtnBg: Color,
    val neutralBtnTop: Color,
    val neutralBtnBottom: Color,
    val neutralBtnBorder: Color,
    val neutralBtnShadowColor: Color,
    val neutralBtnShadowAlpha: Float,
    val dangerBtnBg: Color,
    val dangerBtnFg: Color,
    val dangerBtnTop: Color,
    val dangerBtnBottom: Color,
    val dangerBtnBorder: Color,
    val floatingSurfaceTop: Color,
    val floatingSurfaceBottom: Color,
    val floatingRimTop: Color,
    val floatingRimBottom: Color,
    val floatingShadowColor: Color,
    val floatingShadowAlpha: Float,
    val switchThumbShadowColor: Color,
    val switchThumbShadowAlpha: Float,
    val pressOverlayColor: Color,
    val pressOverlayAlpha: Float,
    // 液态果冻按压光学提亮 & 悬浮底栏液态玻璃高光令牌
    val primaryLuminousOverlay: Color,
    val surfaceLuminousOverlay: Color,
    val surfaceLuminousRim: Color,
    val tabCapsuleRimTop: Color,
    val tabCapsuleRimBottom: Color,
    val tabCapsuleGlow: Color,
    // 方案 B 底部悬浮导航栏（高透玻璃外框 + 横向展开液态胶囊）深浅色专属令牌
    val tabBarSurfaceTop: Color,
    val tabBarSurfaceBottom: Color,
    val tabBarRimTop: Color,
    val tabBarRimBottom: Color,
    val tabCapsuleTop: Color,
    val tabCapsuleBottom: Color,
    val tabSelectedFg: Color,
    val tabUnselectedFg: Color,
)

val LightLinenCobaltColors = LinenCobaltColors(
    isDark = false,
    paper = Color(0xFFF2F4F8),
    card = Color(0xFFFFFFFF),
    drawer = Color(0xFFF6F8FB),
    floatingBar = Color(0xFFFFFFFF),
    well = Color(0xFFEEF1F6),
    hairline = Color(0xFFE2E6EF),
    ink = Color(0xFF0F1115),
    text = Color(0xFF2C313A),
    secondary = Color(0xFF68707D),
    tertiary = Color(0xFF9AA1AE),
    cobalt = Color(0xFF3B5BFD),
    cobaltFill = Color(0xFF3B5BFD),
    cobaltSoft = Color(0x143B5BFD),
    cobaltRest = Color(0x383B5BFD),
    onCobalt = Color(0xFFFFFFFF),
    danger = Color(0xFFDC2626),
    dangerSoft = Color(0x14DC2626),
    success = Color(0xFF059669),
    successSoft = Color(0x14059669),
    warning = Color(0xFFD97706),
    warningSoft = Color(0x1AD97706),
    primaryGradientTop = Color(0xFF3B5BFF),
    primaryGradientBottom = Color(0xFF2F4EE8),
    primaryRimTop = Color(0x38FFFFFF),
    primaryRimBottom = Color(0x00FFFFFF),
    primaryGlowColor = Color(0xFF0F172A),
    primaryGlowAlpha = 0.10f,
    primaryContactShadowColor = Color(0xFF0F172A),
    primaryContactShadowAlpha = 0.09f,
    tonalAccentBg = Color(0xFFEEF2FF),
    tonalAccentFg = Color(0xFF2F4EE8),
    tonalAccentTop = Color(0xFFEEF2FF),
    tonalAccentBottom = Color(0xFFEEF2FF),
    tonalAccentBorder = Color(0x142F4EE8),
    neutralBtnBg = Color(0xFFF8FAFC),
    neutralBtnTop = Color(0xFFF8FAFC),
    neutralBtnBottom = Color(0xFFF8FAFC),
    neutralBtnBorder = Color(0x140F172A),
    neutralBtnShadowColor = Color(0xFF0F1115),
    neutralBtnShadowAlpha = 0.0f,
    dangerBtnBg = Color(0xFFFFF1F2),
    dangerBtnFg = Color(0xFFE11D48),
    dangerBtnTop = Color(0xFFFFF1F2),
    dangerBtnBottom = Color(0xFFFFF1F2),
    dangerBtnBorder = Color.Transparent,
    floatingSurfaceTop = Color(0xFFFFFFFF),
    floatingSurfaceBottom = Color(0xFFF6F8FC),
    floatingRimTop = Color(0xD9FFFFFF),
    floatingRimBottom = Color(0xCCD8DFEC),
    floatingShadowColor = Color(0xFF0F1115),
    floatingShadowAlpha = 0.11f,
    switchThumbShadowColor = Color(0xFF0F1115),
    switchThumbShadowAlpha = 0.16f,
    pressOverlayColor = Color(0xFF0F1115),
    pressOverlayAlpha = 0.08f,
    primaryLuminousOverlay = Color(0x429EF4FF),
    surfaceLuminousOverlay = Color(0x52FFFFFF),
    surfaceLuminousRim = Color(0x99FFFFFF),
    tabCapsuleRimTop = Color(0xBFFFFFFF),
    tabCapsuleRimBottom = Color(0x1F3553E8),
    tabCapsuleGlow = Color(0x243553E8),
    tabBarSurfaceTop = Color(0xEBFFFFFF),
    tabBarSurfaceBottom = Color(0xE0F8FAFF),
    tabBarRimTop = Color(0xF2FFFFFF),
    tabBarRimBottom = Color(0x47CBD5E1),
    tabCapsuleTop = Color(0xFFEEF3FF),
    tabCapsuleBottom = Color(0xFFDFE8FF),
    tabSelectedFg = Color(0xFF3553E8),
    tabUnselectedFg = Color(0xB864748B),
)

val DarkLinenCobaltColors = LinenCobaltColors(
    isDark = true,
    paper = Color(0xFF0C0D10),
    card = Color(0xFF16181D),
    drawer = Color(0xFF121419),
    floatingBar = Color(0xFF1E2128),
    well = Color(0xFF22252C),
    hairline = Color(0xFF2A2E37),
    ink = Color(0xFFF5F7FA),
    text = Color(0xFFD5D9E2),
    secondary = Color(0xFF9BA3B3),
    tertiary = Color(0xFF768092),
    cobalt = Color(0xFF8BA2FF),
    cobaltFill = Color(0xFF4C62F5),
    cobaltSoft = Color(0x268BA2FF),
    cobaltRest = Color(0x524C62F5),
    onCobalt = Color(0xFFFFFFFF),
    danger = Color(0xFFF87171),
    dangerSoft = Color(0x24F87171),
    success = Color(0xFF34D399),
    successSoft = Color(0x2434D399),
    warning = Color(0xFFFBBF24),
    warningSoft = Color(0x26FBBF24),
    primaryGradientTop = Color(0xFF546EFF),
    primaryGradientBottom = Color(0xFF465FE8),
    primaryRimTop = Color(0x2EFFFFFF),
    primaryRimBottom = Color(0x00FFFFFF),
    primaryGlowColor = Color(0xFF000000),
    primaryGlowAlpha = 0.24f,
    primaryContactShadowColor = Color(0xFF000000),
    primaryContactShadowAlpha = 0.20f,
    tonalAccentBg = Color(0x298BA2FF),
    tonalAccentFg = Color(0xFF9BB3FF),
    tonalAccentTop = Color(0x298BA2FF),
    tonalAccentBottom = Color(0x298BA2FF),
    tonalAccentBorder = Color.Transparent,
    neutralBtnBg = Color(0x0FFFFFFF),
    neutralBtnTop = Color(0x0FFFFFFF),
    neutralBtnBottom = Color(0x0FFFFFFF),
    neutralBtnBorder = Color(0x1AFFFFFF),
    neutralBtnShadowColor = Color(0xFF000000),
    neutralBtnShadowAlpha = 0.0f,
    dangerBtnBg = Color(0x2EFB7185),
    dangerBtnFg = Color(0xFFFFB4BE),
    dangerBtnTop = Color(0x2EFB7185),
    dangerBtnBottom = Color(0x2EFB7185),
    dangerBtnBorder = Color.Transparent,
    floatingSurfaceTop = Color(0xFF252933),
    floatingSurfaceBottom = Color(0xFF1C1F27),
    floatingRimTop = Color(0x3DFFFFFF),
    floatingRimBottom = Color(0x0DFFFFFF),
    floatingShadowColor = Color(0xFF000000),
    floatingShadowAlpha = 0.40f,
    switchThumbShadowColor = Color(0xFF000000),
    switchThumbShadowAlpha = 0.36f,
    pressOverlayColor = Color(0xFF000000),
    pressOverlayAlpha = 0.16f,
    primaryLuminousOverlay = Color(0x3686E8FF),
    surfaceLuminousOverlay = Color(0x1EFFFFFF),
    surfaceLuminousRim = Color(0x47FFFFFF),
    tabCapsuleRimTop = Color(0x4D9BB3FF),
    tabCapsuleRimBottom = Color(0x0AFFFFFF),
    tabCapsuleGlow = Color(0x309BB3FF),
    tabBarSurfaceTop = Color(0xEB1F2430),
    tabBarSurfaceBottom = Color(0xE0181C26),
    tabBarRimTop = Color(0x33FFFFFF),
    tabBarRimBottom = Color(0x08FFFFFF),
    tabCapsuleTop = Color(0xFF333E5E),
    tabCapsuleBottom = Color(0xFF27304B),
    tabSelectedFg = Color(0xFF9BB3FF),
    tabUnselectedFg = Color(0x75FFFFFF),
)

object LinenCobaltTypography {
    val largeTitle = TextStyle(
        fontFamily = DisplayFontFamily,
        fontSize = 29.sp,
        fontWeight = FontWeight.SemiBold,
        lineHeight = 35.sp,
        letterSpacing = (-0.5).sp,
    )
    val heroFigure = TextStyle(
        fontFamily = DisplayFontFamily,
        fontSize = 40.sp,
        fontWeight = FontWeight.Bold,
        lineHeight = 40.sp,
        letterSpacing = (-1).sp,
        fontFeatureSettings = "tnum",
    )
    val statFigure = TextStyle(
        fontFamily = DisplayFontFamily,
        fontSize = 26.sp,
        fontWeight = FontWeight.Bold,
        lineHeight = 28.6.sp,
        letterSpacing = (-0.5).sp,
        fontFeatureSettings = "tnum",
    )
    val sectionHead = TextStyle(
        fontFamily = DisplayFontFamily,
        fontSize = 20.sp,
        fontWeight = FontWeight.Bold,
        lineHeight = 25.sp,
        letterSpacing = (-0.3).sp,
        fontFeatureSettings = "tnum",
    )
    val field = TextStyle(
        fontFamily = LinenUiFont,
        fontSize = 18.sp,
        fontWeight = FontWeight.Normal,
        lineHeight = 22.sp,
    )
    val cardTitle = TextStyle(
        fontFamily = LinenUiFont,
        fontSize = 17.5.sp,
        fontWeight = FontWeight.SemiBold,
        lineHeight = 22.sp,
    )
    val rowLabel = TextStyle(
        fontFamily = LinenUiFont,
        fontSize = 15.5.sp,
        fontWeight = FontWeight.Normal,
        lineHeight = 21.sp,
    )
    val optionTitle = TextStyle(
        fontFamily = LinenUiFont,
        fontSize = 15.5.sp,
        fontWeight = FontWeight.SemiBold,
        lineHeight = 21.sp,
    )
    val body = TextStyle(
        fontFamily = LinenUiFont,
        fontSize = 15.sp,
        fontWeight = FontWeight.Normal,
        lineHeight = 22.sp,
    )
    val action = TextStyle(
        fontFamily = LinenUiFont,
        fontSize = 14.5.sp,
        fontWeight = FontWeight.SemiBold,
        lineHeight = 18.sp,
    )
    val optionDesc = TextStyle(
        fontFamily = LinenUiFont,
        fontSize = 14.sp,
        fontWeight = FontWeight.Normal,
        lineHeight = 19.sp,
    )
    val rowSub = TextStyle(
        fontFamily = LinenUiFont,
        fontSize = 13.sp,
        fontWeight = FontWeight.Normal,
        lineHeight = 18.sp,
        fontFeatureSettings = "tnum",
    )
    val countPill = TextStyle(
        fontFamily = DisplayFontFamily,
        fontSize = 12.5.sp,
        fontWeight = FontWeight.SemiBold,
        lineHeight = 14.sp,
        fontFeatureSettings = "tnum",
    )
    val caption = TextStyle(
        fontFamily = LinenUiFont,
        fontSize = 12.5.sp,
        fontWeight = FontWeight.Medium,
        lineHeight = 17.sp,
        letterSpacing = 0.3.sp,
        fontFeatureSettings = "tnum",
    )
    val chartLabel = TextStyle(
        fontFamily = DisplayFontFamily,
        fontSize = 12.5.sp,
        fontWeight = FontWeight.Normal,
        lineHeight = 15.sp,
        fontFeatureSettings = "tnum",
    )
    val mono = TextStyle(
        fontFamily = LinenMonoFont,
        fontSize = 14.sp,
        fontWeight = FontWeight.Medium,
        lineHeight = 18.sp,
        fontFeatureSettings = "tnum",
    )
    val monoSmall = TextStyle(
        fontFamily = DisplayFontFamily,
        fontSize = 11.5.sp,
        fontWeight = FontWeight.Medium,
        lineHeight = 14.sp,
        fontFeatureSettings = "tnum",
    )
    val microBrand = TextStyle(
        fontFamily = DisplayFontFamily,
        fontSize = 11.sp,
        fontWeight = FontWeight.SemiBold,
        lineHeight = 14.sp,
        letterSpacing = 1.6.sp,
    )
}

object LinenCobaltRadius {
    val bar = 5.dp
    val field = 11.dp
    val card = 16.dp
    val full = 9999.dp

    val CardShape = RoundedCornerShape(card)
    val FieldShape = RoundedCornerShape(field)
    val PillShape = CircleShape
}

object LinenCobaltSpacing {
    val margin = 20.dp
    val cardPadding = 16.dp
    val rowHeight = 62.dp
    val rowHeightCompact = 50.dp
    val iconSlot = 30.dp
    val iconTextGap = 12.dp
    val sectionGap = 24.dp
    val headToCard = 12.dp
    val formGroupGap = 20.dp
    val insetDividerStart = 58.dp
}

val LocalLinenColors = staticCompositionLocalOf { LightLinenCobaltColors }
val LocalDarkTheme = staticCompositionLocalOf { false }
