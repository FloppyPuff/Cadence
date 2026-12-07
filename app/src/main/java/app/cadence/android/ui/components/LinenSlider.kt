package app.cadence.android.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.changedToUpIgnoreConsumed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.cadence.android.ui.haptics.LocalLinenHaptics
import app.cadence.android.ui.theme.DisplayFontFamily
import app.cadence.android.ui.theme.LinenCobaltTypography
import app.cadence.android.ui.theme.LocalLinenColors
import kotlin.math.roundToInt

/**
 * Linen Cobalt 极简胶囊轨道滑块（无系统 Material 冗余光晕）。
 * 拖拽跨越整数刻度（或 [hapticBucketCount] 分桶）时触发一次 `TICK` 触感。
 */
@Composable
fun LinenSliderRow(
    label: String,
    valueText: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
    onValueChangeFinished: (() -> Unit)? = null,
    hapticBucketCount: Int = 20,
) {
    val colors = LocalLinenColors.current
    val haptics = LocalLinenHaptics.current
    val currentOnValueChange by rememberUpdatedState(onValueChange)
    val currentOnFinished by rememberUpdatedState(onValueChangeFinished)
    val span = (valueRange.endInclusive - valueRange.start).coerceAtLeast(0.0001f)
    val fraction = ((value - valueRange.start) / span).coerceIn(0f, 1f)
    var lastBucket by remember { mutableIntStateOf((fraction * hapticBucketCount).roundToInt()) }

    val trackBg = colors.well
    val activeTrack = colors.cobaltFill
    val thumbFill = if (colors.isDark) Color(0xFFF5F7FA) else Color.White
    val thumbRim = if (colors.isDark) colors.cobaltFill else colors.cobaltFill.copy(alpha = 0.72f)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 11.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = label,
                color = colors.ink,
                style = LinenCobaltTypography.rowLabel,
                modifier = Modifier.weight(1f),
            )
            Text(
                text = valueText,
                color = colors.cobalt,
                fontFamily = DisplayFontFamily,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                style = LinenCobaltTypography.countPill,
            )
        }

        Spacer(Modifier.height(6.dp))

        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(30.dp)
                .pointerInput(valueRange, hapticBucketCount) {
                    val thumbRadiusPx = 9.5.dp.toPx()
                    val edgeInsetPx = thumbRadiusPx + 1.5.dp.toPx()

                    fun updateForX(x: Float) {
                        val usableWidth = (size.width - edgeInsetPx * 2f).coerceAtLeast(1f)
                        val newFraction = ((x - edgeInsetPx) / usableWidth).coerceIn(0f, 1f)
                        val bucket = (newFraction * hapticBucketCount).roundToInt()
                        if (bucket != lastBucket) {
                            lastBucket = bucket
                            haptics.tick()
                        }
                        currentOnValueChange(valueRange.start + newFraction * span)
                    }

                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        down.consume()
                        updateForX(down.position.x)

                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == down.id } ?: break
                            if (change.changedToUpIgnoreConsumed() || !change.pressed) {
                                currentOnFinished?.invoke()
                                break
                            }
                            change.consume()
                            updateForX(change.position.x)
                        }
                    }
                },
        ) {
            val thumbRadius = 9.5.dp.toPx()
            val edgeInset = thumbRadius + 1.5.dp.toPx()
            val trackHeight = 6.dp.toPx()
            // 轨道两端留出精确滑块半径 + 投影余量，确保 0% 与 100% 严格对齐卡片内容左右基准线
            val trackLeft = edgeInset
            val trackRight = (size.width - edgeInset).coerceAtLeast(trackLeft)
            val trackWidth = (trackRight - trackLeft).coerceAtLeast(0f)
            val centerY = size.height / 2f
            val trackTop = centerY - trackHeight / 2f
            val corner = CornerRadius(trackHeight / 2f, trackHeight / 2f)

            // 底轨
            drawRoundRect(
                color = trackBg,
                topLeft = Offset(trackLeft, trackTop),
                size = Size(trackWidth, trackHeight),
                cornerRadius = corner,
            )

            // 激活轨
            val thumbCenterX = (trackLeft + trackWidth * fraction).coerceIn(trackLeft, trackRight)
            val activeWidth = (thumbCenterX - trackLeft).coerceAtLeast(0f)
            if (activeWidth > 0.5f) {
                drawRoundRect(
                    color = activeTrack,
                    topLeft = Offset(trackLeft, trackTop),
                    size = Size(activeWidth, trackHeight),
                    cornerRadius = corner,
                )
            }

            // 极简微立体圆滑块（轻偏移柔影，无系统光晕且不越界）
            drawCircle(
                color = colors.switchThumbShadowColor.copy(alpha = colors.switchThumbShadowAlpha * 0.45f),
                radius = thumbRadius + 0.5.dp.toPx(),
                center = Offset(thumbCenterX, centerY + 1.2.dp.toPx()),
            )
            drawCircle(
                color = thumbFill,
                radius = thumbRadius,
                center = Offset(thumbCenterX, centerY),
            )
            drawCircle(
                color = thumbRim,
                radius = thumbRadius - 1.dp.toPx(),
                center = Offset(thumbCenterX, centerY),
                style = Stroke(width = 1.75.dp.toPx()),
            )
        }
    }
}
