package eu.kanade.presentation.library.anime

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
import eu.kanade.tachiyomi.ui.library.anime.AnimeLibraryItem
import tachiyomi.domain.library.anime.LibraryAnime
import tachiyomi.presentation.core.util.plus

@Composable
fun AnimeLibraryCardGrid(
    items: List<AnimeLibraryItem>,
    columns: Int,
    contentPadding: PaddingValues,
    selection: List<LibraryAnime>,
    onClick: (LibraryAnime) -> Unit,
    onLongClick: (LibraryAnime) -> Unit,
    onClickContinueWatching: ((LibraryAnime) -> Unit)?,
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
        itemKey = { it.libraryAnime.id },
        contentPadding = contentPadding + PaddingValues(top = 8.dp),
        leading = { globalSearchItem(searchQuery, onGlobalSearchClicked) },
        autoColumns = ::libraryGridAutoColumns,
    ) { libraryItem ->
        val model = remember(libraryItem, cardOptions) {
            AllLibraryItem.Anime(libraryItem).toCardModel(
                options = cardOptions,
                sourceName = libraryItem.sourceName,
                showPillMedia = false,
                showSeasonsLeft = true,
            )
        }
        LibraryCard(
            model = model,
            isSelected = libraryItem.libraryAnime.id in selectedIds,
            inSelectionMode = selectedIds.isNotEmpty(),
            onClick = { onClick(libraryItem.libraryAnime) },
            onLongClick = { onLongClick(libraryItem.libraryAnime) },
            onClickContinue = remember(
                onClickContinueWatching,
                libraryItem.libraryAnime.id,
                libraryItem.unseenCount,
            ) {
                if (onClickContinueWatching != null && libraryItem.unseenCount > 0) {
                    { onClickContinueWatching(libraryItem.libraryAnime) }
                } else {
                    null
                }
            },
        )
    }
}
