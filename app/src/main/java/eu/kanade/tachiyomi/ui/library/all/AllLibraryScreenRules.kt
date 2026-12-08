package eu.kanade.tachiyomi.ui.library.all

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
