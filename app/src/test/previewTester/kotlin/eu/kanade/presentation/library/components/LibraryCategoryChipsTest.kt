package eu.kanade.presentation.library.components

import android.app.Application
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
class LibraryCategoryChipsTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val chips = listOf(
        LibraryCategoryChip("Default", 30),
        LibraryCategoryChip("Favorites", 12),
        LibraryCategoryChip("Weekly", null),
    )

    private fun setChips(selectedIndex: Int, onClick: (Int) -> Unit = {}) {
        composeRule.setContent {
            TachiyomiPreviewTheme {
                LibraryCategoryChips(chips = chips, selectedIndex = selectedIndex, onClick = onClick)
            }
        }
    }

    @Test
    fun `only the chip at the selected index is selected`() {
        setChips(selectedIndex = 1)

        composeRule.onNodeWithText("Favorites (12)").assertIsSelected()
        composeRule.onNodeWithText("Default (30)").assertIsNotSelected()
        composeRule.onNodeWithText("Weekly").assertIsNotSelected()
    }

    @Test
    fun `a chip without a count shows only its name`() {
        setChips(selectedIndex = 0)

        composeRule.onNodeWithText("Weekly").assertExists()
    }

    @Test
    fun `tapping a chip reports its index`() {
        val clicked = mutableListOf<Int>()
        setChips(selectedIndex = 0, onClick = { clicked += it })

        composeRule.onNodeWithText("Weekly").performClick()

        assertEquals(listOf(2), clicked)
    }
}
