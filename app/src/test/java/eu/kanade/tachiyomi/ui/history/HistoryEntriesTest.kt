package eu.kanade.tachiyomi.ui.history

import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import tachiyomi.domain.entries.anime.model.AnimeCover
import tachiyomi.domain.entries.manga.model.MangaCover
import tachiyomi.domain.history.anime.model.AnimeHistoryWithRelations
import tachiyomi.domain.history.manga.model.MangaHistoryWithRelations
import tachiyomi.i18n.MR
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.util.Date

class HistoryEntriesTest {

    private fun millis(year: Int, month: Int, day: Int, hour: Int): Long =
        LocalDateTime.of(year, month, day, hour, 0).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()

    private fun anime(id: Long, at: Long, animeId: Long = id, episodeId: Long = id * 10) = AnimeHistoryWithRelations(
        id = id,
        episodeId = episodeId,
        animeId = animeId,
        title = "Anime $id",
        episodeNumber = 1.0,
        seenAt = Date(at),
        coverData = AnimeCover(animeId, 1L, true, null, 0L),
    )

    private fun manga(id: Long, at: Long, mangaId: Long = id, chapterId: Long = id * 10) = MangaHistoryWithRelations(
        id = id,
        chapterId = chapterId,
        mangaId = mangaId,
        title = "Manga $id",
        chapterNumber = 1.0,
        readAt = Date(at),
        readDuration = 0L,
        coverData = MangaCover(mangaId, 1L, true, null, 0L),
    )

    private val mixedAnime = listOf(
        anime(id = 1, at = millis(2026, 12, 10, 10)),
        anime(id = 2, at = millis(2026, 12, 8, 9)),
    )
    private val mixedManga = listOf(
        manga(id = 1, at = millis(2026, 12, 10, 12)),
        manga(id = 2, at = millis(2026, 12, 9, 9)),
    )

    @Test
    fun `All merges anime and manga rows newest first`() {
        val keys = historyEntries(HistoryMedia.ALL, mixedAnime, mixedManga).map { it.key }

        assertEquals(
            listOf("history-manga-1", "history-anime-1", "history-manga-2", "history-anime-2"),
            keys,
        )
    }

    @Test
    fun `Anime keeps only anime rows and Manga keeps only manga rows`() {
        val animeKeys = historyEntries(HistoryMedia.ANIME, mixedAnime, mixedManga).map { it.key }
        val mangaKeys = historyEntries(HistoryMedia.MANGA, mixedAnime, mixedManga).map { it.key }

        assertEquals(listOf("history-anime-1", "history-anime-2"), animeKeys)
        assertEquals(listOf("history-manga-1", "history-manga-2"), mangaKeys)
    }

    @Test
    fun `an anime row and a manga row with the same id have distinct keys`() {
        val at = millis(2026, 12, 10, 10)
        val keys = historyEntries(HistoryMedia.ALL, listOf(anime(1, at)), listOf(manga(1, at))).map { it.key }

        assertEquals(setOf("history-anime-1", "history-manga-1"), keys.toSet())
        assertNotEquals(keys[0], keys[1])
    }

    @Test
    fun `groupHistoryByDate makes one group per local date with mixed media in one group`() {
        val groups = groupHistoryByDate(historyEntries(HistoryMedia.ALL, mixedAnime, mixedManga))

        assertEquals(
            listOf(LocalDate.of(2026, 12, 10), LocalDate.of(2026, 12, 9), LocalDate.of(2026, 12, 8)),
            groups.map { it.date },
        )
        assertEquals(
            listOf("history-manga-1", "history-anime-1"),
            groups.first().entries.map { it.key },
        )
    }

    @Test
    fun `All resume opens the newest row across both media`() {
        val resumed = mutableListOf<String>()

        resumeNewestEntry(
            media = HistoryMedia.ALL,
            anime = mixedAnime,
            manga = mixedManga,
            resumeAnime = { animeId, episodeId -> resumed += "anime $animeId $episodeId" },
            resumeManga = { mangaId, chapterId -> resumed += "manga $mangaId $chapterId" },
        )

        assertEquals(listOf("manga 1 10"), resumed)
    }

    @Test
    fun `Manga resume never opens an episode even when an anime row is newer`() {
        val newerAnime = listOf(anime(id = 5, at = millis(2026, 12, 11, 20), animeId = 50, episodeId = 500))
        val resumed = mutableListOf<String>()

        resumeNewestEntry(
            media = HistoryMedia.MANGA,
            anime = newerAnime,
            manga = mixedManga,
            resumeAnime = { animeId, episodeId -> resumed += "anime $animeId $episodeId" },
            resumeManga = { mangaId, chapterId -> resumed += "manga $mangaId $chapterId" },
        )

        assertEquals(listOf("manga 1 10"), resumed)
    }

    @Test
    fun `Anime resume opens the newest episode`() {
        val resumed = mutableListOf<String>()

        resumeNewestEntry(
            media = HistoryMedia.ANIME,
            anime = mixedAnime,
            manga = mixedManga,
            resumeAnime = { animeId, episodeId -> resumed += "anime $animeId $episodeId" },
            resumeManga = { mangaId, chapterId -> resumed += "manga $mangaId $chapterId" },
        )

        assertEquals(listOf("anime 1 10"), resumed)
    }

    @Test
    fun `resume with no rows opens nothing`() {
        var calls = 0

        resumeNewestEntry(
            media = HistoryMedia.ALL,
            anime = emptyList(),
            manga = emptyList(),
            resumeAnime = { _, _ -> calls++ },
            resumeManga = { _, _ -> calls++ },
        )

        assertEquals(0, calls)
    }

    @Test
    fun `the media on screen follows the chip with the new interface and the page without it`() {
        assertEquals(HistoryMedia.ALL, historyMediaOnScreen(newUi = true, chip = HistoryMedia.ALL, page = 1))
        assertEquals(HistoryMedia.MANGA, historyMediaOnScreen(newUi = true, chip = HistoryMedia.MANGA, page = 0))
        assertEquals(HistoryMedia.ANIME, historyMediaOnScreen(newUi = false, chip = HistoryMedia.MANGA, page = 0))
        assertEquals(HistoryMedia.MANGA, historyMediaOnScreen(newUi = false, chip = HistoryMedia.ANIME, page = 1))
    }

    @Test
    fun `clearing both media runs both clears even when the first fails`() = runTest {
        var mangaCleared = false

        val result = clearAnimeAndMangaHistory(
            clearAnime = { false },
            clearManga = {
                mangaCleared = true
                true
            },
        )

        assertTrue(mangaCleared)
        assertEquals(false, result)
    }

    @Test
    fun `clearing both media succeeds only when both clears succeed`() = runTest {
        assertEquals(true, clearAnimeAndMangaHistory(clearAnime = { true }, clearManga = { true }))
        assertEquals(false, clearAnimeAndMangaHistory(clearAnime = { true }, clearManga = { false }))
        assertEquals(false, clearAnimeAndMangaHistory(clearAnime = { false }, clearManga = { false }))
    }

    @Test
    fun `the clear message is History deleted on success and internal error on failure`() {
        assertEquals(MR.strings.clear_history_completed, clearHistoryMessage(cleared = true))
        assertEquals(MR.strings.internal_error, clearHistoryMessage(cleared = false))
    }

    @Test
    fun `one search query reaches both media`() {
        val anime = mutableListOf<String?>()
        val manga = mutableListOf<String?>()

        searchBothHistories("frieren", { anime += it }, { manga += it })
        searchBothHistories(null, { anime += it }, { manga += it })

        assertEquals(listOf("frieren", null), anime)
        assertEquals(listOf("frieren", null), manga)
    }
}
