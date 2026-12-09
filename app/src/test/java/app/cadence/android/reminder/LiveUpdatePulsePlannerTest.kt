package app.cadence.android.reminder

import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LiveUpdatePulsePlannerTest {

    private val date = LocalDate.of(2026, 12, 9)

    private fun reminder(
        start: String,
        end: String,
        leadMinutes: Long = 10L,
        courseId: Long = 1L,
        nodeId: Long = 1L,
        name: String = "课",
    ): UpcomingClassReminder {
        val classStart = LocalDateTime.of(date, LocalTime.parse(start))
        val classEnd = LocalDateTime.of(date, LocalTime.parse(end))
        return UpcomingClassReminder(
            scheduleId = 1L,
            courseId = courseId,
            nodeId = nodeId,
            courseName = name,
            room = "A101",
            teacher = "",
            classStartDateTime = classStart,
            triggerDateTime = classStart.minusMinutes(leadMinutes),
            startTimeText = start,
            endTimeText = end,
            classEndDateTime = classEnd,
            startNode = 1,
            endNode = 2,
        )
    }

    private fun at(time: String): LocalDateTime = LocalDateTime.of(date, LocalTime.parse(time))

    @Test
    fun `pre class pulse wakes exactly at class start`() {
        val plan = LiveUpdatePulsePlanner.plan(
            todayCourses = listOf(reminder("10:00", "11:40")),
            now = at("09:55"),
        )
        assertTrue(plan.decision is LiveUpdateDecision.Show)
        assertEquals(LiveUpdatePhase.PRE_CLASS, (plan.decision as LiveUpdateDecision.Show).phase)
        assertEquals(at("10:00"), plan.nextPulseAt)
    }

    @Test
    fun `in class pulse advances on a class-start anchored five minute grid`() {
        val courses = listOf(reminder("10:00", "11:40"))

        assertEquals(at("10:05"), LiveUpdatePulsePlanner.plan(courses, at("10:02")).nextPulseAt)
        // 正好落在网格点上时推进到下一个网格点，而不是原地重复
        assertEquals(at("10:10"), LiveUpdatePulsePlanner.plan(courses, at("10:05")).nextPulseAt)
        // 超过最后网格点后收敛到下课时刻
        assertEquals(at("11:40"), LiveUpdatePulsePlanner.plan(courses, at("11:38")).nextPulseAt)
    }

    @Test
    fun `pulse planning is idempotent for the same now`() {
        val courses = listOf(reminder("10:00", "11:40"))
        val first = LiveUpdatePulsePlanner.plan(courses, at("10:07")).nextPulseAt
        val second = LiveUpdatePulsePlanner.plan(courses, at("10:07")).nextPulseAt
        assertEquals(first, second)
        assertEquals(at("10:10"), first)
    }

    @Test
    fun `back to back classes hand off to next pre class and wake at its start`() {
        val first = reminder("10:00", "11:40", courseId = 1L, name = "A")
        val second = reminder("11:40", "13:20", courseId = 2L, nodeId = 2L, name = "B")
        val plan = LiveUpdatePulsePlanner.plan(listOf(first, second), at("11:36"))

        val show = plan.decision as LiveUpdateDecision.Show
        assertEquals(LiveUpdatePhase.PRE_CLASS, show.phase)
        assertEquals(2L, show.reminder.courseId)
        assertEquals(at("11:40"), plan.nextPulseAt)
    }

    @Test
    fun `after class ends pulse is dismissed without scheduling another wakeup`() {
        val courses = listOf(reminder("10:00", "11:40"))
        val plan = LiveUpdatePulsePlanner.plan(courses, at("11:41"))
        assertEquals(LiveUpdateDecision.Dismiss, plan.decision)
        assertNull(plan.nextPulseAt)
    }

    @Test
    fun `empty day dismisses and leaves next class scheduling to the trigger chain`() {
        val plan = LiveUpdatePulsePlanner.plan(emptyList(), at("10:00"))
        assertEquals(LiveUpdateDecision.Dismiss, plan.decision)
        assertNull(plan.nextPulseAt)
    }

    @Test
    fun `live window policy expires exactly at the active-until boundary`() {
        assertTrue(LiveUpdatePulsePlanner.isLiveWindowActive(active = true, activeUntilMillis = 1_000L, nowMillis = 999L))
        assertTrue(!LiveUpdatePulsePlanner.isLiveWindowActive(active = true, activeUntilMillis = 1_000L, nowMillis = 1_000L))
        assertTrue(!LiveUpdatePulsePlanner.isLiveWindowActive(active = false, activeUntilMillis = 1_000L, nowMillis = 500L))
    }
}
