package eu.kanade.presentation.library.manga

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.unit.dp
import eu.kanade.presentation.library.components.LibraryCard
import eu.kanade.presentation.library.components.LibraryCardGrid
import eu.kanade.presentation.library.components.globalSearchItem
import eu.kanade.presentation.library.components.libraryGridAutoColumns
import eu.kanade.tachiyomi.ui.library.all.AllLibraryItem
import eu.kanade.tachiyomi.ui.library.all.CardOptions
import eu.kanade.tachiyomi.ui.library.all.sourceName
import eu.kanade.tachiyomi.ui.library.all.toCardModel
import eu.kanade.tachiyomi.ui.library.manga.MangaLibraryItem
import tachiyomi.domain.library.manga.LibraryManga
import tachiyomi.presentation.core.util.plus

@Composable
fun MangaLibraryCardGrid(
    items: List<MangaLibraryItem>,
    columns: Int,
    contentPadding: PaddingValues,
    selection: List<LibraryManga>,
    onClick: (LibraryManga) -> Unit,
    onLongClick: (LibraryManga) -> Unit,
    onClickContinueReading: ((LibraryManga) -> Unit)?,
    searchQuery: String?,
    onGlobalSearchClicked: () -> Unit,
    cardOptions: CardOptions,
    gridState: LazyGridState = rememberLazyGridState(),
) {
    val selectedIds = remember(selection) { selection.mapTo(HashSet()) { it.id } }

    LibraryCardGrid(
        items = items,
        columnsPref = columns,
        state = gridState,
        itemKey = { it.libraryManga.id },
        contentPadding = contentPadding + PaddingValues(top = 8.dp),
        leading = { globalSearchItem(searchQuery, onGlobalSearchClicked) },
        autoColumns = ::libraryGridAutoColumns,
    ) { libraryItem ->
        val model = remember(libraryItem, cardOptions) {
            AllLibraryItem.Manga(libraryItem).toCardModel(
                options = cardOptions,
                sourceName = libraryItem.sourceName,
                showPillMedia = false,
                showSeasonsLeft = true,
            )
        }
        LibraryCard(
            model = model,
            isSelected = libraryItem.libraryManga.id in selectedIds,
            inSelectionMode = selectedIds.isNotEmpty(),
            onClick = { onClick(libraryItem.libraryManga) },
            onLongClick = { onLongClick(libraryItem.libraryManga) },
            onClickContinue = remember(
                onClickContinueReading,
                libraryItem.libraryManga.id,
                libraryItem.unreadCount,
            ) {
                if (onClickContinueReading != null && libraryItem.unreadCount > 0) {
                    { onClickContinueReading(libraryItem.libraryManga) }
                } else {
                    null
                }
            },
        )
    }
}
