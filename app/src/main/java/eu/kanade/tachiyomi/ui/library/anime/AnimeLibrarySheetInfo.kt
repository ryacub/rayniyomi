package eu.kanade.tachiyomi.ui.library.anime

import eu.kanade.presentation.library.components.LibrarySheetInfo
import eu.kanade.presentation.library.components.shownCount
import tachiyomi.domain.category.model.Category

internal fun AnimeLibraryScreenModel.State.sheetInfo(category: Category): LibrarySheetInfo {
    val shown = getAnimelibItemsByCategoryId(category.id).orEmpty()
    return LibrarySheetInfo(
        count = shownCount(shown.size, categoryTotals[category.id]),
        firstTitle = shown.firstOrNull()?.libraryAnime?.anime?.title,
        covers = covers,
        searchActive = !searchQuery.isNullOrEmpty(),
    )
}
