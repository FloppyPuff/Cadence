package app.cadence.android.ui.appearance

import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

data class IntCropRect(
    val left: Int,
    val top: Int,
    val width: Int,
    val height: Int,
)

data class PanBounds(
    val minX: Float,
    val maxX: Float,
    val minY: Float,
    val maxY: Float,
)

/**
 * 壁纸级裁切坐标与边界约束数学工具。
 * 假定底图先按 Fit 居中铺满视口，再以视口中心为枢轴执行 [userScale] 缩放与 ([panX], [panY]) 平移。
 */
object CropMath {

    /**
     * 计算使图片完整覆盖裁切框（不露黑边）所需的最小 [userScale]。
     */
    fun computeMinCoverScale(
        bitmapWidth: Int,
        bitmapHeight: Int,
        viewportWidth: Float,
        viewportHeight: Float,
        cropWidth: Float,
        cropHeight: Float,
    ): Float {
        if (bitmapWidth <= 0 || bitmapHeight <= 0 || viewportWidth <= 1f || viewportHeight <= 1f) {
            return 1f
        }
        val fitScale = min(viewportWidth / bitmapWidth.toFloat(), viewportHeight / bitmapHeight.toFloat())
        val baseW = (bitmapWidth * fitScale).coerceAtLeast(1f)
        val baseH = (bitmapHeight * fitScale).coerceAtLeast(1f)
        return max(cropWidth / baseW, cropHeight / baseH).coerceAtLeast(1f)
    }

    /**
     * 计算当前缩放下保证图片完全覆盖裁切框的合法平移区间 [PanBounds]。
     */
    fun computePanBounds(
        bitmapWidth: Int,
        bitmapHeight: Int,
        viewportWidth: Float,
        viewportHeight: Float,
        userScale: Float,
        cropLeft: Float,
        cropTop: Float,
        cropRight: Float,
        cropBottom: Float,
    ): PanBounds {
        if (bitmapWidth <= 0 || bitmapHeight <= 0 || viewportWidth <= 1f || viewportHeight <= 1f) {
            return PanBounds(0f, 0f, 0f, 0f)
        }
        val fitScale = min(viewportWidth / bitmapWidth.toFloat(), viewportHeight / bitmapHeight.toFloat())
        val totalScale = fitScale * userScale.coerceAtLeast(0.1f)
        val renderedW = bitmapWidth * totalScale
        val renderedH = bitmapHeight * totalScale

        val baseLeft = (viewportWidth - renderedW) / 2f
        val baseTop = (viewportHeight - renderedH) / 2f

        // 约束：baseLeft + panX <= cropLeft  且  baseLeft + renderedW + panX >= cropRight
        val maxPanX = cropLeft - baseLeft
        val minPanX = cropRight - (baseLeft + renderedW)
        val maxPanY = cropTop - baseTop
        val minPanY = cropBottom - (baseTop + renderedH)

        return PanBounds(
            minX = min(minPanX, maxPanX),
            maxX = max(minPanX, maxPanX),
            minY = min(minPanY, maxPanY),
            maxY = max(minPanY, maxPanY),
        )
    }

    fun mapViewportCropToBitmapRect(
        bitmapWidth: Int,
        bitmapHeight: Int,
        viewportWidth: Float,
        viewportHeight: Float,
        userScale: Float,
        panX: Float,
        panY: Float,
        cropLeft: Float,
        cropTop: Float,
        cropRight: Float,
        cropBottom: Float,
    ): IntCropRect {
        if (bitmapWidth <= 1 || bitmapHeight <= 1 || viewportWidth <= 1f || viewportHeight <= 1f) {
            return IntCropRect(0, 0, bitmapWidth.coerceAtLeast(1), bitmapHeight.coerceAtLeast(1))
        }
        val fitScale = min(viewportWidth / bitmapWidth.toFloat(), viewportHeight / bitmapHeight.toFloat())
        val totalScale = (fitScale * userScale.coerceAtLeast(0.1f)).coerceAtLeast(0.0001f)

        val renderedWidth = bitmapWidth * totalScale
        val renderedHeight = bitmapHeight * totalScale

        val imgLeft = (viewportWidth - renderedWidth) / 2f + panX
        val imgTop = (viewportHeight - renderedHeight) / 2f + panY

        val srcLeftF = ((cropLeft - imgLeft) / totalScale).coerceIn(0f, (bitmapWidth - 1).toFloat())
        val srcTopF = ((cropTop - imgTop) / totalScale).coerceIn(0f, (bitmapHeight - 1).toFloat())
        val srcRightF = ((cropRight - imgLeft) / totalScale).coerceIn(srcLeftF + 1f, bitmapWidth.toFloat())
        val srcBottomF = ((cropBottom - imgTop) / totalScale).coerceIn(srcTopF + 1f, bitmapHeight.toFloat())

        val left = srcLeftF.roundToInt().coerceIn(0, bitmapWidth - 1)
        val top = srcTopF.roundToInt().coerceIn(0, bitmapHeight - 1)
        val right = srcRightF.roundToInt().coerceIn(left + 1, bitmapWidth)
        val bottom = srcBottomF.roundToInt().coerceIn(top + 1, bitmapHeight)

        return IntCropRect(
            left = left,
            top = top,
            width = (right - left).coerceAtLeast(1),
            height = (bottom - top).coerceAtLeast(1),
        )
    }
}
