package eu.kanade.presentation.library.components

import android.app.Application
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import eu.kanade.presentation.theme.TachiyomiPreviewTheme
import eu.kanade.tachiyomi.ui.library.LibraryMedia
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [34])
class LibraryChipRowTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val counts = mapOf(LibraryMedia.ALL to 5, LibraryMedia.ANIME to 3, LibraryMedia.MANGA to 2)

    private fun setRow(
        selected: LibraryMedia,
        showNovels: Boolean,
        onSelect: (LibraryMedia) -> Unit = {},
    ) {
        composeRule.setContent {
            TachiyomiPreviewTheme {
                LibraryChipRow(
                    selected = selected,
                    onSelect = onSelect,
                    showNovels = showNovels,
                    counts = counts,
                )
            }
        }
    }

    @Test
    fun `shows All, Anime and Manga with their counts`() {
        setRow(selected = LibraryMedia.ALL, showNovels = false)

        composeRule.onNodeWithText("All (5)").assertIsSelected()
        composeRule.onNodeWithText("Anime (3)").assertIsNotSelected()
        composeRule.onNodeWithText("Manga (2)").assertIsNotSelected()
    }

    @Test
    fun `hides the Novels chip until the plugin is ready`() {
        setRow(selected = LibraryMedia.ALL, showNovels = false)

        composeRule.onNodeWithText("Novels").assertDoesNotExist()
    }

    @Test
    fun `shows the Novels chip when the plugin is ready`() {
        setRow(selected = LibraryMedia.ALL, showNovels = true)

        composeRule.onNodeWithText("Novels").assertExists()
    }

    @Test
    fun `tapping a chip reports its media`() {
        val selected = mutableListOf<LibraryMedia>()
        setRow(selected = LibraryMedia.ALL, showNovels = false, onSelect = { selected += it })

        composeRule.onNodeWithText("Manga (2)").performClick()

        assertEquals(listOf(LibraryMedia.MANGA), selected)
    }
}
