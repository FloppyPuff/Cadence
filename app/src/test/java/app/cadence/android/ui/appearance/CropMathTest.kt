package app.cadence.android.ui.appearance

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CropMathTest {

    @Test
    fun `identity fit centered crop maps exactly to full bitmap`() {
        val rect = CropMath.mapViewportCropToBitmapRect(
            bitmapWidth = 1000,
            bitmapHeight = 2000,
            viewportWidth = 500f,
            viewportHeight = 1000f,
            userScale = 1f,
            panX = 0f,
            panY = 0f,
            cropLeft = 0f,
            cropTop = 0f,
            cropRight = 500f,
            cropBottom = 1000f,
        )
        assertEquals(IntCropRect(0, 0, 1000, 2000), rect)
    }

    @Test
    fun `center half crop at 2x zoom maps to inner quarter of bitmap`() {
        val rect = CropMath.mapViewportCropToBitmapRect(
            bitmapWidth = 1000,
            bitmapHeight = 1000,
            viewportWidth = 500f,
            viewportHeight = 500f,
            userScale = 2f,
            panX = 0f,
            panY = 0f,
            cropLeft = 125f,
            cropTop = 125f,
            cropRight = 375f,
            cropBottom = 375f,
        )
        assertEquals(IntCropRect(375, 375, 250, 250), rect)
    }

    @Test
    fun `minCoverScale scales landscape photo to fully fill tall portrait crop frame`() {
        // Landscape photo 1600x900 inside 400x800 viewport with 300x600 portrait crop box
        // fitScale = 400/1600 = 0.25 -> baseW = 400, baseH = 225
        // To cover height 600, need 600 / 225 = 2.6667x
        val minScale = CropMath.computeMinCoverScale(
            bitmapWidth = 1600,
            bitmapHeight = 900,
            viewportWidth = 400f,
            viewportHeight = 800f,
            cropWidth = 300f,
            cropHeight = 600f,
        )
        assertEquals(600f / 225f, minScale, 0.001f)

        val bounds = CropMath.computePanBounds(
            bitmapWidth = 1600,
            bitmapHeight = 900,
            viewportWidth = 400f,
            viewportHeight = 800f,
            userScale = minScale,
            cropLeft = 50f,
            cropTop = 100f,
            cropRight = 350f,
            cropBottom = 700f,
        )
        // Vertically exact fit -> minY == maxY == 0; horizontally plenty of room to pan!
        assertEquals(0f, bounds.minY, 0.5f)
        assertEquals(0f, bounds.maxY, 0.5f)
        assertTrue(bounds.maxX > 300f)
        assertTrue(bounds.minX < -300f)
    }
}
