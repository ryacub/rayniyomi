package eu.kanade.tachiyomi.ui.library.all

import tachiyomi.domain.library.model.LibraryDisplayMode

data class ContinueProgress(val seen: Long, val fraction: Float)

fun AllLibraryItem.continueProgress(): ContinueProgress = ContinueProgress(seen = 0, fraction = 0f)

fun layoutToggleTarget(mode: LibraryDisplayMode): LibraryDisplayMode = LibraryDisplayMode.CompactGrid

fun layoutButtonShowsList(mode: LibraryDisplayMode): Boolean = false

fun categoryTabsVisible(showCategoryTabs: Boolean, categoryCount: Int, searchQuery: String?): Boolean = false

fun showCountPills(showItemCount: Boolean, searchQuery: String?): Boolean = false
