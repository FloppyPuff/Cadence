package app.cadence.android.widget

import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.glance.GlanceModifier
import androidx.glance.ImageProvider
import androidx.glance.action.Action
import androidx.glance.action.clickable
import androidx.glance.appwidget.cornerRadius
import androidx.glance.background
import androidx.glance.layout.Box
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.padding
import androidx.glance.unit.ColorProvider

/**
 * 统一的小组件外层纸感容器：
 * - 单层圆角背景直接承受透明度与动态色，消除双层 Box 嵌套导致的透明背板发灰问题；
 * - 顶层叠加纯透明内芯的 0.8dp 描边轮廓（浅纸 7% 极微边 / 暗夜 11% 微边 / 半透 16% 玻璃高光边）。
 */
@Composable
fun WidgetCardShell(
    palette: WidgetPalettePair,
    contentPadding: Dp,
    rootClick: Action? = null,
    trayTint: ColorProvider? = null,
    content: @Composable () -> Unit,
) {
    val baseModifier = GlanceModifier
        .fillMaxSize()
        .cornerRadius(20.dp)
        .background(palette.background)
        .let { if (rootClick != null) it.clickable(rootClick) else it }

    Box(modifier = baseModifier) {
        // 可选托盘压暗层：仅 2×2 等需要双层层次的组件显式传入，默认 null 保持其他组件原样
        if (trayTint != null) {
            Box(
                modifier = GlanceModifier
                    .fillMaxSize()
                    .cornerRadius(20.dp)
                    .background(trayTint),
            ) {}
        }
        Box(
            modifier = GlanceModifier
                .fillMaxSize()
                .padding(contentPadding),
        ) {
            content()
        }
        Box(
            modifier = GlanceModifier
                .fillMaxSize()
                .background(ImageProvider(palette.edgeDrawableRes)),
        ) {}
    }
}
