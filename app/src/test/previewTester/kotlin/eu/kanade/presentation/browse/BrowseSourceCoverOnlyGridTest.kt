package eu.kanade.presentation.browse

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import androidx.paging.PagingData
import androidx.paging.compose.collectAsLazyPagingItems
import eu.kanade.presentation.browse.anime.BrowseAnimeSourceContent
import eu.kanade.presentation.theme.TachiyomiPreviewTheme
import eu.kanade.tachiyomi.test.create
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flowOf
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import tachiyomi.domain.entries.anime.model.Anime
import tachiyomi.domain.entries.manga.model.Manga
import tachiyomi.domain.library.model.LibraryDisplayMode
import eu.kanade.presentation.browse.manga.BrowseSourceContent as BrowseMangaSourceContent

@RunWith(RobolectricTestRunner::class)
@Config(application = android.app.Application::class, sdk = [28], qualifiers = "w411dp-h891dp")
class BrowseSourceCoverOnlyGridTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun animeCoverOnlyGridHidesTheTitle() {
        val title = "Cover-only anime"
        var clicked = false
        showAnime(Anime.create().copy(id = 1L, source = 2L, title = title)) { clicked = true }

        composeRule.onNode(hasClickAction()).performClick()
        assertTrue(clicked)
        composeRule.onAllNodesWithText(title).assertCountEquals(0)
    }

    @Test
    fun mangaCoverOnlyGridHidesTheTitle() {
        val title = "Cover-only manga"
        var clicked = false
        showManga(Manga.create().copy(id = 1L, source = 2L, title = title)) { clicked = true }

        composeRule.onNode(hasClickAction()).performClick()
        assertTrue(clicked)
        composeRule.onAllNodesWithText(title).assertCountEquals(0)
    }

    private fun showAnime(anime: Anime, onClick: () -> Unit) {
        val pagingData = flowOf<PagingData<StateFlow<Anime>>>(PagingData.from(listOf(MutableStateFlow(anime))))
        composeRule.setContent {
            val items = pagingData.collectAsLazyPagingItems()
            TachiyomiPreviewTheme {
                BrowseAnimeSourceContent(
                    source = null,
                    animeList = items,
                    columns = GridCells.Fixed(1),
                    displayMode = LibraryDisplayMode.CoverOnlyGrid,
                    snackbarHostState = SnackbarHostState(),
                    contentPadding = PaddingValues(0.dp),
                    onWebViewClick = {},
                    onHelpClick = {},
                    onLocalAnimeSourceHelpClick = {},
                    onAnimeClick = { onClick() },
                    onAnimeLongClick = {},
                )
            }
        }
    }

    private fun showManga(manga: Manga, onClick: () -> Unit) {
        val pagingData = flowOf<PagingData<StateFlow<Manga>>>(PagingData.from(listOf(MutableStateFlow(manga))))
        composeRule.setContent {
            val items = pagingData.collectAsLazyPagingItems()
            TachiyomiPreviewTheme {
                BrowseMangaSourceContent(
                    source = null,
                    mangaList = items,
                    columns = GridCells.Fixed(1),
                    displayMode = LibraryDisplayMode.CoverOnlyGrid,
                    snackbarHostState = SnackbarHostState(),
                    contentPadding = PaddingValues(0.dp),
                    onWebViewClick = {},
                    onHelpClick = {},
                    onLocalSourceHelpClick = {},
                    onMangaClick = { onClick() },
                    onMangaLongClick = {},
                )
            }
        }
    }
}
