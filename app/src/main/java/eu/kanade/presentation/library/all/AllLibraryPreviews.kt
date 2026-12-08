package eu.kanade.presentation.library.all

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import eu.kanade.presentation.library.components.BoardWidthPreview
import eu.kanade.presentation.library.components.PillMedia
import eu.kanade.presentation.theme.TachiyomiPreviewTheme
import tachiyomi.domain.entries.anime.model.AnimeCover
import tachiyomi.domain.entries.manga.model.MangaCover

private val AnimeContinue = ContinueCardModel(
    key = "ANIME:1",
    coverData = AnimeCover(animeId = 1, sourceId = 1, isAnimeFavorite = true, url = null, lastModified = 0),
    title = "Frieren: Beyond Journey's End",
    media = PillMedia.ANIME,
    seen = 24,
    fraction = 24f / 28f,
)

private val MangaContinue = ContinueCardModel(
    key = "MANGA:2",
    coverData = MangaCover(mangaId = 2, sourceId = 2, isMangaFavorite = true, url = null, lastModified = 0),
    title = "One Piece",
    media = PillMedia.MANGA,
    seen = 165,
    fraction = 0.4f,
)

@BoardWidthPreview
@Composable
private fun ContinueRowPreview() {
    TachiyomiPreviewTheme {
        Surface {
            Column(modifier = Modifier.width(390.dp)) {
                ContinueRow(
                    items = listOf(AnimeContinue, MangaContinue),
                    onOpen = {},
                    onResume = {},
                    onOpenHistory = {},
                )
            }
        }
    }
}

@BoardWidthPreview
@Composable
private fun CatalogHeaderPreview() {
    TachiyomiPreviewTheme {
        Surface {
            Column(modifier = Modifier.width(390.dp).padding(vertical = 8.dp)) {
                CatalogHeader(
                    title = null,
                    count = 42,
                    sortLabel = "Sort: Alphabetically",
                    showsListIcon = true,
                    onClickSort = {},
                    onClickLayout = {},
                )
                CatalogHeader(
                    title = "Favorites",
                    count = null,
                    sortLabel = "Sort: Last viewed",
                    showsListIcon = false,
                    onClickSort = {},
                    onClickLayout = {},
                )
                AllLibraryTabs(
                    tabs = listOf(AllTab("Default", 30), AllTab("Favorites", 12), AllTab("Weekly", null)),
                    selectedIndex = 1,
                    onClickTab = {},
                )
            }
        }
    }
}
