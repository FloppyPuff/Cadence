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
}
