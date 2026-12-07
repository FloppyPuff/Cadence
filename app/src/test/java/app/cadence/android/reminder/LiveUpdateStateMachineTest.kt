package app.cadence.android.reminder

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDateTime

class LiveUpdateStateMachineTest {

    private fun sampleReminder(
        courseId: Long,
        nodeId: Long,
        name: String,
        start: LocalDateTime,
        end: LocalDateTime,
        leadMinutes: Long = 15L,
    ): UpcomingClassReminder {
        return UpcomingClassReminder(
            scheduleId = 1L,
            courseId = courseId,
            nodeId = nodeId,
            courseName = name,
            room = "北2A217",
            teacher = "李老师",
            classStartDateTime = start,
            triggerDateTime = start.minusMinutes(leadMinutes),
            startTimeText = "%02d:%02d".format(start.hour, start.minute),
            endTimeText = "%02d:%02d".format(end.hour, end.minute),
            classEndDateTime = end,
            startNode = 1,
            endNode = 2,
            colorHex = "#4E6AF0",
        )
    }

    @Test
    fun `single class transitions cleanly from Dismiss to PRE_CLASS to IN_CLASS to Dismiss`() {
        val courseA = sampleReminder(
            courseId = 1L,
            nodeId = 101L,
            name = "计算机网络",
            start = LocalDateTime.of(2026, 3, 2, 8, 0),
            end = LocalDateTime.of(2026, 3, 2, 9, 40),
            leadMinutes = 15,
        )

        // 07:40 早于提醒窗口 -> Dismiss
        assertEquals(
            LiveUpdateDecision.Dismiss,
            LiveUpdateStateMachine.resolve(listOf(courseA), LocalDateTime.of(2026, 3, 2, 7, 40)),
        )

        // 07:45 进入课前提醒窗口 -> PRE_CLASS
        val pre = LiveUpdateStateMachine.resolve(listOf(courseA), LocalDateTime.of(2026, 3, 2, 7, 45))
        assertTrue(pre is LiveUpdateDecision.Show)
        assertEquals(LiveUpdatePhase.PRE_CLASS, (pre as LiveUpdateDecision.Show).phase)
        assertEquals(101L, pre.reminder.nodeId)

        // 08:00 整点开课 -> IN_CLASS
        val inClass = LiveUpdateStateMachine.resolve(listOf(courseA), LocalDateTime.of(2026, 3, 2, 8, 0))
        assertTrue(inClass is LiveUpdateDecision.Show)
        assertEquals(LiveUpdatePhase.IN_CLASS, (inClass as LiveUpdateDecision.Show).phase)

        // 09:40 下课瞬间 -> Dismiss
        assertEquals(
            LiveUpdateDecision.Dismiss,
            LiveUpdateStateMachine.resolve(listOf(courseA), LocalDateTime.of(2026, 3, 2, 9, 40)),
        )
    }

    @Test
    fun `adjacent classes hand off smoothly 5 minutes before previous class ends without blank gap`() {
        val courseA = sampleReminder(
            courseId = 1L,
            nodeId = 101L,
            name = "高等数学",
            start = LocalDateTime.of(2026, 3, 2, 8, 0),
            end = LocalDateTime.of(2026, 3, 2, 9, 40),
            leadMinutes = 15,
        )
        val courseB = sampleReminder(
            courseId = 2L,
            nodeId = 102L,
            name = "大学物理",
            start = LocalDateTime.of(2026, 3, 2, 9, 50),
            end = LocalDateTime.of(2026, 3, 2, 11, 30),
            leadMinutes = 15, // triggers at 09:35
        )
        val courses = listOf(courseA, courseB)

        // 09:30：距离 A 下课还有 10 分钟 -> 保持 A 上课中
        val at0930 = LiveUpdateStateMachine.resolve(courses, LocalDateTime.of(2026, 3, 2, 9, 30)) as LiveUpdateDecision.Show
        assertEquals(101L, at0930.reminder.nodeId)
        assertEquals(LiveUpdatePhase.IN_CLASS, at0930.phase)

        // 09:35：距离 A 下课 5 分钟且已进入 B 提醒窗口 -> 平滑交棒给 B 即将上课
        val at0935 = LiveUpdateStateMachine.resolve(courses, LocalDateTime.of(2026, 3, 2, 9, 35)) as LiveUpdateDecision.Show
        assertEquals(102L, at0935.reminder.nodeId)
        assertEquals(LiveUpdatePhase.PRE_CLASS, at0935.phase)

        // 09:42：A 已下课、大课间中 -> 保持 B 即将上课（无空白期、无旧课残留）
        val at0942 = LiveUpdateStateMachine.resolve(courses, LocalDateTime.of(2026, 3, 2, 9, 42)) as LiveUpdateDecision.Show
        assertEquals(102L, at0942.reminder.nodeId)
        assertEquals(LiveUpdatePhase.PRE_CLASS, at0942.phase)

        // 09:50：B 开课 -> B 上课中
        val at0950 = LiveUpdateStateMachine.resolve(courses, LocalDateTime.of(2026, 3, 2, 9, 50)) as LiveUpdateDecision.Show
        assertEquals(102L, at0950.reminder.nodeId)
        assertEquals(LiveUpdatePhase.IN_CLASS, at0950.phase)
    }

    @Test
    fun `early reminder setting does not prematurely hijack ongoing class until handoff lead window`() {
        val courseA = sampleReminder(
            courseId = 1L,
            nodeId = 101L,
            name = "操作系统",
            start = LocalDateTime.of(2026, 3, 2, 8, 0),
            end = LocalDateTime.of(2026, 3, 2, 9, 40),
            leadMinutes = 30,
        )
        val courseB = sampleReminder(
            courseId = 2L,
            nodeId = 102L,
            name = "编译原理",
            start = LocalDateTime.of(2026, 3, 2, 9, 50),
            end = LocalDateTime.of(2026, 3, 2, 11, 30),
            leadMinutes = 30, // triggers early at 09:20 while A still has 20 min left
        )
        val courses = listOf(courseA, courseB)

        // 09:20：B 闹钟触发，但 A 还有 20 分钟才下课 -> 坚守 A 上课中
        val at0920 = LiveUpdateStateMachine.resolve(courses, LocalDateTime.of(2026, 3, 2, 9, 20)) as LiveUpdateDecision.Show
        assertEquals(101L, at0920.reminder.nodeId)
        assertEquals(LiveUpdatePhase.IN_CLASS, at0920.phase)

        // 09:35：到达下课前 5 分钟交棒点 -> 平滑切换为 B 即将上课
        val at0935 = LiveUpdateStateMachine.resolve(courses, LocalDateTime.of(2026, 3, 2, 9, 35)) as LiveUpdateDecision.Show
        assertEquals(102L, at0935.reminder.nodeId)
        assertEquals(LiveUpdatePhase.PRE_CLASS, at0935.phase)

        val handoffs = LiveUpdateStateMachine.computeHandoffBoundaries(courses, handoffLeadMinutes = 5)
        assertEquals(listOf(LocalDateTime.of(2026, 3, 2, 9, 35)), handoffs)
    }

    @Test
    fun `zero-gap back-to-back classes transition cleanly without losing either phase`() {
        val courseA = sampleReminder(
            courseId = 1L,
            nodeId = 101L,
            name = "线代",
            start = LocalDateTime.of(2026, 3, 2, 8, 0),
            end = LocalDateTime.of(2026, 3, 2, 9, 40),
            leadMinutes = 15,
        )
        val courseB = sampleReminder(
            courseId = 2L,
            nodeId = 102L,
            name = "概率论",
            start = LocalDateTime.of(2026, 3, 2, 9, 40),
            end = LocalDateTime.of(2026, 3, 2, 11, 20),
            leadMinutes = 15,
        )
        val courses = listOf(courseA, courseB)

        val at0934 = LiveUpdateStateMachine.resolve(courses, LocalDateTime.of(2026, 3, 2, 9, 34)) as LiveUpdateDecision.Show
        assertEquals(101L, at0934.reminder.nodeId)
        assertEquals(LiveUpdatePhase.IN_CLASS, at0934.phase)

        val at0935 = LiveUpdateStateMachine.resolve(courses, LocalDateTime.of(2026, 3, 2, 9, 35)) as LiveUpdateDecision.Show
        assertEquals(102L, at0935.reminder.nodeId)
        assertEquals(LiveUpdatePhase.PRE_CLASS, at0935.phase)

        val at0940 = LiveUpdateStateMachine.resolve(courses, LocalDateTime.of(2026, 3, 2, 9, 40)) as LiveUpdateDecision.Show
        assertEquals(102L, at0940.reminder.nodeId)
        assertEquals(LiveUpdatePhase.IN_CLASS, at0940.phase)
    }

    @Test
    fun `zero-minute lead time skips pre-class phase and enters IN_CLASS right at bell`() {
        val courseA = sampleReminder(
            courseId = 1L,
            nodeId = 101L,
            name = "离散数学",
            start = LocalDateTime.of(2026, 3, 2, 8, 0),
            end = LocalDateTime.of(2026, 3, 2, 9, 40),
            leadMinutes = 0,
        )

        // 07:55 尚未开课且 0 分钟不提前 -> Dismiss
        assertEquals(
            LiveUpdateDecision.Dismiss,
            LiveUpdateStateMachine.resolve(listOf(courseA), LocalDateTime.of(2026, 3, 2, 7, 55)),
        )

        // 08:00 整点开课 -> 直接进入 IN_CLASS
        val atBell = LiveUpdateStateMachine.resolve(listOf(courseA), LocalDateTime.of(2026, 3, 2, 8, 0)) as LiveUpdateDecision.Show
        assertEquals(LiveUpdatePhase.IN_CLASS, atBell.phase)
        assertEquals(101L, atBell.reminder.nodeId)
    }
}
