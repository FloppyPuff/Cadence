package app.cadence.android.data.parser

import app.cadence.android.data.local.db.entity.CourseEntity
import app.cadence.android.data.local.db.entity.CourseTimeNodeEntity
import app.cadence.android.data.local.db.entity.ScheduleSwapEntity
import app.cadence.android.data.local.db.entity.ScheduleTableEntity
import app.cadence.android.data.local.db.entity.SwapType
import app.cadence.android.data.local.db.entity.TimeSlotEntity
import app.cadence.android.data.local.db.entity.TimeTableTemplateEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ScheduleBackupSerializerTest {

    @Test
    fun `round-trip preserves all 6 tables and schemaVersion 1`() {
        val payload = ScheduleBackupPayload(
            schemaVersion = 1,
            exportedAt = 1_760_000_000_000L,
            templates = listOf(TimeTableTemplateEntity(id = 1, name = "默认作息")),
            timeSlots = listOf(TimeSlotEntity(id = 1, templateId = 1, nodeIndex = 1, startTime = "08:00", endTime = "08:45")),
            schedules = listOf(ScheduleTableEntity(id = 1, name = "2026秋", startDate = "2026-09-07", timeTableTemplateId = 1)),
            courses = listOf(CourseEntity(id = 10, scheduleId = 1, name = "操作系统A", colorHex = "#0EA5A4", credit = 4f)),
            courseNodes = listOf(
                CourseTimeNodeEntity(
                    id = 100,
                    courseId = 10,
                    dayOfWeek = 3,
                    startNode = 3,
                    step = 2,
                    weeks = listOf(1, 2, 3),
                    room = "北3C403",
                    teacher = "彭老师",
                ),
            ),
            swaps = listOf(
                ScheduleSwapEntity(
                    id = 5,
                    scheduleId = 1,
                    targetDate = "2026-10-01",
                    swapType = SwapType.DAY_OFF,
                    reason = "国庆放假",
                ),
            ),
        )

        val encoded = ScheduleBackupSerializer.encode(payload)
        assertTrue(encoded.contains("\"schemaVersion\": 1"))

        val decoded = ScheduleBackupSerializer.decode(encoded).getOrThrow()
        assertEquals(payload, decoded)
    }

    @Test
    fun `rejects unsupported future schemaVersion`() {
        val raw = """{"schemaVersion": 99, "templates": [], "timeSlots": [], "schedules": [], "courses": [], "courseNodes": [], "swaps": []}"""
        val result = ScheduleBackupSerializer.decode(raw)
        assertTrue(result.isFailure)
    }
}
