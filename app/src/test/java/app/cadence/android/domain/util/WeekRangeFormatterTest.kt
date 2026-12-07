package app.cadence.android.domain.util

import org.junit.Assert.assertEquals
import org.junit.Test

class WeekRangeFormatterTest {

    @Test
    fun `formats single continuous odd even and mixed weeks cleanly`() {
        assertEquals("未选周次", WeekRangeFormatter.format(emptyList()))
        assertEquals("第12周", WeekRangeFormatter.format(listOf(12)))
        assertEquals("1-16周", WeekRangeFormatter.format((1..16).toList()))
        assertEquals("1-9周(单)", WeekRangeFormatter.format(listOf(1, 3, 5, 7, 9)))
        assertEquals("12-14周(双)", WeekRangeFormatter.format(listOf(14, 12)))
        assertEquals("1-2, 4-8周", WeekRangeFormatter.format(listOf(1, 2, 4, 5, 6, 7, 8)))
        assertEquals("2, 7-11周", WeekRangeFormatter.format(listOf(2, 7, 8, 9, 10, 11)))
    }
}
