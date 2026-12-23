package eu.kanade.presentation.entries.components

import eu.kanade.presentation.util.formatEpisodeNumber
import eu.kanade.tachiyomi.ui.entries.anime.EpisodeList
import eu.kanade.tachiyomi.ui.entries.manga.ChapterList
import eu.kanade.tachiyomi.ui.entries.manga.MangaChapterSequence
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList
import tachiyomi.core.common.preference.TriState
import tachiyomi.domain.entries.anime.model.Anime
import tachiyomi.domain.entries.manga.model.Manga
import tachiyomi.domain.entries.manga.model.MangaSourceLink

data class ShownCount(val shown: Int, val total: Int)

internal data class SeasonBlock(val label: String, val lit: Boolean)

internal enum class EntrySortKind { SOURCE, NUMBER, DATE, NAME }

internal fun activeFilterCount(filters: List<TriState>, scanlatorActive: Boolean = false): Int =
    filters.count { it != TriState.DISABLED } + if (scanlatorActive) 1 else 0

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
