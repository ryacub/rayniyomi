package eu.kanade.tachiyomi.ui.library.manga

import eu.kanade.presentation.library.components.LibrarySheetInfo
import eu.kanade.presentation.library.components.shownCount
import tachiyomi.domain.category.model.Category

internal fun MangaLibraryScreenModel.State.sheetInfo(category: Category): LibrarySheetInfo {
    val shown = getLibraryItemsByCategoryId(category.id).orEmpty()
    return LibrarySheetInfo(
        count = shownCount(shown.size, categoryTotals[category.id]),
        firstTitle = shown.firstOrNull()?.libraryManga?.manga?.title,
        covers = covers,
        searchActive = !searchQuery.isNullOrEmpty(),
    )
}
