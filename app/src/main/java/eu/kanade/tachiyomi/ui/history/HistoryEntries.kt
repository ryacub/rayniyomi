package eu.kanade.tachiyomi.ui.history

import dev.icerock.moko.resources.StringResource
import eu.kanade.tachiyomi.util.lang.toLocalDate
import tachiyomi.domain.history.anime.model.AnimeHistoryWithRelations
import tachiyomi.domain.history.manga.model.MangaHistoryWithRelations
import tachiyomi.i18n.MR
import java.time.LocalDate

sealed interface HistoryEntry {
    val key: String
    val timestamp: Long

    data class Anime(val history: AnimeHistoryWithRelations) : HistoryEntry {
        override val key = "history-anime-${history.id}"
        override val timestamp = history.seenAt?.time ?: 0L
    }

    data class Manga(val history: MangaHistoryWithRelations) : HistoryEntry {
        override val key = "history-manga-${history.id}"
        override val timestamp = history.readAt?.time ?: 0L
    }
}

data class HistoryDateGroup(val date: LocalDate, val entries: List<HistoryEntry>)

fun historyEntries(
    media: HistoryMedia,
    anime: List<AnimeHistoryWithRelations>,
    manga: List<MangaHistoryWithRelations>,
): List<HistoryEntry> {
    val animeEntries = if (media == HistoryMedia.MANGA) emptyList() else anime.map(HistoryEntry::Anime)
    val mangaEntries = if (media == HistoryMedia.ANIME) emptyList() else manga.map(HistoryEntry::Manga)
    return (animeEntries + mangaEntries).sortedByDescending { it.timestamp }
}

fun groupHistoryByDate(entries: List<HistoryEntry>): List<HistoryDateGroup> {
    return entries
        .groupBy { it.timestamp.toLocalDate() }
        .map { (date, dayEntries) -> HistoryDateGroup(date, dayEntries) }
}

fun resumeNewestEntry(
    media: HistoryMedia,
    anime: List<AnimeHistoryWithRelations>,
    manga: List<MangaHistoryWithRelations>,
    resumeAnime: (animeId: Long, episodeId: Long) -> Unit,
    resumeManga: (mangaId: Long, chapterId: Long) -> Unit,
) {
    when (val newest = historyEntries(media, anime, manga).firstOrNull()) {
        is HistoryEntry.Anime -> resumeAnime(newest.history.animeId, newest.history.episodeId)
        is HistoryEntry.Manga -> resumeManga(newest.history.mangaId, newest.history.chapterId)
        null -> Unit
    }
}

fun historyMediaOnScreen(newUi: Boolean, chip: HistoryMedia, page: Int): HistoryMedia {
    return when {
        newUi -> chip
        page == 0 -> HistoryMedia.ANIME
        else -> HistoryMedia.MANGA
    }
}

suspend fun clearAnimeAndMangaHistory(
    clearAnime: suspend () -> Boolean,
    clearManga: suspend () -> Boolean,
): Boolean {
    val animeCleared = clearAnime()
    val mangaCleared = clearManga()
    return animeCleared && mangaCleared
}

fun clearHistoryMessage(cleared: Boolean): StringResource {
    return if (cleared) MR.strings.clear_history_completed else MR.strings.internal_error
}

fun searchBothHistories(
    query: String?,
    searchAnime: (String?) -> Unit,
    searchManga: (String?) -> Unit,
) {
    searchAnime(query)
    searchManga(query)
}
