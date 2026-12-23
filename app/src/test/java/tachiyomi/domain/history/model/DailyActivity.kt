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
            return DailyActivity(countByDay = mapOf(today to -1), streakDays = -1)
        }
    }
}
