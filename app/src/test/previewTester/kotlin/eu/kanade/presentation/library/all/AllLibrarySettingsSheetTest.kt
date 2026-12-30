package eu.kanade.presentation.library.all

import android.app.Application
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ApplicationProvider
import eu.kanade.domain.base.BasePreferences
import eu.kanade.domain.ui.UiPreferences
import eu.kanade.presentation.theme.TachiyomiPreviewTheme
import eu.kanade.tachiyomi.data.track.TrackerManager
import eu.kanade.tachiyomi.data.track.AnimeTracker
import eu.kanade.tachiyomi.data.track.BaseTracker
import eu.kanade.tachiyomi.data.track.MangaTracker
import eu.kanade.tachiyomi.ui.library.all.AllLibrarySettingsScreenModel
import eu.kanade.tachiyomi.ui.library.all.AllLibrarySort
import eu.kanade.tachiyomi.ui.library.all.AllLibrarySortType
import eu.kanade.tachiyomi.ui.library.all.AllSettingsPage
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
class AllLibrarySettingsSheetTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val context get() = ApplicationProvider.getApplicationContext<Application>()

    private val store = InMemoryPreferenceStore()
    private val libraryPreferences = LibraryPreferences(store)
    private val uiPreferences = UiPreferences(store)

    private fun setDialog(page: AllSettingsPage, trackers: List<BaseTracker> = emptyList()) {
        val trackerManager = mockk<TrackerManager> {
            every { loggedInTrackersFlow() } returns flowOf(trackers)
            every { loggedInTrackers() } returns trackers
        }
        val screenModel = AllLibrarySettingsScreenModel(
            preferences = BasePreferences(context, store),
            libraryPreferences = libraryPreferences,
            uiPreferences = uiPreferences,
            trackerManager = trackerManager,
        )
        composeRule.setContent {
            TachiyomiPreviewTheme {
                AllLibrarySettingsDialog(
                    page = page,
                    onDismissRequest = {},
                    screenModel = screenModel,
                )
            }
        }
        composeRule.waitForIdle()
    }

    @Test
    fun `mixed tracker tap enables both media filters`() {
        val tracker = mockk<BaseTracker>(moreInterfaces = arrayOf(AnimeTracker::class, MangaTracker::class))
        every { tracker.id } returns 42L
        every { tracker.name } returns "AniList"
        uiPreferences.allFilterTrackedAnime(42).set(TriState.ENABLED_IS)
        uiPreferences.allFilterTrackedManga(42).set(TriState.DISABLED)
        setDialog(AllSettingsPage.FILTER, listOf(tracker))

        composeRule.onNodeWithText("AniList").performScrollTo().performClick()

        assertEquals(TriState.ENABLED_IS, uiPreferences.allFilterTrackedAnime(42).get())
        assertEquals(TriState.ENABLED_IS, uiPreferences.allFilterTrackedManga(42).get())
    }

    @Test
    fun `compact selection and reset update the shown display mode`() {
        setDialog(AllSettingsPage.DISPLAY)
        val compact = context.stringResource(MR.strings.action_display_grid)
        val card = context.stringResource(AYMR.strings.all_display_card_grid)

        composeRule.onNodeWithText(compact).performScrollTo().performClick()

        composeRule.onNodeWithText(compact).assertIsSelected()
        composeRule.onNodeWithText(context.stringResource(MR.strings.action_reset)).performClick()
        composeRule.onNodeWithText(card).assertIsSelected()
        composeRule.onNodeWithText(compact).assertIsNotSelected()
    }

    @Test
    fun `filterTabShowsHintAndIncludedBadge`() {
        uiPreferences.allFilterUnviewed().set(TriState.ENABLED_IS)
        setDialog(AllSettingsPage.FILTER)

        composeRule.onNodeWithText("Tap to include, tap again to exclude").assertExists()
        composeRule.onNodeWithText(context.stringResource(MR.strings.updates_filter_state_included)).assertExists()
    }

    @Test
    fun `sortTabShowsHintAndMarksActiveSelected`() {
        setDialog(AllSettingsPage.SORT)

        composeRule.onNodeWithText("Tap the active option to reverse the order").assertExists()
        composeRule.onNodeWithText(context.stringResource(AYMR.strings.all_sort_alphabetically)).assertIsSelected()
    }

    @Test
    fun `sortTapOnActiveReversesDirection`() {
        setDialog(AllSettingsPage.SORT)

        composeRule.onNodeWithText(context.stringResource(AYMR.strings.all_sort_alphabetically)).performClick()

        assertEquals(
            AllLibrarySort(AllLibrarySortType.ALPHABETICAL, isAscending = false),
            uiPreferences.allSorting().get(),
        )
    }

    @Test
    fun `filterResetClearsFilters`() {
        uiPreferences.allFilterUnviewed().set(TriState.ENABLED_IS)
        uiPreferences.allFilterStarted().set(TriState.ENABLED_NOT)
        setDialog(AllSettingsPage.FILTER)

        composeRule.onNodeWithText(context.stringResource(MR.strings.action_reset)).performClick()

        assertEquals(TriState.DISABLED, uiPreferences.allFilterUnviewed().get())
        assertEquals(TriState.DISABLED, uiPreferences.allFilterStarted().get())
    }

    @Test
    fun `sortResetRestoresAlphabeticalAscending`() {
        uiPreferences.allSorting().set(AllLibrarySort(AllLibrarySortType.TOTAL, isAscending = false))
        setDialog(AllSettingsPage.SORT)

        composeRule.onNodeWithText(context.stringResource(MR.strings.action_reset)).performClick()

        assertEquals(AllLibrarySort.default, uiPreferences.allSorting().get())
    }

    @Test
    fun `displayResetRestoresDefaults`() {
        libraryPreferences.displayMode().set(LibraryDisplayMode.List)
        libraryPreferences.libraryListSize().set(5)
        uiPreferences.allPortraitColumns().set(4)
        uiPreferences.allLandscapeColumns().set(6)
        libraryPreferences.unreadBadge().set(false)
        libraryPreferences.categoryTabs().set(false)
        setDialog(AllSettingsPage.DISPLAY)

        composeRule.onNodeWithText(context.stringResource(MR.strings.action_reset)).performClick()

        assertFalse(libraryPreferences.displayMode().isSet())
        assertEquals(0, libraryPreferences.libraryListSize().get())
        assertEquals(0, uiPreferences.allPortraitColumns().get())
        assertEquals(0, uiPreferences.allLandscapeColumns().get())
        assertTrue(libraryPreferences.unreadBadge().get())
        assertTrue(libraryPreferences.categoryTabs().get())
    }
}
