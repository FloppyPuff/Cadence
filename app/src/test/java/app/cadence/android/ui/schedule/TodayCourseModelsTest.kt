package app.cadence.android.ui.schedule

import app.cadence.android.data.local.db.entity.CourseEntity
import app.cadence.android.data.local.db.entity.CourseTimeNodeEntity
import app.cadence.android.data.local.db.entity.TimeSlotEntity
import app.cadence.android.domain.model.DayCourseItem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalTime

class TodayCourseModelsTest {

    private fun dayItem(
        id: Long,
        name: String,
        startNode: Int = 1,
        step: Int = 2,
    ): DayCourseItem = DayCourseItem(
        course = CourseEntity(
            id = id,
            scheduleId = 1L,
            name = name,
            colorHex = "#D47248",
        ),
        node = CourseTimeNodeEntity(
            id = id,
            courseId = id,
            dayOfWeek = 4,
            startNode = startNode,
            step = step,
            weeks = (1..16).toList(),
            room = "北2A204",
            teacher = "蒋巍巍",
        ),
        isCurrentWeek = true,
    )

    private val slotMap = mapOf(
        1 to TimeSlotEntity(id = 1, templateId = 1, nodeIndex = 1, startTime = "08:30", endTime = "09:10"),
        2 to TimeSlotEntity(id = 2, templateId = 1, nodeIndex = 2, startTime = "09:15", endTime = "09:55"),
        3 to TimeSlotEntity(id = 3, templateId = 1, nodeIndex = 3, startTime = "10:10", endTime = "10:50"),
        4 to TimeSlotEntity(id = 4, templateId = 1, nodeIndex = 4, startTime = "10:55", endTime = "11:35"),
    )

    @Test
    fun `buildTodayCourses sorts by start time and marks lab by name`() {
        val lab = dayItem(id = 1L, name = "计算机网络实验", startNode = 1, step = 2)
        val lecture = dayItem(id = 2L, name = "计算机体系结构", startNode = 3, step = 2)

        val built = buildTodayCourses(listOf(lecture, lab), slotMap)

        assertEquals(listOf(1L, 2L), built.map { it.courseId })
        assertEquals(LocalTime.of(8, 30), built[0].start)
        assertEquals(LocalTime.of(9, 55), built[0].end)
        assertEquals(2, built[0].periods)
        assertEquals("01–02", built[0].sectionShort)
        assertTrue(built[0].isLab)
        assertFalse(built[1].isLab)
    }

    @Test
    fun `phase treats today courses as upcoming ongoing or done`() {
        val course = buildTodayCourses(
            listOf(dayItem(id = 1L, name = "计算机网络实验", startNode = 1, step = 2)),
            slotMap,
        ).single()

        assertEquals(TodayCoursePhase.UPCOMING, course.phase(LocalTime.of(8, 0), isToday = true))
        assertEquals(TodayCoursePhase.ONGOING, course.phase(LocalTime.of(8, 30), isToday = true))
        assertEquals(TodayCoursePhase.ONGOING, course.phase(LocalTime.of(9, 0), isToday = true))
        assertEquals(TodayCoursePhase.DONE, course.phase(LocalTime.of(9, 55), isToday = true))
        assertEquals(TodayCoursePhase.UPCOMING, course.phase(LocalTime.of(9, 0), isToday = false))
    }

    @Test
    fun `progress and minute countdowns follow slot times`() {
        val course = buildTodayCourses(
            listOf(dayItem(id = 1L, name = "计算机网络实验", startNode = 1, step = 2)),
            slotMap,
        ).single()

        assertEquals(0f, course.progress(LocalTime.of(8, 0)), 0.001f)
        assertEquals(0.5f, course.progress(LocalTime.of(9, 12, 30)), 0.001f)
        assertEquals(1f, course.progress(LocalTime.of(10, 0)), 0.001f)
        assertEquals(30L, course.minutesUntilStart(LocalTime.of(8, 0)))
        assertEquals(55L, course.minutesUntilEnd(LocalTime.of(9, 0)))
    }

    @Test
    fun `countdown formatter switches from minutes to hours`() {
        assertEquals("1 分钟", formatTodayCountdown(0L))
        assertEquals("45 分钟", formatTodayCountdown(45L))
        assertEquals("1 小时", formatTodayCountdown(60L))
        assertEquals("1 小时 25 分", formatTodayCountdown(85L))
    }

    @Test
    fun `day relation drives contextual phase and en dash time range`() {
        val today = LocalDate.of(2026, 12, 17)
        assertEquals(TodayDayRelation.PAST, todayDayRelation(LocalDate.of(2026, 12, 16), today))
        assertEquals(TodayDayRelation.TODAY, todayDayRelation(today, today))
        assertEquals(TodayDayRelation.FUTURE, todayDayRelation(LocalDate.of(2026, 12, 18), today))

        val course = buildTodayCourses(
            listOf(dayItem(id = 1L, name = "计算机网络实验", startNode = 1, step = 2)),
            slotMap,
        ).single()
        assertEquals("08:30–09:55", course.timeRangeText)
        assertEquals(TodayCoursePhase.DONE, course.phaseFor(LocalTime.of(8, 0), TodayDayRelation.PAST))
        assertEquals(TodayCoursePhase.UPCOMING, course.phaseFor(LocalTime.of(9, 0), TodayDayRelation.FUTURE))
        assertEquals(TodayCoursePhase.ONGOING, course.phaseFor(LocalTime.of(9, 0), TodayDayRelation.TODAY))
    }
}
