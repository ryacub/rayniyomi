package eu.kanade.tachiyomi.ui.library.anime

import eu.kanade.presentation.library.components.LibrarySheetInfo
import eu.kanade.presentation.library.components.LibraryStripItem
import eu.kanade.presentation.library.components.STRIP_SIZE
import eu.kanade.presentation.library.components.SortReason
import eu.kanade.presentation.library.components.shownCount
import kotlinx.collections.immutable.toImmutableList
import tachiyomi.domain.category.model.Category
import tachiyomi.domain.entries.anime.model.asAnimeCover
import tachiyomi.domain.library.anime.LibraryAnime
import tachiyomi.domain.library.anime.model.AnimeLibrarySort
import tachiyomi.domain.library.anime.model.sort

/**
 * The category the sheet acts on. With the new UI it stays the category from when the sheet opened,
 * even when a filter hides it from the shown categories (for example an emptied Default).
 */
internal fun sheetCategory(categories: List<Category>, opened: Category?, index: Int, newUi: Boolean): Category? =
    if (newUi) {
        categories.firstOrNull { it.id == opened?.id } ?: opened
    } else {
        categories.getOrNull(index)
    }

internal fun AnimeLibraryScreenModel.State.sheetInfo(category: Category): LibrarySheetInfo {
    val shown = getAnimelibItemsByCategoryId(category.id).orEmpty()
    return LibrarySheetInfo(
        count = shownCount(shown.size, categoryTotals[category.id]),
        strip = shown.take(STRIP_SIZE).map { item ->
            val entry = item.libraryAnime
            LibraryStripItem(
                id = entry.id,
                cover = entry.anime.asAnimeCover(),
                title = entry.anime.title,
                reason = animeSortReason(entry, category.sort.type, trackerScores[entry.id]),
            )
        }.toImmutableList(),
        covers = covers,
    )
}

internal fun animeSortReason(entry: LibraryAnime, type: AnimeLibrarySort.Type, score: Double?): SortReason =
    when (type) {
        AnimeLibrarySort.Type.LastSeen -> SortReason.Date(entry.lastSeen)
        AnimeLibrarySort.Type.LastUpdate -> SortReason.Date(entry.anime.lastUpdate)
        AnimeLibrarySort.Type.LatestEpisode -> SortReason.Date(entry.latestUpload)
        AnimeLibrarySort.Type.EpisodeFetchDate -> SortReason.Date(entry.episodeFetchedAt)
        AnimeLibrarySort.Type.DateAdded -> SortReason.Date(entry.anime.dateAdded)
        AnimeLibrarySort.Type.UnseenCount -> SortReason.Unseen(entry.unseenCount)
        AnimeLibrarySort.Type.TotalEpisodes -> SortReason.Episodes(entry.totalCount)
        AnimeLibrarySort.Type.TrackerMean -> score?.let(SortReason::Score) ?: SortReason.None
        AnimeLibrarySort.Type.Alphabetical, AnimeLibrarySort.Type.AiringTime, AnimeLibrarySort.Type.Random ->
            SortReason.None
    }
