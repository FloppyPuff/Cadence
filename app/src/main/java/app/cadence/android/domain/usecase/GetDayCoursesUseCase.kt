package app.cadence.android.domain.usecase

import app.cadence.android.data.local.db.entity.CourseWithNodes
import app.cadence.android.data.local.db.entity.ScheduleSwapEntity
import app.cadence.android.data.local.db.entity.ScheduleTableEntity
import app.cadence.android.data.local.db.entity.SwapType
import app.cadence.android.domain.model.DayCourseItem
import app.cadence.android.domain.model.DayScheduleResult
import java.time.LocalDate
import javax.inject.Inject

/**
 * 单日课程查询（含法定节假日调休动态覆盖）。
 *
 * 规则：
 * 1. 若存在 `targetDate == date` 的调休记录：
 *    - `DAY_OFF`：返回空课表并附带放假标记与原因，不改动原课表；
 *    - `REPLACE_WITH_DATE`：将查询基准日重定向至 `sourceDate`，再执行常规周次查询。
 * 2. 常规查询：按基准日算出 `(weekNumber, dayOfWeek)`，匹配所有 `dayOfWeek` 相同且满足周次条件的节点。
 */
class GetDayCoursesUseCase @Inject constructor(
    private val calculateCurrentWeek: CalculateCurrentWeekUseCase,
) {

    operator fun invoke(
        schedule: ScheduleTableEntity,
        coursesWithNodes: List<CourseWithNodes>,
        swaps: List<ScheduleSwapEntity>,
        targetDate: LocalDate,
        includeNonCurrentWeek: Boolean = false,
    ): DayScheduleResult {
        val startDate = LocalDate.parse(schedule.startDate)
        val targetIso = targetDate.toString()
        val matchedSwap = swaps.firstOrNull { it.targetDate == targetIso }

        if (matchedSwap?.swapType == SwapType.DAY_OFF) {
            val (weekNumber, dayOfWeek) = calculateCurrentWeek.weekAndDayForDate(startDate, targetDate)
            return DayScheduleResult(
                targetDate = targetDate,
                effectiveDate = targetDate,
                weekNumber = weekNumber,
                dayOfWeek = dayOfWeek,
                isDayOff = true,
                swapReason = matchedSwap.reason.ifBlank { null },
                courses = emptyList(),
            )
        }

        val redirectedDate = if (
            matchedSwap?.swapType == SwapType.REPLACE_WITH_DATE &&
            !matchedSwap.sourceDate.isNullOrBlank()
        ) {
            runCatching { LocalDate.parse(matchedSwap.sourceDate) }.getOrNull()
        } else {
            null
        }

        val effectiveDate = redirectedDate ?: targetDate
        val (weekNumber, dayOfWeek) = calculateCurrentWeek.weekAndDayForDate(startDate, effectiveDate)

        val matchedItems = buildList {
            for (entry in coursesWithNodes) {
                for (node in entry.nodes) {
                    if (node.dayOfWeek != dayOfWeek) continue
                    val isCurrentWeek = weekNumber > 0 && weekNumber in node.weeks
                    if (isCurrentWeek || includeNonCurrentWeek) {
                        add(
                            DayCourseItem(
                                course = entry.course,
                                node = node,
                                isCurrentWeek = isCurrentWeek,
                            ),
                        )
                    }
                }
            }
        }.sortedWith(
            compareByDescending<DayCourseItem> { it.isCurrentWeek }
                .thenBy { it.startNode }
                .thenBy { it.node.id },
        )

        return DayScheduleResult(
            targetDate = targetDate,
            effectiveDate = effectiveDate,
            weekNumber = weekNumber,
            dayOfWeek = dayOfWeek,
            isDayOff = false,
            replacedFromDate = redirectedDate,
            swapReason = matchedSwap?.reason?.ifBlank { null },
            courses = matchedItems,
        )
    }
}
