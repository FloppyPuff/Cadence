package app.cadence.android.domain.usecase

import app.cadence.android.domain.model.CurrentWeekInfo
import app.cadence.android.domain.model.TermPhase
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import javax.inject.Inject

/**
 * 根据开学第一周周一日期 [startDate] 与总周数 [totalWeeks] 计算当前周次与学期阶段。
 */
class CalculateCurrentWeekUseCase @Inject constructor() {

    operator fun invoke(
        startDate: LocalDate,
        totalWeeks: Int,
        today: LocalDate = LocalDate.now(),
    ): CurrentWeekInfo {
        val safeTotalWeeks = totalWeeks.coerceAtLeast(1)
        val daysDiff = ChronoUnit.DAYS.between(startDate, today)
        return when {
            daysDiff < 0L -> CurrentWeekInfo(
                phase = TermPhase.NOT_STARTED,
                displayWeek = 1,
                actualWeek = 0,
                daysUntilStart = (-daysDiff).toInt(),
            )

            else -> {
                val week = (daysDiff / 7L).toInt() + 1
                if (week > safeTotalWeeks) {
                    CurrentWeekInfo(
                        phase = TermPhase.ENDED,
                        displayWeek = safeTotalWeeks,
                        actualWeek = week,
                        daysUntilStart = 0,
                    )
                } else {
                    CurrentWeekInfo(
                        phase = TermPhase.IN_SESSION,
                        displayWeek = week,
                        actualWeek = week,
                        daysUntilStart = 0,
                    )
                }
            }
        }
    }

    /**
     * 计算任意日期在学期中的 `(weekNumber, dayOfWeek)`。
     * `dayOfWeek` 严格对齐 ISO 1=周一 .. 7=周日；
     * 若日期早于 [startDate]，`weekNumber <= 0`。
     */
    fun weekAndDayForDate(
        startDate: LocalDate,
        date: LocalDate,
    ): Pair<Int, Int> {
        val daysDiff = ChronoUnit.DAYS.between(startDate, date)
        val weekNumber = if (daysDiff < 0L) {
            Math.floorDiv(daysDiff, 7L).toInt()
        } else {
            (daysDiff / 7L).toInt() + 1
        }
        val dayOfWeek = date.dayOfWeek.value
        return weekNumber to dayOfWeek
    }
}
