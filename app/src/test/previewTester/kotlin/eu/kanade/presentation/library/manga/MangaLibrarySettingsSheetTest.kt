package eu.kanade.presentation.library.manga

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasAnyDescendant
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ApplicationProvider
import dev.icerock.moko.resources.StringResource
import eu.kanade.domain.base.BasePreferences
import eu.kanade.presentation.theme.TachiyomiPreviewTheme
import eu.kanade.tachiyomi.data.track.BaseTracker
import eu.kanade.tachiyomi.data.track.TrackerManager
import eu.kanade.tachiyomi.ui.library.manga.MangaLibrarySettingsScreenModel
import eu.kanade.tachiyomi.ui.updates.InMemoryPreferenceStore
import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import tachiyomi.core.common.i18n.stringResource
import tachiyomi.core.common.preference.Preference
import tachiyomi.core.common.preference.TriState
import tachiyomi.domain.category.manga.interactor.SetSortModeForMangaCategory
import tachiyomi.domain.category.model.Category
import tachiyomi.domain.library.manga.model.MangaLibrarySort
import tachiyomi.domain.library.model.LibraryDisplayMode
import tachiyomi.domain.library.model.plus
import tachiyomi.domain.library.service.LibraryPreferences
import tachiyomi.i18n.MR
import tachiyomi.i18n.aniyomi.AYMR

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [34])
class MangaLibrarySettingsSheetTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val context get() = ApplicationProvider.getApplicationContext<Application>()

    private val store = InMemoryPreferenceStore()
    private val libraryPreferences = LibraryPreferences(store)

    private var category by mutableStateOf<Category?>(null)
    private var shownMode by mutableStateOf<LibraryDisplayMode>(LibraryDisplayMode.CardGrid)
    private val sortWrites = mutableListOf<Pair<MangaLibrarySort.Type, MangaLibrarySort.Direction>>()

    private fun setDialog(
        page: Int,
        newUi: Boolean = true,
        shown: LibraryDisplayMode = LibraryDisplayMode.CardGrid,
        trackers: List<BaseTracker> = emptyList(),
    ) {
        shownMode = shown
        val trackerManager = mockk<TrackerManager> {
            every { loggedInTrackersFlow() } returns flowOf(trackers)
            every { loggedInTrackers() } returns trackers
        }
        val setSort = mockk<SetSortModeForMangaCategory>()
        coEvery { setSort.await(any<Category>(), any(), any()) } answers {
            sortWrites += secondArg<MangaLibrarySort.Type>() to thirdArg<MangaLibrarySort.Direction>()
        }
        val screenModel = MangaLibrarySettingsScreenModel(
            preferences = BasePreferences(context, store),
            libraryPreferences = libraryPreferences,
            setMangaDisplayMode = mockk(relaxed = true),
            setSortModeForCategory = setSort,
            trackerManager = trackerManager,
        )
        composeRule.setContent {
            TachiyomiPreviewTheme {
                MangaLibrarySettingsDialog(
                    onDismissRequest = {},
                    screenModel = screenModel,
                    category = category,
                    shownDisplayMode = shownMode,
                    initialPage = page,
                    newUi = newUi,
                )
            }
        }
        composeRule.waitForIdle()
    }

    private fun text(resource: StringResource) = context.stringResource(resource)

    private val any get() = text(AYMR.strings.entry_sheet_filter_any)
    private val only get() = text(AYMR.strings.entry_sheet_filter_only)
    private val hide get() = text(AYMR.strings.entry_sheet_filter_hide)
    private val reset get() = hasText(text(MR.strings.action_reset))

    private fun tracker(trackerId: Long, trackerName: String) = mockk<BaseTracker> {
        every { id } returns trackerId
        every { name } returns trackerName
    }

    private fun category(type: MangaLibrarySort.Type, direction: MangaLibrarySort.Direction) =
        Category(id = 1L, name = "Reading", order = 0L, flags = 0L + type + direction, hidden = false)

    private fun sortChoices() = composeRule.onAllNodes(
        isSelectable() and hasAnyAncestor(hasContentDescription(text(AYMR.strings.entry_sheet_sort_by))),
    )

    private fun shownSortNames(): List<String> = sortChoices().fetchSemanticsNodes().map {
        it.config[SemanticsProperties.Text].first().text
    }

    private fun tapSort(name: StringResource) {
        composeRule.onNode(
            isSelectable() and hasText(text(name)) and
                hasAnyAncestor(hasContentDescription(text(AYMR.strings.entry_sheet_sort_by))),
        ).performScrollTo().performClick()
    }

    private fun awaitWrites(count: Int) = composeRule.waitUntil { sortWrites.size == count }

    private fun sortNames(withTracker: Boolean): List<String> = listOfNotNull(
        MR.strings.action_sort_last_read,
        MR.strings.action_sort_unread_count,
        MR.strings.action_sort_latest_chapter,
        MR.strings.action_sort_chapter_fetch_date,
        AYMR.strings.action_sort_last_manga_update,
        AYMR.strings.entry_sheet_sort_name,
        MR.strings.action_sort_total,
        MR.strings.action_sort_date_added,
        MR.strings.action_sort_tracker_score.takeIf { withTracker },
        MR.strings.action_sort_random,
    ).map(::text)

    private fun inPage(marker: String) = hasAnyAncestor(
        SemanticsMatcher.keyIsDefined(SemanticsProperties.VerticalScrollAxisRange) and
            hasAnyDescendant(hasText(marker) or hasContentDescription(marker)),
    )

    private fun word(row: String, word: String) =
        composeRule.onNode(hasText(word) and hasAnyAncestor(hasContentDescription(row)))

    @Test
    fun `newUiFilterTabShowsThreeWordsAndNoHint`() {
        libraryPreferences.filterUnread().set(TriState.ENABLED_IS)
        setDialog(page = 0)

        composeRule.onNodeWithText(text(AYMR.strings.library_filter_hint)).assertDoesNotExist()
        composeRule.onAllNodesWithText(hide).assertCountEquals(6)
        word(context.stringResource(MR.strings.action_filter_unread), only).assertIsSelected()
    }

    @Test
    fun `newUiFilterWordsSaveTheTappedState`() {
        setDialog(page = 0)
        val row = context.stringResource(MR.strings.action_filter_unread)
        val pref = libraryPreferences.filterUnread()

        word(row, only).performScrollTo().performClick()
        assertEquals(TriState.ENABLED_IS, pref.get())

        word(row, hide).performScrollTo().performClick()
        assertEquals(TriState.ENABLED_NOT, pref.get())

        word(row, any).performScrollTo().performClick()
        assertEquals(TriState.DISABLED, pref.get())
    }

    @Test
    fun `newUiSortTabMarksNameSelectedAndHasNoHint`() {
        setDialog(page = 1)

        composeRule.onNodeWithText(text(AYMR.strings.entry_sheet_sort_name)).assertIsSelected()
        composeRule.onNodeWithText(text(AYMR.strings.library_sort_hint)).assertDoesNotExist()
    }

    @Test
    fun `newUiFilterResetClearsFilters`() {
        libraryPreferences.filterUnread().set(TriState.ENABLED_IS)
        libraryPreferences.filterStartedManga().set(TriState.ENABLED_NOT)
        setDialog(page = 0)

        composeRule.onNode(
            hasText(context.stringResource(MR.strings.action_reset)) and
                inPage(context.stringResource(MR.strings.action_filter_bookmarked)),
        ).performScrollTo().performClick()

        assertEquals(TriState.DISABLED, libraryPreferences.filterUnread().get())
        assertEquals(TriState.DISABLED, libraryPreferences.filterStartedManga().get())
    }

    @Test
    fun `newUiDisplayResetRestoresDefaults`() {
        libraryPreferences.displayMode().set(LibraryDisplayMode.List)
        libraryPreferences.libraryListSize().set(5)
        libraryPreferences.mangaPortraitColumns().set(4)
        libraryPreferences.mangaLandscapeColumns().set(6)
        libraryPreferences.unreadBadge().set(false)
        libraryPreferences.categoryTabs().set(false)
        setDialog(page = 2, shown = LibraryDisplayMode.List)

        composeRule.onNode(
            hasText(context.stringResource(MR.strings.action_reset)) and
                inPage(context.stringResource(MR.strings.action_display_language_badge)),
        ).performScrollTo().performClick()

        assertFalse(libraryPreferences.displayMode().isSet())
        assertEquals(0, libraryPreferences.libraryListSize().get())
        assertEquals(0, libraryPreferences.mangaPortraitColumns().get())
        assertEquals(0, libraryPreferences.mangaLandscapeColumns().get())
        assertTrue(libraryPreferences.unreadBadge().get())
        assertTrue(libraryPreferences.categoryTabs().get())
    }

    @Test
    fun `oldUiStillUsesTabbedDialog`() {
        setDialog(page = 0, newUi = false)

        composeRule.onNodeWithText(text(AYMR.strings.library_filter_hint)).assertDoesNotExist()
        composeRule.onNodeWithText(context.stringResource(MR.strings.action_reset)).assertDoesNotExist()
        composeRule.onNodeWithText(context.stringResource(MR.strings.action_filter_unread)).assertExists()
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

    @Test
    fun `newUiFilterWordTapOnTheSetWordSavesNothing`() {
        libraryPreferences.filterUnread().set(TriState.ENABLED_IS)
        val scope = CoroutineScope(Dispatchers.Unconfined)
        val writes = mutableListOf<TriState>()
        scope.launch { libraryPreferences.filterUnread().changes().collect { writes += it } }
        setDialog(page = 0)

        word(text(MR.strings.action_filter_unread), only).performScrollTo().performClick()
        composeRule.waitForIdle()
        scope.cancel()

        assertEquals(listOf(TriState.ENABLED_IS), writes)
    }

    @Test
    fun `newUiTrackerWordsSaveTheTappedState`() {
        setDialog(page = 0, trackers = listOf(tracker(1L, "MyAnimeList")))
        val tracked = text(MR.strings.action_filter_tracked)

        word(tracked, only).performScrollTo().performClick()
        assertEquals(TriState.ENABLED_IS, libraryPreferences.filterTrackedManga(1).get())
        word(tracked, hide).performScrollTo().performClick()
        assertEquals(TriState.ENABLED_NOT, libraryPreferences.filterTrackedManga(1).get())
    }

    @Test
    fun `newUiTrackerWordsOfTwoServicesUseTheServiceNames`() {
        setDialog(page = 0, trackers = listOf(tracker(1L, "MyAnimeList"), tracker(2L, "AniList")))

        word("AniList", only).performScrollTo().performClick()

        assertEquals(TriState.ENABLED_IS, libraryPreferences.filterTrackedManga(2).get())
        assertEquals(TriState.DISABLED, libraryPreferences.filterTrackedManga(1).get())
    }

    @Test
    fun `newUiFilterResetClearsStoredDownloadedWhileLocked`() {
        BasePreferences(context, store).downloadedOnly().set(true)
        libraryPreferences.filterDownloadedManga().set(TriState.ENABLED_NOT)
        setDialog(page = 0)

        composeRule.onNode(reset and inPage(text(MR.strings.action_filter_bookmarked)))
            .performScrollTo()
            .performClick()

        assertFalse(libraryPreferences.filterDownloadedManga().isSet())
    }

    @Test
    fun `newUiDownloadedOnlyLocksTheRowAndCountsInTheBadge`() {
        BasePreferences(context, store).downloadedOnly().set(true)
        setDialog(page = 0)
        val row = text(MR.strings.label_downloaded)

        word(row, only).assertIsSelected().assertIsNotEnabled()
        word(row, any).assertIsNotEnabled()
        word(row, hide).assertIsNotEnabled()
        composeRule.onNode(hasText(text(MR.strings.action_filter)) and hasText("1")).assertExists()
    }

    @Test
    fun `newUiSortChoicesFollowTheTicketOrder`() {
        setDialog(page = 1)

        assertEquals(sortNames(withTracker = false), shownSortNames())
    }

    @Test
    fun `newUiSortChoicesWithATrackerAddItsScoreBeforeRandom`() {
        setDialog(page = 1, trackers = listOf(tracker(1L, "MyAnimeList")))

        assertEquals(sortNames(withTracker = true), shownSortNames())
    }

    @Test
    fun `newUiSortTapOnAnotherKeepsTheDirectionWithOneWrite`() {
        category = category(MangaLibrarySort.Type.Alphabetical, MangaLibrarySort.Direction.Ascending)
        setDialog(page = 1)

        tapSort(MR.strings.action_sort_total)
        awaitWrites(1)
        category = category(MangaLibrarySort.Type.Alphabetical, MangaLibrarySort.Direction.Descending)
        tapSort(MR.strings.action_sort_total)
        awaitWrites(2)

        assertEquals(
            listOf(
                MangaLibrarySort.Type.TotalChapters to MangaLibrarySort.Direction.Ascending,
                MangaLibrarySort.Type.TotalChapters to MangaLibrarySort.Direction.Descending,
            ),
            sortWrites,
        )
    }

    @Test
    fun `newUiSortTapOnTheChosenReversesWithOneWrite`() {
        category = category(MangaLibrarySort.Type.TotalChapters, MangaLibrarySort.Direction.Ascending)
        setDialog(page = 1)

        tapSort(MR.strings.action_sort_total)
        awaitWrites(1)
        category = category(MangaLibrarySort.Type.TotalChapters, MangaLibrarySort.Direction.Descending)
        tapSort(MR.strings.action_sort_total)
        awaitWrites(2)

        assertEquals(
            listOf(
                MangaLibrarySort.Type.TotalChapters to MangaLibrarySort.Direction.Descending,
                MangaLibrarySort.Type.TotalChapters to MangaLibrarySort.Direction.Ascending,
            ),
            sortWrites,
        )
    }

    @Test
    fun `newUiShuffleAgainWritesTwice`() {
        category = category(MangaLibrarySort.Type.Random, MangaLibrarySort.Direction.Ascending)
        setDialog(page = 1)

        tapSort(MR.strings.action_sort_random)
        awaitWrites(1)
        tapSort(MR.strings.action_sort_random)
        awaitWrites(2)

        val shuffle = MangaLibrarySort.Type.Random to MangaLibrarySort.Direction.Ascending
        assertEquals(listOf(shuffle, shuffle), sortWrites)
    }

    @Test
    fun `newUiSortResetIsOffOnlyForNameAscending`() {
        category = category(MangaLibrarySort.Type.Alphabetical, MangaLibrarySort.Direction.Ascending)
        setDialog(page = 1)
        val sortReset = composeRule.onNode(reset and inPage(text(AYMR.strings.library_sheet_first_in_library)))

        sortReset.assertIsNotEnabled()
        category = category(MangaLibrarySort.Type.Alphabetical, MangaLibrarySort.Direction.Descending)
        sortReset.assertIsEnabled()
        category = category(MangaLibrarySort.Type.Random, MangaLibrarySort.Direction.Ascending)
        sortReset.assertIsEnabled()
    }

    @Test
    fun `newUiDisplaySwitchesEachWriteOnePreference`() {
        setDialog(page = 2)
        val names = listOf(
            text(MR.strings.label_downloaded),
            text(MR.strings.action_filter_unread),
            text(MR.strings.label_local),
            text(MR.strings.action_display_language_badge),
            text(AYMR.strings.entry_sheet_continue_button),
            text(AYMR.strings.library_sheet_category_chips),
            text(AYMR.strings.library_sheet_item_counts),
        )

        names.forEach { name ->
            val switch = isToggleable() and hasText(name)
            composeRule.onAllNodes(switch).assertCountEquals(1)
            repeat(2) {
                val before = store.getAll()
                composeRule.onNode(switch).performScrollTo().performClick()
                composeRule.waitForIdle()
                val changed = store.getAll().filter { (key, value) -> before[key] != value }
                assertEquals("$name, tap ${it + 1}", 1, changed.size)
            }
        }
    }

    @Test
    fun `newUiDisplayResetIsOnForEachChangedSetting`() {
        setDialog(page = 2)
        val displayReset = composeRule.onNode(reset and inPage(text(MR.strings.action_display_language_badge)))
        val changes: List<Preference<*>> = with(libraryPreferences) {
            listOf(
                libraryListSize().also { it.set(4) },
                mangaPortraitColumns().also { it.set(3) },
                mangaLandscapeColumns().also { it.set(5) },
                downloadBadge().also { it.set(true) },
                unreadBadge().also { it.set(false) },
                localBadge().also { it.set(false) },
                languageBadge().also { it.set(true) },
                showContinueViewingButton().also { it.set(true) },
                categoryTabs().also { it.set(false) },
                categoryNumberOfItems().also { it.set(true) },
            )
        }
        val values = changes.map { it.key() to store.getAll()[it.key()] }
        changes.forEach { it.delete() }
        displayReset.assertIsNotEnabled()

        changes.zip(values).forEach { (preference, value) ->
            preference.setStored(value.second)
            composeRule.waitForIdle()
            displayReset.assertIsEnabled()
            preference.delete()
            composeRule.waitForIdle()
            displayReset.assertIsNotEnabled()
        }

        shownMode = LibraryDisplayMode.CompactGrid
        composeRule.waitForIdle()
        displayReset.assertIsEnabled()
    }

    @Suppress("UNCHECKED_CAST")
    private fun <T> Preference<T>.setStored(value: Any?) = set(value as T)
}
