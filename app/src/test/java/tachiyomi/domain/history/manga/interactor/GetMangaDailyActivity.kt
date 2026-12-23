package tachiyomi.domain.history.manga.interactor

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import tachiyomi.domain.history.manga.repository.MangaHistoryRepository
import tachiyomi.domain.history.model.DailyActivity
import java.time.LocalDate
import java.time.ZoneId

class GetMangaDailyActivity(
    private val repository: MangaHistoryRepository,
) {

    fun subscribe(today: LocalDate, zone: ZoneId): Flow<DailyActivity> {
        return repository.getMangaHistory("").map { rows ->
            DailyActivity.from(rows.mapNotNull { it.readAt }, today, zone)
        }
    }
}
