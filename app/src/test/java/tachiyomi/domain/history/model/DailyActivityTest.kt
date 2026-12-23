package tachiyomi.domain.history.model

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.CsvSource
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.util.Date

class DailyActivityTest {

    private val utc = ZoneId.of("UTC")
    private val warsaw = ZoneId.of("Europe/Warsaw")
    private val today = LocalDate.of(2026, 12, 22)

    private fun date(instant: String) = Date.from(Instant.parse(instant))

    private fun noon(day: LocalDate) = Date.from(day.atTime(12, 0).atZone(utc).toInstant())

    @Test
    fun `entries are counted per day`() {
        val dates = listOf(
            date("2026-12-21T10:00:00Z"),
            date("2026-12-21T20:00:00Z"),
            date("2026-12-22T08:00:00Z"),
        )

        val activity = DailyActivity.from(dates, today, utc)

        assertEquals(mapOf(LocalDate.of(2026, 12, 21) to 2, today to 1), activity.countByDay)
    }

    @Test
    fun `the zone decides the day of a date`() {
        val dates = listOf(date("2026-12-21T23:30:00Z"))

        assertEquals(mapOf(LocalDate.of(2026, 12, 21) to 1), DailyActivity.from(dates, today, utc).countByDay)
        assertEquals(mapOf(LocalDate.of(2026, 12, 22) to 1), DailyActivity.from(dates, today, warsaw).countByDay)
    }

    @ParameterizedTest
    @CsvSource(
        "20 21 22, 3",
        "20 21, 2",
        "20, 0",
        "'', 0",
        "18 19 21 22, 2",
    )
    fun `streak counts the days in a row up to today or yesterday`(days: String, expected: Int) {
        val dates = days.split(' ')
            .filter { it.isNotEmpty() }
            .map { noon(LocalDate.of(2026, 12, it.toInt())) }

        assertEquals(expected, DailyActivity.from(dates, today, utc).streakDays)
    }

    @Test
    fun `a clock change does not break the streak`() {
        val dates = listOf(
            date("2026-03-28T22:30:00Z"),
            date("2026-03-29T00:30:00Z"),
            date("2026-03-29T22:30:00Z"),
        )

        val activity = DailyActivity.from(dates, LocalDate.of(2026, 3, 30), warsaw)

        assertEquals(3, activity.streakDays)
    }

    @Test
    fun `a streak can be longer than 12 weeks`() {
        val dates = (0L until 100L).map { noon(today.minusDays(it)) }

        assertEquals(100, DailyActivity.from(dates, today, utc).streakDays)
    }

    @Test
    fun `a date after today does not add to the streak`() {
        val dates = listOf(21, 22, 23).map { noon(LocalDate.of(2026, 12, it)) }

        assertEquals(2, DailyActivity.from(dates, today, utc).streakDays)
    }
}
