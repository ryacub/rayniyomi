package eu.kanade.tachiyomi.ui.browse.anime.migration.anime.season

import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.remember
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.paging.LoadState
import androidx.paging.LoadStates
import androidx.paging.PagingData
import androidx.paging.compose.collectAsLazyPagingItems
import eu.kanade.presentation.theme.TachiyomiPreviewTheme
import eu.kanade.tachiyomi.test.create
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flowOf
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import tachiyomi.domain.entries.anime.model.Anime
import tachiyomi.domain.library.model.LibraryDisplayMode
import java.io.IOException

@RunWith(RobolectricTestRunner::class)
@Config(application = android.app.Application::class, sdk = [28], qualifiers = "w411dp-h891dp")
class MigrateSeasonSelectSnackbarTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun anAppendErrorShowsTheRetrySnackbar() {
        val anime = Anime.create().copy(id = 1L, source = 2L, title = "Season")
        val pagingData = flowOf<PagingData<StateFlow<Anime>>>(
            PagingData.from(
                listOf(MutableStateFlow(anime)),
                sourceLoadStates = LoadStates(
                    refresh = LoadState.NotLoading(endOfPaginationReached = false),
                    prepend = LoadState.NotLoading(endOfPaginationReached = true),
                    append = LoadState.Error(IOException("offline")),
                ),
            ),
        )
        composeRule.setContent {
            val items = pagingData.collectAsLazyPagingItems()
            val snackbarHostState = remember { SnackbarHostState() }
            TachiyomiPreviewTheme {
                MigrateSeasonSelectContent(
                    title = "Title",
                    source = null,
                    animeList = items,
                    columns = GridCells.Fixed(1),
                    displayMode = LibraryDisplayMode.CompactGrid,
                    snackbarHostState = snackbarHostState,
                    onNavigateUp = {},
                    onWebViewClick = {},
                    onHelpClick = {},
                    onLocalAnimeSourceHelpClick = {},
                    onAnimeClick = {},
                    onAnimeLongClick = {},
                )
            }
        }

        composeRule.waitUntil(5_000) {
            composeRule.onAllNodesWithTextCount("Retry") > 0
        }
        composeRule.onNodeWithText("Retry").assertExists()
    }

    private fun androidx.compose.ui.test.junit4.ComposeContentTestRule.onAllNodesWithTextCount(text: String): Int =
        androidx.compose.ui.test.onAllNodesWithText(text).fetchSemanticsNodes().size
}
