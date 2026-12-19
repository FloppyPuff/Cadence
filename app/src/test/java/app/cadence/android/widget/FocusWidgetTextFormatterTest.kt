package app.cadence.android.widget

import org.junit.Assert.assertEquals
import org.junit.Test

class FocusWidgetTextFormatterTest {

    @Test
    fun formatCjkLatinSpacing_insertsSpaceBetweenCjkAndLatinDigitOrOpenParen() {
        assertEquals("形势与政策 B(V)", formatCjkLatinSpacing("形势与政策B(V)"))
        assertEquals("高等数学 (理)", formatCjkLatinSpacing("高等数学(理)"))
        assertEquals("AI 导论 2", formatCjkLatinSpacing("AI导论2"))
        assertEquals("数据结构 2 版", formatCjkLatinSpacing("数据结构2版"))
    }

    @Test
    fun formatCjkLatinSpacing_keepsExistingSpacingAndNormalizesWhitespace() {
        assertEquals("形势与政策 B(V)", formatCjkLatinSpacing("形势与政策 B(V)"))
        assertEquals("形势 与政策", formatCjkLatinSpacing("  形势   与政策  "))
        assertEquals("", formatCjkLatinSpacing("   "))
        assertEquals("人工智能导论", formatCjkLatinSpacing("人工智能导论"))
    }

    @Test
    fun truncateByVisualWidth_countsCjkAsTwoAndAsciiAsOne() {
        assertEquals("2A204", truncateByVisualWidth("2A204", 5))
        assertEquals("2A2…", truncateByVisualWidth("2A204", 4))
        assertEquals("形势…", truncateByVisualWidth("形势与政策", 6))
        assertEquals("形势…", truncateByVisualWidth("形势与政策", 5))
        assertEquals("形…", truncateByVisualWidth("形势与政策", 4))
    }

    @Test
    fun truncateByVisualWidth_handlesMixedTextAndFullWidthCharacters() {
        assertEquals("形势B(V)", truncateByVisualWidth("形势B(V)", 8))
        assertEquals("形势B…", truncateByVisualWidth("形势B(V)", 6))
        assertEquals("Ａ1", truncateByVisualWidth("Ａ1", 3))
        assertEquals("…", truncateByVisualWidth("Ａ1", 2))
        assertEquals("", truncateByVisualWidth("", 6))
    }

    @Test
    fun visualWidthUnits_matchesFormattingBudget() {
        assertEquals(5, visualWidthUnits("2A204"))
        assertEquals(10, visualWidthUnits("形势与政策"))
        assertEquals(8, visualWidthUnits("形势B(V)"))
    }

    @Test
    fun focusStatusLabel_uses_v2_compact_copy() {
        assertEquals("进行中", focusStatusLabel(FocusWidgetState.IN_PROGRESS, false))
        assertEquals("下一节", focusStatusLabel(FocusWidgetState.UPCOMING, false))
        assertEquals("明日首节", focusStatusLabel(FocusWidgetState.TODAY_FINISHED, true))
        assertEquals("已上完", focusStatusLabel(FocusWidgetState.TODAY_FINISHED, false))
        assertEquals("今日无课", focusStatusLabel(FocusWidgetState.TODAY_EMPTY, false))
        assertEquals("放假", focusStatusLabel(FocusWidgetState.DAY_OFF, false))
        assertEquals("未开学", focusStatusLabel(FocusWidgetState.NOT_STARTED, false))
        assertEquals("", focusStatusLabel(FocusWidgetState.ENDED, false))
    }

    @Test
    fun resolveDayOffFallbackCopy_extracts_primary_name_and_keeps_swap_note() {
        val festival = resolveDayOffFallbackCopy("国庆节 · 法定节假日")
        assertEquals("国庆节", festival.title)
        assertEquals(null, festival.subtitle)

        val swap = resolveDayOffFallbackCopy("五一调休")
        assertEquals("五一", swap.title)
        assertEquals("调休", swap.subtitle)

        val sports = resolveDayOffFallbackCopy("运动会停课")
        assertEquals("运动会", sports.title)
        assertEquals(null, sports.subtitle)

        val blank = resolveDayOffFallbackCopy("   ")
        assertEquals("今日休息", blank.title)
        assertEquals(null, blank.subtitle)
    }

    @Test
    fun sectionRangeToNodeText_strips_zero_padding_and_appends_unit() {
        assertEquals("1-2节", sectionRangeToNodeText("01-02"))
        assertEquals("3节", sectionRangeToNodeText("03"))
        assertEquals("", sectionRangeToNodeText(""))
    }

    @Test
    fun adaptiveTitleSizing_uses_vertical_slack_for_short_single_line_titles() {
        // 6 full-width chars at 107dp content width: 17.5sp fills the line without wrapping.
        assertEquals(17.5f, nextUpcomingTitleFontSize("人工智能导论", 107f, 0, false), 0.01f)
        // 4–5 chars can grow to the 21sp cap and consume the blank space below.
        assertEquals(21f, nextUpcomingTitleFontSize("线性代数", 107f, 0, false), 0.01f)
        // 7 chars stay single-line by falling back to 15sp instead of wrapping an orphan char.
        assertEquals(15f, nextUpcomingTitleFontSize("计算机网络原理", 107f, 0, false), 0.01f)
        // Long names keep the safe two-line tiers.
        assertEquals(14.5f, nextUpcomingTitleFontSize("模拟电子技术实验", 107f, 0, false), 0.01f)
        assertEquals(13.5f, nextUpcomingTitleFontSize("数据结构与算法课程设计", 107f, 0, false), 0.01f)
        // Positive font delta is clamped by the measured single-line width budget.
        assertEquals(17.5f, nextUpcomingTitleFontSize("人工智能导论", 107f, 1, false), 0.01f)
        assertEquals(14f, nextUpcomingTitleFontSize("线性代数", 107f, 0, true), 0.01f)
    }

    @Test
    fun heroTitleSizing_shares_single_line_width_cap_and_keeps_long_name_tiers() {
        assertEquals(21f, heroTitleFontSize("线性代数", true, 107f, 0, false), 0.01f)
        assertEquals(17.5f, heroTitleFontSize("人工智能导论", true, 107f, 0, false), 0.01f)
        assertEquals(21f, heroTitleFontSize("形势与政策", false, 107f, 0, false), 0.01f)
        assertEquals(15.5f, heroTitleFontSize("信息技术与创新创业实践", false, 107f, 0, false), 0.01f)
        assertEquals(14f, heroTitleFontSize("数据结构与算法课程设计", true, 107f, 0, false), 0.01f)
    }
}
