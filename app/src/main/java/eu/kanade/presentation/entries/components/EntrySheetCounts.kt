package eu.kanade.presentation.entries.components

import dev.icerock.moko.resources.StringResource
import eu.kanade.tachiyomi.animesource.model.SAnime
import eu.kanade.tachiyomi.ui.entries.anime.AnimeSeasonItem
import eu.kanade.tachiyomi.ui.entries.anime.EpisodeList
import eu.kanade.tachiyomi.ui.entries.common.EntryNumberRange
import eu.kanade.tachiyomi.ui.entries.manga.ChapterList
import eu.kanade.tachiyomi.ui.entries.manga.MangaChapterSequence
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList
import tachiyomi.core.common.preference.TriState
import tachiyomi.domain.entries.anime.model.Anime
import tachiyomi.domain.entries.manga.model.Manga
import tachiyomi.i18n.aniyomi.AYMR
import tachiyomi.source.local.entries.anime.isLocal
import tachiyomi.source.local.entries.manga.isLocal
import kotlin.math.floor

private const val RANGE_ROW_THRESHOLD = 100
private const val RANGE_BLOCK_SIZE = 100
private const val LARGEST_RANGE_NUMBER = 999_999_999

data class ShownCount(val shown: Int, val total: Int)

data class HalfCounts(val first: Int = 0, val second: Int = 0)

data class EpisodeHalfCounts(
    val unseen: HalfCounts = HalfCounts(),
    val downloaded: HalfCounts = HalfCounts(),
    val bookmarked: HalfCounts = HalfCounts(),
    val filler: HalfCounts = HalfCounts(),
)

data class ChapterHalfCounts(
    val unread: HalfCounts = HalfCounts(),
    val downloaded: HalfCounts = HalfCounts(),
    val bookmarked: HalfCounts = HalfCounts(),
)

data class SeasonHalfCounts(
    val unseen: HalfCounts = HalfCounts(),
    val downloaded: HalfCounts = HalfCounts(),
    val started: HalfCounts = HalfCounts(),
    val completed: HalfCounts = HalfCounts(),
    val bookmarked: HalfCounts = HalfCounts(),
    val filler: HalfCounts = HalfCounts(),
)

/** The number of each row of the title, and of each row that the other filters show. */
data class RangeRows(val all: List<Double> = emptyList(), val beforeRange: List<Double> = emptyList())

internal enum class RangePartLabel { NONE_IN_RANGE, HIDDEN_BY_FILTERS, PICK_A_PART }

internal data class RangePreview(val count: Int, val label: RangePartLabel)

internal sealed interface FilterHeaderLine {
    data class NoneMatches(val first: StringResource, val second: StringResource) : FilterHeaderLine
    data object DownloadedOnly : FilterHeaderLine
    data class ScanlatorsHidden(val count: Int) : FilterHeaderLine
    data object AllShown : FilterHeaderLine
    data object OfTotal : FilterHeaderLine
}

internal data class EntryFilterSummary(
    val shown: Int,
    val total: Int,
    val line: FilterHeaderLine,
    val resetEnabled: Boolean,
    val range: EntryNumberRange?,
    val showRangeRow: Boolean,
)

internal enum class EntrySortKind { SOURCE, NUMBER, DATE, NAME }

internal enum class SeasonSortKind(val mode: Long) {
    NUMBER(Anime.SEASON_SORT_SEASON),
    UPLOAD(Anime.SEASON_SORT_UPLOAD),
    SOURCE(Anime.SEASON_SORT_SOURCE),
    NAME(Anime.SEASON_SORT_ALPHABET),
    UNSEEN(Anime.SEASON_SORT_COUNT),
    LAST_SEEN(Anime.SEASON_SORT_LAST_SEEN),
    FETCHED(Anime.SEASON_SORT_FETCHED),
}

internal fun seasonHalfCounts(seasons: List<AnimeSeasonItem>): SeasonHalfCounts {
    fun halves(first: (AnimeSeasonItem) -> Boolean): HalfCounts {
        val count = seasons.count(first)
        return HalfCounts(first = count, second = seasons.size - count)
    }
    return SeasonHalfCounts(
        unseen = halves { !it.seasonAnime.seen },
        downloaded = halves { it.downloadCount > 0 || it.seasonAnime.anime.isLocal() },
        started = halves { it.seasonAnime.hasStarted },
        completed = halves { it.seasonAnime.anime.status.toInt() == SAnime.COMPLETED },
        bookmarked = halves { it.seasonAnime.hasBookmarks },
        filler = halves { it.seasonAnime.hasFillermarks },
    )
}

internal fun seasonSortKind(mode: Long): SeasonSortKind =
    SeasonSortKind.entries.firstOrNull { it.mode == mode } ?: SeasonSortKind.SOURCE

/** Season sources are not reversed, so Source order reads the other way round than for episodes. */
internal fun seasonSortOrderText(kind: SeasonSortKind, sortDescending: Boolean): StringResource = when (kind) {
    SeasonSortKind.NUMBER ->
        if (sortDescending) AYMR.strings.entry_sheet_number_descending else AYMR.strings.entry_sheet_number_ascending
    SeasonSortKind.UPLOAD, SeasonSortKind.LAST_SEEN, SeasonSortKind.FETCHED ->
        if (sortDescending) AYMR.strings.entry_sheet_newest_first else AYMR.strings.entry_sheet_oldest_first
    SeasonSortKind.SOURCE ->
        if (sortDescending) AYMR.strings.entry_sheet_last_to_first else AYMR.strings.entry_sheet_first_to_last
    SeasonSortKind.NAME ->
        if (sortDescending) AYMR.strings.entry_sheet_z_to_a else AYMR.strings.entry_sheet_a_to_z
    SeasonSortKind.UNSEEN ->
        if (sortDescending) AYMR.strings.entry_sheet_most_first else AYMR.strings.entry_sheet_fewest_first
}

internal fun activeFilterCount(
    filters: List<TriState>,
    scanlatorActive: Boolean = false,
    rangeActive: Boolean = false,
): Int = filters.count { it != TriState.DISABLED } + listOf(scanlatorActive, rangeActive).count { it }

internal fun episodeShownCount(
    visible: List<EpisodeList.Item>,
    all: List<EpisodeList.Item>,
): ShownCount = ShownCount(shown = visible.size, total = all.size)

internal fun episodeHalfCounts(anime: Anime?, episodes: List<EpisodeList.Item>): EpisodeHalfCounts {
    val isLocal = anime?.isLocal() == true
    return EpisodeHalfCounts(
        unseen = HalfCounts(
            first = episodes.count { !it.episode.seen },
            second = episodes.count { it.episode.seen },
        ),
        downloaded = HalfCounts(
            first = episodes.count { it.isDownloaded || isLocal },
            second = episodes.count { !(it.isDownloaded || isLocal) },
        ),
        bookmarked = HalfCounts(
            first = episodes.count { it.episode.bookmark },
            second = episodes.count { !it.episode.bookmark },
        ),
        filler = HalfCounts(
            first = episodes.count { it.episode.fillermark },
            second = episodes.count { !it.episode.fillermark },
        ),
    )
}

internal fun chapterHalfCounts(
    manga: Manga,
    chapters: List<ChapterList.Item>,
    linkedManga: Manga?,
    linkedChapters: List<ChapterList.Item>,
): ChapterHalfCounts {
    val isLocalManga = manga.isLocal()
    val isLocalLinkedManga = linkedManga?.isLocal() == true
    fun rows(half: (ChapterList.Item, Boolean) -> Boolean): Int {
        val openedRows = chapters.filter { half(it, isLocalManga) }
        val linkedRows = linkedChapters.filter { half(it, isLocalLinkedManga) }
        return chapterRowNumbers(openedRows, linkedManga, linkedRows).size
    }
    return ChapterHalfCounts(
        unread = HalfCounts(
            first = rows { item, _ -> !item.chapter.read },
            second = rows { item, _ -> item.chapter.read },
        ),
        downloaded = HalfCounts(
            first = rows { item, isLocal -> item.isDownloaded || isLocal },
            second = rows { item, isLocal -> !(item.isDownloaded || isLocal) },
        ),
        bookmarked = HalfCounts(
            first = rows { item, _ -> item.chapter.bookmark },
            second = rows { item, _ -> !item.chapter.bookmark },
        ),
    )
}

internal fun chapterRowNumbers(
    chapters: List<ChapterList.Item>,
    linkedManga: Manga?,
    linkedChapters: List<ChapterList.Item>,
): List<Double> = if (linkedManga == null) {
    chapters.map { it.chapter.chapterNumber }
} else {
    MangaChapterSequence.rowNumbers(chapters.map { it.chapter }, linkedChapters.map { it.chapter })
}

internal fun rangeBlocks(numbers: List<Double>): ImmutableList<EntryNumberRange> = numbers
    .map { floor(it) }
    .filter { it in 1.0..LARGEST_RANGE_NUMBER.toDouble() }
    .map { (it.toInt() - 1) / RANGE_BLOCK_SIZE }
    .distinct()
    .sorted()
    .map { index -> EntryNumberRange(index * RANGE_BLOCK_SIZE + 1, (index + 1) * RANGE_BLOCK_SIZE) }
    .toImmutableList()

internal fun rangePreview(rows: RangeRows, range: EntryNumberRange?): RangePreview {
    val count = rows.beforeRange.count { range == null || it in range }
    val label = when {
        rows.all.none { range == null || it in range } -> RangePartLabel.NONE_IN_RANGE
        count == 0 -> RangePartLabel.HIDDEN_BY_FILTERS
        else -> RangePartLabel.PICK_A_PART
    }
    return RangePreview(count, label)
}

internal fun chosenWord(state: TriState, first: StringResource, second: StringResource): StringResource? =
    when (state) {
        TriState.DISABLED -> null
        TriState.ENABLED_IS -> first
        TriState.ENABLED_NOT -> second
    }

internal fun entryFilterSummary(
    count: ShownCount,
    chosenWords: List<StringResource>,
    downloadedOnly: Boolean,
    range: EntryNumberRange?,
    hiddenScanlators: Int = 0,
    searchActive: Boolean = false,
    activeTrackers: Int = 0,
): EntryFilterSummary {
    val line = when {
        count.shown == 0 && count.total > 0 && chosenWords.size == 2 && range == null &&
            !searchActive && activeTrackers == 0 ->
            FilterHeaderLine.NoneMatches(chosenWords[0], chosenWords[1])
        downloadedOnly && chosenWords.size == 1 && range == null && activeTrackers == 0 ->
            FilterHeaderLine.DownloadedOnly
        count.total > 0 && count.shown == count.total && hiddenScanlators > 0 ->
            FilterHeaderLine.ScanlatorsHidden(hiddenScanlators)
        count.total > 0 && count.shown == count.total -> FilterHeaderLine.AllShown
        else -> FilterHeaderLine.OfTotal
    }
    return EntryFilterSummary(
        shown = count.shown,
        total = count.total,
        line = line,
        resetEnabled = range != null || chosenWords.size + activeTrackers > (if (downloadedOnly) 1 else 0),
        range = range,
        showRangeRow = count.total > RANGE_ROW_THRESHOLD || range != null,
    )
}

internal fun highestNumber(numbers: List<Double>): Double =
    numbers.maxOrNull()?.coerceAtLeast(1.0) ?: 1.0

internal fun hiddenScanlatorCount(available: Set<String>, excluded: Set<String>): Int =
    excluded.count { it in available }

internal fun episodeSortKind(mode: Long): EntrySortKind = when (mode) {
    Anime.EPISODE_SORTING_NUMBER -> EntrySortKind.NUMBER
    Anime.EPISODE_SORTING_UPLOAD_DATE -> EntrySortKind.DATE
    Anime.EPISODE_SORTING_ALPHABET -> EntrySortKind.NAME
    else -> EntrySortKind.SOURCE
}

internal fun chapterSortKind(mode: Long): EntrySortKind = when (mode) {
    Manga.CHAPTER_SORTING_NUMBER -> EntrySortKind.NUMBER
    Manga.CHAPTER_SORTING_UPLOAD_DATE -> EntrySortKind.DATE
    Manga.CHAPTER_SORTING_ALPHABET -> EntrySortKind.NAME
    else -> EntrySortKind.SOURCE
}

internal fun sortOrderText(kind: EntrySortKind, sortDescending: Boolean): StringResource = when (kind) {
    EntrySortKind.NUMBER ->
        if (sortDescending) AYMR.strings.entry_sheet_number_descending else AYMR.strings.entry_sheet_number_ascending
    EntrySortKind.DATE ->
        if (sortDescending) AYMR.strings.entry_sheet_newest_first else AYMR.strings.entry_sheet_oldest_first
    EntrySortKind.SOURCE ->
        if (sortDescending) AYMR.strings.entry_sheet_first_to_last else AYMR.strings.entry_sheet_last_to_first
    EntrySortKind.NAME ->
        if (sortDescending) AYMR.strings.entry_sheet_z_to_a else AYMR.strings.entry_sheet_a_to_z
}
