package eu.kanade.presentation.library.components

import android.app.Application
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import eu.kanade.presentation.library.all.AllLibraryContent
import eu.kanade.presentation.library.anime.AnimeLibraryContent
import eu.kanade.presentation.library.manga.MangaLibraryContent
import eu.kanade.tachiyomi.ui.library.all.AllLibraryScreenModel
import eu.kanade.tachiyomi.ui.library.all.CardOptions
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import tachiyomi.domain.library.model.LibraryDisplayMode

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [34], qualifiers = "w360dp-h800dp")
class LibraryContentToolsRowTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun allContentShowsThePinnedToolsRow() {
        composeRule.setContent {
            AllLibraryContent(
                state = AllLibraryScreenModel.State(isLoading = false, activeFilterCount = 2),
                contentPadding = PaddingValues(),
                chipRow = null,
                updateStatus = {},
                currentPage = { 0 },
                onChangeCurrentPage = {},
                columnsFor = { 1 },
                onClickItem = {},
                onToggleSelection = {},
                onToggleRangeSelection = {},
                onClickContinueEntry = {},
                onClickCoverContinue = {},
                onOpenHistory = {},
                onRefresh = { false },
                onGlobalSearchClicked = {},
                onClickSort = {},
                onClickFilter = {},
                onClickLayout = {},
            )
        }
        assertToolsAreDisplayed()
    }

    @Test
    fun mangaContentShowsThePinnedToolsRow() {
        composeRule.setContent {
            MangaLibraryContent(
                categories = emptyList(),
                searchQuery = null,
                selection = emptyList(),
                contentPadding = PaddingValues(),
                currentPage = { 0 },
                hasActiveFilters = true,
                showPageTabs = false,
                onChangeCurrentPage = {},
                onMangaClicked = {},
                onContinueReadingClicked = null,
                onToggleSelection = {},
                onToggleRangeSelection = {},
                onRefresh = { false },
                onGlobalSearchClicked = {},
                getNumberOfMangaForCategory = { null },
                displayMode = LibraryDisplayMode.List,
                getColumnsForOrientation = { error("The empty page does not request grid columns") },
                libraryListSize = 1,
                newLayout = testNewLayout(),
                cardOptions = CardOptions(false, false, false, false, false),
                getLibraryForPage = { emptyList() },
            )
        }
        assertToolsAreDisplayed()
    }

    @Test
    fun animeContentShowsThePinnedToolsRow() {
        composeRule.setContent {
            AnimeLibraryContent(
                categories = emptyList(),
                searchQuery = null,
                selection = emptyList(),
                contentPadding = PaddingValues(),
                currentPage = { 0 },
                hasActiveFilters = true,
                showPageTabs = false,
                onChangeCurrentPage = {},
                onAnimeClicked = {},
                onContinueWatchingClicked = null,
                onToggleSelection = {},
                onToggleRangeSelection = {},
                onRefresh = { false },
                onGlobalSearchClicked = {},
                getNumberOfAnimeForCategory = { null },
                displayMode = LibraryDisplayMode.List,
                getColumnsForOrientation = { error("The empty page does not request grid columns") },
                libraryListSize = 1,
                newLayout = testNewLayout(),
                cardOptions = CardOptions(false, false, false, false, false),
                getAnimeLibraryForPage = { emptyList() },
            )
        }
        assertToolsAreDisplayed()
    }

    private fun testNewLayout() = LibraryNewLayout(
        hero = {},
        categoryNameLine = {},
        toolsRow = { _, isScrolled -> LibraryToolsRow("Recent", 2, true, isScrolled, {}, {}, {}) },
    )

    private fun assertToolsAreDisplayed() {
        composeRule.onNodeWithContentDescription("Filter, 2 active").assertIsDisplayed()
    }
}
