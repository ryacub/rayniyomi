package eu.kanade.presentation.history

import android.app.Application
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import eu.kanade.presentation.theme.TachiyomiPreviewTheme
import eu.kanade.tachiyomi.ui.history.HistoryMedia
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [34])
class HistoryMediaScreenTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun setScreen(
        searchQuery: String?,
        media: HistoryMedia = HistoryMedia.ALL,
        onSearchQueryChange: (String?) -> Unit = {},
    ) {
        composeRule.setContent {
            TachiyomiPreviewTheme {
                var selected by remember { mutableStateOf(media) }
                HistoryMediaScreen(
                    media = selected,
                    onSelectMedia = { selected = it },
                    searchQuery = searchQuery,
                    onSearchQueryChange = onSearchQueryChange,
                    groups = emptyList(),
                    snackbarHostState = SnackbarHostState(),
                    onClickCover = {},
                    onClickResume = {},
                    onClickFavorite = {},
                    onClickDelete = {},
                    onClickClearHistory = {},
                )
            }
        }
    }

    @Test
    fun `the chip row shows All Anime and Manga with the selected media selected`() {
        setScreen(searchQuery = null, media = HistoryMedia.MANGA)

        composeRule.onNodeWithText("All").assertIsDisplayed()
        composeRule.onNodeWithText("Anime").assertIsDisplayed()
        composeRule.onNodeWithText("Manga").assertIsSelected()
    }

    @Test
    fun `the search action opens the field with an empty query`() {
        val queries = mutableListOf<String?>()
        setScreen(searchQuery = null, onSearchQueryChange = { queries += it })

        composeRule.onNodeWithContentDescription("Search").performClick()

        assertEquals(listOf<String?>(""), queries)
    }

    @Test
    fun `clearing the field closes search with a null query`() {
        val queries = mutableListOf<String?>()
        setScreen(searchQuery = "frieren", onSearchQueryChange = { queries += it })

        composeRule.onNodeWithContentDescription("Clear search").performClick()

        assertEquals(listOf<String?>(null), queries)
    }

    @Test
    fun `selecting another chip keeps the query in the field and does not change the search`() {
        val queries = mutableListOf<String?>()
        setScreen(searchQuery = "frieren", onSearchQueryChange = { queries += it })

        composeRule.onNodeWithText("Manga").performClick()

        composeRule.onNodeWithText("frieren").assertIsDisplayed()
        assertEquals(emptyList<String?>(), queries)
    }
}
