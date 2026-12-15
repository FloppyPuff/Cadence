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

        assertEquals(98, elegant.exitMs)
        assertEquals(293, elegant.enterMs)
        assertEquals(181, elegant.alphaInMs)

        assertEquals(80, smooth.exitMs)
        assertEquals(240, smooth.enterMs)
        assertEquals(148, smooth.alphaInMs)

        assertEquals(64, snappy.exitMs)
        assertEquals(192, snappy.enterMs)
        assertEquals(118, snappy.alphaInMs)

        // 验证入场淡入严格落在对应档位 Surface 感知周期 T 的 35%–45% 区间内
        listOf(
            MotionSpeedPreset.ELEGANT to elegant,
            MotionSpeedPreset.SMOOTH to smooth,
            MotionSpeedPreset.SNAPPY to snappy,
        ).forEach { (preset, spec) ->
            val surfacePeriodMs = CadenceMotion.effectiveResponse(
                CadenceMotion.Spatial.Surface.baseResponse,
                preset,
            ) * 1000f
            val ratio = spec.alphaInMs / surfacePeriodMs
            assertTrue(
                "alphaInMs ratio ($ratio) for $preset must stay in [0.35, 0.45]",
                ratio in 0.35f..0.45f,
            )
        }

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
