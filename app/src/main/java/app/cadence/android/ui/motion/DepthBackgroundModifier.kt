package app.cadence.android.ui.motion

import android.os.Build
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput

private val DepthScrimLight = Color(0xFF0F172A)
private val DepthScrimDark = Color(0xFF000000)

/**
 * 根级母页与悬浮底栏同步景深退场修饰符（120Hz 零重组）：
 * - 全部状态读取严格发生在 `graphicsLayer` 与 `drawWithContent` 绘制阶段；
 * - `progress == 0f` 时完全卸载 `renderEffect`（置为 `null`），确保常态零 GPU 模糊开销；
 * - Android 12+（API 31+）：启用 `0.dp -> 16.dp` 实时高斯模糊 + `1.0f -> 0.95f` 微缩 + 自适应压暗；
 * - Android 11 及以下：自动平滑降级为纯微缩 + 轻度压暗；
 * - 无障碍减弱动态效果：仅保留极轻压暗，不做缩放与模糊。
 */
fun Modifier.depthBackgroundTransition(
    depthProgressProvider: () -> Float,
    isDark: Boolean,
    reducedMotion: Boolean,
): Modifier = this
    .graphicsLayer {
        val p = depthProgressProvider().coerceIn(0f, 1f)
        if (p <= 0.002f || reducedMotion) {
            scaleX = 1f
            scaleY = 1f
            renderEffect = null
        } else {
            val scale = ContainerMotionTokens.computeDepthScale(p)
            scaleX = scale
            scaleY = scale
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val blurDp = ContainerMotionTokens.computeDepthBlurDp(p)
                val blurPx = blurDp * density
                renderEffect = if (blurPx >= 0.5f) {
                    BlurEffect(blurPx, blurPx, TileMode.Clamp)
                } else {
                    null
                }
            } else {
                renderEffect = null
            }
        }
    }
    .drawWithContent {
        drawContent()
        if (reducedMotion) return@drawWithContent
        val p = depthProgressProvider().coerceIn(0f, 1f)
        if (p > 0.002f) {
            val scrimAlpha = ContainerMotionTokens.computeDepthScrimAlpha(p, isDark)
            if (scrimAlpha > 0.001f) {
                drawRect(
                    color = (if (isDark) DepthScrimDark else DepthScrimLight).copy(alpha = scrimAlpha),
                )
            }
        }
    }

/**
 * 底层母页触摸隔离修饰符：
 * - 展开与高位收起阶段彻底拦截底层母页及悬浮底栏的所有触摸事件，杜绝穿透误触；
 * - 收起末段（`progress < 0.35f`）立即放行，允许用户高频连点抢占新卡片或新设置项。
 */
fun Modifier.blockUnderlyingTouches(
    shouldBlockProvider: () -> Boolean,
): Modifier = this.pointerInput(Unit) {
    awaitPointerEventScope {
        while (true) {
            val event = awaitPointerEvent(PointerEventPass.Initial)
            if (shouldBlockProvider()) {
                event.changes.forEach { change ->
                    if (!change.isConsumed) {
                        change.consume()
                    }
                }
            }
        }
    }
}
