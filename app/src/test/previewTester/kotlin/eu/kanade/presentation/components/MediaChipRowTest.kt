package eu.kanade.presentation.components

import android.app.Application
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Book
import androidx.compose.material.icons.outlined.PlayCircle
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import eu.kanade.presentation.theme.TachiyomiPreviewTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [34])
class MediaChipRowTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val chips = listOf(
        MediaChip(value = "anime", label = "Anime", icon = Icons.Outlined.PlayCircle, count = 3),
        MediaChip(value = "manga", label = "Manga", icon = Icons.Outlined.Book),
    )

    private fun setRow(selected: String, onSelect: (String) -> Unit = {}) {
        composeRule.setContent {
            TachiyomiPreviewTheme {
                MediaChipRow(chips = chips, selected = selected, onSelect = onSelect)
            }
        }
    }

    @Test
    fun `a chip with a count shows the name and the count`() {
        setRow(selected = "anime")

        composeRule.onNodeWithText("Anime (3)").assertExists()
    }

    @Test
    fun `a chip without a count shows only its name`() {
        setRow(selected = "anime")

        composeRule.onNodeWithText("Manga").assertExists()
    }

    @Test
    fun `only the selected chip is selected`() {
        setRow(selected = "manga")

        composeRule.onNodeWithText("Manga").assertIsSelected()
        composeRule.onNodeWithText("Anime (3)").assertIsNotSelected()
    }

    @Test
    fun `tapping a chip reports its value`() {
        val selected = mutableListOf<String>()
        setRow(selected = "anime", onSelect = { selected += it })

        composeRule.onNodeWithText("Manga").performClick()

        assertEquals(listOf("manga"), selected)
    }
}
