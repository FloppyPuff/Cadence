package app.cadence.android.ui.components

import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.hypot
import kotlin.math.sqrt
import kotlin.math.tanh

/**
 * 果冻形变面积守恒模式：
 * - [CIRCULAR]：圆形/小型图标按钮，严格面积守恒 `scalePerp = 1 / scaleAlong`；
 * - [TEXT_CAPSULE]：含文字的胶囊/宽按钮，温和收缩 `scalePerp = 1 / sqrt(scaleAlong)` 防止文字压扁。
 */
enum class JellyAreaMode {
    CIRCULAR,
    TEXT_CAPSULE,
}

data class JellyStretchTransform(
    val dx: Float,
    val dy: Float,
    val angleDegrees: Float,
    val scaleAlong: Float,
    val scalePerp: Float,
    val tension: Float,
)

/**
 * 液态果冻物理微交互纯数学引擎（零 Android 依赖，可独立单测）。
 */
object JellyPhysics {

    /**
     * 非线性阻尼磁吸位移：`visualOffset = maxOffset * tanh(rawOffset / dampingFactor)`。
     * 保证任意大拖拽距离下输出严格收敛于 `(-maxOffset, +maxOffset)`，无硬截断卡顿。
     */
    fun rubberBand(
        rawPx: Float,
        maxOffsetPx: Float,
        dampingFactorPx: Float,
    ): Float {
        if (maxOffsetPx <= 0f || dampingFactorPx <= 0f || rawPx == 0f) return 0f
        return (maxOffsetPx * tanh((rawPx / dampingFactorPx).toDouble())).toFloat()
    }

    /**
     * 基于实时阻尼位移向量 `(dx, dy)` 计算 360° 任意角度果冻拉伸矩阵参数。
     */
    fun computeDirectionalStretch(
        dx: Float,
        dy: Float,
        maxOffsetPx: Float,
        maxStretch: Float,
        areaMode: JellyAreaMode,
    ): JellyStretchTransform {
        val distance = hypot(dx.toDouble(), dy.toDouble()).toFloat()
        if (distance < 0.001f || maxOffsetPx <= 0f || maxStretch <= 0f) {
            return JellyStretchTransform(
                dx = dx,
                dy = dy,
                angleDegrees = 0f,
                scaleAlong = 1f,
                scalePerp = 1f,
                tension = 0f,
            )
        }
        val tension = (distance / maxOffsetPx).coerceIn(0f, 1f)
        val scaleAlong = 1f + maxStretch * tension
        val scalePerp = when (areaMode) {
            JellyAreaMode.CIRCULAR -> 1f / scaleAlong
            JellyAreaMode.TEXT_CAPSULE -> 1f / sqrt(scaleAlong.toDouble()).toFloat()
        }
        val angleDeg = Math.toDegrees(atan2(dy.toDouble(), dx.toDouble())).toFloat()
        return JellyStretchTransform(
            dx = dx,
            dy = dy,
            angleDegrees = angleDeg,
            scaleAlong = scaleAlong,
            scalePerp = scalePerp,
            tension = tension,
        )
    }

    /**
     * 松手点击热区判定：允许外扩 [slopPx]（默认 `24.dp`）缓冲边界，超出仅回弹不触发点击。
     */
    fun isWithinHitSlop(
        x: Float,
        y: Float,
        width: Float,
        height: Float,
        slopPx: Float,
    ): Boolean {
        val margin = slopPx.coerceAtLeast(0f)
        return x >= -margin && x <= width + margin && y >= -margin && y <= height + margin
    }

    /**
     * 底部悬浮导航栏速度驱动液态胶囊拉伸：
     * 随归一化速度 `velocityNormalized ∈ [0, 1]` 水平拉长至 `1 + maxStretchX`、纵向微压至 `1 - maxCompressY`。
     */
    fun computeTabVelocityStretch(
        velocityNormalized: Float,
        maxStretchX: Float = 0.18f,
        maxCompressY: Float = 0.10f,
    ): Pair<Float, Float> {
        val intensity = abs(velocityNormalized).coerceIn(0f, 1f)
        val scaleX = 1f + maxStretchX * intensity
        val scaleY = 1f - maxCompressY * intensity
        return scaleX to scaleY
    }
}
