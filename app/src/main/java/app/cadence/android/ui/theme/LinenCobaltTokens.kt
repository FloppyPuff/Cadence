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
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import app.cadence.android.R

/**
 * Cadence 柔润极简扁平风设计令牌（Single Source of Truth）
 *
 * 内置三套双主题配色预设（默认：暖纸刊物）：
 * - [LinenColorScheme.WARM_PAPER]：暖纸刊物（护眼米白 / 暖炭灰 + 砖红点缀）
 * - [LinenColorScheme.MINIMAL_MONO]：极简墨灰（中性白 / 平静暗灰 + 纯墨/柔白点缀）
 * - [LinenColorScheme.SAGE_QUIET]：鼠尾草绿（清浅冷绿纸 / 深苔灰 + 鼠尾草点缀）
 */
enum class LinenColorScheme(
    val label: String,
    val lightCanvasPreview: Color,
    val lightAccentPreview: Color,
    val darkCanvasPreview: Color,
    val darkAccentPreview: Color,
) {
    WARM_PAPER(
        label = "暖纸刊物",
        lightCanvasPreview = Color(0xFFFAF9F6),
        lightAccentPreview = Color(0xFFC85A32),
        darkCanvasPreview = Color(0xFF1A1918),
        darkAccentPreview = Color(0xFFDC7A54),
    ),
    MINIMAL_MONO(
        label = "极简墨灰",
        lightCanvasPreview = Color(0xFFFAFAFA),
        lightAccentPreview = Color(0xFF18181B),
        darkCanvasPreview = Color(0xFF191919),
        darkAccentPreview = Color(0xFFE4E4E7),
    ),
    SAGE_QUIET(
        label = "鼠尾草绿",
        lightCanvasPreview = Color(0xFFF9FAF8),
        lightAccentPreview = Color(0xFF3B6E5C),
        darkCanvasPreview = Color(0xFF171918),
        darkAccentPreview = Color(0xFF5DA38B),
    ),
}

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
    /** 页面画布 bgCanvas */
    val paper: Color,
    /** 一级卡片面 bgSurface */
    val card: Color,
    /** 抽屉与展开面板底 */
    val drawer: Color,
    /** 弹窗/Toast 浮层表面 */
    val floatingBar: Color,
    /** 次要按钮、分段轨道、提示条 bgSubtle */
    val well: Color,
    /** 按压瞬时反馈 bgPressed */
    val bgPressed: Color,
    /** 精密超细结构线 borderHairline (0.65dp) */
    val hairline: Color,
    /** 分组卡片内部水平分割线（深色提亮至 10% 保证清晰可辨） */
    val cardDivider: Color,
    /** 交互控件边界线 borderControl (0.75dp) */
    val borderControl: Color,
    /** Switch 关闭态滑块色 */
    val switchOffThumb: Color,
    /** 主墨色 inkPrimary */
    val ink: Color,
    /** 正文文字 */
    val text: Color,
    /** 次要文字 inkSecondary */
    val secondary: Color,
    /** 弱化/分组标题文字 inkMuted */
    val tertiary: Color,
    /** 反色悬浮按钮底 invertedBg */
    val invertedBg: Color,
    /** 反色悬浮按钮字 invertedInk */
    val invertedInk: Color,
    /** 核心点缀色 accent（开启壁纸取色时仅替换此族） */
    val cobalt: Color,
    /** 主按钮与开关激活底（纯平单色，零渐变） */
    val cobaltFill: Color,
    /** 点缀色微透明底 accentTint */
    val cobaltSoft: Color,
    /** 点缀色微透明超细边 */
    val cobaltRest: Color,
    /** 点缀色背景上的前景文字 onAccent（严格适配深浅明度对比） */
    val onCobalt: Color,
    /** 危险语义色 */
    val danger: Color,
    val dangerSoft: Color,
    val dangerBorder: Color,
    /** 成功/生效语义色 */
    val success: Color,
    val successSoft: Color,
    val successBorder: Color,
    /** 警告/待授权语义色 */
    val warning: Color,
    val warningSoft: Color,
    val warningBorder: Color,
    // 兼容既有按钮与底栏引用（全部严格收口为零阴影纯平色）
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
    val primaryLuminousOverlay: Color,
    val surfaceLuminousOverlay: Color,
    val surfaceLuminousRim: Color,
    val tabCapsuleRimTop: Color,
    val tabCapsuleRimBottom: Color,
    val tabCapsuleGlow: Color,
    val tabBarSurfaceTop: Color,
    val tabBarSurfaceBottom: Color,
    val tabBarRimTop: Color,
    val tabBarRimBottom: Color,
    val tabCapsuleTop: Color,
    val tabCapsuleBottom: Color,
    val tabSelectedFg: Color,
    val tabUnselectedFg: Color,
    /** 分段控件内部选中块背景 */
    val segmentedThumbBg: Color,
)

private fun buildLinenPalette(
    isDark: Boolean,
    bgCanvas: Color,
    bgSurface: Color,
    bgSubtle: Color,
    bgPressed: Color,
    borderHairline: Color,
    cardDivider: Color,
    borderControl: Color,
    inkPrimary: Color,
    inkSecondary: Color,
    inkMuted: Color,
    accent: Color,
    onAccent: Color,
    accentTint: Color,
    accentBorder: Color,
    invertedBg: Color,
    invertedInk: Color,
    dockSurface: Color,
    tabSelectedFg: Color,
    segmentedThumbBg: Color,
): LinenCobaltColors {
    val danger = if (isDark) Color(0xFFE87A7A) else Color(0xFFDC2626)
    val success = if (isDark) Color(0xFF4AC99B) else Color(0xFF059669)
    val warning = if (isDark) Color(0xFFE5A94C) else Color(0xFFD97706)
    val switchOffThumb = if (isDark) Color(0xFF8B909A) else Color.White
    val tabCapsuleRim = accent.copy(alpha = 0.18f)

    return LinenCobaltColors(
        isDark = isDark,
        paper = bgCanvas,
        card = bgSurface,
        drawer = bgSurface,
        floatingBar = bgSurface,
        well = bgSubtle,
        bgPressed = bgPressed,
        hairline = borderHairline,
        cardDivider = cardDivider,
        borderControl = borderControl,
        switchOffThumb = switchOffThumb,
        ink = inkPrimary,
        text = inkPrimary,
        secondary = inkSecondary,
        tertiary = inkMuted,
        invertedBg = invertedBg,
        invertedInk = invertedInk,
        cobalt = accent,
        cobaltFill = accent,
        cobaltSoft = accentTint,
        cobaltRest = accentBorder,
        onCobalt = onAccent,
        danger = danger,
        dangerSoft = danger.copy(alpha = 0.08f),
        dangerBorder = danger.copy(alpha = 0.20f),
        success = success,
        successSoft = success.copy(alpha = 0.08f),
        successBorder = success.copy(alpha = 0.20f),
        warning = warning,
        warningSoft = warning.copy(alpha = 0.08f),
        warningBorder = warning.copy(alpha = 0.20f),
        primaryGradientTop = accent,
        primaryGradientBottom = accent,
        primaryRimTop = Color.Transparent,
        primaryRimBottom = Color.Transparent,
        primaryGlowColor = Color.Transparent,
        primaryGlowAlpha = 0f,
        primaryContactShadowColor = Color.Transparent,
        primaryContactShadowAlpha = 0f,
        tonalAccentBg = accentTint,
        tonalAccentFg = accent,
        tonalAccentTop = accentTint,
        tonalAccentBottom = accentTint,
        tonalAccentBorder = accentBorder,
        neutralBtnBg = bgSubtle,
        neutralBtnTop = bgSubtle,
        neutralBtnBottom = bgSubtle,
        neutralBtnBorder = borderControl,
        neutralBtnShadowColor = Color.Transparent,
        neutralBtnShadowAlpha = 0f,
        dangerBtnBg = danger.copy(alpha = 0.08f),
        dangerBtnFg = danger,
        dangerBtnTop = danger.copy(alpha = 0.08f),
        dangerBtnBottom = danger.copy(alpha = 0.08f),
        dangerBtnBorder = danger.copy(alpha = 0.20f),
        floatingSurfaceTop = bgSubtle,
        floatingSurfaceBottom = bgSubtle,
        floatingRimTop = borderHairline,
        floatingRimBottom = borderHairline,
        floatingShadowColor = Color.Transparent,
        floatingShadowAlpha = 0f,
        switchThumbShadowColor = Color.Transparent,
        switchThumbShadowAlpha = 0f,
        pressOverlayColor = inkPrimary,
        pressOverlayAlpha = 0.06f,
        primaryLuminousOverlay = if (isDark) Color(0x1A000000) else Color(0x14000000),
        surfaceLuminousOverlay = bgPressed.copy(alpha = if (isDark) 0.65f else 0.55f),
        surfaceLuminousRim = borderControl,
        tabCapsuleRimTop = tabCapsuleRim,
        tabCapsuleRimBottom = tabCapsuleRim,
        tabCapsuleGlow = Color.Transparent,
        tabBarSurfaceTop = dockSurface,
        tabBarSurfaceBottom = dockSurface,
        tabBarRimTop = borderControl,
        tabBarRimBottom = borderControl,
        tabCapsuleTop = accentTint,
        tabCapsuleBottom = accentTint,
        tabSelectedFg = tabSelectedFg,
        tabUnselectedFg = inkSecondary,
        segmentedThumbBg = segmentedThumbBg,
    )
}

// ── 方案 A：暖纸刊物（Warm Paper — 默认） ────────────────────────────────────

val WarmPaperLightColors = buildLinenPalette(
    isDark = false,
    bgCanvas = Color(0xFFFAF9F6),
    bgSurface = Color(0xFFFFFFFF),
    bgSubtle = Color(0xFFF2EFE9),
    bgPressed = Color(0xFFE8E4DC),
    borderHairline = Color(0xFFE7E2D9),
    cardDivider = Color(0xFFE7E2D9),
    borderControl = Color(0xFFD6CFC3),
    inkPrimary = Color(0xFF1C1917),
    inkSecondary = Color(0xFF635D55),
    inkMuted = Color(0xFF979086),
    accent = Color(0xFFC85A32),
    onAccent = Color(0xFFFFFFFF),
    accentTint = Color(0xFFC85A32).copy(alpha = 0.12f),
    accentBorder = Color(0xFFC85A32).copy(alpha = 0.22f),
    invertedBg = Color(0xFF221E1B),
    invertedInk = Color(0xFFFAF9F6),
    dockSurface = Color(0xFFFFFFFF),
    tabSelectedFg = Color(0xFFC85A32),
    segmentedThumbBg = Color(0xFFFFFFFF),
)

val WarmPaperDarkColors = buildLinenPalette(
    isDark = true,
    bgCanvas = Color(0xFF1A1918),
    bgSurface = Color(0xFF22211F),
    bgSubtle = Color(0xFF2B2926),
    bgPressed = Color(0xFF34322E),
    borderHairline = Color(0xFFFFFAF2).copy(alpha = 0.09f),
    cardDivider = Color(0xFFFFFAF2).copy(alpha = 0.10f),
    borderControl = Color(0xFFFFFAF2).copy(alpha = 0.15f),
    inkPrimary = Color(0xFFE8E4DD),
    inkSecondary = Color(0xFF9B958C),
    inkMuted = Color(0xFF69645C),
    accent = Color(0xFFDC7A54),
    onAccent = Color(0xFF1A1918),
    accentTint = Color(0xFFDC7A54).copy(alpha = 0.16f),
    accentBorder = Color(0xFFDC7A54).copy(alpha = 0.26f),
    invertedBg = Color(0xFFE2DDD5),
    invertedInk = Color(0xFF1A1918),
    dockSurface = Color(0xFF272522),
    tabSelectedFg = Color(0xFFDC7A54),
    segmentedThumbBg = Color(0xFF363330),
)

// ── 方案 B：极简墨灰（Minimal Monochrome） ──────────────────────────────────

val MinimalMonoLightColors = buildLinenPalette(
    isDark = false,
    bgCanvas = Color(0xFFFAFAFA),
    bgSurface = Color(0xFFFFFFFF),
    bgSubtle = Color(0xFFF2F2F4),
    bgPressed = Color(0xFFE8E8EC),
    borderHairline = Color(0xFFE6E6EA),
    cardDivider = Color(0xFFE6E6EA),
    borderControl = Color(0xFFD1D1D8),
    inkPrimary = Color(0xFF111113),
    inkSecondary = Color(0xFF5E5E66),
    inkMuted = Color(0xFF93939D),
    accent = Color(0xFF18181B),
    onAccent = Color(0xFFFFFFFF),
    accentTint = Color(0xFF18181B).copy(alpha = 0.08f),
    accentBorder = Color(0xFF18181B).copy(alpha = 0.18f),
    invertedBg = Color(0xFF18181B),
    invertedInk = Color(0xFFFAFAFA),
    dockSurface = Color(0xFFFFFFFF),
    tabSelectedFg = Color(0xFF111113),
    segmentedThumbBg = Color(0xFFFFFFFF),
)

val MinimalMonoDarkColors = buildLinenPalette(
    isDark = true,
    bgCanvas = Color(0xFF191919),
    bgSurface = Color(0xFF212122),
    bgSubtle = Color(0xFF2A2A2C),
    bgPressed = Color(0xFF333336),
    borderHairline = Color.White.copy(alpha = 0.09f),
    cardDivider = Color.White.copy(alpha = 0.10f),
    borderControl = Color.White.copy(alpha = 0.15f),
    inkPrimary = Color(0xFFE6E6E8),
    inkSecondary = Color(0xFF92929A),
    inkMuted = Color(0xFF606068),
    accent = Color(0xFFE4E4E7),
    onAccent = Color(0xFF18181B),
    accentTint = Color(0xFFE4E4E7).copy(alpha = 0.14f),
    accentBorder = Color(0xFFE4E4E7).copy(alpha = 0.24f),
    invertedBg = Color(0xFFE4E4E7),
    invertedInk = Color(0xFF18181B),
    dockSurface = Color(0xFF262629),
    tabSelectedFg = Color(0xFFE6E6E8),
    segmentedThumbBg = Color(0xFF353539),
)

// ── 方案 C：鼠尾草绿（Sage Quiet） ──────────────────────────────────────────

val SageQuietLightColors = buildLinenPalette(
    isDark = false,
    bgCanvas = Color(0xFFF9FAF8),
    bgSurface = Color(0xFFFFFFFF),
    bgSubtle = Color(0xFFEFF3F0),
    bgPressed = Color(0xFFE4EAE5),
    borderHairline = Color(0xFFE1E7E2),
    cardDivider = Color(0xFFE1E7E2),
    borderControl = Color(0xFFCBD4CD),
    inkPrimary = Color(0xFF141C18),
    inkSecondary = Color(0xFF54635B),
    inkMuted = Color(0xFF88968F),
    accent = Color(0xFF3B6E5C),
    onAccent = Color(0xFFFFFFFF),
    accentTint = Color(0xFF3B6E5C).copy(alpha = 0.12f),
    accentBorder = Color(0xFF3B6E5C).copy(alpha = 0.22f),
    invertedBg = Color(0xFF18231E),
    invertedInk = Color(0xFFF4F7F5),
    dockSurface = Color(0xFFFFFFFF),
    tabSelectedFg = Color(0xFF3B6E5C),
    segmentedThumbBg = Color(0xFFFFFFFF),
)

val SageQuietDarkColors = buildLinenPalette(
    isDark = true,
    bgCanvas = Color(0xFF171918),
    bgSurface = Color(0xFF1F2220),
    bgSubtle = Color(0xFF272B29),
    bgPressed = Color(0xFF313633),
    borderHairline = Color(0xFFEBF5F0).copy(alpha = 0.09f),
    cardDivider = Color(0xFFEBF5F0).copy(alpha = 0.10f),
    borderControl = Color(0xFFEBF5F0).copy(alpha = 0.15f),
    inkPrimary = Color(0xFFE1E7E3),
    inkSecondary = Color(0xFF8E9C94),
    inkMuted = Color(0xFF5E6B64),
    accent = Color(0xFF5DA38B),
    onAccent = Color(0xFF111A16),
    accentTint = Color(0xFF5DA38B).copy(alpha = 0.16f),
    accentBorder = Color(0xFF5DA38B).copy(alpha = 0.26f),
    invertedBg = Color(0xFFD9E4DE),
    invertedInk = Color(0xFF171918),
    dockSurface = Color(0xFF242826),
    tabSelectedFg = Color(0xFF5DA38B),
    segmentedThumbBg = Color(0xFF323835),
)

fun resolveLinenColors(
    scheme: LinenColorScheme,
    isDark: Boolean,
): LinenCobaltColors = when (scheme) {
    LinenColorScheme.WARM_PAPER -> if (isDark) WarmPaperDarkColors else WarmPaperLightColors
    LinenColorScheme.MINIMAL_MONO -> if (isDark) MinimalMonoDarkColors else MinimalMonoLightColors
    LinenColorScheme.SAGE_QUIET -> if (isDark) SageQuietDarkColors else SageQuietLightColors
}

/** 兼容默认全局色板引用（指向默认预设：暖纸刊物） */
val LightLinenCobaltColors: LinenCobaltColors = WarmPaperLightColors
val DarkLinenCobaltColors: LinenCobaltColors = WarmPaperDarkColors

object LinenCobaltTypography {
    val largeTitle = TextStyle(
        fontFamily = DisplayFontFamily,
        fontSize = 28.sp,
        fontWeight = FontWeight.SemiBold,
        lineHeight = 34.sp,
        letterSpacing = (-0.02).em,
        fontFeatureSettings = "tnum",
    )
    val heroFigure = TextStyle(
        fontFamily = DisplayFontFamily,
        fontSize = 40.sp,
        fontWeight = FontWeight.SemiBold,
        lineHeight = 40.sp,
        letterSpacing = (-0.02).em,
        fontFeatureSettings = "tnum",
    )
    val statFigure = TextStyle(
        fontFamily = DisplayFontFamily,
        fontSize = 26.sp,
        fontWeight = FontWeight.SemiBold,
        lineHeight = 28.6.sp,
        letterSpacing = (-0.02).em,
        fontFeatureSettings = "tnum",
    )
    val sectionHead = TextStyle(
        fontFamily = DisplayFontFamily,
        fontSize = 18.sp,
        fontWeight = FontWeight.SemiBold,
        lineHeight = 24.sp,
        letterSpacing = (-0.015).em,
        fontFeatureSettings = "tnum",
    )
    val field = TextStyle(
        fontFamily = LinenUiFont,
        fontSize = 16.sp,
        fontWeight = FontWeight.Normal,
        lineHeight = 22.sp,
        fontFeatureSettings = "tnum",
    )
    val cardTitle = TextStyle(
        fontFamily = LinenUiFont,
        fontSize = 16.5.sp,
        fontWeight = FontWeight.SemiBold,
        lineHeight = 22.sp,
        letterSpacing = (-0.01).em,
        fontFeatureSettings = "tnum",
    )
    val rowLabel = TextStyle(
        fontFamily = LinenUiFont,
        fontSize = 15.sp,
        fontWeight = FontWeight.Normal,
        lineHeight = 21.sp,
        fontFeatureSettings = "tnum",
    )
    val optionTitle = TextStyle(
        fontFamily = LinenUiFont,
        fontSize = 15.sp,
        fontWeight = FontWeight.SemiBold,
        lineHeight = 21.sp,
        fontFeatureSettings = "tnum",
    )
    val body = TextStyle(
        fontFamily = LinenUiFont,
        fontSize = 14.5.sp,
        fontWeight = FontWeight.Normal,
        lineHeight = 21.sp,
        fontFeatureSettings = "tnum",
    )
    val action = TextStyle(
        fontFamily = LinenUiFont,
        fontSize = 14.sp,
        fontWeight = FontWeight.Medium,
        lineHeight = 18.sp,
        fontFeatureSettings = "tnum",
    )
    val optionDesc = TextStyle(
        fontFamily = LinenUiFont,
        fontSize = 13.5.sp,
        fontWeight = FontWeight.Normal,
        lineHeight = 19.sp,
        fontFeatureSettings = "tnum",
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
        fontSize = 12.sp,
        fontWeight = FontWeight.Medium,
        lineHeight = 14.sp,
        fontFeatureSettings = "tnum",
    )
    val caption = TextStyle(
        fontFamily = LinenUiFont,
        fontSize = 12.sp,
        fontWeight = FontWeight.Medium,
        lineHeight = 16.sp,
        letterSpacing = 0.1.sp,
        fontFeatureSettings = "tnum",
    )
    val chartLabel = TextStyle(
        fontFamily = DisplayFontFamily,
        fontSize = 12.sp,
        fontWeight = FontWeight.Normal,
        lineHeight = 15.sp,
        fontFeatureSettings = "tnum",
    )
    val mono = TextStyle(
        fontFamily = LinenMonoFont,
        fontSize = 13.5.sp,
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
        letterSpacing = 1.4.sp,
    )
}

object LinenCobaltStroke {
    /** 卡片外框、顶栏线、列表分割线 */
    val hairline = 0.65.dp
    /** 按钮、菜单、分段选中项、顶栏正圆按键外框 */
    val control = 0.75.dp
    /** 悬浮胶囊底栏外描边 */
    val dock = 0.8.dp
}

object LinenCobaltRadius {
    /** 周课表默认课程块圆角（兼顾温润与窄列单行汉字容量） */
    const val defaultCourseCardDp = 9
    /** 全圆角胶囊（中小操作按钮、状态徽章、标签、分段控件） */
    val badge = 9999.dp
    val bar = 9999.dp
    /** 卡片内通栏主/次大按钮、顶部提示条、表单输入控件 */
    val button = 12.dp
    val banner = 12.dp
    val control = 12.dp
    val field = 12.dp
    /** 大卡片、分组容器、预览框 */
    val card = 16.dp
    /** 模态弹窗与底部抽屉 */
    val dialog = 18.dp
    val full = 9999.dp

    val CardShape = RoundedCornerShape(card)
    val DialogShape = RoundedCornerShape(dialog)
    val ButtonShape = RoundedCornerShape(button)
    val BannerShape = RoundedCornerShape(banner)
    val ControlShape = RoundedCornerShape(control)
    val FieldShape = RoundedCornerShape(field)
    val BadgeShape = CircleShape
    val PillShape = CircleShape
}

object LinenCobaltSpacing {
    val margin = 16.dp
    val cardPadding = 16.dp
    val rowHeight = 54.dp
    val rowHeightCompact = 52.dp
    /** 裸露 18dp 细线性图标槽位 */
    val iconSlot = 18.dp
    val iconTextGap = 12.dp
    /** 分组标题上方间距 20dp，下方间距 8dp */
    val sectionGap = 20.dp
    val headToCard = 8.dp
    val formGroupGap = 20.dp
    /** 与文字左边缘严格对齐的细分割线起始缩进（16dp 行距 + 18dp 裸露图标 + 12dp 间距） */
    val insetDividerStart = 46.dp
    /** 底部紧凑悬浮胶囊导航栏高度与安全底距 */
    val bottomNavHeight = 54.dp
    val floatingDockBottomMargin = 12.dp
    /** 底部悬浮底栏后方纯画布色渐变遮罩高度（上缘柔和渐隐，底栏区域严格 100% 不透明，防滚动内容穿帮） */
    val floatingDockScrimHeight = 104.dp
    /** 带悬浮底栏页面滚动区底部留白：渐隐遮罩高度（104dp）+ 28dp 呼吸，确保末项完整露出 */
    val bottomScrollClearance = floatingDockScrimHeight + 28.dp
}

val LocalLinenColors = staticCompositionLocalOf { LightLinenCobaltColors }
val LocalDarkTheme = staticCompositionLocalOf { false }
