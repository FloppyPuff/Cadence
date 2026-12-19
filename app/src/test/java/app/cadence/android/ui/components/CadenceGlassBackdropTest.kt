package app.cadence.android.ui.components

import androidx.compose.ui.unit.dp
import app.cadence.android.data.local.prefs.UserPreferences
import org.junit.Assert.assertEquals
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

    @Test
    fun `surface blur geometry includes overscan and halves resolution`() {
        val geometry = computeGlassBlurLayerGeometry(
            widthPx = 201f,
            heightPx = 81f,
            overscanPx = 15f,
            downscale = 0.5f,
            minHalfPx = 2,
        )
        assertEquals(231f, geometry.paddedWidthPx, 0f)
        assertEquals(111f, geometry.paddedHeightPx, 0f)
        assertEquals(116, geometry.halfWidthPx)
        assertEquals(56, geometry.halfHeightPx)
    }

    @Test
    fun `scrim geometry without overscan matches half screen size`() {
        val geometry = computeGlassBlurLayerGeometry(
            widthPx = 1272f,
            heightPx = 2768f,
            overscanPx = 0f,
            downscale = 0.5f,
            minHalfPx = 1,
        )
        assertEquals(636, geometry.halfWidthPx)
        assertEquals(1384, geometry.halfHeightPx)
        assertEquals(636f * 2f, geometry.paddedWidthPx, 0f)
        assertEquals(1384f * 2f, geometry.paddedHeightPx, 0f)
    }

    @Test
    fun `geometry never collapses to zero sized layer for tiny or invalid input`() {
        val tiny = computeGlassBlurLayerGeometry(0f, -4f, 0f, 0.5f, 2)
        assertTrue(tiny.paddedWidthPx >= 2f)
        assertTrue(tiny.paddedHeightPx >= 2f)
        assertTrue(tiny.halfWidthPx >= 2)
        assertTrue(tiny.halfHeightPx >= 2)

        val negativeOverscan = computeGlassBlurLayerGeometry(40f, 40f, -10f, 0.5f, 1)
        assertEquals(40f, negativeOverscan.paddedWidthPx, 0f)
        assertEquals(20, negativeOverscan.halfWidthPx)
    }

    @Test
    fun `scroll source record throttling skips alternate 120hz frames only while scrolling`() {
        val interval = GLASS_SOURCE_SCROLL_MIN_INTERVAL_NANOS
        val last = 1_000_000_000L
        // 静止态永不节流（保证最终画面 / 长按截帧刷新）
        assertFalse(shouldThrottleGlassSourceRecord(false, last, last + 1_000_000L, interval))
        // 首次录制与无间隔配置不节流
        assertFalse(shouldThrottleGlassSourceRecord(true, 0L, last, interval))
        assertFalse(shouldThrottleGlassSourceRecord(true, last, last + 1_000_000L, 0L))
        // 120Hz 隔帧（约 8.3ms）在窗口内跳过，达到最小间隔后恢复录制
        if (interval > 8_300_000L) {
            assertTrue(shouldThrottleGlassSourceRecord(true, last, last + 8_300_000L, interval))
        }
        assertTrue(shouldThrottleGlassSourceRecord(true, last, last + interval - 1L, interval))
        assertFalse(shouldThrottleGlassSourceRecord(true, last, last + interval, interval))
        assertFalse(shouldThrottleGlassSourceRecord(true, last, last + interval * 2, interval))
        // 时钟回拨 / 负间隔安全退化：不节流
        assertFalse(shouldThrottleGlassSourceRecord(true, last, last - 5_000_000L, interval))
    }

    @Test
    fun `half resolution blur radius scales and clamps safely`() {
        assertEquals(7.5f, glassHalfResBlurRadiusPx(15f, 0.5f, 4f, 44f), 0f)
        assertEquals(4f, glassHalfResBlurRadiusPx(2f, 0.5f, 4f, 44f), 0f)
        assertEquals(44f, glassHalfResBlurRadiusPx(200f, 0.5f, 4f, 44f), 0f)
        assertEquals(4f, glassHalfResBlurRadiusPx(Float.NaN, 0.5f, 4f, 44f), 0f)
        assertEquals(4f, glassHalfResBlurRadiusPx(15f, Float.POSITIVE_INFINITY, 4f, 44f), 0f)
        // scrim 预设 min=1、无上限
        assertEquals(10f, glassHalfResBlurRadiusPx(20f, 0.5f, 1f, Float.MAX_VALUE), 0f)
        assertEquals(1f, glassHalfResBlurRadiusPx(0f, 0.5f, 1f, Float.MAX_VALUE), 0f)
    }
}
