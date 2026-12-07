package app.cadence.android.reminder

import java.time.Duration
import java.time.LocalDateTime

/**
 * 流体云实况通知单槽位状态裁决结果。
 */
sealed interface LiveUpdateDecision {
    data class Show(
        val reminder: UpcomingClassReminder,
        val phase: LiveUpdatePhase,
        val effectiveTimeoutEnd: LocalDateTime,
    ) : LiveUpdateDecision

    data object Dismiss : LiveUpdateDecision
}

/**
 * 流体云实况通知纯函数状态机：
 * 统一裁决任意时刻 [now] 应展示「即将上课」「正在上课」还是「收回」，
 * 并处理紧邻课程（如 1-2 节紧接 3-4 节）在上一节下课前 [handoffLeadMinutes] 分钟内的无缝交棒。
 */
object LiveUpdateStateMachine {

    const val DEFAULT_HANDOFF_LEAD_MINUTES = 5L
    private const val BOUNDARY_JITTER_SECONDS = 30L

    fun resolve(
        todayCourses: List<UpcomingClassReminder>,
        now: LocalDateTime,
        handoffLeadMinutes: Long = DEFAULT_HANDOFF_LEAD_MINUTES,
    ): LiveUpdateDecision {
        if (todayCourses.isEmpty()) return LiveUpdateDecision.Dismiss

        val sorted = todayCourses.sortedBy { it.classStartDateTime }

        // 1. 当前正在上的课（允许开课前 30s 闹钟抖动；距下课不足 10s 视为已下课，避免旧课残留）
        val active = sorted.firstOrNull { course ->
            !now.isBefore(course.classStartDateTime.minusSeconds(BOUNDARY_JITTER_SECONDS)) &&
                now.isBefore(course.classEndDateTime.minusSeconds(10))
        }

        // 2. 下一节已进入课前提醒窗口、但尚未开课的课程（排除当前正在上的课）
        val nextPreClass = sorted.firstOrNull { course ->
            val isSameAsActive = active != null &&
                course.courseId == active.courseId &&
                course.nodeId == active.nodeId
            !isSameAsActive &&
                now.isBefore(course.classStartDateTime.minusSeconds(BOUNDARY_JITTER_SECONDS)) &&
                !now.isBefore(course.triggerDateTime.minusSeconds(BOUNDARY_JITTER_SECONDS))
        }

        val handoffSeconds = handoffLeadMinutes.coerceAtLeast(0L) * 60L

        return when {
            active != null && nextPreClass != null -> {
                val remainingSeconds = Duration.between(now, active.classEndDateTime).seconds
                if (remainingSeconds <= handoffSeconds + BOUNDARY_JITTER_SECONDS) {
                    // 距当前课程下课 <= handoffLeadMinutes：平滑提前交棒给下一节「即将上课」
                    LiveUpdateDecision.Show(
                        reminder = nextPreClass,
                        phase = LiveUpdatePhase.PRE_CLASS,
                        effectiveTimeoutEnd = nextPreClass.classEndDateTime,
                    )
                } else {
                    // 当前课程仍剩余较长时间：保持当前课中态，不被过早的提醒抢占
                    LiveUpdateDecision.Show(
                        reminder = active,
                        phase = LiveUpdatePhase.IN_CLASS,
                        effectiveTimeoutEnd = active.classEndDateTime,
                    )
                }
            }

            active != null -> LiveUpdateDecision.Show(
                reminder = active,
                phase = LiveUpdatePhase.IN_CLASS,
                effectiveTimeoutEnd = active.classEndDateTime,
            )

            nextPreClass != null -> LiveUpdateDecision.Show(
                reminder = nextPreClass,
                phase = LiveUpdatePhase.PRE_CLASS,
                effectiveTimeoutEnd = nextPreClass.classEndDateTime,
            )

            else -> LiveUpdateDecision.Dismiss
        }
    }

    /**
     * 计算紧邻课程需要提前交棒的精确唤醒时刻：
     * 当课程 B 的课前提醒窗口与课程 A 的上课区间重叠（或紧邻在 A 下课瞬间）时，
     * 交棒时刻为 max(B.triggerDateTime, A.classEndDateTime - handoffLeadMinutes)。
     */
    fun computeHandoffBoundaries(
        todayCourses: List<UpcomingClassReminder>,
        handoffLeadMinutes: Long = DEFAULT_HANDOFF_LEAD_MINUTES,
    ): List<LocalDateTime> {
        if (todayCourses.size < 2) return emptyList()
        val sorted = todayCourses.sortedBy { it.classStartDateTime }
        val lead = handoffLeadMinutes.coerceAtLeast(0L)
        val result = mutableListOf<LocalDateTime>()

        for (i in 0 until sorted.lastIndex) {
            val current = sorted[i]
            val next = sorted[i + 1]
            // 仅当下一节提醒窗口在当前节下课之前（含下课整点）即已打开，才存在课中交棒点
            if (!next.triggerDateTime.isAfter(current.classEndDateTime)) {
                val desiredHandoff = current.classEndDateTime.minusMinutes(lead)
                val actualHandoff = if (next.triggerDateTime.isAfter(desiredHandoff)) {
                    next.triggerDateTime
                } else {
                    desiredHandoff
                }
                if (actualHandoff.isAfter(current.classStartDateTime) &&
                    !actualHandoff.isAfter(next.classStartDateTime)
                ) {
                    result.add(actualHandoff)
                }
            }
        }
        return result
    }
}
