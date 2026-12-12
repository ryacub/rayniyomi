package eu.kanade.tachiyomi.ui.history

import eu.kanade.presentation.history.anime.AnimeHistoryUiModel
import eu.kanade.presentation.history.manga.MangaHistoryUiModel
import eu.kanade.tachiyomi.ui.history.anime.AnimeHistoryScreenModel
import eu.kanade.tachiyomi.ui.history.manga.MangaHistoryScreenModel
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

    private fun animeState(vararg rows: AnimeHistoryWithRelations?) = AnimeHistoryScreenModel.State(
        list = rows.map { row ->
            if (row == null) AnimeHistoryUiModel.Header(LocalDate.of(2026, 12, 10)) else AnimeHistoryUiModel.Item(row)
        },
    )

    private fun mangaState(vararg rows: MangaHistoryWithRelations?) = MangaHistoryScreenModel.State(
        list = rows.map { row ->
            if (row == null) MangaHistoryUiModel.Header(LocalDate.of(2026, 12, 10)) else MangaHistoryUiModel.Item(row)
        },
    )

    private fun reselect(
        newUi: Boolean,
        chip: HistoryMedia,
        page: Int,
        anime: AnimeHistoryScreenModel.State,
        manga: MangaHistoryScreenModel.State,
    ): List<String> {
        val resumed = mutableListOf<String>()
        resumeOnReselect(
            newUi = newUi,
            chip = chip,
            page = page,
            animeState = anime,
            mangaState = manga,
            resumeAnime = { animeId, episodeId -> resumed += "anime $animeId $episodeId" },
            resumeManga = { mangaId, chapterId -> resumed += "manga $mangaId $chapterId" },
        )
        return resumed
    }

    private val newerAnime = anime(id = 5, at = millis(2026, 12, 11, 20), animeId = 50, episodeId = 500)

    @Test
    fun `reselect with the switch off on the Manga page resumes only manga even when an anime row is newer`() {
        val resumed =
            reselect(false, HistoryMedia.ALL, 1, animeState(null, newerAnime), mangaState(null, mixedManga[0]))

        assertEquals(listOf("manga 1 10"), resumed)
    }

    @Test
    fun `reselect with the switch off on the Anime page resumes the newest episode`() {
        val resumed =
            reselect(false, HistoryMedia.MANGA, 0, animeState(null, mixedAnime[0]), mangaState(null, mixedManga[0]))

        assertEquals(listOf("anime 1 10"), resumed)
    }

    @Test
    fun `reselect with the switch on and the All chip picks the newer media`() {
        val mangaNewer =
            reselect(true, HistoryMedia.ALL, 0, animeState(null, mixedAnime[0]), mangaState(null, mixedManga[0]))
        val animeNewer =
            reselect(true, HistoryMedia.ALL, 1, animeState(null, newerAnime), mangaState(null, mixedManga[0]))

        assertEquals(listOf("manga 1 10"), mangaNewer)
        assertEquals(listOf("anime 50 500"), animeNewer)
    }

    @Test
    fun `reselect with the switch on follows the chip and ignores the page`() {
        val resumed =
            reselect(true, HistoryMedia.MANGA, 0, animeState(null, newerAnime), mangaState(null, mixedManga[0]))

        assertEquals(listOf("manga 1 10"), resumed)
    }

    @Test
    fun `reselect with a null list or only headers resumes nothing`() {
        val loading =
            reselect(true, HistoryMedia.ALL, 0, AnimeHistoryScreenModel.State(), MangaHistoryScreenModel.State())
        val headersOnly = reselect(true, HistoryMedia.ALL, 0, animeState(null), mangaState(null))

        assertEquals(emptyList<String>(), loading)
        assertEquals(emptyList<String>(), headersOnly)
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
