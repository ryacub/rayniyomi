package eu.kanade.tachiyomi.ui.library.all

import tachiyomi.core.common.preference.TriState
import tachiyomi.domain.library.model.LibraryDisplayMode

data class ContinueProgress(val seen: Long, val fraction: Float)

fun AllLibraryItem.continueProgress(): ContinueProgress {
    val seen = (totalCount - unviewedCount).coerceAtLeast(0)
    val fraction = if (totalCount > 0) (seen.toFloat() / totalCount).coerceIn(0f, 1f) else 0f
    return ContinueProgress(seen, fraction)
}

fun layoutToggleTarget(mode: LibraryDisplayMode): LibraryDisplayMode {
    return if (mode == LibraryDisplayMode.List) LibraryDisplayMode.CardGrid else LibraryDisplayMode.List
}

fun layoutButtonShowsList(mode: LibraryDisplayMode): Boolean = mode != LibraryDisplayMode.List

fun categoryTabsVisible(showCategoryTabs: Boolean, categoryCount: Int, searchQuery: String?): Boolean {
    return (showCategoryTabs || !searchQuery.isNullOrEmpty()) && categoryCount > 1
}

fun showCountPills(showItemCount: Boolean, searchQuery: String?): Boolean {
    return showItemCount || !searchQuery.isNullOrEmpty()
}

internal fun combinedTrackerFilterValues(
    anime: Map<Long, TriState>,
    manga: Map<Long, TriState>,
): List<TriState> = (anime.keys + manga.keys).map { id ->
    val animeActive = anime[id]?.let { it != TriState.DISABLED } == true
    val mangaActive = manga[id]?.let { it != TriState.DISABLED } == true
    if (animeActive || mangaActive) TriState.ENABLED_IS else TriState.DISABLED
}

enum class SelectionWords { ANIME, MANGA, MIXED }

fun selectionWords(kind: SelectionKind): SelectionWords = when (kind) {
    SelectionKind.ANIME_ONLY -> SelectionWords.ANIME
    SelectionKind.MANGA_ONLY -> SelectionWords.MANGA
    SelectionKind.MIXED -> SelectionWords.MIXED
}

data class AllBottomBar(val showSetCategories: Boolean, val showDownload: Boolean)

fun allBottomBar(kind: SelectionKind, containsLocal: Boolean): AllBottomBar {
    return AllBottomBar(showSetCategories = kind.canSetCategories, showDownload = !containsLocal)
}

enum class AllSettingsPage(val index: Int) {
    FILTER(0),
    SORT(1),
    DISPLAY(2),
}
