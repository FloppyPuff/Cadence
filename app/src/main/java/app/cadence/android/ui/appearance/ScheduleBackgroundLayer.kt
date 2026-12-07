package app.cadence.android.ui.appearance

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import kotlin.math.roundToInt

/**
 * 独立于滑动容器之外的静态背景图与暗色遮罩层。
 *
 * 120Hz 性能保障：
 * - 位图模糊在后台仅按整数模糊档位计算一次并静态缓存；
 * - 翻周或滚动时仅执行普通单张纹理贴图 + 纯色遮罩，零每帧实时模糊 FBO。
 */
@Composable
fun ScheduleBackgroundLayer(
    backgroundPath: String?,
    blurRadius: Float,
    dimAlpha: Float,
    modifier: Modifier = Modifier,
) {
    val quantizedBlur = blurRadius.roundToInt().coerceIn(0, 25)
    var cachedBitmap by remember(backgroundPath) { mutableStateOf<ImageBitmap?>(null) }

    LaunchedEffect(backgroundPath, quantizedBlur) {
        if (backgroundPath.isNullOrBlank()) {
            cachedBitmap = null
        } else {
            val loaded = ScheduleBackgroundStore.loadStaticBackground(
                path = backgroundPath,
                blurRadius = quantizedBlur.toFloat(),
            )
            if (loaded != null) {
                cachedBitmap = loaded
            }
        }
    }

    val bitmap = cachedBitmap ?: return
    val clampedDim = dimAlpha.coerceIn(0f, 0.8f)

    Box(modifier = modifier) {
        Image(
            bitmap = bitmap,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            filterQuality = FilterQuality.Medium,
            modifier = Modifier.fillMaxSize(),
        )
        if (clampedDim > 0.005f) {
            Spacer(
                modifier = Modifier
                    .fillMaxSize()
                    .drawBehind { drawRect(Color.Black.copy(alpha = clampedDim)) },
            )
        }
    }
}
