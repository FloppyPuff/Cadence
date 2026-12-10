package app.cadence.android.ui.widget

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import app.cadence.android.ui.theme.LinenCobaltColors
import app.cadence.android.ui.theme.LinenCobaltRadius
import app.cadence.android.ui.theme.LinenCobaltStroke
import app.cadence.android.ui.theme.LocalLinenColors

enum class WidgetPreviewKind {
    FOCUS_2X2,
    TODAY_LIST_4X2,
    DUAL_DAY_4X2,
    WEEK_GRID_4X4,
}

/**
 * 4 款桌面小组件的纯 Compose 微型骨架预览（零图片依赖，天然适配浅色/深色与动态取色）：
 * - `2×2` 聚焦进度条卡
 * - `4×2` 左侧时间轴今日日程
 * - `4×2` 今明双列对比卡
 * - `4×4` 整周莫兰迪色块网格
 */
@Composable
fun WidgetMiniSkeletonPreview(
    kind: WidgetPreviewKind,
    modifier: Modifier = Modifier,
) {
    val colors = LocalLinenColors.current
    val bayShape = LinenCobaltRadius.ControlShape

    Box(
        modifier = modifier
            .size(width = 94.dp, height = 82.dp)
            .background(colors.well, bayShape)
            .border(LinenCobaltStroke.hairline, colors.hairline, bayShape),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.size(width = 82.dp, height = 70.dp)) {
            when (kind) {
                WidgetPreviewKind.FOCUS_2X2 -> drawFocus2x2(colors)
                WidgetPreviewKind.TODAY_LIST_4X2 -> drawTodayList4x2(colors)
                WidgetPreviewKind.DUAL_DAY_4X2 -> drawDualDay4x2(colors)
                WidgetPreviewKind.WEEK_GRID_4X4 -> drawWeekGrid4x4(colors)
            }
        }
    }
}

private fun DrawScope.drawMiniWidgetFrame(
    colors: LinenCobaltColors,
    left: Float,
    top: Float,
    width: Float,
    height: Float,
    radius: Float = 8.dp.toPx(),
) {
    val cr = CornerRadius(radius, radius)
    drawRoundRect(
        color = colors.card,
        topLeft = Offset(left, top),
        size = Size(width, height),
        cornerRadius = cr,
    )
    drawRoundRect(
        color = colors.hairline,
        topLeft = Offset(left, top),
        size = Size(width, height),
        cornerRadius = cr,
        style = Stroke(width = LinenCobaltStroke.hairline.toPx()),
    )
}

/** 2×2 静态 Hero：日期/状态微页头 + 大字号教室骨架 + 底部静态剩余课光谱 */
private fun DrawScope.drawFocus2x2(colors: LinenCobaltColors) {
    val boxSize = size.height * 0.92f
    val left = (size.width - boxSize) / 2f
    val top = (size.height - boxSize) / 2f
    val pad = 6.dp.toPx()
    val accent = if (colors.isDark) colors.cobalt else colors.cobaltFill
    val teal = if (colors.isDark) Color(0xFF2DD4BF) else Color(0xFF0EA5A4)
    val inkBar = colors.ink.copy(alpha = if (colors.isDark) 0.82f else 0.74f)
    val subBar = colors.tertiary.copy(alpha = 0.52f)

    drawMiniWidgetFrame(colors, left, top, boxSize, boxSize, radius = 10.dp.toPx())

    // 顶部：墨色日期胶囊 + 中性状态胶囊（无翻页器）
    drawRoundRect(
        color = colors.ink,
        topLeft = Offset(left + pad, top + pad),
        size = Size(18.dp.toPx(), 6.dp.toPx()),
        cornerRadius = CornerRadius(3.dp.toPx(), 3.dp.toPx()),
    )
    drawRoundRect(
        color = colors.well,
        topLeft = Offset(left + boxSize - pad - 16.dp.toPx(), top + pad),
        size = Size(16.dp.toPx(), 6.dp.toPx()),
        cornerRadius = CornerRadius(3.dp.toPx(), 3.dp.toPx()),
    )

    // Hero 底板：Hero 时间眉标 + 大号教室骨架 + 课名/教师
    val heroTop = top + pad + 9.dp.toPx()
    val heroBottom = top + boxSize - pad - 11.dp.toPx()
    val heroLeft = left + pad
    val heroW = boxSize - pad * 2f
    drawRoundRect(
        color = colors.well.copy(alpha = if (colors.isDark) 0.55f else 0.5f),
        topLeft = Offset(heroLeft, heroTop),
        size = Size(heroW, heroBottom - heroTop),
        cornerRadius = CornerRadius(5.dp.toPx(), 5.dp.toPx()),
    )
    drawRoundRect(
        color = subBar,
        topLeft = Offset(heroLeft + 4.dp.toPx(), heroTop + 4.dp.toPx()),
        size = Size(11.dp.toPx(), 2.4.dp.toPx()),
        cornerRadius = CornerRadius(1.2.dp.toPx(), 1.2.dp.toPx()),
    )
    drawRoundRect(
        color = subBar,
        topLeft = Offset(heroLeft + heroW - 14.dp.toPx(), heroTop + 4.dp.toPx()),
        size = Size(10.dp.toPx(), 2.4.dp.toPx()),
        cornerRadius = CornerRadius(1.2.dp.toPx(), 1.2.dp.toPx()),
    )
    drawRoundRect(
        color = inkBar,
        topLeft = Offset(heroLeft + 4.dp.toPx(), heroTop + 12.dp.toPx()),
        size = Size(heroW * 0.42f, 5.dp.toPx()),
        cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx()),
    )
    drawRoundRect(
        color = inkBar.copy(alpha = inkBar.alpha * 0.7f),
        topLeft = Offset(heroLeft + 4.dp.toPx(), heroTop + 21.dp.toPx()),
        size = Size(heroW * 0.58f, 3.dp.toPx()),
        cornerRadius = CornerRadius(1.5.dp.toPx(), 1.5.dp.toPx()),
    )

    // 底部静态光谱：轨道 + 理论/实验/理论色块 + 右侧「光谱」微标签
    val barY = top + boxSize - pad - 4.dp.toPx()
    val barW = heroW - 11.dp.toPx()
    val barH = 4.dp.toPx()
    drawRoundRect(
        color = colors.well,
        topLeft = Offset(heroLeft, barY),
        size = Size(barW, barH),
        cornerRadius = CornerRadius(barH / 2f, barH / 2f),
    )
    val segW = barW * 0.2f
    drawRoundRect(
        color = accent,
        topLeft = Offset(heroLeft, barY),
        size = Size(segW, barH),
        cornerRadius = CornerRadius(barH / 2f, barH / 2f),
    )
    drawRoundRect(
        color = teal,
        topLeft = Offset(heroLeft + segW + 2.dp.toPx(), barY),
        size = Size(segW * 0.8f, barH),
        cornerRadius = CornerRadius(barH / 2f, barH / 2f),
    )
    drawRoundRect(
        color = accent.copy(alpha = 0.42f),
        topLeft = Offset(heroLeft + segW * 2.1f, barY),
        size = Size(segW * 1.2f, barH),
        cornerRadius = CornerRadius(barH / 2f, barH / 2f),
    )
    drawRoundRect(
        color = subBar,
        topLeft = Offset(heroLeft + barW + 3.dp.toPx(), barY),
        size = Size(6.dp.toPx(), 2.4.dp.toPx()),
        cornerRadius = CornerRadius(1.2.dp.toPx(), 1.2.dp.toPx()),
    )
}

/** 4×2 今日日程列表：顶栏切换胶囊 + 左侧时间轴 + 3 条课程行 */
private fun DrawScope.drawTodayList4x2(colors: LinenCobaltColors) {
    val w = size.width
    val h = size.height * 0.78f
    val top = (size.height - h) / 2f
    val pad = 6.dp.toPx()
    val accent = if (colors.isDark) colors.cobalt else colors.cobaltFill
    val teal = if (colors.isDark) Color(0xFF2DD4BF) else Color(0xFF0EA5A4)
    val coral = if (colors.isDark) Color(0xFFF0946E) else Color(0xFFD47248)
    val barInk = colors.ink.copy(alpha = if (colors.isDark) 0.72f else 0.62f)
    val barSub = colors.tertiary.copy(alpha = 0.50f)

    drawMiniWidgetFrame(colors, 0f, top, w, h, radius = 9.dp.toPx())

    // 顶部日期 + 右侧轻量节数微条
    drawRoundRect(
        color = barInk,
        topLeft = Offset(pad, top + pad),
        size = Size(24.dp.toPx(), 3.6.dp.toPx()),
        cornerRadius = CornerRadius(1.8.dp.toPx(), 1.8.dp.toPx()),
    )
    drawRoundRect(
        color = barSub,
        topLeft = Offset(w - pad - 10.dp.toPx(), top + pad + 0.4.dp.toPx()),
        size = Size(10.dp.toPx(), 2.8.dp.toPx()),
        cornerRadius = CornerRadius(1.4.dp.toPx(), 1.4.dp.toPx()),
    )

    // 左侧时间轴竖线 + 三条课程
    val listTop = top + pad + 9.dp.toPx()
    val rowGap = 9.5.dp.toPx()
    val timeAxisX = pad + 11.dp.toPx()
    drawLine(
        color = colors.hairline,
        start = Offset(timeAxisX, listTop + 1.dp.toPx()),
        end = Offset(timeAxisX, top + h - pad),
        strokeWidth = 1.dp.toPx(),
    )

    val rowColors = listOf(accent, teal, coral)
    val widths = listOf(0.84f, 0.68f, 0.74f)
    rowColors.forEachIndexed { idx, rowColor ->
        val y = listTop + idx * rowGap
        drawRoundRect(
            color = barSub,
            topLeft = Offset(pad, y + 1.5.dp.toPx()),
            size = Size(8.dp.toPx(), 2.6.dp.toPx()),
            cornerRadius = CornerRadius(1.3.dp.toPx(), 1.3.dp.toPx()),
        )
        drawRoundRect(
            color = rowColor,
            topLeft = Offset(timeAxisX + 3.dp.toPx(), y),
            size = Size(2.2.dp.toPx(), 6.5.dp.toPx()),
            cornerRadius = CornerRadius(1.1.dp.toPx(), 1.1.dp.toPx()),
        )
        val contentLeft = timeAxisX + 7.5.dp.toPx()
        val maxContentW = (w - pad - contentLeft).coerceAtLeast(10f)
        drawRoundRect(
            color = barInk,
            topLeft = Offset(contentLeft, y + 0.5.dp.toPx()),
            size = Size(maxContentW * widths[idx], 3.dp.toPx()),
            cornerRadius = CornerRadius(1.5.dp.toPx(), 1.5.dp.toPx()),
        )
        drawRoundRect(
            color = barSub,
            topLeft = Offset(contentLeft, y + 4.5.dp.toPx()),
            size = Size(maxContentW * 0.45f, 2.dp.toPx()),
            cornerRadius = CornerRadius(1.dp.toPx(), 1.dp.toPx()),
        )
    }
}

/** 4×2 今明双列卡：中线分栏 + 左列主蓝「今」+ 右列中性「明」 */
private fun DrawScope.drawDualDay4x2(colors: LinenCobaltColors) {
    val w = size.width
    val h = size.height * 0.78f
    val top = (size.height - h) / 2f
    val pad = 6.dp.toPx()
    val midX = w / 2f
    val accent = if (colors.isDark) colors.cobalt else colors.cobaltFill
    val barInk = colors.ink.copy(alpha = if (colors.isDark) 0.72f else 0.62f)
    val barSub = colors.tertiary.copy(alpha = 0.52f)

    drawMiniWidgetFrame(colors, 0f, top, w, h, radius = 9.dp.toPx())

    // 中央分栏细线
    drawLine(
        color = colors.hairline,
        start = Offset(midX, top + pad),
        end = Offset(midX, top + h - pad),
        strokeWidth = 0.8.dp.toPx(),
    )

    val colW = midX - pad * 1.6f

    // 左列（今日：主蓝标题胶囊 + 2 条高亮课块）
    drawRoundRect(
        color = accent,
        topLeft = Offset(pad, top + pad),
        size = Size(13.dp.toPx(), 4.2.dp.toPx()),
        cornerRadius = CornerRadius(2.1.dp.toPx(), 2.1.dp.toPx()),
    )
    for (i in 0..1) {
        val y = top + pad + 9.dp.toPx() + i * 13.dp.toPx()
        drawRoundRect(
            color = colors.cobaltSoft,
            topLeft = Offset(pad, y),
            size = Size(colW, 10.dp.toPx()),
            cornerRadius = CornerRadius(3.dp.toPx(), 3.dp.toPx()),
        )
        drawRoundRect(
            color = accent,
            topLeft = Offset(pad + 2.dp.toPx(), y + 2.dp.toPx()),
            size = Size(1.8.dp.toPx(), 6.dp.toPx()),
            cornerRadius = CornerRadius(0.9.dp.toPx(), 0.9.dp.toPx()),
        )
        drawRoundRect(
            color = barInk,
            topLeft = Offset(pad + 5.5.dp.toPx(), y + 3.4.dp.toPx()),
            size = Size(colW * (if (i == 0) 0.65f else 0.50f), 2.8.dp.toPx()),
            cornerRadius = CornerRadius(1.4.dp.toPx(), 1.4.dp.toPx()),
        )
    }

    // 右列（明日：中性标题条 + 2 条柔和课块）
    val rightX = midX + pad * 0.65f
    drawRoundRect(
        color = barSub,
        topLeft = Offset(rightX, top + pad),
        size = Size(13.dp.toPx(), 4.2.dp.toPx()),
        cornerRadius = CornerRadius(2.1.dp.toPx(), 2.1.dp.toPx()),
    )
    for (i in 0..1) {
        val y = top + pad + 9.dp.toPx() + i * 13.dp.toPx()
        drawRoundRect(
            color = colors.well,
            topLeft = Offset(rightX, y),
            size = Size(colW, 10.dp.toPx()),
            cornerRadius = CornerRadius(3.dp.toPx(), 3.dp.toPx()),
        )
        drawRoundRect(
            color = barSub,
            topLeft = Offset(rightX + 3.5.dp.toPx(), y + 3.4.dp.toPx()),
            size = Size(colW * (if (i == 0) 0.56f else 0.68f), 2.8.dp.toPx()),
            cornerRadius = CornerRadius(1.4.dp.toPx(), 1.4.dp.toPx()),
        )
    }
}

/** 4×4 整周课表网格：顶部星期胶囊（当天蓝点）+ 莫兰迪多色块网格 */
private fun DrawScope.drawWeekGrid4x4(colors: LinenCobaltColors) {
    val w = size.width * 0.88f
    val h = size.height
    val left = (size.width - w) / 2f
    val pad = 5.5.dp.toPx()
    val accent = if (colors.isDark) colors.cobalt else colors.cobaltFill
    val teal = if (colors.isDark) Color(0xFF2DD4BF) else Color(0xFF0EA5A4)
    val coral = if (colors.isDark) Color(0xFFF0946E) else Color(0xFFD47248)
    val lilac = if (colors.isDark) Color(0xFFC084FC) else Color(0xFF9A63B8)
    val sage = if (colors.isDark) Color(0xFF6EE7B7) else Color(0xFF4F8A5B)
    val tileAlpha = if (colors.isDark) 0.36f else 0.24f

    drawMiniWidgetFrame(colors, left, 0f, w, h, radius = 9.dp.toPx())

    val innerW = w - pad * 2f
    val cols = 5
    val colW = innerW / cols
    val headerY = pad + 2.dp.toPx()

    // 顶部 5 天微表头（第 3 列当天主蓝高亮）
    for (c in 0 until cols) {
        val cx = left + pad + c * colW + colW / 2f
        if (c == 2) {
            drawCircle(color = accent, radius = 3.2.dp.toPx(), center = Offset(cx, headerY + 1.5.dp.toPx()))
        } else {
            drawRoundRect(
                color = colors.tertiary.copy(alpha = 0.52f),
                topLeft = Offset(cx - 3.dp.toPx(), headerY),
                size = Size(6.dp.toPx(), 2.6.dp.toPx()),
                cornerRadius = CornerRadius(1.3.dp.toPx(), 1.3.dp.toPx()),
            )
        }
    }

    val gridTop = pad + 9.dp.toPx()
    val gridH = h - gridTop - pad
    val rows = 4
    val rowH = gridH / rows

    // 极淡网格横线
    for (r in 1 until rows) {
        val y = gridTop + r * rowH
        drawLine(
            color = colors.hairline.copy(alpha = 0.55f),
            start = Offset(left + pad, y),
            end = Offset(left + w - pad, y),
            strokeWidth = 0.6.dp.toPx(),
        )
    }

    // 莫兰迪色块课卡
    fun drawTile(col: Int, startRow: Int, span: Int, color: Color) {
        val gap = 1.4.dp.toPx()
        val x = left + pad + col * colW + gap
        val y = gridTop + startRow * rowH + gap
        val tw = colW - gap * 2f
        val th = rowH * span - gap * 2f
        drawRoundRect(
            color = color.copy(alpha = tileAlpha),
            topLeft = Offset(x, y),
            size = Size(tw, th),
            cornerRadius = CornerRadius(2.6.dp.toPx(), 2.6.dp.toPx()),
        )
        drawRoundRect(
            color = color.copy(alpha = 0.85f),
            topLeft = Offset(x + 1.dp.toPx(), y + 1.5.dp.toPx()),
            size = Size(1.4.dp.toPx(), (th - 3.dp.toPx()).coerceAtLeast(2f)),
            cornerRadius = CornerRadius(0.7.dp.toPx(), 0.7.dp.toPx()),
        )
    }

    drawTile(col = 0, startRow = 0, span = 2, color = accent)
    drawTile(col = 1, startRow = 1, span = 2, color = teal)
    drawTile(col = 2, startRow = 0, span = 2, color = coral)
    drawTile(col = 2, startRow = 2, span = 2, color = accent)
    drawTile(col = 3, startRow = 1, span = 2, color = lilac)
    drawTile(col = 4, startRow = 0, span = 2, color = sage)
}
