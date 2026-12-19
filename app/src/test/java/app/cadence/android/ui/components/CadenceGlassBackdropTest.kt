package app.cadence.android.ui.components

import androidx.compose.ui.unit.dp
import app.cadence.android.data.local.prefs.UserPreferences
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CadenceGlassBackdropTest {

    @Test
    fun `all glass presets have valid positive blur radius and overscan`() {
        CadenceGlassPreset.entries.forEach { preset ->
            assertTrue("${preset.name} blurRadiusDp must be > 0", preset.blurRadiusDp > 0.dp)
            assertTrue("${preset.name} overscanDp must be > 0", preset.overscanDp > 0.dp)
            assertTrue(
                "${preset.name} overscanDp should stay proportional to blurRadiusDp",
                preset.overscanDp <= preset.blurRadiusDp,
            )
        }
    }

    @Test
    fun `all glass presets keep tint and sheen alphas within valid translucent bounds`() {
        CadenceGlassPreset.entries.forEach { preset ->
            assertTrue("${preset.name} lightTopAlpha out of range", preset.lightTopAlpha in 0.25f..0.85f)
            assertTrue("${preset.name} lightBottomAlpha out of range", preset.lightBottomAlpha in 0.25f..0.85f)
            assertTrue("${preset.name} darkTopAlpha out of range", preset.darkTopAlpha in 0.25f..0.85f)
            assertTrue("${preset.name} darkBottomAlpha out of range", preset.darkBottomAlpha in 0.25f..0.85f)
            assertTrue("${preset.name} lightSheenAlpha out of range", preset.lightSheenAlpha in 0f..0.5f)
            assertTrue("${preset.name} darkSheenAlpha out of range", preset.darkSheenAlpha in 0f..0.5f)
            assertFalse(
                "${preset.name} should not enable both full specular rim and top-only rim",
                preset.drawSpecularRim && preset.drawTopRim,
            )
        }
    }

    @Test
    fun `user preferences enables glass blur by default`() {
        val defaults = UserPreferences()
        assertTrue(defaults.glassBlurEnabled)
    }
}
