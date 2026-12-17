package eu.kanade.presentation.library.anime

import android.app.Application
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import eu.kanade.domain.base.BasePreferences
import eu.kanade.presentation.theme.TachiyomiPreviewTheme
import eu.kanade.tachiyomi.data.track.TrackerManager
import eu.kanade.tachiyomi.ui.library.anime.AnimeLibrarySettingsScreenModel
import eu.kanade.tachiyomi.ui.updates.InMemoryPreferenceStore
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.flow.flowOf
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import tachiyomi.core.common.i18n.stringResource
import tachiyomi.core.common.preference.TriState
import tachiyomi.domain.library.model.LibraryDisplayMode
import tachiyomi.domain.library.service.LibraryPreferences
import tachiyomi.i18n.MR
import tachiyomi.i18n.aniyomi.AYMR

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [34])
class AnimeLibrarySettingsSheetTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val context get() = ApplicationProvider.getApplicationContext<Application>()

    private val store = InMemoryPreferenceStore()
    private val libraryPreferences = LibraryPreferences(store)

    private fun setDialog(
        page: Int,
        newUi: Boolean = true,
        shown: LibraryDisplayMode = LibraryDisplayMode.CardGrid,
    ) {
        val trackerManager = mockk<TrackerManager> {
            every { loggedInTrackersFlow() } returns flowOf(emptyList())
            every { loggedInTrackers() } returns emptyList()
        }
        val screenModel = AnimeLibrarySettingsScreenModel(
            preferences = BasePreferences(context, store),
            libraryPreferences = libraryPreferences,
            setAnimeDisplayMode = mockk(relaxed = true),
            setSortModeForCategory = mockk(relaxed = true),
            trackerManager = trackerManager,
        )
        composeRule.setContent {
            TachiyomiPreviewTheme {
                AnimeLibrarySettingsDialog(
                    onDismissRequest = {},
                    screenModel = screenModel,
                    category = null,
                    shownDisplayMode = shown,
                    initialPage = page,
                    newUi = newUi,
                )
            }
        }
        composeRule.waitForIdle()
    }

    private fun hasState(value: String) = SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, value)

    @Test
    fun `newUiFilterTabShowsHintAndIncludedBadge`() {
        libraryPreferences.filterUnseen().set(TriState.ENABLED_IS)
        setDialog(page = 0)

        composeRule.onNodeWithText("Tap to include, tap again to exclude").assertExists()
        composeRule.onNodeWithText(context.stringResource(MR.strings.updates_filter_state_included)).assertExists()
    }

    @Test
    fun `newUiFilterRowCyclesThreeStates`() {
        setDialog(page = 0)
        val row = context.stringResource(AYMR.strings.action_filter_unseen)
        val pref = libraryPreferences.filterUnseen()

        composeRule.onNodeWithText(row).performClick()
        assertEquals(TriState.ENABLED_IS, pref.get())
        composeRule.onNodeWithText(row).assert(hasState("Included"))

        composeRule.onNodeWithText(row).performClick()
        assertEquals(TriState.ENABLED_NOT, pref.get())
        composeRule.onNodeWithText(row).assert(hasState("Excluded"))

        composeRule.onNodeWithText(row).performClick()
        assertEquals(TriState.DISABLED, pref.get())
    }

    @Test
    fun `newUiSortTabShowsHintAndMarksActiveSelected`() {
        setDialog(page = 1)

        composeRule.onNodeWithText("Tap the active option to reverse the order").assertExists()
        composeRule.onNodeWithText(context.stringResource(MR.strings.action_sort_alpha)).assertIsSelected()
    }

    @Test
    fun `newUiFilterResetClearsFilters`() {
        libraryPreferences.filterUnseen().set(TriState.ENABLED_IS)
        libraryPreferences.filterStartedAnime().set(TriState.ENABLED_NOT)
        setDialog(page = 0)

        composeRule.onNodeWithText(context.stringResource(MR.strings.action_reset)).performClick()

        assertEquals(TriState.DISABLED, libraryPreferences.filterUnseen().get())
        assertEquals(TriState.DISABLED, libraryPreferences.filterStartedAnime().get())
    }

    @Test
    fun `newUiDisplayResetRestoresDefaults`() {
        libraryPreferences.displayMode().set(LibraryDisplayMode.List)
        libraryPreferences.libraryListSize().set(5)
        libraryPreferences.animePortraitColumns().set(4)
        libraryPreferences.animeLandscapeColumns().set(6)
        libraryPreferences.unreadBadge().set(false)
        libraryPreferences.categoryTabs().set(false)
        setDialog(page = 2, shown = LibraryDisplayMode.List)

        composeRule.onNodeWithText(context.stringResource(MR.strings.action_reset)).performClick()

        assertFalse(libraryPreferences.displayMode().isSet())
        assertEquals(0, libraryPreferences.libraryListSize().get())
        assertEquals(0, libraryPreferences.animePortraitColumns().get())
        assertEquals(0, libraryPreferences.animeLandscapeColumns().get())
        assertTrue(libraryPreferences.unreadBadge().get())
        assertTrue(libraryPreferences.categoryTabs().get())
    }

    @Test
    fun `oldUiStillUsesTabbedDialog`() {
        setDialog(page = 0, newUi = false)

        composeRule.onNodeWithText("Tap to include, tap again to exclude").assertDoesNotExist()
        composeRule.onNodeWithText(context.stringResource(MR.strings.action_reset)).assertDoesNotExist()
        composeRule.onNodeWithText(context.stringResource(AYMR.strings.action_filter_unseen)).assertExists()
    }

    @Test
    fun `newUiDisplayShowsItemsPerRowForGridModes`() {
        setDialog(page = 2, shown = LibraryDisplayMode.CardGrid)

        composeRule.onNodeWithText(context.stringResource(MR.strings.pref_library_columns)).assertExists()
        composeRule.onNodeWithText(context.stringResource(AYMR.strings.pref_library_rows)).assertDoesNotExist()
    }

    @Test
    fun `newUiDisplayShowsOnlyListSizeForList`() {
        setDialog(page = 2, shown = LibraryDisplayMode.List)

        composeRule.onNodeWithText(context.stringResource(AYMR.strings.pref_library_rows)).assertExists()
        composeRule.onNodeWithText(context.stringResource(MR.strings.pref_library_columns)).assertDoesNotExist()
    }
}
