package eu.kanade.tachiyomi.ui.library.all

import eu.kanade.presentation.entries.DownloadAction
import eu.kanade.tachiyomi.ui.library.LibraryMedia
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList
import tachiyomi.core.common.preference.CheckboxState
import tachiyomi.core.common.preference.TriState
import tachiyomi.domain.category.model.Category
import tachiyomi.domain.entries.anime.model.Anime
import tachiyomi.domain.entries.applyFilter
import tachiyomi.domain.entries.manga.model.Manga
import eu.kanade.tachiyomi.ui.library.anime.librarySearchMatcher as animeSearchMatcher
import eu.kanade.tachiyomi.ui.library.manga.librarySearchMatcher as mangaSearchMatcher

data class AllLibrary(
    val categories: List<AllCategory> = emptyList(),
    val itemsByCategory: Map<String, List<AllLibraryItem>> = emptyMap(),
)

fun effectiveDownloadFilter(filter: TriState, downloadedOnly: Boolean): TriState {
    return if (downloadedOnly) TriState.ENABLED_IS else filter
}

fun matchesTrackerFilter(trackerIds: List<Long>, filter: Map<Long, TriState>): Boolean {
    val excluded = filter.mapNotNull { if (it.value == TriState.ENABLED_NOT) it.key else null }
    val included = filter.mapNotNull { if (it.value == TriState.ENABLED_IS) it.key else null }
    if (excluded.isEmpty() && included.isEmpty()) return true

    val isExcluded = excluded.isNotEmpty() && trackerIds.any { it in excluded }
    val isIncluded = included.isEmpty() || trackerIds.any { it in included }
    return !isExcluded && isIncluded
}

fun filterAllItems(
    items: List<AllLibraryItem>,
    downloadFilter: TriState,
    animeTrackerFilter: Map<Long, TriState>,
    mangaTrackerFilter: Map<Long, TriState>,
    trackerIdsByKey: Map<String, List<Long>>,
    isDownloaded: (AllLibraryItem) -> Boolean,
): List<AllLibraryItem> {
    return items.filter { item ->
        val trackerFilter = when (item.media) {
            LibraryMedia.MANGA -> mangaTrackerFilter
            else -> animeTrackerFilter
        }
        applyFilter(downloadFilter) { isDownloaded(item) } &&
            matchesTrackerFilter(trackerIdsByKey[item.key].orEmpty(), trackerFilter)
    }
}

fun allSearchMatcher(query: String?): (AllLibraryItem) -> Boolean {
    val anime = animeSearchMatcher(query)
    val manga = mangaSearchMatcher(query)
    return {
        when (it) {
            is AllLibraryItem.Anime -> anime(it.item)
            is AllLibraryItem.Manga -> manga(it.item)
        }
    }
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
    val animeByCategory = items.filter { it.media == LibraryMedia.ANIME }.groupBy { it.categoryId }
    val mangaByCategory = items.filter { it.media == LibraryMedia.MANGA }.groupBy { it.categoryId }
    val categories = mergeAllCategories(animeCategories, mangaCategories, animeByCategory, mangaByCategory)

    val visible = items.filter(filter)
    val itemsByCategory = categories.associate { category ->
        val inCategory = visible.filter {
            when (it.media) {
                LibraryMedia.MANGA -> category.mangaCategoryId == it.categoryId
                else -> category.animeCategoryId == it.categoryId
            }
        }
        val sorted = sortAllItems(inCategory, sort, trackerScores, randomSeed)
        category.key to if (matches != null) sorted.filter(matches) else sorted
    }
    return AllLibrary(categories, itemsByCategory)
}

fun chipCounts(animeIds: List<Long>, mangaIds: List<Long>): Map<LibraryMedia, Int> {
    val anime = animeIds.distinct().size
    val manga = mangaIds.distinct().size
    return mapOf(
        LibraryMedia.ALL to anime + manga,
        LibraryMedia.ANIME to anime,
        LibraryMedia.MANGA to manga,
    )
}

fun toggleSelection(selection: List<AllLibraryItem>, item: AllLibraryItem): List<AllLibraryItem> {
    return if (selection.any { it.key == item.key }) {
        selection.filterNot { it.key == item.key }
    } else {
        selection + item
    }
}

fun rangeSelection(
    selection: List<AllLibraryItem>,
    item: AllLibraryItem,
    tabItems: List<AllLibraryItem>,
): List<AllLibraryItem> {
    val last = selection.lastOrNull()
    val lastIndex = tabItems.indexOfFirst { it.key == last?.key }
    val index = tabItems.indexOfFirst { it.key == item.key }
    if (last == null || lastIndex < 0 || index < 0) return selection + item
    if (lastIndex == index) return selection

    val selectedKeys = selection.mapTo(HashSet()) { it.key }
    val range = tabItems.subList(minOf(lastIndex, index), maxOf(lastIndex, index) + 1)
    return selection + range.filterNot { it.key in selectedKeys }
}

fun selectAllItems(selection: List<AllLibraryItem>, tabItems: List<AllLibraryItem>): List<AllLibraryItem> {
    val selectedKeys = selection.mapTo(HashSet()) { it.key }
    return selection + tabItems.filterNot { it.key in selectedKeys }
}

fun invertSelection(selection: List<AllLibraryItem>, tabItems: List<AllLibraryItem>): List<AllLibraryItem> {
    val tabKeys = tabItems.mapTo(HashSet()) { it.key }
    val selectedKeys = selection.mapTo(HashSet()) { it.key }
    return selection.filterNot { it.key in tabKeys } + tabItems.filterNot { it.key in selectedKeys }
}

data class MediaSplit(val anime: List<Anime>, val manga: List<Manga>)

fun splitByMedia(selection: List<AllLibraryItem>): MediaSplit {
    return MediaSplit(
        anime = selection.filterIsInstance<AllLibraryItem.Anime>().map { it.item.libraryAnime.anime },
        manga = selection.filterIsInstance<AllLibraryItem.Manga>().map { it.item.libraryManga.manga },
    )
}

fun downloadAmount(action: DownloadAction): Int? = when (action) {
    DownloadAction.NEXT_1_ITEM -> 1
    DownloadAction.NEXT_5_ITEMS -> 5
    DownloadAction.NEXT_10_ITEMS -> 10
    DownloadAction.NEXT_25_ITEMS -> 25
    DownloadAction.UNVIEWED_ITEMS -> null
}

fun preselectedCategories(
    categories: List<Category>,
    common: Collection<Category>,
    mix: Collection<Category>,
): ImmutableList<CheckboxState<Category>> {
    return categories
        .filterNot { it.isSystemCategory }
        .map {
            when (it) {
                in common -> CheckboxState.State.Checked(it)
                in mix -> CheckboxState.TriState.Exclude(it)
                else -> CheckboxState.State.None(it)
            }
        }
        .toImmutableList()
}
