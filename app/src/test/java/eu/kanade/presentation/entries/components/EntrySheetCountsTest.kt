package eu.kanade.presentation.entries.components

import aniyomi.domain.anime.SeasonAnime
import dev.icerock.moko.resources.StringResource
import eu.kanade.domain.base.BasePreferences
import eu.kanade.presentation.entries.anime.seasonFilterSummary
import eu.kanade.tachiyomi.animesource.model.SAnime
import eu.kanade.tachiyomi.data.download.anime.model.AnimeDownload
import eu.kanade.tachiyomi.data.download.manga.model.MangaDownload
import eu.kanade.tachiyomi.di.testAppGraph
import eu.kanade.tachiyomi.ui.entries.anime.AnimeScreenModel
import eu.kanade.tachiyomi.ui.entries.anime.AnimeSeasonItem
import eu.kanade.tachiyomi.ui.entries.anime.EpisodeList
import eu.kanade.tachiyomi.ui.entries.common.EntryNumberRange
import eu.kanade.tachiyomi.ui.entries.manga.ChapterList
import eu.kanade.tachiyomi.ui.entries.manga.MangaScreenModel
import io.kotest.matchers.shouldBe
import io.mockk.every
import io.mockk.mockk
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import tachiyomi.core.common.preference.InMemoryPreferenceStore
import tachiyomi.core.common.preference.TriState
import tachiyomi.domain.entries.anime.model.Anime
import tachiyomi.domain.entries.manga.model.Manga
import tachiyomi.domain.items.chapter.model.Chapter
import tachiyomi.domain.items.chapter.service.getChapterSort
import tachiyomi.domain.items.episode.model.Episode
import tachiyomi.domain.items.episode.service.getEpisodeSort
import tachiyomi.domain.items.season.service.getSeasonSortComparator
import tachiyomi.i18n.MR
import tachiyomi.i18n.aniyomi.AYMR
import tachiyomi.source.local.entries.anime.LocalAnimeSource
import tachiyomi.source.local.entries.manga.LocalMangaSource

class EntrySheetCountsTest {

    private val oneToHundred = EntryNumberRange(1, 100)
    private val threeWords = listOf(MR.strings.all, MR.strings.label_downloaded, MR.strings.action_reset)

    @BeforeEach
    fun setUp() {
        every { testAppGraph.basePreferences } returns BasePreferences(mockk(relaxed = true), InMemoryPreferenceStore())
    }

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
    fun `the badge counts the range once`() {
        activeFilterCount(emptyList(), rangeActive = true) shouldBe 1
        activeFilterCount(listOf(TriState.ENABLED_NOT), scanlatorActive = true, rangeActive = true) shouldBe 3
    }

    @Test
    fun `each episode half equals the list with only that filter`() {
        val episodes = mixedEpisodes()
        for (source in listOf(NORMAL_SOURCE, LocalAnimeSource.ID)) {
            val anime = Anime.create().copy(id = 1L, source = source)
            fun shown(flag: Long) = animeState(anime.copy(episodeFlags = flag), episodes).processedEpisodes.size

            episodeHalfCounts(anime, episodes) shouldBe EpisodeHalfCounts(
                unseen = HalfCounts(shown(Anime.EPISODE_SHOW_UNSEEN), shown(Anime.EPISODE_SHOW_SEEN)),
                downloaded = HalfCounts(
                    shown(Anime.EPISODE_SHOW_DOWNLOADED),
                    shown(Anime.EPISODE_SHOW_NOT_DOWNLOADED),
                ),
                bookmarked = HalfCounts(
                    shown(Anime.EPISODE_SHOW_BOOKMARKED),
                    shown(Anime.EPISODE_SHOW_NOT_BOOKMARKED),
                ),
                filler = HalfCounts(
                    shown(Anime.EPISODE_SHOW_FILLERMARKED),
                    shown(Anime.EPISODE_SHOW_NOT_FILLERMARKED),
                ),
            )
        }
        val normal = Anime.create().copy(id = 1L, source = NORMAL_SOURCE)
        episodeHalfCounts(normal, episodes) shouldBe EpisodeHalfCounts(
            unseen = HalfCounts(4, 3),
            downloaded = HalfCounts(2, 5),
            bookmarked = HalfCounts(1, 6),
            filler = HalfCounts(5, 2),
        )
        episodeHalfCounts(normal.copy(source = LocalAnimeSource.ID), episodes).downloaded shouldBe HalfCounts(7, 0)
    }

    @Test
    fun `each chapter half equals the list with only that filter`() {
        val chapters = mixedChapters()
        val normal = Manga.create().copy(id = 1L, source = NORMAL_SOURCE)
        val partner = Manga.create().copy(id = 2L, source = 8L, chapterFlags = Manga.CHAPTER_SHOW_UNREAD)
        // Chapter 5 is read here and unread at the partner.
        val partnerChapters = listOf(
            chapterItem(21L, 5.0, 0L),
            chapterItem(22L, 20.0, 1L),
            chapterItem(23L, 21.0, 2L).let { it.copy(chapter = it.chapter.copy(read = true)) },
        )
        val cases = listOf(
            mangaState(normal, chapters),
            mangaState(normal.copy(source = LocalMangaSource.ID), chapters),
            mangaState(normal, chapters.drop(2)).copy(
                availableScanlators = setOf("Hidden"),
                excludedScanlators = setOf("Hidden"),
            ),
            mangaState(normal, chapters).copy(linkedManga = partner, linkedChapters = partnerChapters),
        )

        val counts = cases.map { state ->
            fun shown(flag: Long) = state.copy(manga = state.manga.copy(chapterFlags = flag)).processedChapters.size
            val counts = chapterHalfCounts(state.manga, state.chapters, state.linkedManga, state.linkedChapters)
            counts shouldBe ChapterHalfCounts(
                unread = HalfCounts(shown(Manga.CHAPTER_SHOW_UNREAD), shown(Manga.CHAPTER_SHOW_READ)),
                downloaded = HalfCounts(
                    shown(Manga.CHAPTER_SHOW_DOWNLOADED),
                    shown(Manga.CHAPTER_SHOW_NOT_DOWNLOADED),
                ),
                bookmarked = HalfCounts(
                    shown(Manga.CHAPTER_SHOW_BOOKMARKED),
                    shown(Manga.CHAPTER_SHOW_NOT_BOOKMARKED),
                ),
            )
            counts
        }

        counts[0] shouldBe ChapterHalfCounts(HalfCounts(4, 3), HalfCounts(2, 5), HalfCounts(1, 6))
        counts[1].downloaded shouldBe HalfCounts(7, 0)
        counts[3].unread shouldBe HalfCounts(6, 4)
        for (state in listOf(cases[0], cases[3])) {
            val stored = state.manga.copy(chapterFlags = Manga.CHAPTER_SHOW_READ)
            chapterHalfCounts(stored, state.chapters, state.linkedManga, state.linkedChapters) shouldBe
                chapterHalfCounts(state.manga, state.chapters, state.linkedManga, state.linkedChapters)
        }
    }

    @Test
    fun `half counts ignore the stored filters`() {
        val episodes = mixedEpisodes()
        val chapters = mixedChapters()
        val anime = Anime.create().copy(id = 1L, source = NORMAL_SOURCE)
        val manga = Manga.create().copy(id = 1L, source = NORMAL_SOURCE)
        val animeFlags = Anime.EPISODE_SHOW_SEEN or Anime.EPISODE_SHOW_DOWNLOADED
        val mangaFlags = Manga.CHAPTER_SHOW_READ or Manga.CHAPTER_SHOW_DOWNLOADED

        episodeHalfCounts(anime.copy(episodeFlags = animeFlags), episodes) shouldBe episodeHalfCounts(anime, episodes)
        chapterHalfCounts(manga.copy(chapterFlags = mangaFlags), chapters, null, emptyList()) shouldBe
            chapterHalfCounts(manga, chapters, null, emptyList())
    }

    @Test
    fun `chapter row numbers count merged rows`() {
        val linked = Manga.create().copy(id = 2L)
        val ten = (1..10).map { chapterItem(it.toLong(), it.toDouble(), it.toLong()) }
        val chapters = listOf(1.0, 2.0, 3.0).mapIndexed { i, n -> chapterItem((i + 1).toLong(), n, i.toLong()) }
        val linkedChapters = listOf(2.0, 3.0, 4.0).mapIndexed { i, n -> chapterItem((i + 11).toLong(), n, i.toLong()) }

        chapterRowNumbers(ten, null, emptyList()).size shouldBe 10
        chapterRowNumbers(chapters, linked, linkedChapters).size shouldBe 4
    }

    @Test
    fun `the first header rule that fits wins`() {
        fun line(shown: Int, words: Int = 0, downloadedOnly: Boolean = false, hidden: Int = 0) =
            entryFilterSummary(ShownCount(shown, 10), threeWords.take(words), downloadedOnly, null, hidden).line

        line(shown = 0, words = 2) shouldBe FilterHeaderLine.NoneMatches(threeWords[0], threeWords[1])
        line(shown = 0, words = 1) shouldBe FilterHeaderLine.OfTotal
        line(shown = 0, words = 3) shouldBe FilterHeaderLine.OfTotal
        line(shown = 3, words = 2) shouldBe FilterHeaderLine.OfTotal
        line(shown = 3, words = 1, downloadedOnly = true) shouldBe FilterHeaderLine.DownloadedOnly
        line(shown = 3, words = 2, downloadedOnly = true) shouldBe FilterHeaderLine.OfTotal
        line(shown = 10, hidden = 2) shouldBe FilterHeaderLine.ScanlatorsHidden(2)
        line(shown = 3, words = 1, hidden = 2) shouldBe FilterHeaderLine.OfTotal
        line(shown = 10) shouldBe FilterHeaderLine.AllShown
        line(shown = 3, words = 1) shouldBe FilterHeaderLine.OfTotal

        line(shown = 10, words = 1, downloadedOnly = true, hidden = 2) shouldBe FilterHeaderLine.DownloadedOnly
        line(shown = 10, words = 1, downloadedOnly = true) shouldBe FilterHeaderLine.DownloadedOnly
    }

    @Test
    fun `a range turns the reason line off`() {
        fun line(shown: Int, words: Int, downloadedOnly: Boolean) = entryFilterSummary(
            ShownCount(shown, 10),
            threeWords.take(words),
            downloadedOnly,
            oneToHundred,
        ).line

        line(shown = 0, words = 2, downloadedOnly = false) shouldBe FilterHeaderLine.OfTotal
        line(shown = 3, words = 1, downloadedOnly = true) shouldBe FilterHeaderLine.OfTotal
    }

    @Test
    fun `an empty title reads of zero`() {
        val summary = entryFilterSummary(ShownCount(0, 0), threeWords.take(2), false, null, hiddenScanlators = 1)

        summary.line shouldBe FilterHeaderLine.OfTotal
        summary.total shouldBe 0
        summary.showRangeRow shouldBe false
    }

    @Test
    fun `reset has nothing to do with only the locked pair`() {
        fun enabled(words: Int, downloadedOnly: Boolean) =
            entryFilterSummary(ShownCount(3, 10), threeWords.take(words), downloadedOnly, null).resetEnabled

        enabled(words = 0, downloadedOnly = false) shouldBe false
        enabled(words = 1, downloadedOnly = false) shouldBe true
        enabled(words = 1, downloadedOnly = true) shouldBe false
        enabled(words = 2, downloadedOnly = true) shouldBe true
    }

    @Test
    fun `reset is on with a range`() {
        entryFilterSummary(ShownCount(3, 10), emptyList(), false, oneToHundred).resetEnabled shouldBe true
        entryFilterSummary(ShownCount(3, 10), threeWords.take(1), true, oneToHundred).resetEnabled shouldBe true
    }

    @Test
    fun `the range row starts at 101 rows`() {
        entryFilterSummary(ShownCount(100, 100), emptyList(), false, null).showRangeRow shouldBe false
        entryFilterSummary(ShownCount(101, 101), emptyList(), false, null).showRangeRow shouldBe true
    }

    @Test
    fun `a range keeps the row at 12 rows`() {
        entryFilterSummary(ShownCount(12, 12), emptyList(), false, oneToHundred).showRangeRow shouldBe true
    }

    @Test
    fun `the range label follows the held and the visible items`() {
        val linked = Manga.create().copy(id = 2L)
        val chapters = listOf(1.0, 2.0, 150.0).mapIndexed { i, n -> chapterItem((i + 1).toLong(), n, i.toLong()) }
        val linkedChapters = listOf(2.0, 151.0).mapIndexed { i, n -> chapterItem((i + 11).toLong(), n, i.toLong()) }
        val rowSets = listOf(
            chapterRowNumbers(chapters, null, emptyList()),
            chapterRowNumbers(chapters, linked, linkedChapters),
        )

        for (rows in rowSets) {
            fun label(range: EntryNumberRange, visible: List<Double>) = rangePreview(RangeRows(rows, visible), range)

            label(EntryNumberRange(500, 600), rows) shouldBe RangePreview(0, RangePartLabel.NONE_IN_RANGE)
            label(oneToHundred, rows.filter { it > 100.0 }) shouldBe RangePreview(0, RangePartLabel.HIDDEN_BY_FILTERS)
            label(oneToHundred, rows) shouldBe RangePreview(2, RangePartLabel.PICK_A_PART)
        }
        rangePreview(RangeRows(), null) shouldBe RangePreview(0, RangePartLabel.NONE_IN_RANGE)
    }

    @Test
    fun `the button count equals the list after the range`() {
        val anime = Anime.create().copy(id = 1L, episodeFlags = Anime.EPISODE_SHOW_UNSEEN)
        val state = animeState(anime, mixedEpisodes())
        val rows = RangeRows(
            all = state.episodes.map { it.episode.episodeNumber },
            beforeRange = state.episodesBeforeRange.map { it.episode.episodeNumber },
        )

        for (range in listOf(EntryNumberRange(1, 3), EntryNumberRange(4, null), EntryNumberRange(50, null), null)) {
            rangePreview(rows, range).count shouldBe state.copy(episodeRange = range).processedEpisodes.size
        }
    }

    @Test
    fun `the button count equals the chapter list after the range`() {
        val unread = Manga.create().copy(id = 1L, source = NORMAL_SOURCE, chapterFlags = Manga.CHAPTER_SHOW_UNREAD)
        val partner = Manga.create().copy(id = 2L, source = 8L, chapterFlags = Manga.CHAPTER_SHOW_UNREAD)
        // Chapter 3 merges with a row here. Chapter 20 is only at the partner.
        val partnerChapters = listOf(chapterItem(21L, 3.0, 0L), chapterItem(22L, 20.0, 1L))
        val states = listOf(
            mangaState(unread, mixedChapters()),
            mangaState(unread, mixedChapters()).copy(linkedManga = partner, linkedChapters = partnerChapters),
        )
        val ranges = listOf(EntryNumberRange(1, 3), EntryNumberRange(4, null), EntryNumberRange(50, null), null)

        val counts = states.map { state ->
            val rows = RangeRows(
                all = chapterRowNumbers(state.chapters, state.linkedManga, state.linkedChapters),
                beforeRange = state.chaptersBeforeRange.map { it.chapter.chapterNumber },
            )
            ranges.map { range ->
                val count = rangePreview(rows, range).count
                count shouldBe state.copy(chapterRange = range).processedChapters.size
                count
            }
        }

        counts shouldBe listOf(listOf(3, 1, 0, 4), listOf(3, 2, 0, 5))
    }

    @Test
    fun `blocks hold an item`() {
        rangeBlocks(listOf(0.0, -1.0, 0.5)) shouldBe emptyList()
        rangeBlocks(listOf(100.5)) shouldBe listOf(EntryNumberRange(1, 100))
        rangeBlocks(listOf(101.0)) shouldBe listOf(EntryNumberRange(101, 200))
        rangeBlocks(listOf(20_240_101.0)) shouldBe listOf(EntryNumberRange(20_240_101, 20_240_200))
        rangeBlocks(listOf(350.0, 1.0, 2.0)) shouldBe listOf(EntryNumberRange(1, 100), EntryNumberRange(301, 400))
        rangeBlocks(listOf(999_999_999.0, 1_000_000_000.0)) shouldBe
            listOf(EntryNumberRange(999_999_901, 1_000_000_000))
    }

    @Test
    fun `episode count uses the visible and the full list`() {
        val all = (1..12).map { episodeItem(it.toLong(), it.toDouble(), it.toLong()) }

        episodeShownCount(all.take(5), all) shouldBe ShownCount(5, 12)
        episodeShownCount(emptyList(), all) shouldBe ShownCount(0, 12)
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
    fun `episode order text names the order of the sorted list`() {
        val fixtures = episodeOrderFixtures()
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
                val first = fixtures.sortedWith(getEpisodeSort(anime, descending)).first()
                val expected: StringResource = when (kind) {
                    EntrySortKind.NUMBER -> if (first.episodeNumber == fixtures.minOf { it.episodeNumber }) {
                        AYMR.strings.entry_sheet_number_ascending
                    } else {
                        AYMR.strings.entry_sheet_number_descending
                    }
                    EntrySortKind.DATE -> if (first.dateUpload == fixtures.minOf { it.dateUpload }) {
                        AYMR.strings.entry_sheet_oldest_first
                    } else {
                        AYMR.strings.entry_sheet_newest_first
                    }
                    EntrySortKind.SOURCE -> if (first.sourceOrder == fixtures.minOf { it.sourceOrder }) {
                        AYMR.strings.entry_sheet_first_to_last
                    } else {
                        AYMR.strings.entry_sheet_last_to_first
                    }
                    EntrySortKind.NAME -> if (first.name == fixtures.minOf { it.name }) {
                        AYMR.strings.entry_sheet_a_to_z
                    } else {
                        AYMR.strings.entry_sheet_z_to_a
                    }
                }
                sortOrderText(kind, descending) shouldBe expected
            }
        }
        episodeSortKind(999L) shouldBe EntrySortKind.SOURCE
    }

    @Test
    fun `chapter order text names the order of the sorted list`() {
        val fixtures = chapterOrderFixtures()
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
                val first = fixtures.sortedWith(getChapterSort(manga, descending)).first()
                val expected: StringResource = when (kind) {
                    EntrySortKind.NUMBER -> if (first.chapterNumber == fixtures.minOf { it.chapterNumber }) {
                        AYMR.strings.entry_sheet_number_ascending
                    } else {
                        AYMR.strings.entry_sheet_number_descending
                    }
                    EntrySortKind.DATE -> if (first.dateUpload == fixtures.minOf { it.dateUpload }) {
                        AYMR.strings.entry_sheet_oldest_first
                    } else {
                        AYMR.strings.entry_sheet_newest_first
                    }
                    EntrySortKind.SOURCE -> if (first.sourceOrder == fixtures.minOf { it.sourceOrder }) {
                        AYMR.strings.entry_sheet_first_to_last
                    } else {
                        AYMR.strings.entry_sheet_last_to_first
                    }
                    EntrySortKind.NAME -> if (first.name == fixtures.minOf { it.name }) {
                        AYMR.strings.entry_sheet_a_to_z
                    } else {
                        AYMR.strings.entry_sheet_z_to_a
                    }
                }
                sortOrderText(kind, descending) shouldBe expected
            }
        }
        chapterSortKind(999L) shouldBe EntrySortKind.SOURCE
    }

    @Test
    fun `each season half equals the list with only that filter`() {
        val seasons = mixedSeasons()
        val anime = Anime.create().copy(id = 1L, source = NORMAL_SOURCE)
        fun shown(flag: Long) = seasonState(anime.copy(seasonFlags = flag), seasons).processedSeasons.size

        val counts = seasonHalfCounts(seasons)

        counts shouldBe SeasonHalfCounts(
            unseen = HalfCounts(shown(Anime.SEASON_SHOW_UNSEEN), shown(Anime.SEASON_SHOW_SEEN)),
            downloaded = HalfCounts(shown(Anime.SEASON_SHOW_DOWNLOADED), shown(Anime.SEASON_SHOW_NOT_DOWNLOADED)),
            started = HalfCounts(shown(Anime.SEASON_SHOW_STARTED), shown(Anime.SEASON_SHOW_NOT_STARTED)),
            completed = HalfCounts(shown(Anime.SEASON_SHOW_COMPLETED), shown(Anime.SEASON_SHOW_NOT_COMPLETED)),
            bookmarked = HalfCounts(shown(Anime.SEASON_SHOW_BOOKMARKED), shown(Anime.SEASON_SHOW_NOT_BOOKMARKED)),
            filler = HalfCounts(
                shown(Anime.SEASON_SHOW_FILLERMARKED),
                shown(Anime.SEASON_SHOW_NOT_FILLERMARKED),
            ),
        )
        counts shouldBe SeasonHalfCounts(
            unseen = HalfCounts(4, 3),
            downloaded = HalfCounts(3, 4),
            started = HalfCounts(5, 2),
            completed = HalfCounts(1, 6),
            bookmarked = HalfCounts(2, 5),
            filler = HalfCounts(6, 1),
        )
    }

    @Test
    fun `season counts do not change when a filter is on`() {
        val anime = Anime.create().copy(id = 1L, source = NORMAL_SOURCE, seasonFlags = Anime.SEASON_SHOW_SEEN)
        val state = seasonState(anime, mixedSeasons())

        state.processedSeasons.size shouldBe 3
        seasonHalfCounts(state.seasons) shouldBe seasonHalfCounts(mixedSeasons())
    }

    @Test
    fun `season counts do not change when the download badge is off`() {
        val anime = Anime.create().copy(id = 1L, source = NORMAL_SOURCE, seasonFlags = 0L)
        val state = seasonState(anime, mixedSeasons())

        // The shown list drops the download count when the badge is off.
        state.processedSeasons.all { it.downloadCount == -1L } shouldBe true
        seasonHalfCounts(state.seasons).downloaded shouldBe HalfCounts(3, 4)
    }

    @Test
    fun `a local season counts as downloaded`() {
        val local = seasonItem(1L).let { item ->
            val anime = item.seasonAnime.anime.copy(source = LocalAnimeSource.ID)
            item.copy(seasonAnime = item.seasonAnime.copy(anime = anime), downloadCount = 0L)
        }

        seasonHalfCounts(listOf(local)).downloaded shouldBe HalfCounts(1, 0)
    }

    @Test
    fun `season summary gives the four header lines`() {
        seasonSummary(shown = 0, unseen = TriState.ENABLED_IS, completed = TriState.ENABLED_NOT).line shouldBe
            FilterHeaderLine.NoneMatches(
                AYMR.strings.entry_sheet_word_unseen,
                AYMR.strings.entry_sheet_word_not_completed,
            )
        seasonSummary(shown = 0, download = TriState.ENABLED_NOT, started = TriState.ENABLED_IS).line shouldBe
            FilterHeaderLine.NoneMatches(
                AYMR.strings.entry_sheet_word_not_downloaded,
                AYMR.strings.entry_sheet_word_started,
            )
        seasonSummary(shown = 0, bookmarked = TriState.ENABLED_IS, filler = TriState.ENABLED_NOT).line shouldBe
            FilterHeaderLine.NoneMatches(
                AYMR.strings.entry_sheet_word_bookmarked,
                AYMR.strings.entry_sheet_word_no_filler,
            )
        seasonSummary(shown = 3, download = TriState.ENABLED_IS, downloadedOnly = true).line shouldBe
            FilterHeaderLine.DownloadedOnly
        seasonSummary(shown = 7).line shouldBe FilterHeaderLine.AllShown
        seasonSummary(shown = 3, started = TriState.ENABLED_IS).line shouldBe FilterHeaderLine.OfTotal
    }

    @Test
    fun `season summary enables reset only for an unlocked pair`() {
        seasonSummary(shown = 7).resetEnabled shouldBe false
        seasonSummary(shown = 3, filler = TriState.ENABLED_NOT).resetEnabled shouldBe true
        seasonSummary(shown = 3, download = TriState.ENABLED_IS, downloadedOnly = true).resetEnabled shouldBe false
        seasonSummary(
            shown = 3,
            unseen = TriState.ENABLED_IS,
            download = TriState.ENABLED_IS,
            downloadedOnly = true,
        ).resetEnabled shouldBe true
    }

    @Test
    fun `each season sort mode has its order words in both directions`() {
        val words = mapOf(
            Anime.SEASON_SORT_SEASON to
                (AYMR.strings.entry_sheet_number_ascending to AYMR.strings.entry_sheet_number_descending),
            Anime.SEASON_SORT_UPLOAD to
                (AYMR.strings.entry_sheet_oldest_first to AYMR.strings.entry_sheet_newest_first),
            Anime.SEASON_SORT_SOURCE to
                (AYMR.strings.entry_sheet_first_to_last to AYMR.strings.entry_sheet_last_to_first),
            Anime.SEASON_SORT_ALPHABET to
                (AYMR.strings.entry_sheet_a_to_z to AYMR.strings.entry_sheet_z_to_a),
            Anime.SEASON_SORT_COUNT to
                (AYMR.strings.entry_sheet_fewest_first to AYMR.strings.entry_sheet_most_first),
            Anime.SEASON_SORT_LAST_SEEN to
                (AYMR.strings.entry_sheet_oldest_first to AYMR.strings.entry_sheet_newest_first),
            Anime.SEASON_SORT_FETCHED to
                (AYMR.strings.entry_sheet_oldest_first to AYMR.strings.entry_sheet_newest_first),
        )
        SeasonSortKind.entries.map { it.mode } shouldBe words.keys.toList()
        for ((mode, pair) in words) {
            val kind = seasonSortKind(mode)
            kind.mode shouldBe mode
            seasonSortOrderText(kind, sortDescending = false) shouldBe pair.first
            seasonSortOrderText(kind, sortDescending = true) shouldBe pair.second
        }
    }

    @Test
    fun `season order words match the comparator`() {
        val fixtures = seasonOrderFixtures()
        for (kind in SeasonSortKind.entries) {
            val comparator = getSeasonSortComparator(Anime.create().copy(seasonFlags = kind.mode))
            for (descending in listOf(false, true)) {
                val first = fixtures.sortedWith(if (descending) comparator.reversed() else comparator).first()
                fun <T : Comparable<T>> isLowest(value: (SeasonAnime) -> T): Boolean {
                    val lowest = value(first) == fixtures.minOf(value)
                    // The words describe an end of the list, so the first season must hold one.
                    (lowest || value(first) == fixtures.maxOf(value)) shouldBe true
                    return lowest
                }
                val expected: StringResource = when (kind) {
                    SeasonSortKind.NUMBER -> if (isLowest { it.anime.seasonNumber }) {
                        AYMR.strings.entry_sheet_number_ascending
                    } else {
                        AYMR.strings.entry_sheet_number_descending
                    }
                    SeasonSortKind.UPLOAD, SeasonSortKind.LAST_SEEN, SeasonSortKind.FETCHED -> if (
                        isLowest {
                            when (kind) {
                                SeasonSortKind.UPLOAD -> it.latestUpload
                                SeasonSortKind.LAST_SEEN -> it.lastSeen
                                else -> it.fetchedAt
                            }
                        }
                    ) {
                        AYMR.strings.entry_sheet_oldest_first
                    } else {
                        AYMR.strings.entry_sheet_newest_first
                    }
                    SeasonSortKind.SOURCE -> if (isLowest { it.anime.seasonSourceOrder }) {
                        AYMR.strings.entry_sheet_first_to_last
                    } else {
                        AYMR.strings.entry_sheet_last_to_first
                    }
                    SeasonSortKind.NAME -> if (isLowest { it.anime.title }) {
                        AYMR.strings.entry_sheet_a_to_z
                    } else {
                        AYMR.strings.entry_sheet_z_to_a
                    }
                    SeasonSortKind.UNSEEN -> if (isLowest { it.unseenCount }) {
                        AYMR.strings.entry_sheet_fewest_first
                    } else {
                        AYMR.strings.entry_sheet_most_first
                    }
                }
                seasonSortOrderText(kind, descending) shouldBe expected
            }
        }
    }

    @Test
    fun `an unknown season sort mode is source order`() {
        seasonSortKind(999L) shouldBe SeasonSortKind.SOURCE
    }

    private fun seasonSummary(
        shown: Int,
        unseen: TriState = TriState.DISABLED,
        download: TriState = TriState.DISABLED,
        started: TriState = TriState.DISABLED,
        completed: TriState = TriState.DISABLED,
        bookmarked: TriState = TriState.DISABLED,
        filler: TriState = TriState.DISABLED,
        downloadedOnly: Boolean = false,
    ) = seasonFilterSummary(
        count = ShownCount(shown, 7),
        unseenFilter = unseen,
        downloadFilter = download,
        startedFilter = started,
        completedFilter = completed,
        bookmarkedFilter = bookmarked,
        fillermarkedFilter = filler,
        downloadedOnly = downloadedOnly,
    )

    // 4 unseen, 3 downloaded, 5 started, 1 completed, 2 bookmarked, 6 filler: the two sides of each pair differ.
    private fun mixedSeasons() = (1L..7L).map { id ->
        val seen = when {
            id > 4L -> 2L
            id > 2L -> 1L
            else -> 0L
        }
        val item = seasonItem(id)
        val anime = item.seasonAnime.anime.copy(status = if (id == 1L) SAnime.COMPLETED.toLong() else 0L)
        item.copy(
            seasonAnime = item.seasonAnime.copy(
                anime = anime,
                seenCount = seen,
                bookmarkCount = if (id <= 2L) 1L else 0L,
                fillermarkCount = if (id <= 6L) 1L else 0L,
            ),
            downloadCount = if (id >= 5L) 1L else 0L,
        )
    }

    private fun seasonItem(id: Long) = AnimeSeasonItem(
        seasonAnime = SeasonAnime(
            anime = Anime.create().copy(id = 100L + id, source = NORMAL_SOURCE, title = "Season $id"),
            totalCount = 2L,
            seenCount = 0L,
            bookmarkCount = 0L,
            fillermarkCount = 0L,
            latestUpload = 0L,
            fetchedAt = 0L,
            lastSeen = 0L,
        ),
    )

    // Each field sorts the four seasons in its own order, so a mix-up of two fields changes the order.
    private fun seasonOrderFixtures(): List<SeasonAnime> {
        fun season(
            id: Long,
            number: Double,
            order: Long,
            title: String,
            upload: Long,
            fetched: Long,
            lastSeen: Long,
            seen: Long,
        ) = seasonItem(id).seasonAnime.let {
            it.copy(
                anime = it.anime.copy(seasonNumber = number, seasonSourceOrder = order, title = title),
                totalCount = 10L,
                seenCount = seen,
                latestUpload = upload,
                fetchedAt = fetched,
                lastSeen = lastSeen,
            )
        }
        return listOf(
            season(1L, 4.0, order = 0L, title = "Delta", upload = 100L, fetched = 20L, lastSeen = 20L, seen = 1L),
            season(2L, 1.0, order = 1L, title = "Bravo", upload = 400L, fetched = 40L, lastSeen = 10L, seen = 5L),
            season(3L, 2.0, order = 2L, title = "Alpha", upload = 200L, fetched = 10L, lastSeen = 30L, seen = 3L),
            season(4L, 3.0, order = 3L, title = "Charlie", upload = 300L, fetched = 30L, lastSeen = 40L, seen = 9L),
        )
    }

    private fun seasonState(anime: Anime, seasons: List<AnimeSeasonItem>) = AnimeScreenModel.State.Success(
        anime = anime,
        source = mockk(relaxed = true),
        isFromSource = false,
        episodes = emptyList(),
        seasons = seasons,
    )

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

    // 4 unseen, 2 downloaded, 1 bookmarked, 5 filler: the two sides of each pair differ.
    private fun mixedEpisodes() = (1L..7L).map { id ->
        val item = episodeItem(id, id.toDouble(), id)
        item.copy(
            episode = item.episode.copy(seen = id > 4L, bookmark = id == 7L, fillermark = id > 2L),
            downloadState = if (id in 3L..4L) AnimeDownload.State.DOWNLOADED else AnimeDownload.State.NOT_DOWNLOADED,
        )
    }

    private fun mixedChapters() = (1L..7L).map { id ->
        val item = chapterItem(id, id.toDouble(), id)
        item.copy(
            chapter = item.chapter.copy(read = id > 4L, bookmark = id == 7L),
            downloadState = if (id in 3L..4L) MangaDownload.State.DOWNLOADED else MangaDownload.State.NOT_DOWNLOADED,
        )
    }

    private fun animeState(anime: Anime, episodes: List<EpisodeList.Item>) = AnimeScreenModel.State.Success(
        anime = anime,
        source = mockk(relaxed = true),
        isFromSource = false,
        episodes = episodes,
        seasons = emptyList(),
    )

    private fun mangaState(manga: Manga, chapters: List<ChapterList.Item>) = MangaScreenModel.State.Success(
        manga = manga,
        source = mockk(relaxed = true),
        isFromSource = false,
        chapters = chapters,
        availableScanlators = emptySet(),
        excludedScanlators = emptySet(),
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

    private companion object {
        const val NORMAL_SOURCE = 7L
    }
}
