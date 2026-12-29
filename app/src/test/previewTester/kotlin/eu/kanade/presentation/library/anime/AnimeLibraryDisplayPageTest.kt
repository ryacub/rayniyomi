package eu.kanade.presentation.library.anime

import android.app.Application
import androidx.compose.foundation.layout.Column
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.test.core.app.ApplicationProvider
import eu.kanade.presentation.theme.TachiyomiPreviewTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import tachiyomi.core.common.i18n.stringResource
import tachiyomi.core.common.preference.InMemoryPreferenceStore
import tachiyomi.domain.library.model.LibraryDisplayMode
import tachiyomi.domain.library.service.LibraryPreferences
import tachiyomi.i18n.MR
import tachiyomi.i18n.aniyomi.AYMR

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [34])
class AnimeLibraryDisplayPageTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val context get() = ApplicationProvider.getApplicationContext<Application>()

    private fun setPage(shown: LibraryDisplayMode, newUi: Boolean) {
        val preferences = LibraryPreferences(InMemoryPreferenceStore(emptySequence()))
        composeRule.setContent {
            TachiyomiPreviewTheme {
                Column {
                    DisplayPage(
                        libraryPreferences = preferences,
                        displayMode = shown,
                        newUi = newUi,
                        onSelectDisplayMode = {},
                    )
                }
            }
        }
    }

    @Test
    fun `with the new interface the Card tile is selected and the category chips switch shows`() {
        setPage(LibraryDisplayMode.CardGrid, newUi = true)

        composeRule.onNode(
            hasText(context.stringResource(AYMR.strings.library_sheet_layout_card)) and isSelectable(),
        ).assertIsSelected()
        composeRule.onNodeWithText(context.stringResource(AYMR.strings.library_sheet_category_chips)).assertExists()
    }

    @Test
    fun `without the new interface there is no Card grid chip and the tabs checkbox keeps its label`() {
        setPage(LibraryDisplayMode.ComfortableGrid, newUi = false)

        composeRule.onNodeWithText(context.stringResource(AYMR.strings.all_display_card_grid)).assertDoesNotExist()
        composeRule.onNodeWithText(
            context.stringResource(MR.strings.action_display_comfortable_grid),
        ).assertIsSelected()
        composeRule.onNodeWithText(context.stringResource(MR.strings.action_display_show_tabs)).assertExists()
    }
}
