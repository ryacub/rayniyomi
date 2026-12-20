package mihon.feature.upcoming

import android.app.Application
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import eu.kanade.presentation.theme.TachiyomiPreviewTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import tachiyomi.core.common.i18n.stringResource
import tachiyomi.domain.category.model.Category
import tachiyomi.i18n.MR
import tachiyomi.i18n.aniyomi.AYMR

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [34])
class UpcomingCategoryFilterSheetTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val context get() = ApplicationProvider.getApplicationContext<Application>()

    private val horror = Category(id = 1, name = "Horror", order = 0, flags = 0, hidden = false)
    private val romance = Category(id = 2, name = "Romance", order = 1, flags = 0, hidden = false)

    private fun setSheet(
        onCycleCategory: (Category) -> Unit = {},
        onReset: () -> Unit = {},
    ) {
        composeRule.setContent {
            TachiyomiPreviewTheme {
                UpcomingCategoryFilterSheet(
                    categories = listOf(horror, romance),
                    included = setOf("1"),
                    excluded = setOf("2"),
                    detailsText = "Details of the filter",
                    onCycleCategory = onCycleCategory,
                    onReset = onReset,
                    onDismissRequest = {},
                )
            }
        }
        composeRule.waitForIdle()
    }

    @Test
    fun `the title Categories shows once`() {
        setSheet()

        composeRule.onAllNodesWithText(context.stringResource(MR.strings.categories)).assertCountEquals(1)
    }

    @Test
    fun `the sheet shows the hint and the details text`() {
        setSheet()

        composeRule.onNodeWithText(context.stringResource(AYMR.strings.library_filter_hint)).assertExists()
        composeRule.onNodeWithText("Details of the filter").assertExists()
    }

    @Test
    fun `tapping Reset calls onReset`() {
        var resets = 0
        setSheet(onReset = { resets++ })

        composeRule.onNodeWithText(context.stringResource(MR.strings.action_reset)).performClick()

        assertEquals(1, resets)
    }

    @Test
    fun `tapping a category row cycles it`() {
        val cycled = mutableListOf<Category>()
        setSheet(onCycleCategory = { cycled += it })

        composeRule.onNodeWithText("Romance").performClick()

        assertEquals(listOf(romance), cycled)
    }
}
