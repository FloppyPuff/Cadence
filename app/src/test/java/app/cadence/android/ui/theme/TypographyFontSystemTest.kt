package app.cadence.android.ui.theme

import org.junit.Assert.assertEquals
import org.junit.Test

class TypographyFontSystemTest {

    @Test
    fun brandAndControlTypography_usesSpaceGroteskDisplayFamily() {
        val displayTokens = listOf(
            LinenCobaltTypography.largeTitle,
            LinenCobaltTypography.heroFigure,
            LinenCobaltTypography.statFigure,
            LinenCobaltTypography.sectionHead,
            LinenCobaltTypography.cardTitle,
            LinenCobaltTypography.rowLabel,
            LinenCobaltTypography.optionTitle,
            LinenCobaltTypography.action,
            LinenCobaltTypography.rowSub,
            LinenCobaltTypography.countPill,
            LinenCobaltTypography.caption,
            LinenCobaltTypography.chartLabel,
            LinenCobaltTypography.mono,
            LinenCobaltTypography.monoSmall,
            LinenCobaltTypography.microBrand,
        )
        displayTokens.forEach { style ->
            assertEquals(DisplayFontFamily, style.fontFamily)
        }
    }

    @Test
    fun longFormAndInputTypography_keepsSystemUiFontForChineseReadability() {
        val uiTokens = listOf(
            LinenCobaltTypography.field,
            LinenCobaltTypography.body,
            LinenCobaltTypography.optionDesc,
        )
        uiTokens.forEach { style ->
            assertEquals(LinenUiFont, style.fontFamily)
        }
    }
}
