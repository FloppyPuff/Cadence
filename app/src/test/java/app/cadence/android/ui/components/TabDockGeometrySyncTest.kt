package app.cadence.android.ui.components

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TabDockGeometrySyncTest {

    private val unselected = 162f // 54dp @3x
    private val selected = 270f // 90dp @3x
    private val count = 3

    @Test
    fun `single source geometry keeps total slot width invariant across arbitrary progress`() {
        val expectedTotal = selected + unselected * (count - 1)
        var p = 0f
        while (p <= 2f + 1e-4f) {
            val g = FloatingTabBarMath.computeGeometry(
                progress = p,
                count = count,
                unselectedWidthPx = unselected,
                selectedWidthPx = selected,
            )
            assertEquals("p=$p slot count", count, g.slots.size)
            assertEquals("p=$p total width invariant", expectedTotal, g.totalWidthPx, 0.05f)
            assertEquals(
                "p=$p slot widths sum equals reported total",
                g.totalWidthPx,
                g.slots.sumOf { it.widthPx.toDouble() }.toFloat(),
                0.05f,
            )
            assertEquals("p=$p pill width stays selected width", selected, g.pillWidthPx, 0.01f)
            // 槽位连续无重叠/缝隙
            for (i in 0 until count) {
                val slot = g.slots[i]
                assertTrue("p=$p slot $i width range", slot.widthPx >= unselected - 0.01f && slot.widthPx <= selected + 0.01f)
                if (i > 0) {
                    assertEquals("p=$p slot $i left contiguous", g.slots[i - 1].leftPx + g.slots[i - 1].widthPx, slot.leftPx, 0.05f)
                }
                assertEquals("p=$p slot $i center", slot.leftPx + slot.widthPx / 2f, slot.centerPx, 0.01f)
            }
            p += 0.05f
        }
    }

    @Test
    fun `rest progress pill bounds exactly match selected slot bounds`() {
        for (i in 0 until count) {
            val g = FloatingTabBarMath.computeGeometry(
                progress = i.toFloat(),
                count = count,
                unselectedWidthPx = unselected,
                selectedWidthPx = selected,
            )
            val slot = g.slots[i]
            assertEquals("rest $i pill left", slot.leftPx, g.pillLeftPx, 0.05f)
            assertEquals("rest $i pill right", slot.leftPx + slot.widthPx, g.pillRightPx, 0.05f)
            assertEquals("rest $i pill center", slot.centerPx, g.pillCenterPx, 0.05f)
            assertEquals("rest $i expanded progress", 1f, slot.expandProgress, 1e-5f)
            for (j in 0 until count) {
                if (j != i) {
                    assertEquals("rest $i other $j collapsed", 0f, g.slots[j].expandProgress, 1e-5f)
                }
            }
        }
    }

    @Test
    fun `mid transit pill remains centered on the shared slot boundary`() {
        val g = FloatingTabBarMath.computeGeometry(
            progress = 0.5f,
            count = count,
            unselectedWidthPx = unselected,
            selectedWidthPx = selected,
        )
        assertEquals(0.5f, g.slots[0].expandProgress, 1e-5f)
        assertEquals(0.5f, g.slots[1].expandProgress, 1e-5f)
        assertEquals(0f, g.slots[2].expandProgress, 1e-5f)
        // 0.5 进度时胶囊中心应落在槽位 0/1 的分界线上
        assertEquals(g.slots[0].leftPx + g.slots[0].widthPx, g.pillCenterPx, 0.05f)
        // 两侧图标真实重叠比例对称且高于 0.5，确保深色胶囊上图文反色可读
        val icon0Center = g.slots[0].centerPx
        val icon1Center = g.slots[1].centerPx
        val o0 = FloatingTabBarMath.iconOverlapRatio(icon0Center, 31.5f, g.pillLeftPx, g.pillRightPx)
        val o1 = FloatingTabBarMath.iconOverlapRatio(icon1Center, 31.5f, g.pillLeftPx, g.pillRightPx)
        assertTrue("overlap0=$o0 overlap1=$o1", o0 > 0.5f && o1 > 0.5f)
        assertEquals(o0, o1, 1e-4f)
    }

    @Test
    fun `icon overlap ratio boundary values are clamped`() {
        assertEquals(0f, FloatingTabBarMath.iconOverlapRatio(0f, 10f, 20f, 40f), 0f)
        assertEquals(1f, FloatingTabBarMath.iconOverlapRatio(30f, 10f, 20f, 40f), 0f)
        assertEquals(0.5f, FloatingTabBarMath.iconOverlapRatio(10f, 10f, 10f, 30f), 1e-5f)
        assertEquals(1f, FloatingTabBarMath.iconOverlapRatio(20f, 10f, 0f, 40f), 0f)
        assertEquals(0f, FloatingTabBarMath.iconOverlapRatio(10f, 10f, 20f, 20f), 0f)
        assertEquals(0f, FloatingTabBarMath.iconOverlapRatio(10f, 0f, 0f, 20f), 0f)
        assertEquals(0f, FloatingTabBarMath.iconOverlapRatio(30f, 10f, 20f, 0f), 0f)
    }

    @Test
    fun `label reveal progress uses second half expand curve`() {
        assertEquals(0f, FloatingTabBarMath.labelRevealProgress(-1f), 0f)
        assertEquals(0f, FloatingTabBarMath.labelRevealProgress(0f), 0f)
        assertEquals(0f, FloatingTabBarMath.labelRevealProgress(0.55f), 1e-6f)
        assertEquals(0.5f, FloatingTabBarMath.labelRevealProgress(0.775f), 1e-4f)
        assertEquals(1f, FloatingTabBarMath.labelRevealProgress(1f), 1e-6f)
        assertEquals(1f, FloatingTabBarMath.labelRevealProgress(2f), 1e-6f)
    }
}
