package app.cadence.android.ui.motion

import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ContainerMotionMathTest {

    @Test
    fun `SharedMotionKeys generates unique deterministic keys for repeated courses across slots and screens`() {
        val monMorning = SharedMotionKeys.courseCard("week", courseId = 42L, dayOfWeek = 1, startSection = 1)
        val wedAfternoon = SharedMotionKeys.courseCard("week", courseId = 42L, dayOfWeek = 3, startSection = 6)
        val todayMorning = SharedMotionKeys.courseCard("today", courseId = 42L, dayOfWeek = 1, startSection = 1)
        val monMorningRepeat = SharedMotionKeys.courseCard("week", courseId = 42L, dayOfWeek = 1, startSection = 1)

        assertEquals(monMorning, monMorningRepeat)
        assertNotEquals(monMorning, wedAfternoon)
        assertNotEquals(monMorning, todayMorning)
        assertNotEquals(SharedMotionKeys.settingItem("appearance"), SharedMotionKeys.settingItem("reminder"))
        assertNotEquals(SharedMotionKeys.createAction("week_topbar"), SharedMotionKeys.createAction("week_cell"))
    }

    @Test
    fun `asymmetric crossfade avoids blank white gap while closing and keeps surface opaque`() {
        // Opening: source 0% -> 24% (1 -> 0), target 18% -> 72% (0 -> 1)
        assertEquals(1f, ContainerMotionTokens.computeSourceContentAlpha(0f, isClosing = false), 0.001f)
        assertTrue(ContainerMotionTokens.computeSourceContentAlpha(0.12f, isClosing = false) in 0.45f..0.55f)
        assertEquals(0f, ContainerMotionTokens.computeSourceContentAlpha(0.24f, isClosing = false), 0.001f)

        assertEquals(0f, ContainerMotionTokens.computeTargetContentAlpha(0.18f, isClosing = false), 0.001f)
        assertTrue(ContainerMotionTokens.computeTargetContentAlpha(0.45f, isClosing = false) in 0.45f..0.55f)
        assertEquals(1f, ContainerMotionTokens.computeTargetContentAlpha(0.72f, isClosing = false), 0.001f)

        // Closing: target stays legible down past 0.22f (0.52 -> 0.18), source emerges 0.45 -> 0.15 -> ZERO blank white gap!
        assertTrue(ContainerMotionTokens.computeTargetContentAlpha(0.25f, isClosing = true) > 0.15f)
        assertEquals(0f, ContainerMotionTokens.computeTargetContentAlpha(0.18f, isClosing = true), 0.001f)
        assertEquals(0f, ContainerMotionTokens.computeSourceContentAlpha(0.45f, isClosing = true), 0.001f)
        assertEquals(1f, ContainerMotionTokens.computeSourceContentAlpha(0.15f, isClosing = true), 0.001f)
        for (step in 15..52) {
            val p = step / 100f
            val combined = ContainerMotionTokens.computeTargetContentAlpha(p, isClosing = true) +
                ContainerMotionTokens.computeSourceContentAlpha(p, isClosing = true)
            assertTrue("No mid-flight blank white gap at p=$p (combined=$combined)", combined >= 0.75f)
        }

        // Opaque container surface stays strictly 1f down to 0.02f when anchor is valid
        assertEquals(1f, ContainerMotionTokens.computeContainerSurfaceAlpha(0.50f, hasValidAnchor = true), 0.001f)
        assertEquals(1f, ContainerMotionTokens.computeContainerSurfaceAlpha(0.10f, hasValidAnchor = true), 0.001f)
        assertEquals(1f, ContainerMotionTokens.computeContainerSurfaceAlpha(0.02f, hasValidAnchor = true), 0.001f)
        assertEquals(0.5f, ContainerMotionTokens.computeContainerSurfaceAlpha(0.01f, hasValidAnchor = true), 0.001f)
        assertEquals(0f, ContainerMotionTokens.computeContainerSurfaceAlpha(0f, hasValidAnchor = true), 0.001f)
    }

    @Test
    fun `equal-width FillWidth scaling computes accurate ratio for narrow 7-column course cards`() {
        // 7-column narrow card ~144px wide on 1080px screen
        val narrowRatio = ContainerMotionTokens.computeEqualWidthScale(containerWidthPx = 144f, rootWidthPx = 1080f)
        assertEquals(144f / 1080f, narrowRatio, 0.0005f)
        assertEquals(1f, ContainerMotionTokens.computeEqualWidthScale(1080f, 1080f), 0.0001f)
        assertEquals(0.01f, ContainerMotionTokens.computeEqualWidthScale(0f, 1080f), 0.0001f)
        assertEquals(1f, ContainerMotionTokens.computeEqualWidthScale(144f, 0f), 0.0001f)
    }

    @Test
    fun `flight corner radius arches through full 34dp mid-flight and converges cleanly to physical screen corner`() {
        val screenCorner = 38f
        val start = ContainerMotionTokens.computeFlightCornerRadiusDp(
            progress = 0f,
            sourceCornerDp = 12f,
            screenCornerDp = screenCorner,
        )
        val mid = ContainerMotionTokens.computeFlightCornerRadiusDp(
            progress = 0.5f,
            sourceCornerDp = 12f,
            screenCornerDp = screenCorner,
        )
        val end = ContainerMotionTokens.computeFlightCornerRadiusDp(
            progress = 1f,
            sourceCornerDp = 12f,
            screenCornerDp = screenCorner,
        )

        assertEquals(12f, start, 0.01f)
        assertTrue("Mid-flight corner should stay plump (>= 34dp)", mid >= 34f)
        assertEquals(screenCorner, end, 0.01f)

        // Flat screen (0dp physical corner) still arches to 34dp mid-flight then converges to 0dp
        val flatMid = ContainerMotionTokens.computeFlightCornerRadiusDp(
            progress = 0.5f,
            sourceCornerDp = 10f,
            screenCornerDp = 0f,
        )
        val flatEnd = ContainerMotionTokens.computeFlightCornerRadiusDp(
            progress = 1f,
            sourceCornerDp = 10f,
            screenCornerDp = 0f,
        )
        assertEquals(34f, flatMid, 0.01f)
        assertEquals(0f, flatEnd, 0.01f)
    }

    @Test
    fun `depth blur quantizes cleanly and releases completely at rest`() {
        assertEquals(0f, ContainerMotionTokens.computeDepthBlurDp(0f), 0.001f)
        assertEquals(0f, ContainerMotionTokens.computeDepthBlurDp(0.003f), 0.001f)
        assertEquals(16f, ContainerMotionTokens.computeDepthBlurDp(1f), 0.001f)
        assertEquals(1f, ContainerMotionTokens.computeDepthScale(0f), 0.001f)
        assertEquals(0.95f, ContainerMotionTokens.computeDepthScale(1f), 0.001f)
        assertTrue(
            ContainerMotionTokens.computeDepthScrimAlpha(1f, isDark = true) >
                ContainerMotionTokens.computeDepthScrimAlpha(1f, isDark = false),
        )
    }

    @Test
    fun `2D predictive back shifts opposite to swipe edge and applies damped vertical follow`() {
        val leftSwipe = ContainerMotionTokens.computePredictiveBackRect(
            progress = 0.5f,
            swipeEdge = 0, // EDGE_LEFT -> shifts right
            touchYDeltaPx = 120f,
            rootWidthPx = 1080f,
            rootHeightPx = 2400f,
        )
        val rightSwipe = ContainerMotionTokens.computePredictiveBackRect(
            progress = 0.5f,
            swipeEdge = 1, // EDGE_RIGHT -> shifts left
            touchYDeltaPx = -120f,
            rootWidthPx = 1080f,
            rootHeightPx = 2400f,
        )

        assertTrue(leftSwipe.center.x > 540f)
        assertTrue(leftSwipe.center.y > 1200f)
        assertTrue(rightSwipe.center.x < 540f)
        assertTrue(rightSwipe.center.y < 1200f)
        assertTrue(leftSwipe.width < 1080f && leftSwipe.width >= 1080f * 0.82f)
    }

    @Test
    fun `MotionAnchorRegistry rejects unregistered or offscreen bounds for safe fallback`() {
        val registry = MotionAnchorRegistry()
        val viewport = Size(1080f, 2400f)
        val key = SharedMotionKeys.settingItem("appearance")

        assertNull(registry.resolveValidBounds(key, viewport))

        registry.registerOrUpdate(
            key = key,
            boundsInRoot = Rect(40f, 600f, 1040f, 750f),
            cornerRadiusDp = 16f,
            surfaceColor = Color.White,
            accentColor = Color.Transparent,
            graphicsLayer = null,
        )
        assertNotNull(registry.resolveValidBounds(key, viewport))

        // Offscreen after scrolling or switching tab -> must return null instead of flying offscreen
        registry.registerOrUpdate(
            key = key,
            boundsInRoot = Rect(1200f, 600f, 2200f, 750f),
            cornerRadiusDp = 16f,
            surfaceColor = Color.White,
            accentColor = Color.Transparent,
            graphicsLayer = null,
        )
        assertNull(registry.resolveValidBounds(key, viewport))

        // Deleted / disposed -> must return null
        registry.unregister(key)
        assertNull(registry.resolveValidBounds(key, viewport))

        // Single source of truth hidden key switches atomically with zero stale hidden rows
        var activeKey: String? = SharedMotionKeys.settingItem("schedule_manager")
        registry.bindHiddenKeyProvider { activeKey }
        assertTrue(registry.isHidden(SharedMotionKeys.settingItem("schedule_manager")))
        assertTrue(!registry.isHidden(SharedMotionKeys.settingItem("time_templates")))

        activeKey = SharedMotionKeys.settingItem("time_templates")
        assertTrue(!registry.isHidden(SharedMotionKeys.settingItem("schedule_manager")))
        assertTrue(registry.isHidden(SharedMotionKeys.settingItem("time_templates")))
    }

    @Test
    fun `MotionAnchorRegistry freezes bounds during depth scale and honors dual-layer priority`() {
        val registry = MotionAnchorRegistry()
        val viewport = Size(1080f, 2400f)
        val courseKey = SharedMotionKeys.courseCard("week_13", courseId = 7L, dayOfWeek = 1, startSection = 1)
        val addKey = SharedMotionKeys.createAction("week_topbar_add")
        val stationaryRect = Rect(120f, 300f, 260f, 520f)
        val scaledDepthRect = Rect(145f, 340f, 278f, 549f)

        // Register stationary resting bounds
        registry.registerOrUpdate(courseKey, stationaryRect, 12f, Color.White, Color.Blue, null)
        assertEquals(stationaryRect, registry.resolveValidBounds(courseKey, viewport))

        // Freeze updates during 0.95x depth scale -> shifted bounds must NOT overwrite resting slot
        var frozen = true
        registry.bindFreezeUpdatesProvider { frozen }
        registry.registerOrUpdate(courseKey, scaledDepthRect, 12f, Color.White, Color.Blue, null)
        assertEquals(stationaryRect, registry.resolveValidBounds(courseKey, viewport))

        // Dual-layer hidden priority: Z=2 editor takes precedence, restoring Z=1 detail anchor upon editor dismiss
        var primaryHidden: String? = courseKey
        var editorHidden: String? = addKey
        registry.bindHiddenKeyProvider { editorHidden ?: primaryHidden }
        assertTrue(registry.isHidden(addKey))
        assertTrue(!registry.isHidden(courseKey))

        editorHidden = null
        assertTrue(registry.isHidden(courseKey))

        // Deleting course while frozen still unregisters anchor so closing degrades safely
        registry.unregister(courseKey)
        assertNull(registry.resolveValidBounds(courseKey, viewport))
        frozen = false
    }
}
