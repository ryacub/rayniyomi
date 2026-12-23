package tachiyomi.domain.history.model

import java.time.LocalDate
import java.time.ZoneId
import java.util.Date

data class DailyActivity(
    val countByDay: Map<LocalDate, Int>,
    val streakDays: Int,
) {
    companion object {
        fun from(dates: List<Date>, today: LocalDate, zone: ZoneId): DailyActivity {
            val countByDay = dates
                .groupingBy { it.toInstant().atZone(zone).toLocalDate() }
                .eachCount()
            val lastStreakDay = if (today in countByDay) today else today.minusDays(1)
            val streakDays = generateSequence(lastStreakDay) { it.minusDays(1) }
                .takeWhile { it in countByDay }
                .count()
            return DailyActivity(countByDay, streakDays)
        }
    }
}
