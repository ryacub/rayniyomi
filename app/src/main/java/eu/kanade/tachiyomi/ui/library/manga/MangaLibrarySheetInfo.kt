package eu.kanade.tachiyomi.ui.library.manga

import eu.kanade.presentation.library.components.LibrarySheetInfo
import eu.kanade.presentation.library.components.LibraryStripItem
import eu.kanade.presentation.library.components.STRIP_SIZE
import eu.kanade.presentation.library.components.SortReason
import eu.kanade.presentation.library.components.shownCount
import kotlinx.collections.immutable.toImmutableList
import tachiyomi.domain.category.model.Category
import tachiyomi.domain.entries.manga.model.asMangaCover
import tachiyomi.domain.library.manga.LibraryManga
import tachiyomi.domain.library.manga.model.MangaLibrarySort
import tachiyomi.domain.library.manga.model.sort

internal fun MangaLibraryScreenModel.State.sheetInfo(category: Category): LibrarySheetInfo {
    val shown = getLibraryItemsByCategoryId(category.id).orEmpty()
    return LibrarySheetInfo(
        count = shownCount(shown.size, categoryTotals[category.id]),
        strip = shown.take(STRIP_SIZE).map { item ->
            val entry = item.libraryManga
            LibraryStripItem(
                id = entry.id,
                cover = entry.manga.asMangaCover(),
                title = entry.manga.title,
                reason = mangaSortReason(entry, category.sort.type, trackerScores[entry.id]),
            )
        }.toImmutableList(),
        covers = covers,
        searchActive = !searchQuery.isNullOrEmpty(),
    )
}

internal fun mangaSortReason(entry: LibraryManga, type: MangaLibrarySort.Type, score: Double?): SortReason =
    when (type) {
        MangaLibrarySort.Type.LastRead -> SortReason.Date(entry.lastRead)
        MangaLibrarySort.Type.LastUpdate -> SortReason.Date(entry.manga.lastUpdate)
        MangaLibrarySort.Type.LatestChapter -> SortReason.Date(entry.latestUpload)
        MangaLibrarySort.Type.ChapterFetchDate -> SortReason.Date(entry.chapterFetchedAt)
        MangaLibrarySort.Type.DateAdded -> SortReason.Date(entry.manga.dateAdded)
        MangaLibrarySort.Type.UnreadCount -> SortReason.Unread(entry.unreadCount)
        MangaLibrarySort.Type.TotalChapters -> SortReason.Chapters(entry.totalChapters)
        MangaLibrarySort.Type.TrackerMean -> score?.let(SortReason::Score) ?: SortReason.None
        MangaLibrarySort.Type.Alphabetical, MangaLibrarySort.Type.Random -> SortReason.None
    }
