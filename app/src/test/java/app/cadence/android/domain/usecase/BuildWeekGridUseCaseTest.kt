package app.cadence.android.domain.usecase

import app.cadence.android.data.local.db.entity.CourseEntity
import app.cadence.android.data.local.db.entity.CourseTimeNodeEntity
import app.cadence.android.data.local.db.entity.CourseWithNodes
import app.cadence.android.data.local.db.entity.ScheduleAppearance
import app.cadence.android.data.local.db.entity.ScheduleSwapEntity
import app.cadence.android.data.local.db.entity.ScheduleTableEntity
import app.cadence.android.data.local.db.entity.SwapType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class BuildWeekGridUseCaseTest {

    private val useCase = BuildWeekGridUseCase(
        getDayCourses = GetDayCoursesUseCase(CalculateCurrentWeekUseCase()),
        resolveConflicts = ResolveCourseConflictsUseCase(),
    )

    private val baseSchedule = ScheduleTableEntity(
        id = 1L,
        name = "测试学期",
        startDate = "2026-02-23",
        totalWeeks = 20,
        timeTableTemplateId = 1L,
        showWeekend = true,
        showNonCurrentWeekCourses = true,
    )

    @Test
    fun `respects showWeekend false and builds 5 weekday columns`() {
        val grid = useCase(
            schedule = baseSchedule.copy(showWeekend = false),
            coursesWithNodes = emptyList(),
            swaps = emptyList(),
            weekNumber = 1,
            today = LocalDate.of(2026, 2, 25),
        )

        assertEquals(5, grid.columns.size)
        assertEquals(listOf(1, 2, 3, 4, 5), grid.columns.map { it.dayOfWeek })
        assertTrue(grid.columns[2].isToday)
        assertEquals("2月", grid.monthLabel)
    }

    @Test
    fun `marks DAY_OFF swap and groups overlapping courses within a column`() {
        val courses = listOf(
            CourseWithNodes(
                course = CourseEntity(id = 1L, scheduleId = 1L, name = "理论课", colorHex = "#4E6AF0"),
                nodes = listOf(
                    CourseTimeNodeEntity(
                        id = 11L,
                        courseId = 1L,
                        dayOfWeek = 1,
                        startNode = 1,
                        step = 2,
                        weeks = listOf(1),
                    ),
                ),
            ),
            CourseWithNodes(
                course = CourseEntity(id = 2L, scheduleId = 1L, name = "实验课", colorHex = "#0EA5A4"),
                nodes = listOf(
                    CourseTimeNodeEntity(
                        id = 22L,
                        courseId = 2L,
                        dayOfWeek = 1,
                        startNode = 1,
                        step = 2,
                        weeks = listOf(2),
                    ),
                ),
            ),
        )
        val swaps = listOf(
            ScheduleSwapEntity(
                id = 1L,
                scheduleId = 1L,
                targetDate = "2026-02-24", // Week 1 Tuesday
                swapType = SwapType.DAY_OFF,
                reason = "全校运动会",
            ),
        )

        val grid = useCase(
            schedule = baseSchedule,
            coursesWithNodes = courses,
            swaps = swaps,
            weekNumber = 1,
            today = LocalDate.of(2026, 2, 23),
        )

        val monday = grid.columns[0]
        // 理论课为本周课，实验课为非本周课且在同一时段，非本周课自动让位隐藏不制造虚假冲突角标
        assertEquals(1, monday.conflictGroups.size)
        assertEquals(0, monday.conflictGroups.first().conflictCount)
        assertEquals("理论课", monday.conflictGroups.first().primary.course.name)

        val tuesday = grid.columns[1]
        assertTrue(tuesday.isDayOff)
        assertEquals("全校运动会", tuesday.swapReason)
    }

    @Test
    fun `respects independent showSaturday and showSunday flags`() {
        val satOnly = useCase(
            schedule = baseSchedule.copy(
                showWeekend = true,
                appearance = ScheduleAppearance(showSaturday = true, showSunday = false),
            ),
            coursesWithNodes = emptyList(),
            swaps = emptyList(),
            weekNumber = 1,
            today = LocalDate.of(2026, 2, 25),
        )
        assertEquals(listOf(1, 2, 3, 4, 5, 6), satOnly.columns.map { it.dayOfWeek })

        val sunOnly = useCase(
            schedule = baseSchedule.copy(
                showWeekend = true,
                appearance = ScheduleAppearance(showSaturday = false, showSunday = true),
            ),
            coursesWithNodes = emptyList(),
            swaps = emptyList(),
            weekNumber = 1,
            today = LocalDate.of(2026, 2, 25),
        )
        assertEquals(listOf(1, 2, 3, 4, 5, 7), sunOnly.columns.map { it.dayOfWeek })
    }

    @Test
    fun `week 13 hides ended 4-8 week course and displays upcoming course cleanly without conflict`() {
        val courses = listOf(
            CourseWithNodes(
                course = CourseEntity(id = 1L, scheduleId = 1L, name = "文献检索", colorHex = "#E11D48"),
                nodes = listOf(
                    CourseTimeNodeEntity(
                        id = 11L,
                        courseId = 1L,
                        dayOfWeek = 3,
                        startNode = 11,
                        step = 2,
                        weeks = (4..8).toList(),
                    ),
                ),
            ),
            CourseWithNodes(
                course = CourseEntity(id = 2L, scheduleId = 1L, name = "形势与政策B (V)", colorHex = "#3B82F6"),
                nodes = listOf(
                    CourseTimeNodeEntity(
                        id = 22L,
                        courseId = 2L,
                        dayOfWeek = 3,
                        startNode = 11,
                        step = 2,
                        weeks = listOf(14, 15),
                    ),
                ),
            ),
        )

        val grid = useCase(
            schedule = baseSchedule,
            coursesWithNodes = courses,
            swaps = emptyList(),
            weekNumber = 13,
            today = LocalDate.of(2026, 5, 18),
        )

        val wednesday = grid.columns[2]
        assertEquals(1, wednesday.conflictGroups.size)
        assertEquals("形势与政策B (V)", wednesday.conflictGroups.first().primary.course.name)
        assertEquals(0, wednesday.conflictGroups.first().conflictCount)
    }
}
