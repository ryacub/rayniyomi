package eu.kanade.presentation.library.anime

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import eu.kanade.presentation.library.components.DownloadsBadge
import eu.kanade.presentation.library.components.EntryCompactGridItem
import eu.kanade.presentation.library.components.LanguageBadge
import eu.kanade.presentation.library.components.LazyLibraryGrid
import eu.kanade.presentation.library.components.UnviewedBadge
import eu.kanade.presentation.library.components.globalSearchItem
import eu.kanade.tachiyomi.ui.library.all.CardOptions
import eu.kanade.tachiyomi.ui.library.anime.AnimeLibraryItem
import tachiyomi.domain.entries.anime.model.AnimeCover
import tachiyomi.domain.library.anime.LibraryAnime

@Composable
fun AnimeLibraryCompactGrid(
    items: List<AnimeLibraryItem>,
    showTitle: Boolean,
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

    LazyLibraryGrid(
        modifier = Modifier.fillMaxSize(),
        columns = columns,
        contentPadding = contentPadding,
        state = gridState,
    ) {
        globalSearchItem(searchQuery, onGlobalSearchClicked)

        items(
            items = items,
            key = { it.libraryAnime.id },
            contentType = { "anime_library_compact_grid_item" },
        ) { libraryItem ->
            val badges = libraryItem.badges(cardOptions)
            val anime = libraryItem.libraryAnime.anime
            EntryCompactGridItem(
                isSelected = libraryItem.libraryAnime.id in selectedIds,
                inSelectionMode = selectedIds.isNotEmpty(),
                title = anime.title.takeIf { showTitle },
                coverData = AnimeCover(
                    animeId = anime.id,
                    sourceId = anime.source,
                    isAnimeFavorite = anime.favorite,
                    url = anime.thumbnailUrl,
                    lastModified = anime.coverLastModified,
                ),
                coverBadgeStart = {
                    DownloadsBadge(count = badges.downloadCount)
                    UnviewedBadge(count = badges.unviewedCount)
                },
                coverBadgeEnd = {
                    LanguageBadge(
                        isLocal = badges.isLocal,
                        sourceLanguage = badges.sourceLanguage,
                    )
                },
                onLongClick = { onLongClick(libraryItem.libraryAnime) },
                onClick = { onClick(libraryItem.libraryAnime) },
                onClickContinueViewing = remember(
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
}
