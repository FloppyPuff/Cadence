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
    fun `MotionSpeedPreset maps all four tiers to expected physics stiffness and OFF degradation`() {
        val elegant = ContainerMotionTokens.profileFor(MotionSpeedPreset.ELEGANT)
        val smooth = ContainerMotionTokens.profileFor(MotionSpeedPreset.SMOOTH)
        val snappy = ContainerMotionTokens.profileFor(MotionSpeedPreset.SNAPPY)
        val off = ContainerMotionTokens.profileFor(MotionSpeedPreset.OFF)

        assertEquals(175f, elegant.boundsSpring.stiffness, 0.01f)
        assertEquals(0.85f, elegant.boundsSpring.dampingRatio, 0.001f)
        assertEquals(260f, smooth.boundsSpring.stiffness, 0.01f)
        assertEquals(0.86f, smooth.boundsSpring.dampingRatio, 0.001f)
        assertEquals(400f, snappy.boundsSpring.stiffness, 0.01f)
        assertEquals(0.88f, snappy.boundsSpring.dampingRatio, 0.001f)

        // Stiffness strictly increases from ELEGANT -> SMOOTH -> SNAPPY (including tab bar spring)
        assertTrue(elegant.boundsSpring.stiffness < smooth.boundsSpring.stiffness)
        assertTrue(smooth.boundsSpring.stiffness < snappy.boundsSpring.stiffness)
        assertTrue(elegant.tabExpandSpring.stiffness < smooth.tabExpandSpring.stiffness)
        assertTrue(smooth.tabExpandSpring.stiffness < snappy.tabExpandSpring.stiffness)

        // Default BoundsSpring matches new default SMOOTH tier
        assertEquals(smooth.boundsSpring.stiffness, ContainerMotionTokens.BoundsSpring.stiffness, 0.01f)

        // OFF disables container transform and depth blur and falls back to 120ms lightweight fade
        assertTrue(elegant.isContainerTransformEnabled && elegant.isDepthBlurEnabled)
        assertTrue(smooth.isContainerTransformEnabled && smooth.isDepthBlurEnabled)
        assertTrue(snappy.isContainerTransformEnabled && snappy.isDepthBlurEnabled)
        assertTrue(!off.isContainerTransformEnabled)
        assertTrue(!off.isDepthBlurEnabled)
        assertEquals(120, off.fadeDurationMs)
    }

    @Test
    fun `staggered crossfade eliminates dual-title ghosting while keeping surface opaque down to 0_06f`() {
        // Opening: source fades out rapidly 0.00 -> 0.16, target fades in 0.14 -> 0.36
        assertEquals(1f, ContainerMotionTokens.computeSourceContentAlpha(0f, isClosing = false), 0.001f)
        assertEquals(0.5f, ContainerMotionTokens.computeSourceContentAlpha(0.08f, isClosing = false), 0.001f)
        assertEquals(0f, ContainerMotionTokens.computeSourceContentAlpha(0.16f, isClosing = false), 0.001f)

        assertEquals(0f, ContainerMotionTokens.computeTargetContentAlpha(0.14f, isClosing = false), 0.001f)
        assertTrue(ContainerMotionTokens.computeTargetContentAlpha(0.25f, isClosing = false) in 0.45f..0.55f)
        assertEquals(1f, ContainerMotionTokens.computeTargetContentAlpha(0.36f, isClosing = false), 0.001f)
        // Main flight (0.36..1.00) has pure target content with zero source overlay
        assertEquals(0f, ContainerMotionTokens.computeSourceContentAlpha(0.36f, isClosing = false), 0.001f)
        assertEquals(1f, ContainerMotionTokens.computeTargetContentAlpha(0.50f, isClosing = false), 0.001f)

        // Closing: target stays 100% clear from 1.00 -> 0.30, fades out 0.30 -> 0.16; source emerges 0.18 -> 0.04
        assertEquals(1f, ContainerMotionTokens.computeTargetContentAlpha(0.50f, isClosing = true), 0.001f)
        assertEquals(1f, ContainerMotionTokens.computeTargetContentAlpha(0.30f, isClosing = true), 0.001f)
        assertEquals(0f, ContainerMotionTokens.computeTargetContentAlpha(0.16f, isClosing = true), 0.001f)

        assertEquals(0f, ContainerMotionTokens.computeSourceContentAlpha(0.30f, isClosing = true), 0.001f)
        assertEquals(0f, ContainerMotionTokens.computeSourceContentAlpha(0.18f, isClosing = true), 0.001f)
        assertEquals(1f, ContainerMotionTokens.computeSourceContentAlpha(0.04f, isClosing = true), 0.001f)

        // Zero simultaneous medium-opacity overlap outside the tiny 0.16..0.18 handoff window
        for (step in 20..95) {
            val p = step / 100f
            val srcOpen = ContainerMotionTokens.computeSourceContentAlpha(p, isClosing = false)
            val srcClose = ContainerMotionTokens.computeSourceContentAlpha(p, isClosing = true)
            assertEquals("No source ghosting at p=$p when opening", 0f, srcOpen, 0.001f)
            assertEquals("No source ghosting at p=$p when closing", 0f, srcClose, 0.001f)
        }

        // Opaque container surface stays strictly 1f for all progress >= 0.06f when anchor is valid
        assertEquals(1f, ContainerMotionTokens.computeContainerSurfaceAlpha(0.50f, hasValidAnchor = true), 0.001f)
        assertEquals(1f, ContainerMotionTokens.computeContainerSurfaceAlpha(0.06f, hasValidAnchor = true), 0.001f)
        assertEquals(0.5f, ContainerMotionTokens.computeContainerSurfaceAlpha(0.03f, hasValidAnchor = true), 0.001f)
        assertEquals(0f, ContainerMotionTokens.computeContainerSurfaceAlpha(0f, hasValidAnchor = true), 0.001f)
    }

    @Test
    fun `source snapshot scale never exceeds 1_0x for narrow 7-column course cards`() {
        // 7-column narrow card (144px wide) inside wide mid-flight container (420px / 1080px): MUST stay clamped at 1.0x!
        assertEquals(1f, ContainerMotionTokens.computeSourceSnapshotScale(containerWidthPx = 420f, sourceWidthPx = 144f), 0.0001f)
        assertEquals(1f, ContainerMotionTokens.computeSourceSnapshotScale(containerWidthPx = 1080f, sourceWidthPx = 144f), 0.0001f)
        assertEquals(1f, ContainerMotionTokens.computeSourceSnapshotScale(containerWidthPx = 144f, sourceWidthPx = 144f), 0.0001f)
        // Only scales down if container is somehow narrower than source
        assertEquals(0.5f, ContainerMotionTokens.computeSourceSnapshotScale(containerWidthPx = 72f, sourceWidthPx = 144f), 0.0001f)
        assertEquals(0.01f, ContainerMotionTokens.computeSourceSnapshotScale(containerWidthPx = 0f, sourceWidthPx = 144f), 0.0001f)
    }

    @Test
    fun `bottom-occluded course cards clip cleanly above floating tab bar and freeze bar top during depth scale`() {
        val registry = MotionAnchorRegistry()
        val viewport = Size(1080f, 2400f)
        val gridViewport = Rect(0f, 260f, 1080f, 2320f)
        val floatingBarTopPx = 2120f
        val bottomCourseKey = SharedMotionKeys.courseCard("week_13", courseId = 99L, dayOfWeek = 5, startSection = 8)

        // Register stationary bottom floating bar top
        registry.updateBottomOccludingTopPx(floatingBarTopPx)

        // Course card spans y=1900..2260 (partially behind the floating tab bar at y=2120)
        registry.registerOrUpdate(
            key = bottomCourseKey,
            boundsInRoot = Rect(740f, 1900f, 890f, 2260f),
            cornerRadiusDp = 12f,
            surfaceColor = Color.White,
            accentColor = Color.Blue,
            graphicsLayer = null,
            viewportClipRect = gridViewport,
            respectBottomOccludingBar = true,
        )

        val clipped = registry.resolveValidBounds(bottomCourseKey, viewport)
        assertNotNull(clipped)
        assertEquals(1900f, clipped!!.top, 0.01f)
        assertEquals(floatingBarTopPx, clipped.bottom, 0.01f)

        // During depth scale freeze, shifted floating bar top (e.g. 2060f) MUST NOT overwrite stationary top
        registry.bindFreezeUpdatesProvider { true }
        registry.updateBottomOccludingTopPx(2060f)
        assertEquals(floatingBarTopPx, registry.getBottomOccludingTopPx()!!, 0.01f)
        assertEquals(floatingBarTopPx, registry.resolveValidBounds(bottomCourseKey, viewport)!!.bottom, 0.01f)

        // Card completely hidden below floating bar -> returns null for safe shrink-fade fallback
        registry.bindFreezeUpdatesProvider { false }
        registry.registerOrUpdate(
            key = bottomCourseKey,
            boundsInRoot = Rect(740f, 2115f, 890f, 2340f),
            cornerRadiusDp = 12f,
            surfaceColor = Color.White,
            accentColor = Color.Blue,
            graphicsLayer = null,
            viewportClipRect = gridViewport,
            respectBottomOccludingBar = true,
        )
        assertNull(registry.resolveValidBounds(bottomCourseKey, viewport))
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
