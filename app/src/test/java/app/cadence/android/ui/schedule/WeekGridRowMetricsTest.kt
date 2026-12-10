package app.cadence.android.ui.schedule

import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Test

class WeekGridRowMetricsTest {

    @Test
    fun compressedNoonSlot_reducesFifthRowTo70PercentAndKeepsAllMappingsConsistent() {
        val metrics = WeekGridRowMetrics(
            maxNodes = 12,
            baseNodeHeightDp = 60.dp,
            baseNodeHeightPx = 180f,
            compressNoonSlot = true,
        )

        // 总高 = 11 * 60 + 60 * 0.70 = 702dp
        assertEquals(702f, metrics.totalHeightDp.value, 0.01f)
        // 第 5 节（index 4）高 180 * 0.70 = 126px，其余节次 180px
        assertEquals(180f, metrics.rowHeightPx(3), 0.01f)
        assertEquals(126f, metrics.rowHeightPx(4), 0.01f)
        assertEquals(180f, metrics.rowHeightPx(5), 0.01f)

        // 第 6 节顶边 = 4 * 180 + 126 = 846px
        assertEquals(846f, metrics.spanTopPx(6), 0.01f)
        // 连续行 4.5（第 5 节中点）映射至 720 + 63 = 783px
        assertEquals(783f, metrics.continuousRowToPx(4.5f), 0.01f)
        // 点击反算：y=780 落在第 5 节，y=850 落在第 6 节
        assertEquals(5, metrics.yPxToNode1Based(780f))
        assertEquals(6, metrics.yPxToNode1Based(850f))
    }

    @Test
    fun uncompressedGrid_keepsUniformRowHeights() {
        val metrics = WeekGridRowMetrics(
            maxNodes = 12,
            baseNodeHeightDp = 60.dp,
            baseNodeHeightPx = 180f,
            compressNoonSlot = false,
        )
        assertEquals(720f, metrics.totalHeightDp.value, 0.01f)
        assertEquals(180f, metrics.rowHeightPx(4), 0.01f)
        assertEquals(900f, metrics.spanTopPx(6), 0.01f)
    }
}
