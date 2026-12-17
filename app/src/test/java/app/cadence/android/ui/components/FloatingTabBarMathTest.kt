package app.cadence.android.ui.components

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.tanh

class FloatingTabBarMathTest {

    private val wUnselected = 58f
    private val wSelected = 114f
    private val totalInnerWidth = wSelected + 2f * wUnselected // 230f

    @Test
    fun adjacentMode_preservesTotalWidthAndAlignsPillAtEveryStep() {
        for (step in 0..200) {
            val p = step / 100f
            val e0 = FloatingTabBarMath.adjacentExpansion(p, 0)
            val e1 = FloatingTabBarMath.adjacentExpansion(p, 1)
            val e2 = FloatingTabBarMath.adjacentExpansion(p, 2)
            assertEquals("Expansion sum must equal 1 at p=$p", 1f, e0 + e1 + e2, 1e-4f)

            val w0 = FloatingTabBarMath.slotWidth(e0, wUnselected, wSelected)
            val w1 = FloatingTabBarMath.slotWidth(e1, wUnselected, wSelected)
            val w2 = FloatingTabBarMath.slotWidth(e2, wUnselected, wSelected)
            assertEquals("Total width must remain invariant at p=$p", totalInnerWidth, w0 + w1 + w2, 1e-3f)

            val pillLeft = FloatingTabBarMath.adjacentPillOffsetX(p, wUnselected, maxIndex = 2)
            val pillRight = pillLeft + wSelected
            assertTrue("Pill must stay inside track at p=$p", pillLeft >= -1e-4f && pillRight <= totalInnerWidth + 1e-4f)
        }

        // 整数点与目标槽位 100% 像素重合
        assertEquals(0f, FloatingTabBarMath.adjacentPillOffsetX(0f, wUnselected, 2), 1e-4f)
        assertEquals(wUnselected, FloatingTabBarMath.adjacentPillOffsetX(1f, wUnselected, 2), 1e-4f)
        assertEquals(2f * wUnselected, FloatingTabBarMath.adjacentPillOffsetX(2f, wUnselected, 2), 1e-4f)

        // 中点 p=0.5 绝不侵入 Tab 2（Tab 2 起点为 172f）
        val midRight01 = FloatingTabBarMath.adjacentPillOffsetX(0.5f, wUnselected, 2) + wSelected
        assertTrue("Pill at p=0.5 must not overlap Tab 2", midRight01 < wSelected + wUnselected)
        // 中点 p=1.5 绝不侵入 Tab 0（Tab 0 右边界为 58f）
        val midLeft12 = FloatingTabBarMath.adjacentPillOffsetX(1.5f, wUnselected, 2)
        assertTrue("Pill at p=1.5 must not overlap Tab 0", midLeft12 > wUnselected)
    }

    @Test
    fun jumpMode_keepsMiddleTabCollapsedAndPreservesTotalWidth() {
        val pairs = listOf(0 to 2, 2 to 0)
        for ((from, to) in pairs) {
            for (step in 0..100) {
                val t = step / 100f
                val e0 = FloatingTabBarMath.jumpExpansion(t, from, to, 0)
                val e1 = FloatingTabBarMath.jumpExpansion(t, from, to, 1)
                val e2 = FloatingTabBarMath.jumpExpansion(t, from, to, 2)

                assertEquals("Middle tab must stay strictly collapsed at t=$t", 0f, e1, 1e-5f)
                assertEquals("Label alpha of middle tab must be 0", 0f, FloatingTabBarMath.labelAlpha(e1), 1e-5f)

                val sumW = FloatingTabBarMath.slotWidth(e0, wUnselected, wSelected) +
                    FloatingTabBarMath.slotWidth(e1, wUnselected, wSelected) +
                    FloatingTabBarMath.slotWidth(e2, wUnselected, wSelected)
                assertEquals("Jump total width must remain invariant at t=$t", totalInnerWidth, sumW, 1e-3f)
            }
            assertEquals(
                from * wUnselected,
                FloatingTabBarMath.jumpPillOffsetX(0f, from, to, wUnselected),
                1e-4f,
            )
            assertEquals(
                to * wUnselected,
                FloatingTabBarMath.jumpPillOffsetX(1f, from, to, wUnselected),
                1e-4f,
            )
        }
    }

    @Test
    fun labelAlpha_staysZeroBelowThresholdAndRampsSmoothlyToOne() {
        assertEquals(0f, FloatingTabBarMath.labelAlpha(0f), 1e-5f)
        assertEquals(0f, FloatingTabBarMath.labelAlpha(0.759f), 1e-5f)
        assertEquals(0f, FloatingTabBarMath.labelAlpha(0.76f), 1e-5f)
        assertTrue(FloatingTabBarMath.labelAlpha(0.86f) in 0.1f..0.9f)
        assertTrue(FloatingTabBarMath.labelAlpha(0.92f) > 0.5f)
        assertEquals(1f, FloatingTabBarMath.labelAlpha(0.96f), 1e-5f)
        assertEquals(1f, FloatingTabBarMath.labelAlpha(1f), 1e-5f)
    }

    @Test
    fun maxWeights_trackNearestSlotAndJumpMidpoint() {
        assertEquals(1f, FloatingTabBarMath.maxAdjacentWeight(0f, 3), 1e-5f)
        assertEquals(0.6f, FloatingTabBarMath.maxAdjacentWeight(0.4f, 3), 1e-5f)
        assertEquals(0.5f, FloatingTabBarMath.maxAdjacentWeight(0.5f, 3), 1e-5f)
        assertEquals(1f, FloatingTabBarMath.maxJumpWeight(0f), 1e-5f)
        assertEquals(0.5f, FloatingTabBarMath.maxJumpWeight(0.5f), 1e-5f)
    }

    @Test
    fun capsuleBreathFactor_collapsesToEightyEightAtMidTransit() {
        assertEquals(1f, FloatingTabBarMath.capsuleBreathFactor(1f), 1e-5f)
        assertEquals(
            88f / 114f,
            FloatingTabBarMath.capsuleBreathFactor(0.5f),
            1e-5f,
        )
        assertEquals(
            88f / 114f,
            FloatingTabBarMath.capsuleBreathFactor(0f),
            1e-5f,
        )
        assertTrue(FloatingTabBarMath.capsuleBreathFactor(0.75f) in (88f / 114f)..1f)
    }

    @Test
    fun slotWidth_usesSmoothStepAndKeepsTotalWidthConstant() {
        val quarter = FloatingTabBarMath.slotWidth(0.25f, wUnselected, wSelected)
        val smoothQuarter = 0.25f * 0.25f * (3f - 2f * 0.25f)
        assertEquals(
            wUnselected + (wSelected - wUnselected) * smoothQuarter,
            quarter,
            1e-5f,
        )
        val total = FloatingTabBarMath.slotWidth(0.2f, wUnselected, wSelected) +
            FloatingTabBarMath.slotWidth(0.8f, wUnselected, wSelected) +
            FloatingTabBarMath.slotWidth(0f, wUnselected, wSelected)
        assertEquals(totalInnerWidth, total, 1e-3f)
    }

    @Test
    fun pillCenters_interpolateBetweenRestCenters() {
        assertEquals(
            wSelected / 2f,
            FloatingTabBarMath.adjacentPillCenter(0f, wSelected, wUnselected),
            1e-5f,
        )
        assertEquals(
            wSelected / 2f + wUnselected,
            FloatingTabBarMath.adjacentPillCenter(1f, wSelected, wUnselected),
            1e-5f,
        )
        assertEquals(
            wSelected / 2f + 2f * wUnselected,
            FloatingTabBarMath.adjacentPillCenter(2f, wSelected, wUnselected),
            1e-5f,
        )
        assertEquals(
            wSelected / 2f + wUnselected,
            FloatingTabBarMath.jumpPillCenter(0.5f, 0, 2, wSelected, wUnselected),
            1e-5f,
        )
    }

    @Test
    fun labelCoverage_hidesPartiallyClippedLabelsWithSoftEdge() {
        assertEquals(
            1f,
            FloatingTabBarMath.labelCoverage(10f, 20f, 0f, 30f, fadePx = 6f),
            1e-5f,
        )
        assertEquals(
            0f,
            FloatingTabBarMath.labelCoverage(25f, 35f, 0f, 30f, fadePx = 6f),
            1e-5f,
        )
        assertEquals(
            1f / 3f,
            FloatingTabBarMath.labelCoverage(2f, 8f, 0f, 10f, fadePx = 6f),
            1e-5f,
        )
    }

    @Test
    fun rubberBand_decaysOvershootWithTanhAsymptote() {
        val limit = 0.25f
        val expectedOvershoot = limit * tanh((0.4f / limit).toDouble()).toFloat()
        assertEquals(-expectedOvershoot, FloatingTabBarMath.rubberBand(-0.4f, 0f, 2f, limit), 1e-5f)
        assertEquals(2f + expectedOvershoot, FloatingTabBarMath.rubberBand(2.4f, 0f, 2f, limit), 1e-5f)
        assertEquals(0.5f, FloatingTabBarMath.rubberBand(0.5f, 0f, 2f, limit), 1e-5f)
        val huge = FloatingTabBarMath.rubberBand(200f, 0f, 2f, limit)
        assertTrue(huge > 2f && huge <= 2f + limit)
    }

    @Test
    fun dragProgressFromDelta_startsFromVisualProgressAndResistsEdges() {
        assertEquals(
            0.5f,
            FloatingTabBarMath.dragProgressFromDelta(0.5f, 0f, wUnselected, 2),
            1e-5f,
        )
        assertEquals(
            1.5f,
            FloatingTabBarMath.dragProgressFromDelta(0.5f, wUnselected, wUnselected, 2),
            1e-5f,
        )
        val maxOverscroll = FloatingTabBarMath.DRAG_MAX_OVERSCROLL_SLOTS
        val endOvershoot = maxOverscroll * tanh((0.4f / maxOverscroll).toDouble()).toFloat()
        assertEquals(
            2f + endOvershoot,
            FloatingTabBarMath.dragProgressFromDelta(2f, 0.4f * wUnselected, wUnselected, 2),
            1e-5f,
        )
        assertEquals(
            -endOvershoot,
            FloatingTabBarMath.dragProgressFromDelta(0f, -0.4f * wUnselected, wUnselected, 2),
            1e-5f,
        )
    }

    @Test
    fun capsuleStretch_capsAtElevenPercentAndSquishesVertically() {
        assertEquals(1f, FloatingTabBarMath.capsuleStretch(0f), 1e-5f)
        assertEquals(1.06f, FloatingTabBarMath.capsuleStretch(333f), 1e-3f)
        assertEquals(1.10f, FloatingTabBarMath.capsuleStretch(556f), 1e-3f)
        assertEquals(1.11f, FloatingTabBarMath.capsuleStretch(2000f), 1e-5f)
        assertTrue(FloatingTabBarMath.capsuleSquish(1.11f) in 0.94f..0.96f)
    }

    @Test
    fun computeDragProgress_mapsPillCentersExactlyWithoutDrift() {
        assertEquals(
            0f,
            FloatingTabBarMath.computeDragProgress(wSelected / 2f, wSelected, wUnselected, 2),
            1e-4f,
        )
        assertEquals(
            1f,
            FloatingTabBarMath.computeDragProgress(wUnselected + wSelected / 2f, wSelected, wUnselected, 2),
            1e-4f,
        )
        assertEquals(
            2f,
            FloatingTabBarMath.computeDragProgress(2f * wUnselected + wSelected / 2f, wSelected, wUnselected, 2),
            1e-4f,
        )
        // 超出轨道两端稳定钳位在 [0, 2]
        assertEquals(0f, FloatingTabBarMath.computeDragProgress(-40f, wSelected, wUnselected, 2), 1e-4f)
        assertEquals(2f, FloatingTabBarMath.computeDragProgress(500f, wSelected, wUnselected, 2), 1e-4f)
    }

    @Test
    fun resolveDragTargetIndex_respectsVelocityFlingAndSlowNearestSnap() {
        val threshold = 400f
        // 慢速松手按最近整数吸附
        assertEquals(0, FloatingTabBarMath.resolveDragTargetIndex(0.49f, 50f, threshold, 2))
        assertEquals(1, FloatingTabBarMath.resolveDragTargetIndex(0.51f, -50f, threshold, 2))
        assertEquals(2, FloatingTabBarMath.resolveDragTargetIndex(1.52f, 0f, threshold, 2))

        // 快速向右甩动顺势进一档
        assertEquals(1, FloatingTabBarMath.resolveDragTargetIndex(0.25f, 650f, threshold, 2))
        assertEquals(2, FloatingTabBarMath.resolveDragTargetIndex(1.25f, 650f, threshold, 2))
        // 快速向左甩动顺势退一档
        assertEquals(1, FloatingTabBarMath.resolveDragTargetIndex(1.75f, -650f, threshold, 2))
        assertEquals(0, FloatingTabBarMath.resolveDragTargetIndex(0.75f, -650f, threshold, 2))
    }

    @Test
    fun resolveTapIndex_hitsExactActiveAndIdleSlotBounds() {
        // Tab 1 选中时：Tab 0 = [0, 58], Tab 1 = [58, 172], Tab 2 = [172, 230]
        val exp = floatArrayOf(0f, 1f, 0f)
        assertEquals(0, FloatingTabBarMath.resolveTapIndex(30f, exp, wUnselected, wSelected))
        assertEquals(1, FloatingTabBarMath.resolveTapIndex(60f, exp, wUnselected, wSelected))
        assertEquals(1, FloatingTabBarMath.resolveTapIndex(170f, exp, wUnselected, wSelected))
        assertEquals(2, FloatingTabBarMath.resolveTapIndex(175f, exp, wUnselected, wSelected))
    }
}
