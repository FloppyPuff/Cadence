package app.cadence.android.reminder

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
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDateTime

class NextClassReminderFinderTest {

    private val finder = NextClassReminderFinder(GetDayCoursesUseCase(CalculateCurrentWeekUseCase()))

    private val schedule = ScheduleTableEntity(
        id = 1L,
        name = "2026测试",
        startDate = "2026-03-02", // Week 1 Monday
        totalWeeks = 20,
        timeTableTemplateId = 1L,
        reminderEnabled = true,
        reminderMinutesBefore = 15,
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
                CourseTimeNodeEntity(102L, 10L, dayOfWeek = 1, startNode = 3, step = 2, weeks = listOf(1, 2), room = "北3A203"),
            ),
        ),
    )

    @Test
    fun `finds next reminder 15 minutes before class and skips already-passed trigger`() {
        // At 07:50, 08:00 class trigger (07:45) has passed -> must pick 10:00 class (trigger 09:45)
        val next = finder.findNextReminder(
            schedule = schedule,
            courses = courses,
            swaps = emptyList(),
            timeSlots = slots,
            now = LocalDateTime.of(2026, 3, 2, 7, 50),
        )

        assertNotNull(next)
        assertEquals(102L, next!!.nodeId)
        assertEquals(LocalDateTime.of(2026, 3, 2, 9, 45), next.triggerDateTime)
    }

    @Test
    fun `skips DAY_OFF holiday and picks next week Monday`() {
        val holiday = ScheduleSwapEntity(
            id = 1L,
            scheduleId = 1L,
            targetDate = "2026-03-02",
            swapType = SwapType.DAY_OFF,
            reason = "放假",
        )
        val next = finder.findNextReminder(
            schedule = schedule,
            courses = courses,
            swaps = listOf(holiday),
            timeSlots = slots,
            now = LocalDateTime.of(2026, 3, 2, 7, 0),
        )

        assertNotNull(next)
        assertEquals(LocalDateTime.of(2026, 3, 9, 7, 45), next!!.triggerDateTime)
    }

    @Test
    fun `findNextWidgetBoundary returns nearest class start, end, or 00 01 midnight`() {
        val beforeClass = finder.findNextWidgetBoundary(
            schedule, courses, emptyList(), slots,
            now = LocalDateTime.of(2026, 3, 2, 7, 30),
        )
        assertEquals(LocalDateTime.of(2026, 3, 2, 8, 0), beforeClass)

        val duringClass = finder.findNextWidgetBoundary(
            schedule, courses, emptyList(), slots,
            now = LocalDateTime.of(2026, 3, 2, 8, 30),
        )
        assertEquals(LocalDateTime.of(2026, 3, 2, 9, 40, 5), duringClass)

        val afterAllClasses = finder.findNextWidgetBoundary(
            schedule, courses, emptyList(), slots,
            now = LocalDateTime.of(2026, 3, 2, 18, 0),
        )
        assertEquals(LocalDateTime.of(2026, 3, 3, 0, 1), afterAllClasses)
    }

    @Test
    fun `findActiveInProgressClass matches live class window and populates period and color metadata`() {
        val activeAtBell = finder.findActiveInProgressClass(
            schedule = schedule,
            courses = courses,
            swaps = emptyList(),
            timeSlots = slots,
            now = LocalDateTime.of(2026, 3, 2, 8, 0),
        )
        assertNotNull(activeAtBell)
        assertEquals(101L, activeAtBell!!.nodeId)
        assertEquals(1, activeAtBell.startNode)
        assertEquals(2, activeAtBell.endNode)
        assertEquals("09:40", activeAtBell.endTimeText)
        assertEquals("#4E6AF0", activeAtBell.colorHex)
        assertEquals(LocalDateTime.of(2026, 3, 2, 9, 40), activeAtBell.classEndDateTime)

        val duringBreak = finder.findActiveInProgressClass(
            schedule = schedule,
            courses = courses,
            swaps = emptyList(),
            timeSlots = slots,
            now = LocalDateTime.of(2026, 3, 2, 9, 50),
        )
        assertNull(duringBreak)
    }

    @Test
    fun `populates subSlots for continuous classes and adds sub-period and handoff boundaries when live update enabled`() {
        val next = finder.findNextReminder(
            schedule = schedule,
            courses = courses,
            swaps = emptyList(),
            timeSlots = slots,
            now = LocalDateTime.of(2026, 3, 2, 7, 0),
        )
        assertNotNull(next)
        assertEquals(2, next!!.subSlots.size)

        // 开启流体云精细边界后：08:30 应先唤醒第 1 节下课边界 08:45，而不是等到 09:40:05
        val subBoundary = finder.findNextWidgetBoundary(
            schedule = schedule,
            courses = courses,
            swaps = emptyList(),
            timeSlots = slots,
            now = LocalDateTime.of(2026, 3, 2, 8, 30),
            includeLiveUpdateSubBoundaries = true,
        )
        assertEquals(LocalDateTime.of(2026, 3, 2, 8, 45), subBoundary)

        // 构造紧邻 10 分钟课间的两节课（08:00-09:40 与 09:50-11:30），验证 09:35 提前交棒边界
        val tightSlots = listOf(
            TimeSlotEntity(1, 1, 1, "08:00", "08:45"),
            TimeSlotEntity(2, 1, 2, "08:55", "09:40"),
            TimeSlotEntity(3, 1, 3, "09:50", "10:35"),
            TimeSlotEntity(4, 1, 4, "10:45", "11:30"),
        )
        val handoffBoundary = finder.findNextWidgetBoundary(
            schedule = schedule,
            courses = courses,
            swaps = emptyList(),
            timeSlots = tightSlots,
            now = LocalDateTime.of(2026, 3, 2, 9, 10),
            includeLiveUpdateSubBoundaries = true,
        )
        assertEquals(LocalDateTime.of(2026, 3, 2, 9, 35), handoffBoundary)
    }

    @Test
    fun `supports 0 to 30 minute lead time including 0-minute bell trigger and clamps above 30`() {
        val zeroLeadSchedule = schedule.copy(reminderMinutesBefore = 0)
        val atZero = finder.findNextReminder(
            schedule = zeroLeadSchedule,
            courses = courses,
            swaps = emptyList(),
            timeSlots = slots,
            now = LocalDateTime.of(2026, 3, 2, 7, 55),
        )
        assertNotNull(atZero)
        assertEquals(LocalDateTime.of(2026, 3, 2, 8, 0), atZero!!.triggerDateTime)

        // 超过 30 分钟时自动钳位至 30 分钟
        val clampedSchedule = schedule.copy(reminderMinutesBefore = 45)
        val clamped = finder.findNextReminder(
            schedule = clampedSchedule,
            courses = courses,
            swaps = emptyList(),
            timeSlots = slots,
            now = LocalDateTime.of(2026, 3, 2, 7, 0),
        )
        assertNotNull(clamped)
        assertEquals(LocalDateTime.of(2026, 3, 2, 7, 30), clamped!!.triggerDateTime)
    }
}
