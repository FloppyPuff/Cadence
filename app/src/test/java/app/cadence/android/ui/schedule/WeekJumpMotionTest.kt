package app.cadence.android.ui.schedule

import app.cadence.android.ui.motion.MotionSpeedPreset
import app.cadence.android.ui.theme.CadenceMotion
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WeekJumpMotionTest {

    @Test
    fun `cross week fold durations follow the four motion speed tiers`() {
        val elegant = WeekJumpMotionSpec.forPreset(MotionSpeedPreset.ELEGANT)!!
        val smooth = WeekJumpMotionSpec.forPreset(MotionSpeedPreset.SMOOTH)!!
        val snappy = WeekJumpMotionSpec.forPreset(MotionSpeedPreset.SNAPPY)!!

        assertEquals(116, elegant.exitMs)
        assertEquals(329, elegant.enterMs)
        assertEquals(134, elegant.alphaInMs)

        assertEquals(95, smooth.exitMs)
        assertEquals(270, smooth.enterMs)
        assertEquals(110, smooth.alphaInMs)

        assertEquals(76, snappy.exitMs)
        assertEquals(216, snappy.enterMs)
        assertEquals(88, snappy.alphaInMs)

        assertNull(WeekJumpMotionSpec.forPreset(MotionSpeedPreset.OFF))
    }

    @Test
    fun `adjacent spring softens with lower tiers and fold offsets stay directional`() {
        val elegant = WeekJumpMotionSpec.forPreset(MotionSpeedPreset.ELEGANT)!!
        val smooth = WeekJumpMotionSpec.forPreset(MotionSpeedPreset.SMOOTH)!!
        val snappy = WeekJumpMotionSpec.forPreset(MotionSpeedPreset.SNAPPY)!!

        listOf(
            MotionSpeedPreset.ELEGANT,
            MotionSpeedPreset.SMOOTH,
            MotionSpeedPreset.SNAPPY,
        ).forEach { preset ->
            val spec = WeekJumpMotionSpec.forPreset(preset)!!
            val surface = CadenceMotion.spatialSpring(CadenceMotion.Spatial.Surface, preset)
            assertEquals(surface.dampingRatio, spec.adjacentSpring.dampingRatio, 0.0001f)
            assertEquals(surface.stiffness, spec.adjacentSpring.stiffness, 0.01f)
            assertEquals(surface.stiffness, spec.enterSpring.stiffness, 0.01f)
        }

        listOf(elegant, smooth, snappy).forEach { spec ->
            assertEquals(28f, spec.exitOffsetDp, 0.01f)
            assertEquals(42f, spec.enterOffsetDp, 0.01f)
            assertEquals(0.984f, spec.exitScale, 0.0001f)
            assertEquals(0.986f, spec.enterScale, 0.0001f)
            assertTrue(spec.alphaInMs < spec.enterMs)
        }
    }

    @Test
    fun `fold alpha keeps a visible floor and uses cubic ease in out`() {
        assertEquals(0.05f, WeekJumpMotionSpec.EXIT_ALPHA, 0.0001f)
        assertEquals(0.18f, WeekJumpMotionSpec.ENTER_ALPHA, 0.0001f)

        listOf(
            MotionSpeedPreset.ELEGANT,
            MotionSpeedPreset.SMOOTH,
            MotionSpeedPreset.SNAPPY,
        ).forEach { preset ->
            val spec = WeekJumpMotionSpec.forPreset(preset)!!
            assertEquals(0f, spec.alphaExitEasing.transform(0f), 0.0001f)
            assertEquals(
                CadenceMotion.EffectsExitEasing.transform(0.5f),
                spec.alphaExitEasing.transform(0.5f),
                0.0001f,
            )
            assertEquals(1f, spec.alphaExitEasing.transform(1f), 0.0001f)
            assertEquals(0f, spec.alphaEnterEasing.transform(0f), 0.0001f)
            assertEquals(
                CadenceMotion.EffectsEnterEasing.transform(0.5f),
                spec.alphaEnterEasing.transform(0.5f),
                0.0001f,
            )
            assertEquals(1f, spec.alphaEnterEasing.transform(1f), 0.0001f)
        }
    }
}
