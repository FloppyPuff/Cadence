package app.cadence.android.domain.model

import androidx.compose.runtime.Immutable
import app.cadence.android.data.local.db.entity.CourseEntity
import app.cadence.android.data.local.db.entity.CourseTimeNodeEntity
import java.time.LocalDate

enum class TermPhase {
    NOT_STARTED,
    IN_SESSION,
    ENDED,
}

@Immutable
data class CurrentWeekInfo(
    val phase: TermPhase,
    /** 视图建议展示的周次（未开学默认 1，已放假默认 totalWeeks） */
    val displayWeek: Int,
    /** 真实算出的周次（未开学为 0，已放假可能大于 totalWeeks） */
    val actualWeek: Int,
    /** 仅当 [phase] == [TermPhase.NOT_STARTED] 时大于 0 */
    val daysUntilStart: Int = 0,
)

@Immutable
data class DayCourseItem(
    val course: CourseEntity,
    val node: CourseTimeNodeEntity,
    val isCurrentWeek: Boolean,
) {
    val startNode: Int get() = node.startNode
    val endNode: Int get() = node.startNode + node.step.coerceAtLeast(1) - 1
}

@Immutable
data class DayScheduleResult(
    val targetDate: LocalDate,
    val effectiveDate: LocalDate,
    val weekNumber: Int,
    val dayOfWeek: Int,
    val isDayOff: Boolean = false,
    val replacedFromDate: LocalDate? = null,
    val swapReason: String? = null,
    val courses: List<DayCourseItem> = emptyList(),
)

@Immutable
data class CourseConflictGroup(
    val primary: DayCourseItem,
    val allItems: List<DayCourseItem>,
    val spanStartNode: Int,
    val spanEndNode: Int,
) {
    val conflictCount: Int get() = (allItems.size - 1).coerceAtLeast(0)
    val hasConflict: Boolean get() = allItems.size > 1
}
