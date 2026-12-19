package app.cadence.android.widget

import app.cadence.android.data.local.db.entity.CourseEntity
import app.cadence.android.data.local.db.entity.CourseTimeNodeEntity
import app.cadence.android.data.local.db.entity.CourseWithNodes
import app.cadence.android.data.local.db.entity.ScheduleSwapEntity
import app.cadence.android.data.local.db.entity.ScheduleTableEntity
import app.cadence.android.data.local.db.entity.SwapType
import app.cadence.android.data.local.db.entity.TimeSlotEntity
import app.cadence.android.domain.usecase.BuildWeekGridUseCase
import app.cadence.android.domain.usecase.CalculateCurrentWeekUseCase
import app.cadence.android.domain.usecase.GetDayCoursesUseCase
import app.cadence.android.domain.usecase.ResolveCourseConflictsUseCase
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDateTime

class WidgetDataMapperTest {

    private val calcWeek = CalculateCurrentWeekUseCase()
    private val getDay = GetDayCoursesUseCase(calcWeek)
    private val buildWeek = BuildWeekGridUseCase(getDay, ResolveCourseConflictsUseCase())
    private val mapper = WidgetDataMapper(calcWeek, getDay, buildWeek)

    private val schedule = ScheduleTableEntity(
        id = 1L,
        name = "2026春季",
        startDate = "2026-03-02", // Week 1 Monday
        totalWeeks = 20,
        timeTableTemplateId = 1L,
    )

    private val slots = listOf(
        TimeSlotEntity(1, 1, 1, "08:00", "08:45"),
        TimeSlotEntity(2, 1, 2, "08:55", "09:40"),
        TimeSlotEntity(3, 1, 3, "10:00", "10:45"),
        TimeSlotEntity(4, 1, 4, "10:55", "11:40"),
    )

    private val courses = listOf(
        CourseWithNodes(
            course = CourseEntity(10L, 1L, "计算机网络A", "#4E6AF0"),
            nodes = listOf(
                CourseTimeNodeEntity(101L, 10L, dayOfWeek = 1, startNode = 1, step = 2, weeks = listOf(1, 2), room = "北3A203"),
            ),
        ),
        CourseWithNodes(
            course = CourseEntity(20L, 1L, "操作系统A", "#0EA5A4"),
            nodes = listOf(
                CourseTimeNodeEntity(201L, 20L, dayOfWeek = 2, startNode = 3, step = 2, weeks = listOf(1, 2), room = "北3C403"),
            ),
        ),
    )

    @Test
    fun `detects IN_PROGRESS class with accurate progress and remaining minutes`() {
        val now = LocalDateTime.of(2026, 3, 2, 8, 50) // 50 min into 100 min class (08:00-09:40)
        val focus = mapper.projectFocus(schedule, courses, emptyList(), slots, WidgetInstanceConfig(), now)

        val focused = focus.focusedCourse
        assertNotNull(focused)
        assertEquals(FocusWidgetState.IN_PROGRESS, focus.state)
        assertEquals(java.time.LocalDate.of(2026, 3, 2), focus.todayDate)
        assertEquals(focus.todayDate, focus.focusDate)
        assertEquals(WidgetCourseStatus.IN_PROGRESS, focused?.status)
        assertEquals(0.5f, focused?.progressFraction ?: 0f, 0.02f)
        assertEquals(50L, focused?.remainingMinutes)
    }

    @Test
    fun `auto switches to tomorrow after all classes today have finished`() {
        val now = LocalDateTime.of(2026, 3, 2, 18, 0) // Monday evening after 09:40
        val day = mapper.projectDay(
            schedule = schedule,
            courses = courses,
            swaps = emptyList(),
            timeSlots = slots,
            config = WidgetInstanceConfig(autoSwitchTomorrow = true),
            now = now,
        )

        assertTrue(day.autoSwitchedToTomorrow)
        assertTrue(day.isTomorrow)
        assertEquals(1, day.visibleCourses.size)
        assertEquals("操作系统A", day.visibleCourses.first().name)

        // When user toggles back to today on the same date, auto-switch stays suppressed for today
        val returnedToToday = mapper.projectDay(
            schedule = schedule,
            courses = courses,
            swaps = emptyList(),
            timeSlots = slots,
            config = WidgetInstanceConfig(
                autoSwitchTomorrow = true,
                suppressAutoTomorrowDate = "2026-03-02",
            ),
            now = now,
        )
        assertFalse(returnedToToday.autoSwitchedToTomorrow)
        assertFalse(returnedToToday.isTomorrow)
        assertEquals(1, returnedToToday.totalCount)
    }

    @Test
    fun `auto switches to tomorrow when today originally has no classes but tomorrow has classes`() {
        // Sunday 2026-03-08 (Week 1 Sun, 0 classes) -> tomorrow is Week 2 Monday (计算机网络A)
        val sunMorning = LocalDateTime.of(2026, 3, 8, 9, 30)
        val day = mapper.projectDay(
            schedule = schedule,
            courses = courses,
            swaps = emptyList(),
            timeSlots = slots,
            config = WidgetInstanceConfig(autoSwitchTomorrow = true),
            now = sunMorning,
        )

        assertTrue(day.autoSwitchedToTomorrow)
        assertTrue(day.isTomorrow)
        assertEquals(2, day.weekNumber)
        assertEquals(1, day.visibleCourses.size)
        assertEquals("计算机网络A", day.visibleCourses.first().name)

        // Manual toggle back to today stays on Sunday for the rest of the day
        val manualToday = mapper.projectDay(
            schedule = schedule,
            courses = courses,
            swaps = emptyList(),
            timeSlots = slots,
            config = WidgetInstanceConfig(
                autoSwitchTomorrow = true,
                suppressAutoTomorrowDate = "2026-03-08",
            ),
            now = sunMorning,
        )
        assertFalse(manualToday.autoSwitchedToTomorrow)
        assertFalse(manualToday.isTomorrow)
        assertTrue(manualToday.visibleCourses.isEmpty())

        // When autoSwitchTomorrow is disabled, stays on Sunday
        val disabledAuto = mapper.projectDay(
            schedule = schedule,
            courses = courses,
            swaps = emptyList(),
            timeSlots = slots,
            config = WidgetInstanceConfig(autoSwitchTomorrow = false),
            now = sunMorning,
        )
        assertFalse(disabledAuto.autoSwitchedToTomorrow)
        assertFalse(disabledAuto.isTomorrow)
        assertTrue(disabledAuto.visibleCourses.isEmpty())
    }

    @Test
    fun `empty day scans ahead up to 14 days to find next upcoming course`() {
        val now = LocalDateTime.of(2026, 3, 4, 9, 0) // Wednesday (no classes Wed-Sun)
        val day = mapper.projectDay(
            schedule = schedule,
            courses = courses,
            swaps = emptyList(),
            timeSlots = slots,
            config = WidgetInstanceConfig(),
            now = now,
        )

        assertTrue(day.visibleCourses.isEmpty())
        val next = day.nextUpcomingSummary
        assertNotNull(next)
        assertEquals("计算机网络A", next?.courseName)
        assertEquals("08:00", next?.startTimeText)
        assertEquals("09:40", next?.endTimeText)
        assertEquals("周一", next?.dayLabel)
        assertEquals("01-02", next?.sectionRange)
        assertEquals("1-2节", next?.nodeRangeText)
        assertEquals("北3A203", next?.room)
    }

    @Test
    fun `swapped day sets swap badge and reflects redirected schedule`() {
        val swap = ScheduleSwapEntity(
            id = 1L,
            scheduleId = 1L,
            targetDate = "2026-03-04", // Wednesday borrows Tuesday
            swapType = SwapType.REPLACE_WITH_DATE,
            sourceDate = "2026-03-03",
            reason = "调休",
        )
        val now = LocalDateTime.of(2026, 3, 4, 8, 0)
        val day = mapper.projectDay(schedule, courses, listOf(swap), slots, WidgetInstanceConfig(), now)

        assertTrue(day.isSwapped)
        assertFalse(day.isDayOff)
        assertEquals("调·按周二", day.swapBadgeText)
        assertEquals("操作系统A", day.visibleCourses.first().name)
    }

    @Test
    fun `projectFocus distinguishes TODAY_FINISHED with tomorrow preview vs no tomorrow classes`() {
        // Monday evening (after 09:40): Tuesday has 操作系统A -> TODAY_FINISHED + hasTomorrowClasses=true
        val monEvening = LocalDateTime.of(2026, 3, 2, 18, 0)
        val focusWithTomorrow = mapper.projectFocus(schedule, courses, emptyList(), slots, WidgetInstanceConfig(), monEvening)
        assertEquals(FocusWidgetState.TODAY_FINISHED, focusWithTomorrow.state)
        assertTrue(focusWithTomorrow.hasTomorrowClasses)
        assertEquals("操作系统A", focusWithTomorrow.focusedCourse?.name)
        assertEquals(java.time.LocalDate.of(2026, 3, 2), focusWithTomorrow.todayDate)
        assertEquals(java.time.LocalDate.of(2026, 3, 3), focusWithTomorrow.focusDate)

        // Tuesday evening (after 11:40): Wednesday has no classes -> TODAY_FINISHED + hasTomorrowClasses=false
        val tueEvening = LocalDateTime.of(2026, 3, 3, 18, 0)
        val focusNoTomorrow = mapper.projectFocus(schedule, courses, emptyList(), slots, WidgetInstanceConfig(), tueEvening)
        assertEquals(FocusWidgetState.TODAY_FINISHED, focusNoTomorrow.state)
        assertFalse(focusNoTomorrow.hasTomorrowClasses)
        assertNull(focusNoTomorrow.focusedCourse)
        assertEquals("计算机网络A", focusNoTomorrow.nextUpcomingSummary?.courseName)
        assertEquals(java.time.DayOfWeek.MONDAY, focusNoTomorrow.nextUpcomingSummary?.date?.dayOfWeek)
    }

    @Test
    fun `projectFocus marks TODAY_EMPTY when day originally has zero classes`() {
        val wedMorning = LocalDateTime.of(2026, 3, 4, 9, 0)
        val focusEmpty = mapper.projectFocus(schedule, courses, emptyList(), slots, WidgetInstanceConfig(), wedMorning)
        assertEquals(FocusWidgetState.TODAY_EMPTY, focusEmpty.state)
        assertNull(focusEmpty.focusedCourse)
        assertEquals("计算机网络A", focusEmpty.nextUpcomingSummary?.courseName)
    }

    @Test
    fun `projectDualDay empty tomorrow scans after tomorrow rather than returning today's remaining course`() {
        // Tuesday 08:30: today still has 操作系统A at 10:00, tomorrow (Wednesday) has no classes
        val tueMorning = LocalDateTime.of(2026, 3, 3, 8, 30)
        val dual = mapper.projectDualDay(schedule, courses, emptyList(), slots, WidgetInstanceConfig(), tueMorning)
        assertEquals(1, dual.today.visibleCourses.size)
        assertTrue(dual.tomorrow.visibleCourses.isEmpty())
        // Next upcoming for tomorrow column must be Week 2 Monday, NOT today's 10:00 操作系统A
        assertEquals("计算机网络A", dual.tomorrow.nextUpcomingSummary?.courseName)
        assertEquals(java.time.LocalDate.of(2026, 3, 9), dual.tomorrow.nextUpcomingSummary?.date)
    }

    @Test
    fun `projectWeek sets unified renderMaxPeriod when actual course endNode exceeds schedule setting`() {
        val compactSchedule = schedule.copy(maxNodesPerDay = 8)
        val lateCourse = courses + CourseWithNodes(
            course = CourseEntity(30L, 1L, "晚间实验", "#D97706"),
            nodes = listOf(
                CourseTimeNodeEntity(301L, 30L, dayOfWeek = 3, startNode = 10, step = 2, weeks = listOf(1), room = "实训101"),
            ),
        )
        val weekProj = mapper.projectWeek(compactSchedule, lateCourse, emptyList(), WidgetInstanceConfig(), java.time.LocalDate.of(2026, 3, 2))
        assertEquals(11, weekProj.renderMaxPeriod)
    }

    @Test
    fun `projectDay distinguishes hideFinished today finished state from truly empty day`() {
        // Monday evening (after 09:40): 1 course today, hidden when hideFinished=true
        val monEvening = LocalDateTime.of(2026, 3, 2, 18, 0)
        val hiddenToday = mapper.projectDay(
            schedule = schedule,
            courses = courses,
            swaps = emptyList(),
            timeSlots = slots,
            config = WidgetInstanceConfig(hideFinished = true, autoSwitchTomorrow = false),
            now = monEvening,
        )
        assertEquals(1, hiddenToday.totalCount)
        assertTrue(hiddenToday.visibleCourses.isEmpty())
        assertTrue(hiddenToday.isTodayFinishedHidden)

        // Wednesday morning: 0 courses scheduled
        val wedMorning = LocalDateTime.of(2026, 3, 4, 9, 0)
        val emptyToday = mapper.projectDay(
            schedule = schedule,
            courses = courses,
            swaps = emptyList(),
            timeSlots = slots,
            config = WidgetInstanceConfig(hideFinished = true, autoSwitchTomorrow = false),
            now = wedMorning,
        )
        assertEquals(0, emptyToday.totalCount)
        assertTrue(emptyToday.visibleCourses.isEmpty())
        assertFalse(emptyToday.isTodayFinishedHidden)
    }
}
