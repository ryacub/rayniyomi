package tachiyomi.domain.history.anime.interactor

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import tachiyomi.domain.history.anime.repository.AnimeHistoryRepository
import tachiyomi.domain.history.model.DailyActivity
import java.time.LocalDate
import java.time.ZoneId

class GetAnimeDailyActivity(
    private val repository: AnimeHistoryRepository,
) {

    fun subscribe(today: LocalDate, zone: ZoneId): Flow<DailyActivity> {
        return repository.getAnimeHistory("").map { rows ->
            DailyActivity.from(rows.mapNotNull { it.seenAt }, today, zone)
        }
    }
}
