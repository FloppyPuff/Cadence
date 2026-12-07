package app.cadence.android.data.parser

import app.cadence.android.data.local.db.entity.CourseEntity
import app.cadence.android.data.local.db.entity.CourseTimeNodeEntity
import app.cadence.android.data.local.db.entity.CourseWithNodes
import app.cadence.android.data.local.db.entity.ScheduleSwapEntity
import app.cadence.android.data.local.db.entity.ScheduleTableEntity
import app.cadence.android.data.local.db.entity.SwapType
import app.cadence.android.data.local.db.entity.TimeSlotEntity
import app.cadence.android.domain.usecase.CalculateCurrentWeekUseCase
import app.cadence.android.domain.usecase.GetDayCoursesUseCase
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDateTime

class IcsCalendarExporterTest {

    private val exporter = IcsCalendarExporter(GetDayCoursesUseCase(CalculateCurrentWeekUseCase()))

    @Test
    fun `expands courses with CRLF honoring DAY_OFF and REPLACE_WITH_DATE swaps`() {
        val schedule = ScheduleTableEntity(
            id = 1L,
            name = "2026测试学期",
            startDate = "2026-03-02", // Week 1 Monday
            totalWeeks = 2,
            timeTableTemplateId = 1L,
        )
        val slots = listOf(
            TimeSlotEntity(id = 1, templateId = 1, nodeIndex = 1, startTime = "08:00", endTime = "08:45"),
            TimeSlotEntity(id = 2, templateId = 1, nodeIndex = 2, startTime = "08:55", endTime = "09:40"),
        )
        val courses = listOf(
            CourseWithNodes(
                course = CourseEntity(id = 10L, scheduleId = 1L, name = "计算机网络A", colorHex = "#4E6AF0"),
                nodes = listOf(
                    CourseTimeNodeEntity(
                        id = 101L,
                        courseId = 10L,
                        dayOfWeek = 1, // Mondays: 2026-03-02 & 2026-03-09
                        startNode = 1,
                        step = 2,
                        weeks = listOf(1, 2),
                        room = "北3A203",
                        teacher = "蒋老师",
                    ),
                ),
            ),
        )
        val swaps = listOf(
            // Week 1 Monday is DAY_OFF -> no event on 2026-03-02
            ScheduleSwapEntity(
                id = 1L,
                scheduleId = 1L,
                targetDate = "2026-03-02",
                swapType = SwapType.DAY_OFF,
                reason = "放假",
            ),
            // Week 1 Sunday 2026-03-08 borrows Week 2 Monday 2026-03-09 -> emits event on 2026-03-08!
            ScheduleSwapEntity(
                id = 2L,
                scheduleId = 1L,
                targetDate = "2026-03-08",
                swapType = SwapType.REPLACE_WITH_DATE,
                sourceDate = "2026-03-09",
                reason = "调休补课",
            ),
        )

        val result = exporter.export(
            schedule = schedule,
            coursesWithNodes = courses,
            swaps = swaps,
            timeSlots = slots,
            generatedAtUtc = LocalDateTime.of(2026, 3, 1, 12, 0, 0),
        )

        // Expected 2 events: 2026-03-08 (swapped) + 2026-03-09 (normal week 2 Monday); 2026-03-02 skipped!
        assertEquals(2, result.eventCount)
        assertTrue(result.content.contains("\r\n"))
        assertTrue(result.content.contains("DTSTART;TZID=Asia/Shanghai:20260308T080000"))
        assertTrue(result.content.contains("DTEND;TZID=Asia/Shanghai:20260308T094000"))
        assertTrue(result.content.contains("DTSTART;TZID=Asia/Shanghai:20260309T080000"))
        assertFalse(result.content.contains("20260302T080000"))
        assertTrue(result.content.contains("SUMMARY:计算机网络A"))
        assertTrue(result.content.contains("LOCATION:北3A203"))
    }
}
