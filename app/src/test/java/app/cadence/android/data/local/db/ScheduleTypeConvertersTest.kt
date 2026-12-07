package app.cadence.android.data.local.db

import app.cadence.android.data.local.db.entity.SwapType
import org.junit.Assert.assertEquals
import org.junit.Test

class ScheduleTypeConvertersTest {

    private val converters = ScheduleTypeConverters()

    @Test
    fun `weeks list normalizes order deduplicates and ignores non-positive numbers`() {
        val serialized = converters.fromWeeksList(listOf(9, 3, 1, 3, -1, 0, 5, 2))
        assertEquals("1,2,3,5,9", serialized)
        assertEquals(listOf(1, 2, 3, 5, 9), converters.toWeeksList(serialized))
    }

    @Test
    fun `blank weeks string deserializes to empty list`() {
        assertEquals(emptyList<Int>(), converters.toWeeksList(""))
        assertEquals(emptyList<Int>(), converters.toWeeksList("   "))
    }

    @Test
    fun `swap type converts cleanly and falls back safely on unknown value`() {
        assertEquals("REPLACE_WITH_DATE", converters.fromSwapType(SwapType.REPLACE_WITH_DATE))
        assertEquals(SwapType.REPLACE_WITH_DATE, converters.toSwapType("REPLACE_WITH_DATE"))
        assertEquals(SwapType.DAY_OFF, converters.toSwapType("UNKNOWN_VALUE"))
    }
}
