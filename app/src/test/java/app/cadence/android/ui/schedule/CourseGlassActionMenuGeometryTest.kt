package app.cadence.android.ui.schedule

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CourseGlassActionMenuGeometryTest {

    @Test
    fun todayCard_20dpGlowOuterCornerAddsConcentricOutset() {
        val density = 3f
        val baseCornerPx = 20f * density
        val glowOutsetPx = 4f * density
        val cardWidthPx = 260f
        val cardHeightPx = 420f

        // 挖空 / 内层高光描边：outset = 0，半径与 20dp 课程卡一致
        assertEquals(
            baseCornerPx,
            concentricOutsetCornerRadiusPx(
                baseCornerRadiusPx = baseCornerPx,
                outsetPx = 0f,
                widthPx = cardWidthPx,
                heightPx = cardHeightPx,
            ),
            0.001f,
        )
        // 外层柔光环：outset = 4dp，同心半径 = 20dp + 4dp = 24dp
        assertEquals(
            24f * density,
            concentricOutsetCornerRadiusPx(
                baseCornerRadiusPx = baseCornerPx,
                outsetPx = glowOutsetPx,
                widthPx = cardWidthPx + glowOutsetPx * 2f,
                heightPx = cardHeightPx + glowOutsetPx * 2f,
            ),
            0.001f,
        )
    }

    @Test
    fun weekDynamicCard_4To16dpGlowCornerStaysConcentricWithoutClampDistortion() {
        val density = 2.75f
        val cardWidthPx = 132f
        val cardHeightPx = 220f
        val glowOutsetPx = 4f * density

        for (cornerDp in 4..16) {
            val baseCornerPx = cornerDp * density
            val outerCornerPx = concentricOutsetCornerRadiusPx(
                baseCornerRadiusPx = baseCornerPx,
                outsetPx = glowOutsetPx,
                widthPx = cardWidthPx + glowOutsetPx * 2f,
                heightPx = cardHeightPx + glowOutsetPx * 2f,
            )
            assertEquals(baseCornerPx + glowOutsetPx, outerCornerPx, 0.001f)
        }
    }

    @Test
    fun narrowCardAndExtremeRadius_clampsOuterCornerToHalfShortSide() {
        val glowOutsetPx = 12f
        val cardWidthPx = 20f
        val cardHeightPx = 200f
        val outerWidthPx = cardWidthPx + glowOutsetPx * 2f // 44px，短边一半 = 22px

        // 底层卡片实际半径被自身短边钳制到 10px，同心外扩后为 10 + 12 = 22px
        val clamped = concentricOutsetCornerRadiusPx(
            baseCornerRadiusPx = 48f,
            outsetPx = glowOutsetPx,
            widthPx = outerWidthPx,
            heightPx = cardHeightPx + glowOutsetPx * 2f,
        )
        assertEquals(22f, clamped, 0.001f)

        val invalidInputs = concentricOutsetCornerRadiusPx(
            baseCornerRadiusPx = Float.NaN,
            outsetPx = -Float.POSITIVE_INFINITY,
            widthPx = -1f,
            heightPx = Float.POSITIVE_INFINITY,
        )
        assertTrue(invalidInputs.isFinite())
        assertEquals(0f, invalidInputs, 0.001f)
    }
}
