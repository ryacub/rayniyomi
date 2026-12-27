package eu.kanade.presentation.library.components

import android.app.Application
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.Text
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotDisplayed
import androidx.compose.ui.test.hasAnyDescendant
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNode
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.unit.dp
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
    @Config(application = Application::class, sdk = [34], qualifiers = "w360dp-h320dp")
    fun allMediaChipsScrollAwayWhileToolsStayPinnedOnAnEmptyPage() {
        composeRule.setContent {
            AllLibraryContent(
                state = AllLibraryScreenModel.State(isLoading = false, activeFilterCount = 2),
                contentPadding = PaddingValues(),
                chipRow = {
                    Box(Modifier.fillMaxWidth().height(360.dp).testTag("media chips")) {
                        Text("Media chips")
                    }
                },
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

        composeRule.onNode(hasScrollAction() and hasAnyDescendant(hasTestTag("media chips")))
            .performSemanticsAction(SemanticsActions.ScrollBy) { it(0f, 1000f) }

        composeRule.onNodeWithText("Media chips").assertIsNotDisplayed()
        composeRule.onNodeWithContentDescription("Filter, 2 active").assertIsDisplayed()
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
