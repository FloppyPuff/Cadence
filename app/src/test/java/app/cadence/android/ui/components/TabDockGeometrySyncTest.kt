package app.cadence.android.ui.components

import kotlin.math.abs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TabDockGeometrySyncTest {

    private val unselected = 162f // 54dp @3x
    private val selected = 270f // 90dp @3x
    private val compact = 156f // 52dp @3x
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
                compactPillWidthPx = compact,
            )
            assertEquals("p=$p slot count", count, g.slots.size)
            assertEquals("p=$p total width invariant", expectedTotal, g.totalWidthPx, 0.05f)
            assertEquals(
                "p=$p slot widths sum equals reported total",
                g.totalWidthPx,
                g.slots.sumOf { it.widthPx.toDouble() }.toFloat(),
                0.05f,
            )
            assertTrue(
                "p=$p pill width range ${g.pillWidthPx}",
                g.pillWidthPx >= compact - 0.01f && g.pillWidthPx <= selected + 0.01f,
            )
            assertTrue("p=$p pill left in bounds", g.pillLeftPx >= -0.01f)
            assertTrue("p=$p pill right in bounds", g.pillRightPx <= g.totalWidthPx + 0.01f)
            assertTrue("p=$p pill positive width", g.pillRightPx > g.pillLeftPx)
            assertEquals("p=$p pill center", (g.pillLeftPx + g.pillRightPx) / 2f, g.pillCenterPx, 0.01f)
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
                compactPillWidthPx = compact,
            )
            val slot = g.slots[i]
            assertEquals("rest $i pill width equals selected width", selected, g.pillWidthPx, 0.01f)
            assertEquals("rest $i breath factor zero", 0f, g.breathFactor, 1e-5f)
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
    fun `mid transit pill breathes to compact width centered between adjacent icons`() {
        for (mid in listOf(0.5f, 1.5f)) {
            val g = FloatingTabBarMath.computeGeometry(
                progress = mid,
                count = count,
                unselectedWidthPx = unselected,
                selectedWidthPx = selected,
                compactPillWidthPx = compact,
            )
            assertEquals("mid $mid compact width", compact, g.pillWidthPx, 0.01f)
            assertEquals("mid $mid breath factor", 1f, g.breathFactor, 1e-5f)
            val leftSlot = g.slots[mid.toInt()]
            val rightSlot = g.slots[mid.toInt() + 1]
            assertEquals(0.5f, leftSlot.expandProgress, 1e-5f)
            assertEquals(0.5f, rightSlot.expandProgress, 1e-5f)
            // 胶囊中心严格落在相邻槽位分界线上，左右对称
            val boundary = leftSlot.leftPx + leftSlot.widthPx
            assertEquals("mid $mid pill center", boundary, g.pillCenterPx, 0.05f)
            assertEquals("mid $mid pill left", boundary - compact / 2f, g.pillLeftPx, 0.05f)
            assertEquals("mid $mid pill right", boundary + compact / 2f, g.pillRightPx, 0.05f)
            // 两侧图标真实重叠比例对称且极低（近乎无双擦边）
            val icon0Center = leftSlot.centerPx
            val icon1Center = rightSlot.centerPx
            val o0 = FloatingTabBarMath.iconOverlapRatio(icon0Center, 31.5f, g.pillLeftPx, g.pillRightPx)
            val o1 = FloatingTabBarMath.iconOverlapRatio(icon1Center, 31.5f, g.pillLeftPx, g.pillRightPx)
            assertTrue("mid=$mid overlap0=$o0 overlap1=$o1 should be near zero", o0 <= 0.05f && o1 <= 0.05f)
            assertEquals(o0, o1, 1e-4f)
        }
    }

    @Test
    fun `breath curve is symmetric and c1 continuous at page boundaries`() {
        val q1 = FloatingTabBarMath.computeGeometry(
            progress = 0.25f,
            count = count,
            unselectedWidthPx = unselected,
            selectedWidthPx = selected,
            compactPillWidthPx = compact,
        )
        val q3 = FloatingTabBarMath.computeGeometry(
            progress = 0.75f,
            count = count,
            unselectedWidthPx = unselected,
            selectedWidthPx = selected,
            compactPillWidthPx = compact,
        )
        assertEquals("breath symmetric around 0.5", q1.pillWidthPx, q3.pillWidthPx, 0.01f)
        assertEquals(
            "breath symmetric factor around 0.5",
            q1.breathFactor,
            q3.breathFactor,
            1e-5f,
        )
        assertTrue("quarter width wider than compact", q1.pillWidthPx > compact)
        assertTrue("quarter width narrower than selected", q1.pillWidthPx < selected)
        // 整页附近 C1 连续：接近整页宽度的宽度应平滑回到 selectedWidth
        val nearRest = FloatingTabBarMath.computeGeometry(
            progress = 0.001f,
            count = count,
            unselectedWidthPx = unselected,
            selectedWidthPx = selected,
            compactPillWidthPx = compact,
        )
        assertTrue(
            "near rest width close to selected width: ${nearRest.pillWidthPx}",
            abs(nearRest.pillWidthPx - selected) < 0.5f,
        )
        assertTrue("near rest breath near zero", nearRest.breathFactor < 0.001f)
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
