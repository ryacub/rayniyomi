package eu.kanade.presentation.entries.components

import eu.kanade.tachiyomi.data.download.anime.model.AnimeDownload
import eu.kanade.tachiyomi.data.download.manga.model.MangaDownload
import eu.kanade.tachiyomi.ui.entries.anime.EpisodeList
import eu.kanade.tachiyomi.ui.entries.manga.ChapterList
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test
import tachiyomi.core.common.preference.TriState
import tachiyomi.domain.entries.anime.model.Anime
import tachiyomi.domain.entries.manga.model.Manga
import tachiyomi.domain.entries.manga.model.MangaSourceLink
import tachiyomi.domain.items.chapter.model.Chapter
import tachiyomi.domain.items.chapter.service.getChapterSort
import tachiyomi.domain.items.episode.model.Episode
import tachiyomi.domain.items.episode.service.getEpisodeSort

class EntrySheetCountsTest {

    @Test
    fun `the badge counts rows that are not Any plus the scanlator filter`() {
        activeFilterCount(emptyList()) shouldBe 0
        activeFilterCount(listOf(TriState.DISABLED, TriState.DISABLED)) shouldBe 0
        activeFilterCount(listOf(TriState.ENABLED_IS, TriState.DISABLED, TriState.ENABLED_NOT)) shouldBe 2
        activeFilterCount(
            listOf(TriState.ENABLED_IS, TriState.DISABLED, TriState.ENABLED_NOT),
            scanlatorActive = true,
        ) shouldBe 3
        // A locked Downloaded row is ENABLED_IS and still counts.
        activeFilterCount(listOf(TriState.ENABLED_IS)) shouldBe 1
    }

    @Test
    fun `episode count uses the visible and the full list`() {
        val all = (1..12).map { episodeItem(it.toLong(), it.toDouble(), it.toLong()) }

        episodeShownCount(all.take(5), all) shouldBe ShownCount(5, 12)
        episodeShownCount(emptyList(), all) shouldBe ShownCount(0, 12)
    }

    @Test
    fun `chapter count without a link uses the chapter lists`() {
        val manga = Manga.create().copy(id = 1L)
        val chapters = (1..10).map { chapterItem(it.toLong(), it.toDouble(), it.toLong()) }

        val count = chapterShownCount(
            manga,
            "Source",
            chapters,
            chapters.take(4),
            null,
            null,
            emptyList(),
            null,
        )

        count shouldBe ShownCount(4, 10)
    }

    @Test
    fun `linked chapters count merged rows`() {
        val manga = Manga.create().copy(id = 1L)
        val linked = Manga.create().copy(id = 2L)
        val chapters = listOf(1.0, 2.0, 3.0).mapIndexed { i, n -> chapterItem((i + 1).toLong(), n, i.toLong()) }
        val linkedChapters =
            listOf(2.0, 3.0, 4.0).mapIndexed { i, n -> chapterItem((i + 11).toLong(), n, i.toLong()) }

        val count = chapterShownCount(
            manga,
            "First",
            chapters,
            chapters.take(2),
            linked,
            "Second",
            linkedChapters,
            null,
        )

        count shouldBe ShownCount(2, 4)
        chapterShownCount(
            manga,
            "First",
            chapters,
            chapters.take(2),
            linked,
            "Second",
            linkedChapters,
            MangaSourceLink(1L, 2L),
        ) shouldBe ShownCount(2, 4)
    }

    @Test
    fun `a block is lit exactly when its episode is visible`() {
        val all = (12 downTo 1).map { episodeItem(it.toLong(), it.toDouble(), (12 - it).toLong()) }
        val visible = all.filter { it.id == 1L || it.id == 3L || it.id == 12L }

        val blocks = seasonBlocks(visible, all)

        blocks.size shouldBe 12
        seasonBlocks(emptyList(), all).none { it.lit } shouldBe true
        blocks.map { it.label } shouldBe (1..12).map { it.toString() }
        blocks.map { it.lit } shouldBe (1..12).map { it == 1 || it == 3 || it == 12 }

        val forty = (40 downTo 1).map { episodeItem(it.toLong(), it.toDouble(), (40 - it).toLong()) }
        val fortyBlocks = seasonBlocks(forty.take(10), forty)

        fortyBlocks.size shouldBe 40
        fortyBlocks.map { it.label } shouldBe (1..40).map { it.toString() }
        fortyBlocks.count { it.lit } shouldBe 10
    }

    @Test
    fun `the highest number is at least one`() {
        highestNumber(emptyList()) shouldBe 1.0
        highestNumber(listOf(-1.0, -1.0)) shouldBe 1.0
        highestNumber(listOf(0.5, 12.5)) shouldBe 12.5
        highestNumber(listOf(3.0)) shouldBe 3.0
    }

    @Test
    fun `hidden scanlators ignore names that are not available`() {
        hiddenScanlatorCount(setOf("A", "B", "C"), setOf("B", "X")) shouldBe 1
        hiddenScanlatorCount(setOf("A", "B"), setOf("A", "B")) shouldBe 2
        hiddenScanlatorCount(setOf("A"), emptySet()) shouldBe 0
    }

    @Test
    fun `each episode order label matches the displayed list`() {
        val fixtures = episodeOrderFixtures()
        val expectedFirst = mapOf(
            EntrySortKind.SOURCE to (1L to 3L),
            EntrySortKind.NUMBER to (2L to 1L),
            EntrySortKind.DATE to (2L to 1L),
            EntrySortKind.NAME to (2L to 1L),
        )
        val modes = mapOf(
            EntrySortKind.SOURCE to Anime.EPISODE_SORTING_SOURCE,
            EntrySortKind.NUMBER to Anime.EPISODE_SORTING_NUMBER,
            EntrySortKind.DATE to Anime.EPISODE_SORTING_UPLOAD_DATE,
            EntrySortKind.NAME to Anime.EPISODE_SORTING_ALPHABET,
        )
        for ((kind, mode) in modes) {
            episodeSortKind(mode) shouldBe kind
            val anime = Anime.create().copy(id = 99L, episodeFlags = mode)
            for (descending in listOf(true, false)) {
                val sorted = fixtures.sortedWith(getEpisodeSort(anime, descending))
                val (firstExpected, secondExpected) = expectedFirst.getValue(kind)
                val expected = if (isFirstOrderSelected(kind, descending)) firstExpected else secondExpected
                sorted.first().id shouldBe expected
            }
        }
        episodeSortKind(999L) shouldBe EntrySortKind.SOURCE
    }

    @Test
    fun `each chapter order label matches the displayed list`() {
        val fixtures = chapterOrderFixtures()
        val expectedFirst = mapOf(
            EntrySortKind.SOURCE to (1L to 3L),
            EntrySortKind.NUMBER to (2L to 1L),
            EntrySortKind.DATE to (2L to 1L),
            EntrySortKind.NAME to (2L to 1L),
        )
        val modes = mapOf(
            EntrySortKind.SOURCE to Manga.CHAPTER_SORTING_SOURCE,
            EntrySortKind.NUMBER to Manga.CHAPTER_SORTING_NUMBER,
            EntrySortKind.DATE to Manga.CHAPTER_SORTING_UPLOAD_DATE,
            EntrySortKind.NAME to Manga.CHAPTER_SORTING_ALPHABET,
        )
        for ((kind, mode) in modes) {
            chapterSortKind(mode) shouldBe kind
            val manga = Manga.create().copy(id = 99L, chapterFlags = mode)
            for (descending in listOf(true, false)) {
                val sorted = fixtures.sortedWith(getChapterSort(manga, descending))
                val (firstExpected, secondExpected) = expectedFirst.getValue(kind)
                val expected = if (isFirstOrderSelected(kind, descending)) firstExpected else secondExpected
                sorted.first().id shouldBe expected
            }
        }
        chapterSortKind(999L) shouldBe EntrySortKind.SOURCE
    }

    private fun episodeItem(id: Long, number: Double, sourceOrder: Long) = EpisodeList.Item(
        episode = Episode.create().copy(id = id, episodeNumber = number, sourceOrder = sourceOrder),
        downloadState = AnimeDownload.State.NOT_DOWNLOADED,
        downloadProgress = 0,
    )

    private fun chapterItem(id: Long, number: Double, sourceOrder: Long) = ChapterList.Item(
        chapter = Chapter.create().copy(id = id, chapterNumber = number, sourceOrder = sourceOrder),
        downloadState = MangaDownload.State.NOT_DOWNLOADED,
        downloadProgress = 0,
    )

    private fun episodeOrderFixtures() = listOf(
        Episode.create().copy(id = 1L, sourceOrder = 0L, episodeNumber = 3.0, dateUpload = 100L, name = "Charlie"),
        Episode.create().copy(id = 2L, sourceOrder = 1L, episodeNumber = 1.0, dateUpload = 300L, name = "Alpha"),
        Episode.create().copy(id = 3L, sourceOrder = 2L, episodeNumber = 2.0, dateUpload = 200L, name = "Bravo"),
    )

    private fun chapterOrderFixtures() = listOf(
        Chapter.create().copy(id = 1L, sourceOrder = 0L, chapterNumber = 3.0, dateUpload = 100L, name = "Charlie"),
        Chapter.create().copy(id = 2L, sourceOrder = 1L, chapterNumber = 1.0, dateUpload = 300L, name = "Alpha"),
        Chapter.create().copy(id = 3L, sourceOrder = 2L, chapterNumber = 2.0, dateUpload = 200L, name = "Bravo"),
    )
}
