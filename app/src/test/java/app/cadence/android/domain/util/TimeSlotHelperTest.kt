package app.cadence.android.domain.util

import app.cadence.android.data.local.db.entity.TimeSlotEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TimeSlotHelperTest {

    @Test
    fun `validates HH mm format and start before end`() {
        assertTrue(TimeSlotHelper.isValidSlotRange("08:00", "08:45"))
        assertTrue(TimeSlotHelper.isValidSlotRange("8:00", "08:45"))
        assertFalse(TimeSlotHelper.isValidSlotRange("09:00", "08:45"))
        assertFalse(TimeSlotHelper.isValidSlotRange("08:45", "08:45"))
        assertFalse(TimeSlotHelper.isValidSlotRange("25:00", "25:45"))
        assertFalse(TimeSlotHelper.isValidSlotRange("invalid", "08:45"))
    }

    @Test
    fun `shifts time within day bounds`() {
        assertEquals("08:05", TimeSlotHelper.shiftTimeMinutes("08:00", 5))
        assertEquals("07:55", TimeSlotHelper.shiftTimeMinutes("08:00", -5))
        assertEquals("00:00", TimeSlotHelper.shiftTimeMinutes("00:02", -10))
        assertEquals("23:59", TimeSlotHelper.shiftTimeMinutes("23:55", 10))
    }

    @Test
    fun `suggests next slot with 10 min break and 45 min duration`() {
        val current = listOf(
            TimeSlotEntity(id = 1, templateId = 1, nodeIndex = 1, startTime = "08:00", endTime = "08:45"),
        )
        val next = TimeSlotHelper.suggestNextSlot(current, templateId = 1)
        assertEquals(2, next.nodeIndex)
        assertEquals("08:55", next.startTime)
        assertEquals("09:40", next.endTime)
    }
}
