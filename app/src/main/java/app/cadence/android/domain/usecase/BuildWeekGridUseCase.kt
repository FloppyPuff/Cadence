package app.cadence.android.domain.usecase

import androidx.compose.runtime.Immutable
import app.cadence.android.data.local.db.entity.CourseWithNodes
import app.cadence.android.data.local.db.entity.ScheduleSwapEntity
import app.cadence.android.data.local.db.entity.ScheduleTableEntity
import app.cadence.android.domain.model.CourseConflictGroup
import java.time.LocalDate
import javax.inject.Inject

@Immutable
data class WeekDayColumn(
    val date: LocalDate,
    val dayOfWeek: Int,
    val isToday: Boolean,
    val isDayOff: Boolean,
    val isReplaced: Boolean,
    val swapReason: String?,
    val conflictGroups: List<CourseConflictGroup>,
)

@Immutable
data class WeekGridData(
    val weekNumber: Int,
    val monthLabel: String,
    val columns: List<WeekDayColumn>,
)

/**
 * 为周视图指定周次 [weekNumber] 构建完整的各列日期、调休标记与冲突分组课程数据。
 */
class BuildWeekGridUseCase @Inject constructor(
    private val getDayCourses: GetDayCoursesUseCase,
    private val resolveConflicts: ResolveCourseConflictsUseCase,
) {

    operator fun invoke(
        schedule: ScheduleTableEntity,
        coursesWithNodes: List<CourseWithNodes>,
        swaps: List<ScheduleSwapEntity>,
        weekNumber: Int,
        today: LocalDate = LocalDate.now(),
    ): WeekGridData {
        val safeWeek = weekNumber.coerceAtLeast(1)
        val termMonday = LocalDate.parse(schedule.startDate)
        val weekMonday = termMonday.plusWeeks((safeWeek - 1).toLong())

        val showSat = schedule.effectiveShowSaturday
        val showSun = schedule.effectiveShowSunday
        val orderedDates: List<LocalDate> = if (schedule.firstDayOfWeek == 7) {
            // 周日为首日：从该周周日（即 weekMonday 前一天）起排列 7 天
            val weekSunday = weekMonday.minusDays(1)
            (0L..6L).map { weekSunday.plusDays(it) }
        } else {
            (0L..6L).map { weekMonday.plusDays(it) }
        }.filter { date ->
            when (date.dayOfWeek.value) {
                6 -> showSat
                7 -> showSun
                else -> true
            }
        }

        val columns = orderedDates.map { date ->
            val dayResult = getDayCourses(
                schedule = schedule,
                coursesWithNodes = coursesWithNodes,
                swaps = swaps,
                targetDate = date,
                includeNonCurrentWeek = schedule.showNonCurrentWeekCourses,
            )
            WeekDayColumn(
                date = date,
                dayOfWeek = date.dayOfWeek.value,
                isToday = date == today,
                isDayOff = dayResult.isDayOff,
                isReplaced = dayResult.replacedFromDate != null,
                swapReason = dayResult.swapReason,
                conflictGroups = resolveConflicts(
                    dayItems = dayResult.courses,
                    currentWeek = dayResult.weekNumber,
                ),
            )
        }

        val firstDate = orderedDates.firstOrNull() ?: weekMonday
        return WeekGridData(
            weekNumber = safeWeek,
            monthLabel = "${firstDate.monthValue}月",
            columns = columns,
        )
    }
}
