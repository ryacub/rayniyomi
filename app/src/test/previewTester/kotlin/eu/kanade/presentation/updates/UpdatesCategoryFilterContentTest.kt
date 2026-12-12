package eu.kanade.presentation.updates

import android.app.Application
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
import tachiyomi.domain.category.model.Category

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [34])
class UpdatesCategoryFilterContentTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val horror = Category(id = 1, name = "Horror", order = 0, flags = 0, hidden = false)
    private val romance = Category(id = 2, name = "Romance", order = 1, flags = 0, hidden = false)
    private val action = Category(id = 3, name = "Action", order = 2, flags = 0, hidden = false)

    private fun setContent(onCycleCategory: (Category) -> Unit = {}) {
        composeRule.setContent {
            TachiyomiPreviewTheme {
                UpdatesCategoryFilterContent(
                    categories = listOf(horror, romance, action),
                    included = setOf("1"),
                    excluded = setOf("2"),
                    detailsText = "Details",
                    onCycleCategory = onCycleCategory,
                )
            }
        }
    }

    @Test
    fun `each row shows the state word of its category`() {
        setContent()

        composeRule.onNodeWithText("Included").assertExists()
        composeRule.onNodeWithText("Excluded").assertExists()
        composeRule.onNodeWithText("Not filtered").assertExists()
    }

    @Test
    fun `tapping a row cycles its category`() {
        val cycled = mutableListOf<Category>()
        setContent(onCycleCategory = { cycled += it })

        composeRule.onNodeWithText("Romance").performClick()

        assertEquals(listOf(romance), cycled)
    }
}
