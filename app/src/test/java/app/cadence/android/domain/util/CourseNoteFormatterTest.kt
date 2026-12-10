package app.cadence.android.domain.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CourseNoteFormatterTest {

    @Test
    fun `legacy nature tag is stripped from note`() {
        assertEquals("", CourseNoteFormatter.cleanNote("实验"))
        assertEquals("", CourseNoteFormatter.cleanNote("  实验  "))
        assertEquals("需带电脑", CourseNoteFormatter.cleanNote("实验 · 需带电脑"))
        assertEquals("分组答辩", CourseNoteFormatter.cleanNote("实践 · 分组答辩"))
        assertEquals("需带电脑", CourseNoteFormatter.cleanNote("需带电脑"))
        assertEquals("实验报告", CourseNoteFormatter.cleanNote("实验报告"))
    }

    @Test
    fun `split returns legacy tag separately`() {
        assertEquals("实验" to "需带电脑", CourseNoteFormatter.splitLegacyNatureTag("实验 · 需带电脑"))
        assertEquals("实践" to "", CourseNoteFormatter.splitLegacyNatureTag("实践"))
        assertEquals("" to "复习第三章", CourseNoteFormatter.splitLegacyNatureTag("复习第三章"))
    }

    @Test
    fun `lab is detected by name suffix only`() {
        assertTrue(CourseNoteFormatter.isLabCourseName("计算机网络实验"))
        assertTrue(CourseNoteFormatter.isLabCourseName("操作系统实验 "))
        assertFalse(CourseNoteFormatter.isLabCourseName("实验室安全"))
        assertFalse(CourseNoteFormatter.isLabCourseName("实验心理学"))
        assertFalse(CourseNoteFormatter.isLabCourseName("计算机体系结构"))
    }
}
