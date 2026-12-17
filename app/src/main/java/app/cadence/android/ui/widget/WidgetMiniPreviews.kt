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
 * - `2×2` 聚焦 Hero 卡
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
    // 桌面小组件实际由 Glance 按标准圆角渲染，预览骨架保持标准圆角以维持观感一致
    val bayShape = RoundedCornerShape(12.dp)

    Box(
        modifier = modifier
            .size(width = 94.dp, height = 82.dp)
            .background(colors.well, bayShape),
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

/** 2×2 双层聚焦：外托盘 + 顶栏双胶囊（浅色日期胶囊 / 强调态状态胶囊）+ 同心圆角内卡片骨架 */
private fun DrawScope.drawFocus2x2(colors: LinenCobaltColors) {
    val boxSize = size.height * 0.92f
    val left = (size.width - boxSize) / 2f
    val top = (size.height - boxSize) / 2f
    val pad = 5.dp.toPx()
    val inkBar = colors.ink.copy(alpha = if (colors.isDark) 0.82f else 0.74f)
    val subBar = colors.tertiary.copy(alpha = 0.52f)
    val accent = if (colors.isDark) colors.cobalt else colors.cobaltFill
    val trayColor = colors.card
    val innerCardColor = if (colors.isDark) Color(0xFF24242A) else Color(0xFFFFFFFF)
    val innerBorder = colors.ink.copy(alpha = if (colors.isDark) 0.08f else 0.06f)
    val capsuleBg = if (colors.isDark) Color(0xFF2F2F37) else Color(0xFFEFEFEA)

    // 外托盘：浅色叠加极淡暖灰压暗层，深色保持原托盘底色
    val outerRadius = 10.dp.toPx()
    val outerTopLeft = Offset(left, top)
    val outerSize = Size(boxSize, boxSize)
    drawRoundRect(
        color = trayColor,
        topLeft = outerTopLeft,
        size = outerSize,
        cornerRadius = CornerRadius(outerRadius, outerRadius),
    )
    if (!colors.isDark) {
        drawRoundRect(
            color = colors.ink.copy(alpha = 0.035f),
            topLeft = outerTopLeft,
            size = outerSize,
            cornerRadius = CornerRadius(outerRadius, outerRadius),
        )
    }
    drawRoundRect(
        color = colors.hairline,
        topLeft = outerTopLeft,
        size = outerSize,
        cornerRadius = CornerRadius(outerRadius, outerRadius),
        style = Stroke(width = LinenCobaltStroke.hairline.toPx()),
    )

    // 顶栏左侧：浅色悬浮日期胶囊
    val pillH = 6.5.dp.toPx()
    val datePillW = 20.dp.toPx()
    val datePillLeft = left + pad
    val topPillTop = top + pad
    drawRoundRect(
        color = innerCardColor,
        topLeft = Offset(datePillLeft, topPillTop),
        size = Size(datePillW, pillH),
        cornerRadius = CornerRadius(3.25.dp.toPx(), 3.25.dp.toPx()),
    )
    drawRoundRect(
        color = inkBar,
        topLeft = Offset(datePillLeft + 3.2.dp.toPx(), topPillTop + 2.dp.toPx()),
        size = Size(4.8.dp.toPx(), 2.6.dp.toPx()),
        cornerRadius = CornerRadius(1.2.dp.toPx(), 1.2.dp.toPx()),
    )
    drawRoundRect(
        color = subBar,
        topLeft = Offset(datePillLeft + 9.6.dp.toPx(), topPillTop + 2.45.dp.toPx()),
        size = Size(7.dp.toPx(), 1.8.dp.toPx()),
        cornerRadius = CornerRadius(0.9.dp.toPx(), 0.9.dp.toPx()),
    )

    // 顶栏右侧：强调态状态胶囊（柔底 + 圆点 + 文字）
    val statusPillW = 17.dp.toPx()
    val statusPillLeft = left + boxSize - pad - statusPillW
    drawRoundRect(
        color = accent.copy(alpha = if (colors.isDark) 0.22f else 0.14f),
        topLeft = Offset(statusPillLeft, topPillTop),
        size = Size(statusPillW, pillH),
        cornerRadius = CornerRadius(3.25.dp.toPx(), 3.25.dp.toPx()),
    )
    drawCircle(
        color = accent,
        radius = 1.05.dp.toPx(),
        center = Offset(statusPillLeft + 3.2.dp.toPx(), topPillTop + pillH / 2f),
    )
    drawRoundRect(
        color = accent.copy(alpha = 0.86f),
        topLeft = Offset(statusPillLeft + 5.8.dp.toPx(), topPillTop + pillH / 2f - 1.dp.toPx()),
        size = Size(7.5.dp.toPx(), 2.dp.toPx()),
        cornerRadius = CornerRadius(1.dp.toPx(), 1.dp.toPx()),
    )

    // 同心圆角内卡片
    val innerLeft = left + pad
    val innerTop = top + pad + pillH + 3.dp.toPx()
    val innerW = boxSize - pad * 2f
    val innerH = top + boxSize - pad - innerTop
    val innerRadius = 7.5.dp.toPx()
    drawRoundRect(
        color = innerCardColor,
        topLeft = Offset(innerLeft, innerTop),
        size = Size(innerW, innerH),
        cornerRadius = CornerRadius(innerRadius, innerRadius),
    )
    drawRoundRect(
        color = innerBorder,
        topLeft = Offset(innerLeft, innerTop),
        size = Size(innerW, innerH),
        cornerRadius = CornerRadius(innerRadius, innerRadius),
        style = Stroke(width = 0.6.dp.toPx()),
    )

    val contentPad = 4.dp.toPx()
    val contentLeft = innerLeft + contentPad
    val contentW = innerW - contentPad * 2f
    val contentTop = innerTop + contentPad
    val contentBottom = innerTop + innerH - contentPad

    // 顶部块：时间眉标 + 理论微标 + 课名标题
    drawRoundRect(
        color = subBar,
        topLeft = Offset(contentLeft, contentTop),
        size = Size(12.dp.toPx(), 2.2.dp.toPx()),
        cornerRadius = CornerRadius(1.1.dp.toPx(), 1.1.dp.toPx()),
    )
    drawRoundRect(
        color = subBar.copy(alpha = 0.65f),
        topLeft = Offset(contentLeft + contentW - 9.5.dp.toPx(), contentTop),
        size = Size(9.5.dp.toPx(), 2.2.dp.toPx()),
        cornerRadius = CornerRadius(1.1.dp.toPx(), 1.1.dp.toPx()),
    )
    drawRoundRect(
        color = inkBar,
        topLeft = Offset(contentLeft, contentTop + 5.5.dp.toPx()),
        size = Size(contentW * 0.62f, 3.2.dp.toPx()),
        cornerRadius = CornerRadius(1.6.dp.toPx(), 1.6.dp.toPx()),
    )

    // 底部锚定块：楼栋微标 + 大号教室号；教师 + 节次底行
    val roomTop = contentBottom - 12.dp.toPx()
    drawRoundRect(
        color = capsuleBg,
        topLeft = Offset(contentLeft, roomTop + 0.75.dp.toPx()),
        size = Size(6.dp.toPx(), 3.5.dp.toPx()),
        cornerRadius = CornerRadius(1.dp.toPx(), 1.dp.toPx()),
    )
    drawRoundRect(
        color = inkBar,
        topLeft = Offset(contentLeft + 7.5.dp.toPx(), roomTop),
        size = Size(contentW * 0.44f, 5.dp.toPx()),
        cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx()),
    )
    drawRoundRect(
        color = subBar,
        topLeft = Offset(contentLeft, contentBottom - 4.5.dp.toPx()),
        size = Size(contentW * 0.32f, 2.dp.toPx()),
        cornerRadius = CornerRadius(1.dp.toPx(), 1.dp.toPx()),
    )
    drawRoundRect(
        color = subBar,
        topLeft = Offset(contentLeft + contentW - 12.dp.toPx(), contentBottom - 4.5.dp.toPx()),
        size = Size(12.dp.toPx(), 2.dp.toPx()),
        cornerRadius = CornerRadius(1.dp.toPx(), 1.dp.toPx()),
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
