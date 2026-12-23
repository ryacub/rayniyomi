package tachiyomi.data.history

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import tachiyomi.domain.history.anime.repository.AnimeHistoryRepository
import tachiyomi.domain.history.manga.repository.MangaHistoryRepository
import java.util.Date

fun AnimeHistoryRepository.getSeenDates(): Flow<List<Date>> {
    return getAnimeHistory("").map { rows -> rows.mapNotNull { it.seenAt } }
}

fun MangaHistoryRepository.getReadDates(): Flow<List<Date>> {
    return getMangaHistory("").map { rows -> rows.mapNotNull { it.readAt } }
}
