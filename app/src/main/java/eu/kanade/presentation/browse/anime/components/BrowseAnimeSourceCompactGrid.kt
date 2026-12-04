package eu.kanade.presentation.browse.anime.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.unit.dp
import androidx.paging.LoadState
import androidx.paging.compose.LazyPagingItems
import eu.kanade.presentation.browse.BrowseSourceDesignGridItem
import eu.kanade.presentation.browse.BrowseSourceLoadingItem
import eu.kanade.presentation.browse.InLibraryBadge
import eu.kanade.presentation.library.components.CommonEntryItemDefaults
import eu.kanade.presentation.library.components.EntryCompactGridItem
import eu.kanade.presentation.util.LibraryTransitionCover
import kotlinx.coroutines.flow.StateFlow
import tachiyomi.domain.entries.anime.model.Anime
import tachiyomi.domain.entries.anime.model.AnimeCover
import tachiyomi.domain.library.model.LibraryDisplayMode
import tachiyomi.presentation.core.util.plus

@Composable
fun BrowseAnimeSourceCompactGrid(
    animeList: LazyPagingItems<StateFlow<Anime>>,
    columns: GridCells,
    displayMode: LibraryDisplayMode,
    newUi: Boolean = false,
    contentPadding: PaddingValues,
    onAnimeClick: (Anime) -> Unit,
    onAnimeLongClick: (Anime) -> Unit,
) {
    LazyVerticalGrid(
        columns = columns,
        contentPadding = contentPadding + PaddingValues(8.dp),
        verticalArrangement = Arrangement.spacedBy(CommonEntryItemDefaults.GridVerticalSpacer),
        horizontalArrangement = Arrangement.spacedBy(CommonEntryItemDefaults.GridHorizontalSpacer),
    ) {
        if (animeList.loadState.prepend is LoadState.Loading) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                BrowseSourceLoadingItem()
            }
        }

        items(count = animeList.itemCount) { index ->
            val anime by animeList[index]?.collectAsState() ?: return@items
            BrowseAnimeSourceCompactGridItem(
                anime = anime,
                onClick = { onAnimeClick(anime) },
                displayMode = displayMode,
                newUi = newUi,
                onLongClick = { onAnimeLongClick(anime) },
            )
        }

        if (animeList.loadState.refresh is LoadState.Loading || animeList.loadState.append is LoadState.Loading) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                BrowseSourceLoadingItem()
            }
        }
    }
}

@Composable
private fun BrowseAnimeSourceCompactGridItem(
    anime: Anime,
    displayMode: LibraryDisplayMode,
    newUi: Boolean,
    onClick: () -> Unit = {},
    onLongClick: () -> Unit = onClick,
) {
    val cover = AnimeCover(
        animeId = anime.id,
        sourceId = anime.source,
        isAnimeFavorite = anime.favorite,
        url = anime.thumbnailUrl,
        lastModified = anime.coverLastModified,
    )
    if (newUi) {
        BrowseSourceDesignGridItem(
            title = anime.title,
            cover = { modifier -> LibraryTransitionCover(data = cover, modifier = modifier, source = true) },
            inLibrary = anime.favorite,
            displayMode = displayMode,
            onClick = onClick,
            onLongClick = onLongClick,
        )
    } else {
        EntryCompactGridItem(
            title = anime.title.takeUnless { displayMode == LibraryDisplayMode.CoverOnlyGrid },
            contentDescription = anime.title,
            coverData = cover,
            coverAlpha = if (anime.favorite) CommonEntryItemDefaults.BrowseFavoriteCoverAlpha else 1f,
            coverBadgeStart = { InLibraryBadge(enabled = anime.favorite) },
            onLongClick = onLongClick,
            onClick = onClick,
        )
    }
}
