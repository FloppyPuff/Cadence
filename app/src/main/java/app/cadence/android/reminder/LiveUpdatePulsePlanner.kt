package app.cadence.android.reminder

import java.time.Duration
import java.time.LocalDateTime

/**
 * 一次流体云脉冲规划结果：
 * - [decision] 沿用 [LiveUpdateStateMachine] 的单槽位裁决；
 * - [nextPulseAt] 下一次需要唤醒进程刷新进度/相位的时刻（null 表示无需再唤醒）。
 */
data class LiveUpdatePulsePlan(
    val decision: LiveUpdateDecision,
    val nextPulseAt: LocalDateTime?,
)

/**
 * 流体云离散脉冲规划器（纯函数，零 Android 依赖）：
 * - 课前阶段下一跳为开课时刻（用于切到课中态）；
 * - 课中阶段按**锚定 classStart 的 5 分钟网格**推进，天然幂等、不会因重复调用漂移；
 * - 下课 / 无课返回 null，由独立的「下一节课前提醒」闹钟链负责跨天预约。
 */
object LiveUpdatePulsePlanner {

    const val DEFAULT_PULSE_STEP_MINUTES = 5L

    fun plan(
        todayCourses: List<UpcomingClassReminder>,
        now: LocalDateTime,
        pulseStepMinutes: Long = DEFAULT_PULSE_STEP_MINUTES,
    ): LiveUpdatePulsePlan {
        val decision = LiveUpdateStateMachine.resolve(todayCourses, now)
        val step = pulseStepMinutes.coerceAtLeast(1L)
        val nextPulseAt = when (decision) {
            LiveUpdateDecision.Dismiss -> null
            is LiveUpdateDecision.Show -> when (decision.phase) {
                LiveUpdatePhase.PRE_CLASS ->
                    decision.reminder.classStartDateTime.takeIf { it.isAfter(now) }

                LiveUpdatePhase.IN_CLASS ->
                    nextInClassPulse(decision.reminder, now, step)
            }
        }
        return LiveUpdatePulsePlan(decision = decision, nextPulseAt = nextPulseAt)
    }

    /**
     * 课中下一次脉冲 = 下一个 5 分钟网格点；超过 [UpcomingClassReminder.classEndDateTime] 时收敛到下课时刻。
     * 网格锚定 `classStart`（不是 `now + step`），重复规划同一 now 永远得到同一时间点。
     */
    private fun nextInClassPulse(
        reminder: UpcomingClassReminder,
        now: LocalDateTime,
        stepMinutes: Long,
    ): LocalDateTime? {
        val classEnd = reminder.classEndDateTime
        if (!classEnd.isAfter(now)) return null
        val classStart = reminder.classStartDateTime
        val elapsedMinutes = Duration.between(classStart, now).toMinutes().coerceAtLeast(0L)
        val nextGridMinutes = (elapsedMinutes / stepMinutes + 1L) * stepMinutes
        val candidate = classStart.plusMinutes(nextGridMinutes)
        return if (candidate.isBefore(classEnd)) candidate else classEnd
    }

    /**
     * 任务划掉恢复窗口判定：快照标记为活跃且尚未超过有效的到期时刻。
     * 供 [LiveReminderTaskGuardService] 在 `onTaskRemoved` 里毫秒级判断，纯函数可单测。
     */
    fun isLiveWindowActive(
        active: Boolean,
        activeUntilMillis: Long,
        nowMillis: Long,
    ): Boolean = active && nowMillis < activeUntilMillis
}
