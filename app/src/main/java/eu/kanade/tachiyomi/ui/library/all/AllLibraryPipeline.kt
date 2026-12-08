package eu.kanade.tachiyomi.ui.library.all

import eu.kanade.tachiyomi.ui.library.LibraryMedia
import tachiyomi.core.common.preference.TriState
import tachiyomi.domain.category.model.Category
import tachiyomi.domain.entries.applyFilter
import eu.kanade.tachiyomi.ui.library.anime.librarySearchMatcher as animeSearchMatcher
import eu.kanade.tachiyomi.ui.library.manga.librarySearchMatcher as mangaSearchMatcher

data class AllLibrary(
    val categories: List<AllCategory> = emptyList(),
    val itemsByCategory: Map<String, List<AllLibraryItem>> = emptyMap(),
)

fun effectiveDownloadFilter(filter: TriState, downloadedOnly: Boolean): TriState {
    return filter
}

fun matchesTrackerFilter(trackerIds: List<Long>, filter: Map<Long, TriState>): Boolean {
    return false
}

fun filterAllItems(
    items: List<AllLibraryItem>,
    downloadFilter: TriState,
    animeTrackerFilter: Map<Long, TriState>,
    mangaTrackerFilter: Map<Long, TriState>,
    trackerIdsByKey: Map<String, List<Long>>,
    isDownloaded: (AllLibraryItem) -> Boolean,
): List<AllLibraryItem> {
    return items
}

fun allSearchMatcher(query: String?): (AllLibraryItem) -> Boolean {
    return { false }
}

fun buildAllLibrary(
    items: List<AllLibraryItem>,
    animeCategories: List<Category>,
    mangaCategories: List<Category>,
    filter: (AllLibraryItem) -> Boolean,
    sort: AllLibrarySort,
    trackerScores: Map<String, Double>,
    randomSeed: Int,
    matches: ((AllLibraryItem) -> Boolean)?,
): AllLibrary {
    return AllLibrary()
}

fun chipCounts(animeIds: List<Long>, mangaIds: List<Long>): Map<LibraryMedia, Int> {
    return emptyMap()
}

fun toggleSelection(selection: List<AllLibraryItem>, item: AllLibraryItem): List<AllLibraryItem> {
    return selection
}

fun rangeSelection(
    selection: List<AllLibraryItem>,
    item: AllLibraryItem,
    tabItems: List<AllLibraryItem>,
): List<AllLibraryItem> {
    return selection
}

fun selectAllItems(selection: List<AllLibraryItem>, tabItems: List<AllLibraryItem>): List<AllLibraryItem> {
    return selection
}

fun invertSelection(selection: List<AllLibraryItem>, tabItems: List<AllLibraryItem>): List<AllLibraryItem> {
    return selection
}
