package app.cadence.android.domain.usecase

import app.cadence.android.domain.model.TermPhase
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

class CalculateCurrentWeekUseCaseTest {

    private val useCase = CalculateCurrentWeekUseCase()
    private val termStart = LocalDate.of(2026, 2, 23) // Monday

    @Test
    fun `before term start returns NOT_STARTED with days countdown and displayWeek 1`() {
        val result = useCase(
            startDate = termStart,
            totalWeeks = 20,
            today = LocalDate.of(2026, 2, 18),
        )
        assertEquals(TermPhase.NOT_STARTED, result.phase)
        assertEquals(5, result.daysUntilStart)
        assertEquals(1, result.displayWeek)
        assertEquals(0, result.actualWeek)
    }

    @Test
    fun `first day and seventh day both belong to week 1`() {
        val day1 = useCase(termStart, 20, termStart)
        val day7 = useCase(termStart, 20, termStart.plusDays(6))

        assertEquals(TermPhase.IN_SESSION, day1.phase)
        assertEquals(1, day1.actualWeek)
        assertEquals(1, day1.displayWeek)

        assertEquals(TermPhase.IN_SESSION, day7.phase)
        assertEquals(1, day7.actualWeek)
        assertEquals(1, day7.displayWeek)
    }

    @Test
    fun `eighth day advances to week 2 and final day stays IN_SESSION`() {
        val week2Start = useCase(termStart, 20, termStart.plusDays(7))
        val lastDay = useCase(termStart, 20, termStart.plusDays(20L * 7L - 1L))

        assertEquals(2, week2Start.actualWeek)
        assertEquals(TermPhase.IN_SESSION, lastDay.phase)
        assertEquals(20, lastDay.actualWeek)
        assertEquals(20, lastDay.displayWeek)
    }

    @Test
    fun `after totalWeeks returns ENDED clamped to last displayWeek`() {
        val afterTerm = useCase(termStart, 18, termStart.plusWeeks(18))

        assertEquals(TermPhase.ENDED, afterTerm.phase)
        assertEquals(19, afterTerm.actualWeek)
        assertEquals(18, afterTerm.displayWeek)
        assertEquals(0, afterTerm.daysUntilStart)
    }

    @Test
    fun `weekAndDayForDate computes ISO weekday and negative week before term`() {
        assertEquals(1 to 1, useCase.weekAndDayForDate(termStart, termStart))
        assertEquals(2 to 3, useCase.weekAndDayForDate(termStart, termStart.plusDays(9)))
        assertEquals(-1 to 7, useCase.weekAndDayForDate(termStart, termStart.minusDays(1)))
    }
}
