package app.cadence.android.domain.usecase

import app.cadence.android.data.local.db.entity.CourseEntity
import app.cadence.android.data.local.db.entity.CourseTimeNodeEntity
import app.cadence.android.data.local.db.entity.CourseWithNodes
import app.cadence.android.data.local.db.entity.ScheduleSwapEntity
import app.cadence.android.data.local.db.entity.ScheduleTableEntity
import app.cadence.android.data.local.db.entity.SwapType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class GetDayCoursesUseCaseTest {

    private val useCase = GetDayCoursesUseCase(CalculateCurrentWeekUseCase())

    private val schedule = ScheduleTableEntity(
        id = 1L,
        name = "2026春季学期",
        startDate = "2026-02-23", // Week 1 Monday
        totalWeeks = 20,
        timeTableTemplateId = 1L,
    )

    private val mathCourse = CourseWithNodes(
        course = CourseEntity(id = 10L, scheduleId = 1L, name = "高等数学", colorHex = "#4E6AF0"),
        nodes = listOf(
            CourseTimeNodeEntity(
                id = 101L,
                courseId = 10L,
                dayOfWeek = 1, // Monday
                startNode = 1,
                step = 2,
                weeks = listOf(1, 2, 3, 4),
                room = "教三-201",
                teacher = "张教授",
            ),
            CourseTimeNodeEntity(
                id = 102L,
                courseId = 10L,
                dayOfWeek = 3, // Wednesday
                startNode = 3,
                step = 2,
                weeks = listOf(1, 3, 5), // odd weeks
                room = "教三-205",
                teacher = "张教授",
            ),
        ),
    )

    private val labCourse = CourseWithNodes(
        course = CourseEntity(id = 20L, scheduleId = 1L, name = "计网实验", colorHex = "#0EA5A4"),
        nodes = listOf(
            CourseTimeNodeEntity(
                id = 201L,
                courseId = 20L,
                dayOfWeek = 3, // Wednesday
                startNode = 5,
                step = 2,
                weeks = listOf(2, 4, 6), // even weeks
                room = "实验楼-402",
                teacher = "李老师",
            ),
        ),
    )

    @Test
    fun `normal day filters by weekday and week list`() {
        // Week 2 Wednesday: 2026-03-04
        val result = useCase(
            schedule = schedule,
            coursesWithNodes = listOf(mathCourse, labCourse),
            swaps = emptyList(),
            targetDate = LocalDate.of(2026, 3, 4),
            includeNonCurrentWeek = false,
        )

        assertFalse(result.isDayOff)
        assertNull(result.replacedFromDate)
        assertEquals(2, result.weekNumber)
        assertEquals(3, result.dayOfWeek)
        assertEquals(1, result.courses.size)
        assertEquals("计网实验", result.courses.first().course.name)
        assertTrue(result.courses.first().isCurrentWeek)
    }

    @Test
    fun `includeNonCurrentWeek returns both active and inactive courses sorted with active first`() {
        // Week 2 Wednesday: lab active, math inactive
        val result = useCase(
            schedule = schedule,
            coursesWithNodes = listOf(mathCourse, labCourse),
            swaps = emptyList(),
            targetDate = LocalDate.of(2026, 3, 4),
            includeNonCurrentWeek = true,
        )

        assertEquals(2, result.courses.size)
        assertEquals("计网实验", result.courses[0].course.name)
        assertTrue(result.courses[0].isCurrentWeek)
        assertEquals("高等数学", result.courses[1].course.name)
        assertFalse(result.courses[1].isCurrentWeek)
    }

    @Test
    fun `DAY_OFF swap clears courses and marks holiday without mutating original schedule`() {
        val swap = ScheduleSwapEntity(
            id = 1L,
            scheduleId = 1L,
            targetDate = "2026-02-23", // Week 1 Monday
            swapType = SwapType.DAY_OFF,
            reason = "法定节假日放假",
        )

        val result = useCase(
            schedule = schedule,
            coursesWithNodes = listOf(mathCourse, labCourse),
            swaps = listOf(swap),
            targetDate = LocalDate.of(2026, 2, 23),
            includeNonCurrentWeek = true,
        )

        assertTrue(result.isDayOff)
        assertEquals("法定节假日放假", result.swapReason)
        assertTrue(result.courses.isEmpty())
    }

    @Test
    fun `REPLACE_WITH_DATE redirects Sunday to Week 1 Wednesday schedule`() {
        // Sunday 2026-03-08 borrows Week 1 Wednesday 2026-02-25 (math odd week)
        val swap = ScheduleSwapEntity(
            id = 2L,
            scheduleId = 1L,
            targetDate = "2026-03-08",
            swapType = SwapType.REPLACE_WITH_DATE,
            sourceDate = "2026-02-25",
            reason = "节假日调休补周三课",
        )

        val result = useCase(
            schedule = schedule,
            coursesWithNodes = listOf(mathCourse, labCourse),
            swaps = listOf(swap),
            targetDate = LocalDate.of(2026, 3, 8),
            includeNonCurrentWeek = false,
        )

        assertFalse(result.isDayOff)
        assertEquals(LocalDate.of(2026, 2, 25), result.replacedFromDate)
        assertEquals("节假日调休补周三课", result.swapReason)
        assertEquals(1, result.courses.size)
        assertEquals("高等数学", result.courses.first().course.name)
        assertEquals(102L, result.courses.first().node.id)
    }
}
