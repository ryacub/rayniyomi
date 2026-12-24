package eu.kanade.presentation.entries.components

import dev.icerock.moko.resources.StringResource
import eu.kanade.domain.items.chapter.model.applyFilters
import eu.kanade.presentation.util.formatEpisodeNumber
import eu.kanade.tachiyomi.ui.entries.anime.EpisodeList
import eu.kanade.tachiyomi.ui.entries.common.EntryNumberRange
import eu.kanade.tachiyomi.ui.entries.manga.ChapterList
import eu.kanade.tachiyomi.ui.entries.manga.MangaChapterSequence
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList
import tachiyomi.core.common.preference.TriState
import tachiyomi.domain.entries.anime.model.Anime
import tachiyomi.domain.entries.manga.model.Manga
import tachiyomi.domain.entries.manga.model.MangaSourceLink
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

internal data class SeasonBlock(val label: String, val lit: Boolean)

internal enum class EntrySortKind { SOURCE, NUMBER, DATE, NAME }

internal fun activeFilterCount(
    filters: List<TriState>,
    scanlatorActive: Boolean = false,
    rangeActive: Boolean = false,
): Int = filters.count { it != TriState.DISABLED } + listOf(scanlatorActive, rangeActive).count { it }

internal fun episodeShownCount(
    visible: List<EpisodeList.Item>,
    all: List<EpisodeList.Item>,
): ShownCount = ShownCount(shown = visible.size, total = all.size)

internal fun chapterShownCount(
    manga: Manga,
    sourceName: String,
    chapters: List<ChapterList.Item>,
    processedChapters: List<ChapterList.Item>,
    linkedManga: Manga?,
    linkedSourceName: String?,
    linkedChapters: List<ChapterList.Item>,
    link: MangaSourceLink?,
): ShownCount {
    val total = if (linkedManga == null) {
        chapters.size
    } else {
        MangaChapterSequence.project(
            firstManga = manga,
            firstChapters = chapters.map { it.chapter },
            firstSourceName = sourceName,
            secondManga = linkedManga,
            secondChapters = linkedChapters.map { it.chapter },
            secondSourceName = linkedSourceName.orEmpty(),
            link = link ?: MangaSourceLink(manga.id, linkedManga.id),
            descending = manga.sortDescending(),
        ).size
    }
    return ShownCount(shown = processedChapters.size, total = total)
}

internal fun seasonBlocks(
    visible: List<EpisodeList.Item>,
    all: List<EpisodeList.Item>,
): ImmutableList<SeasonBlock> {
    val visibleIds = visible.mapTo(mutableSetOf()) { it.id }
    return all.sortedWith(
        compareBy(
            { !it.episode.isRecognizedNumber },
            { it.episode.episodeNumber },
            { it.episode.sourceOrder },
        ),
    ).map { item ->
        SeasonBlock(
            label = if (item.episode.isRecognizedNumber) {
                formatEpisodeNumber(item.episode.episodeNumber)
            } else {
                ""
            },
            lit = item.id in visibleIds,
        )
    }.toImmutableList()
}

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
    val isLocal = manga.isLocal()
    val linkedRows = linkedManga?.let { linkedChapters.applyFilters(it).toList() }.orEmpty()
    fun rows(half: (ChapterList.Item) -> Boolean): Int =
        chapterRowNumbers(chapters.filter(half), linkedManga, linkedRows).size
    return ChapterHalfCounts(
        unread = HalfCounts(
            first = rows { !it.chapter.read },
            second = rows { it.chapter.read },
        ),
        downloaded = HalfCounts(
            first = rows { it.isDownloaded || isLocal },
            second = rows { !(it.isDownloaded || isLocal) },
        ),
        bookmarked = HalfCounts(
            first = rows { it.chapter.bookmark },
            second = rows { !it.chapter.bookmark },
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
): EntryFilterSummary {
    val line = when {
        count.shown == 0 && count.total > 0 && chosenWords.size == 2 && range == null ->
            FilterHeaderLine.NoneMatches(chosenWords[0], chosenWords[1])
        downloadedOnly && chosenWords.size == 1 && range == null -> FilterHeaderLine.DownloadedOnly
        count.total > 0 && count.shown == count.total && hiddenScanlators > 0 ->
            FilterHeaderLine.ScanlatorsHidden(hiddenScanlators)
        count.total > 0 && count.shown == count.total -> FilterHeaderLine.AllShown
        else -> FilterHeaderLine.OfTotal
    }
    return EntryFilterSummary(
        shown = count.shown,
        total = count.total,
        line = line,
        resetEnabled = range != null || chosenWords.size > (if (downloadedOnly) 1 else 0),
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

internal fun isFirstOrderSelected(kind: EntrySortKind, sortDescending: Boolean): Boolean =
    (kind == EntrySortKind.SOURCE || kind == EntrySortKind.DATE) == sortDescending
