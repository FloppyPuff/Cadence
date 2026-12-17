package app.cadence.android.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.cadence.android.ui.theme.LocalLinenColors
import app.cadence.android.ui.theme.shadowCompatibleShape

/**
 * Linen Cobalt 冷雾磨砂玻璃面板（仅用于长按菜单等瞬态浮层）：
 * - 浅色模式：冷白半透明渐变 + 明亮顶部柔光描边 + 冷调弥散投影；
 * - 深色模式：冷夜幕炭半透明渐变 + 极细冰白描边 + 深色投影；
 * - 透出下层一次性静态模糊截图，菜单文字保持高对比可读。
 */
@Composable
fun Modifier.linenGlassSurface(
    shape: Shape,
    elevation: Dp = 22.dp,
): Modifier {
    val colors = LocalLinenColors.current
    val isDark = colors.isDark
    val fillAlpha = if (isDark) 0.84f else 0.86f
    val topColor = if (isDark) Color(0xFF2A2A38) else Color(0xFFFDFDFF)
    val bottomColor = if (isDark) Color(0xFF1B1B26) else Color(0xFFF0F3FA)
    val fillBrush = Brush.verticalGradient(
        listOf(
            topColor.copy(alpha = fillAlpha),
            bottomColor.copy(alpha = fillAlpha),
        ),
    )
    val rimBrush = if (isDark) {
        Brush.verticalGradient(
            listOf(
                Color.White.copy(alpha = 0.24f),
                Color.White.copy(alpha = 0.05f),
            ),
        )
    } else {
        Brush.verticalGradient(
            listOf(
                Color.White.copy(alpha = 0.95f),
                Color.White.copy(alpha = 0.38f),
            ),
        )
    }
    val ambient = if (isDark) {
        Color.Black.copy(alpha = 0.34f)
    } else {
        colors.shadowTint.copy(alpha = 0.15f)
    }
    val spot = if (isDark) {
        Color.Black.copy(alpha = 0.40f)
    } else {
        colors.shadowTint.copy(alpha = 0.19f)
    }
    return this
        .shadow(
            elevation = elevation,
            shape = shape.shadowCompatibleShape(),
            clip = false,
            ambientColor = ambient,
            spotColor = spot,
        )
        .clip(shape)
        .background(fillBrush, shape)
        .border(0.75.dp, rimBrush, shape)
}
