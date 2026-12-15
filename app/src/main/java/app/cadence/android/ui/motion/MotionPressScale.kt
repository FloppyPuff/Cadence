package app.cadence.android.ui.motion

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.changedToUpIgnoreConsumed
import androidx.compose.ui.input.pointer.pointerInput
import app.cadence.android.ui.theme.CadenceMotion

/**
 * 源控件按压蓄力微缩：
 * - 按下走 [CadenceMotion.interactivePressDown]（高刚度且慢速档钳制 <= 1.06x 防发粘），
 *   松手走 [CadenceMotion.interactiveRelease]（完整跟随四档速度倍率）；
 * - 只改绘制期 graphicsLayer，不参与 layout / motionAnchor 的 Rect 采样；
 * - OFF / 系统移除动画直通 1f。
 *
 * 挂载顺序必须为 `Modifier.motionAnchor(...).motionPressScale()`：
 * motionAnchor 在外层，先采集未缩放的真实槽位 Rect；pressScale 在内层，仅缩放绘制内容。
 */
fun Modifier.motionPressScale(
    pressedScale: Float = 0.965f,
    interactionSource: InteractionSource? = null,
): Modifier = composed {
    val speed = rememberEffectiveMotionSpeed()
    if (!CadenceMotion.isMotionEnabled(speed)) {
        return@composed this
    }

    val source: InteractionSource = interactionSource ?: remember { MutableInteractionSource() }
    val pressDownSpring = remember(speed) { CadenceMotion.interactivePressDown(speed) }
    val releaseSpring = remember(speed) { CadenceMotion.interactiveRelease(speed) }
    val scale = remember { Animatable(1f) }
    val isPressed by source.collectIsPressedAsState()

    LaunchedEffect(isPressed, pressDownSpring, releaseSpring) {
        scale.animateTo(
            targetValue = if (isPressed) pressedScale else 1f,
            animationSpec = if (isPressed) pressDownSpring else releaseSpring,
        )
    }

    val inputModifier = if (interactionSource == null) {
        Modifier.pointerInput(source) {
            val mutableSource = source as MutableInteractionSource
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false)
                val press = PressInteraction.Press(down.position)
                mutableSource.tryEmit(press)
                var released = false
                try {
                    while (true) {
                        val event = awaitPointerEvent(PointerEventPass.Final)
                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                        if (change.changedToUpIgnoreConsumed()) {
                            mutableSource.tryEmit(PressInteraction.Release(press))
                            released = true
                            break
                        }
                        if (!change.pressed) {
                            mutableSource.tryEmit(PressInteraction.Cancel(press))
                            released = true
                            break
                        }
                    }
                } finally {
                    if (!released) {
                        mutableSource.tryEmit(PressInteraction.Cancel(press))
                    }
                }
            }
        }
    } else {
        Modifier
    }

    this
        .then(inputModifier)
        .graphicsLayer {
            val value = scale.value
            scaleX = value
            scaleY = value
        }
}
