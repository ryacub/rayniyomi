package eu.kanade.presentation.library.anime

import android.app.Application
import android.content.res.Configuration
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.click
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasAnyDescendant
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeUp
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.toSize
import androidx.test.core.app.ApplicationProvider
import dev.icerock.moko.resources.StringResource
import eu.kanade.domain.base.BasePreferences
import eu.kanade.presentation.entries.components.ShownCount
import eu.kanade.presentation.library.components.LibrarySheetInfo
import eu.kanade.presentation.theme.TachiyomiPreviewTheme
import eu.kanade.tachiyomi.data.track.BaseTracker
import eu.kanade.tachiyomi.data.track.TrackerManager
import eu.kanade.tachiyomi.ui.library.anime.AnimeLibrarySettingsScreenModel
import eu.kanade.tachiyomi.ui.updates.InMemoryPreferenceStore
import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import tachiyomi.core.common.i18n.stringResource
import tachiyomi.core.common.preference.Preference
import tachiyomi.core.common.preference.TriState
import tachiyomi.domain.category.anime.interactor.SetAnimeDisplayMode
import tachiyomi.domain.category.anime.interactor.SetSortModeForAnimeCategory
import tachiyomi.domain.category.model.Category
import tachiyomi.domain.library.anime.model.AnimeLibrarySort
import tachiyomi.domain.library.model.LibraryDisplayMode
import tachiyomi.domain.library.model.plus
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

    private var category by mutableStateOf<Category?>(null)
    private var dialogSheetInfo by mutableStateOf(LibrarySheetInfo())
    private var shownMode by mutableStateOf<LibraryDisplayMode>(LibraryDisplayMode.CardGrid)
    private var dialogFontScale by mutableStateOf<Float?>(null)
    private val sortWrites = mutableListOf<Pair<AnimeLibrarySort.Type, AnimeLibrarySort.Direction>>()
    private val displayModeWrites = mutableListOf<LibraryDisplayMode>()

    private fun setDialog(
        page: Int,
        newUi: Boolean = true,
        shown: LibraryDisplayMode = LibraryDisplayMode.CardGrid,
        trackers: List<BaseTracker> = emptyList(),
        sheetInfo: LibrarySheetInfo = LibrarySheetInfo(),
    ) {
        dialogSheetInfo = sheetInfo
        shownMode = shown
        val trackerManager = mockk<TrackerManager> {
            every { loggedInTrackersFlow() } returns flowOf(trackers)
            every { loggedInTrackers() } returns trackers
        }
        val setSort = mockk<SetSortModeForAnimeCategory>()
        coEvery { setSort.await(any<Category>(), any(), any()) } answers {
            sortWrites += secondArg<AnimeLibrarySort.Type>() to thirdArg<AnimeLibrarySort.Direction>()
        }
        val setDisplayMode = mockk<SetAnimeDisplayMode>()
        every { setDisplayMode.await(any()) } answers { displayModeWrites += firstArg<LibraryDisplayMode>() }
        val screenModel = AnimeLibrarySettingsScreenModel(
            preferences = BasePreferences(context, store),
            libraryPreferences = libraryPreferences,
            setAnimeDisplayMode = setDisplayMode,
            setSortModeForCategory = setSort,
            trackerManager = trackerManager,
        )
        composeRule.setContent {
            val currentDensity = LocalDensity.current
            CompositionLocalProvider(
                LocalDensity provides Density(currentDensity.density, dialogFontScale ?: currentDensity.fontScale),
            ) {
                TachiyomiPreviewTheme {
                    AnimeLibrarySettingsDialog(
                        onDismissRequest = {},
                        screenModel = screenModel,
                        category = category,
                        shownDisplayMode = shownMode,
                        sheetInfo = dialogSheetInfo,
                        initialPage = page,
                        newUi = newUi,
                    )
                }
            }
        }
        composeRule.waitForIdle()
    }

    private fun text(resource: StringResource) = context.stringResource(resource)

    private val reset get() = hasText(text(MR.strings.action_reset))

    private fun tracker(trackerId: Long, trackerName: String) = mockk<BaseTracker> {
        every { id } returns trackerId
        every { name } returns trackerName
    }

    private fun category(type: AnimeLibrarySort.Type, direction: AnimeLibrarySort.Direction) =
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
        AYMR.strings.action_sort_last_seen,
        AYMR.strings.action_sort_unseen_count,
        AYMR.strings.action_sort_latest_episode,
        AYMR.strings.action_sort_episode_fetch_date,
        AYMR.strings.action_sort_last_anime_update,
        AYMR.strings.action_sort_airing_time,
        AYMR.strings.entry_sheet_sort_name,
        AYMR.strings.action_sort_total_episodes,
        MR.strings.action_sort_date_added,
        MR.strings.action_sort_tracker_score.takeIf { withTracker },
        MR.strings.action_sort_random,
    ).map(::text)

    private fun inPage(marker: String) = hasAnyAncestor(
        SemanticsMatcher.keyIsDefined(SemanticsProperties.VerticalScrollAxisRange) and
            hasAnyDescendant(hasText(marker) or hasContentDescription(marker)),
    )

    @Test
    fun `newUiSortTabMarksNameSelectedAndHasNoHint`() {
        setDialog(page = 1)

        composeRule.onNodeWithText(text(AYMR.strings.entry_sheet_sort_name)).assertIsSelected()
        composeRule.onNodeWithText(text(AYMR.strings.library_sort_hint)).assertDoesNotExist()
    }

    @Test
    fun `newUiFilterResetClearsFilters`() {
        libraryPreferences.filterDownloadedAnime().set(TriState.ENABLED_IS)
        libraryPreferences.filterUnseen().set(TriState.ENABLED_NOT)
        libraryPreferences.filterStartedAnime().set(TriState.ENABLED_IS)
        libraryPreferences.filterBookmarkedAnime().set(TriState.ENABLED_NOT)
        libraryPreferences.filterCompletedAnime().set(TriState.ENABLED_IS)
        libraryPreferences.filterIntervalCustom().set(TriState.ENABLED_NOT)
        libraryPreferences.filterTrackedAnime(1).set(TriState.ENABLED_IS)
        setDialog(page = 0, trackers = listOf(tracker(1L, "MyAnimeList")))

        composeRule.onNode(
            hasText(context.stringResource(MR.strings.action_reset)) and
                inPage(context.stringResource(AYMR.strings.entry_sheet_not_bookmarked)),
        ).performScrollTo().performClick()

        assertEquals(TriState.DISABLED, libraryPreferences.filterDownloadedAnime().get())
        assertEquals(TriState.DISABLED, libraryPreferences.filterUnseen().get())
        assertEquals(TriState.DISABLED, libraryPreferences.filterStartedAnime().get())
        assertEquals(TriState.DISABLED, libraryPreferences.filterBookmarkedAnime().get())
        assertEquals(TriState.DISABLED, libraryPreferences.filterCompletedAnime().get())
        assertEquals(TriState.DISABLED, libraryPreferences.filterIntervalCustom().get())
        assertEquals(TriState.DISABLED, libraryPreferences.filterTrackedAnime(1).get())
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

        composeRule.onNode(
            hasText(context.stringResource(MR.strings.action_reset)) and
                inPage(context.stringResource(MR.strings.action_display_language_badge)),
        ).performScrollTo().performClick()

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
        composeRule.onNodeWithText(text(AYMR.strings.library_filter_hint)).assertDoesNotExist()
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

    @Test
    fun `newUiFilterResetClearsStoredDownloadedWhileLocked`() {
        BasePreferences(context, store).downloadedOnly().set(true)
        libraryPreferences.filterDownloadedAnime().set(TriState.ENABLED_NOT)
        libraryPreferences.filterUnseen().set(TriState.ENABLED_IS)
        setDialog(page = 0)

        composeRule.onNode(reset and inPage(text(MR.strings.action_filter_bookmarked)))
            .performScrollTo()
            .performClick()

        assertFalse(libraryPreferences.filterDownloadedAnime().isSet())
    }

    @Test
    fun `newUiDownloadedOnlyLocksTheRow`() {
        BasePreferences(context, store).downloadedOnly().set(true)
        libraryPreferences.filterDownloadedAnime().set(TriState.ENABLED_NOT)
        setDialog(page = 0)
        val name = text(MR.strings.label_downloaded)

        assertRow(name, text(AYMR.strings.library_sheet_downloaded_locked))
        row(name).assertIsNotEnabled()
        row(name).performScrollTo().performClick()
        composeRule.waitForIdle()

        assertEquals(TriState.ENABLED_NOT, libraryPreferences.filterDownloadedAnime().get())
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
        category = category(AnimeLibrarySort.Type.Alphabetical, AnimeLibrarySort.Direction.Ascending)
        setDialog(page = 1)

        tapSort(AYMR.strings.action_sort_last_seen)
        awaitWrites(1)
        category = category(AnimeLibrarySort.Type.LastSeen, AnimeLibrarySort.Direction.Ascending)
        composeRule.onNode(hasText("Oldest first · Tap to reverse"), useUnmergedTree = true).assertExists()

        category = category(AnimeLibrarySort.Type.Alphabetical, AnimeLibrarySort.Direction.Descending)
        tapSort(AYMR.strings.action_sort_last_seen)
        awaitWrites(2)
        category = category(AnimeLibrarySort.Type.LastSeen, AnimeLibrarySort.Direction.Descending)
        composeRule.onNode(hasText("Newest first · Tap to reverse"), useUnmergedTree = true).assertExists()

        assertEquals(
            listOf(
                AnimeLibrarySort.Type.LastSeen to AnimeLibrarySort.Direction.Ascending,
                AnimeLibrarySort.Type.LastSeen to AnimeLibrarySort.Direction.Descending,
            ),
            sortWrites,
        )
    }

    @Test
    fun `newUiSortTapOnTheChosenReversesWithOneWrite`() {
        category = category(AnimeLibrarySort.Type.TotalEpisodes, AnimeLibrarySort.Direction.Ascending)
        setDialog(page = 1)

        tapSort(AYMR.strings.action_sort_total_episodes)
        awaitWrites(1)
        category = category(AnimeLibrarySort.Type.TotalEpisodes, AnimeLibrarySort.Direction.Descending)
        tapSort(AYMR.strings.action_sort_total_episodes)
        awaitWrites(2)

        assertEquals(
            listOf(
                AnimeLibrarySort.Type.TotalEpisodes to AnimeLibrarySort.Direction.Descending,
                AnimeLibrarySort.Type.TotalEpisodes to AnimeLibrarySort.Direction.Ascending,
            ),
            sortWrites,
        )
    }

    @Test
    fun `newUiShuffleAgainWritesTwice`() {
        category = category(AnimeLibrarySort.Type.Random, AnimeLibrarySort.Direction.Ascending)
        setDialog(page = 1)

        tapSort(MR.strings.action_sort_random)
        awaitWrites(1)
        tapSort(MR.strings.action_sort_random)
        awaitWrites(2)

        val shuffle = AnimeLibrarySort.Type.Random to AnimeLibrarySort.Direction.Ascending
        assertEquals(listOf(shuffle, shuffle), sortWrites)
    }

    @Test
    fun `newUiSortResetIsOffOnlyForNameAscending`() {
        category = category(AnimeLibrarySort.Type.Alphabetical, AnimeLibrarySort.Direction.Ascending)
        setDialog(page = 1)
        val sortReset = composeRule.onNode(reset and inPage(text(AYMR.strings.library_sheet_no_titles_to_show)))

        sortReset.assertIsNotEnabled()
        category = category(AnimeLibrarySort.Type.Alphabetical, AnimeLibrarySort.Direction.Descending)
        sortReset.assertIsEnabled()
        category = category(AnimeLibrarySort.Type.Random, AnimeLibrarySort.Direction.Ascending)
        sortReset.assertIsEnabled()
    }

    @Test
    fun `newUiDisplaySwitchesEachWriteOnePreference`() {
        setDialog(page = 2)
        val cardSwitches = listOf(
            text(MR.strings.label_downloaded) to libraryPreferences.downloadBadge(),
            text(AYMR.strings.action_filter_unseen) to libraryPreferences.unreadBadge(),
            text(MR.strings.label_local) to libraryPreferences.localBadge(),
            text(MR.strings.action_display_language_badge) to libraryPreferences.languageBadge(),
            text(AYMR.strings.entry_sheet_continue_button) to libraryPreferences.showContinueViewingButton(),
        )
        val switches = cardSwitches + listOf(
            text(AYMR.strings.library_sheet_category_chips) to libraryPreferences.categoryTabs(),
            text(AYMR.strings.library_sheet_item_counts) to libraryPreferences.categoryNumberOfItems(),
        )

        switches.forEach { (name, pref) ->
            val switch = isToggleable() and hasText(name)
            composeRule.onAllNodes(switch).assertCountEquals(1)
            val isCard = cardSwitches.any { it.second === pref }
            repeat(2) {
                fun assertMark() {
                    if (!isCard) return
                    composeRule.onAllNodes(hasContentDescription(name), useUnmergedTree = true)
                        .assertCountEquals(if (pref.get()) 1 else 0)
                    composeRule.onAllNodes(hasContentDescription(name)).assertCountEquals(0)
                }
                assertMark()
                val before = store.getAll()
                val node = composeRule.onNode(switch).performScrollTo()
                val bounds = node.fetchSemanticsNode().boundsInRoot
                node.performTouchInput {
                    // First tap the name (left), then the switch (right).
                    if (it == 0) {
                        click(Offset(24f, bounds.height / 2))
                    } else {
                        click(Offset(bounds.width - 24f, bounds.height / 2))
                    }
                }
                composeRule.waitForIdle()
                val changed = store.getAll().filter { (key, value) -> before[key] != value }
                assertEquals("$name, tap ${it + 1}", setOf(pref.key()), changed.keys)
                assertMark()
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
                animePortraitColumns().also { it.set(3) },
                animeLandscapeColumns().also { it.set(5) },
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

    private class FilterCase(
        val off: String,
        val opposite: String,
        val onWord: StringResource,
        val oppositeWord: StringResource,
        val pref: Preference<TriState>,
    )

    /** The six filters in the order of the rows. */
    private fun filterCases() = listOf(
        FilterCase(
            off = text(AYMR.strings.action_filter_unseen),
            opposite = text(AYMR.strings.entry_sheet_seen),
            onWord = AYMR.strings.entry_sheet_word_unseen,
            oppositeWord = AYMR.strings.entry_sheet_word_seen,
            pref = libraryPreferences.filterUnseen(),
        ),
        FilterCase(
            off = text(MR.strings.label_downloaded),
            opposite = text(AYMR.strings.entry_sheet_not_downloaded),
            onWord = AYMR.strings.entry_sheet_word_downloaded,
            oppositeWord = AYMR.strings.entry_sheet_word_not_downloaded,
            pref = libraryPreferences.filterDownloadedAnime(),
        ),
        FilterCase(
            off = text(MR.strings.label_started),
            opposite = text(AYMR.strings.entry_sheet_not_started),
            onWord = AYMR.strings.entry_sheet_word_started,
            oppositeWord = AYMR.strings.entry_sheet_word_not_started,
            pref = libraryPreferences.filterStartedAnime(),
        ),
        FilterCase(
            off = text(MR.strings.completed),
            opposite = text(AYMR.strings.entry_sheet_not_completed),
            onWord = AYMR.strings.entry_sheet_word_completed,
            oppositeWord = AYMR.strings.entry_sheet_word_not_completed,
            pref = libraryPreferences.filterCompletedAnime(),
        ),
        FilterCase(
            off = text(MR.strings.action_filter_bookmarked),
            opposite = text(AYMR.strings.entry_sheet_not_bookmarked),
            onWord = AYMR.strings.entry_sheet_word_bookmarked,
            oppositeWord = AYMR.strings.entry_sheet_word_not_bookmarked,
            pref = libraryPreferences.filterBookmarkedAnime(),
        ),
        FilterCase(
            off = text(AYMR.strings.library_sheet_custom_schedule),
            opposite = text(AYMR.strings.library_sheet_auto_schedule),
            onWord = AYMR.strings.library_sheet_word_custom_schedule,
            oppositeWord = AYMR.strings.library_sheet_word_auto_schedule,
            pref = libraryPreferences.filterIntervalCustom(),
        ),
    )

    private fun row(name: String) = composeRule.onNode(isToggleable() and hasText(name))

    private fun tapRow(name: String) {
        row(name).performScrollTo().performClick()
        composeRule.waitForIdle()
    }

    /** The name and the second line of a row, and its checkbox. A row without a second line is off. */
    private fun assertRow(name: String, detail: String?) {
        val texts = row(name).fetchSemanticsNode().config[SemanticsProperties.Text].map { it.text }
        assertEquals(listOfNotNull(name, detail), texts)
        if (detail == null) row(name).assertIsOff() else row(name).assertIsOn()
    }

    private fun tapAgain(name: String) = context.stringResource(AYMR.strings.library_sheet_tap_again, name)

    private val tapAgainOff get() = text(AYMR.strings.library_sheet_tap_again_off)

    private fun filterReset() =
        composeRule.onNode(reset and inPage(text(AYMR.strings.library_sheet_custom_schedule)))

    @Test
    fun `newUiFilterShowsSixRowsInOrderAndNoHint`() {
        setDialog(page = 0)

        composeRule.onNodeWithText(text(AYMR.strings.library_filter_hint)).assertDoesNotExist()
        val names = composeRule.onAllNodes(isToggleable()).fetchSemanticsNodes()
            .map { it.config[SemanticsProperties.Text].first().text }
        assertEquals(filterCases().map { it.off }, names)
    }

    @Test
    fun `newUiFilterTapsGoThroughThreeStates`() {
        setDialog(page = 0)
        val cases = filterCases()

        cases.forEach { case ->
            tapRow(case.off)
            assertEquals("${case.off} on", TriState.ENABLED_IS, case.pref.get())
            assertRow(case.off, tapAgain(case.opposite))

            tapRow(case.off)
            assertEquals("${case.off} opposite", TriState.ENABLED_NOT, case.pref.get())
            assertRow(case.opposite, tapAgainOff)
            cases.filter { it !== case }.forEach {
                assertEquals("${it.off} with ${case.off}", TriState.DISABLED, it.pref.get())
            }

            tapRow(case.opposite)
            assertEquals("${case.off} off", TriState.DISABLED, case.pref.get())
            assertRow(case.off, null)
        }
    }

    @Test
    fun `newUiFilterTapWritesOnce`() {
        setDialog(page = 0, trackers = listOf(tracker(1L, "MyAnimeList")))
        val cases = filterCases()
        val trackerPref = libraryPreferences.filterTrackedAnime(1)
        val on = context.stringResource(AYMR.strings.library_sheet_on_tracker, "MyAnimeList")
        val notOn = context.stringResource(AYMR.strings.library_sheet_not_on_tracker, "MyAnimeList")
        val expected = listOf(
            TriState.DISABLED,
            TriState.ENABLED_IS,
            TriState.ENABLED_NOT,
            TriState.DISABLED,
        )

        fun assertWritesOnce(first: String, second: String, third: String, pref: Preference<TriState>) {
            (cases.map { it.pref } + trackerPref).forEach { it.set(TriState.DISABLED) }
            composeRule.waitForIdle()
            val writes = mutableListOf<TriState>()
            val scope = CoroutineScope(Dispatchers.Unconfined)
            scope.launch { pref.changes().collect { writes += it } }

            tapRow(first)
            tapRow(second)
            tapRow(third)
            scope.cancel()

            assertEquals(first, expected, writes)
        }

        cases.forEach { case -> assertWritesOnce(case.off, case.off, case.opposite, case.pref) }
        assertWritesOnce("MyAnimeList", on, notOn, trackerPref)
    }

    @Test
    fun `newUiTrackerTapsGoThroughThreeStates`() {
        setDialog(page = 0, trackers = listOf(tracker(1L, "MyAnimeList")))
        val pref = libraryPreferences.filterTrackedAnime(1)
        val on = context.stringResource(AYMR.strings.library_sheet_on_tracker, "MyAnimeList")
        val notOn = context.stringResource(AYMR.strings.library_sheet_not_on_tracker, "MyAnimeList")

        tapRow("MyAnimeList")
        assertEquals(TriState.ENABLED_IS, pref.get())
        assertRow(on, tapAgain(notOn))

        tapRow(on)
        assertEquals(TriState.ENABLED_NOT, pref.get())
        assertRow(notOn, tapAgainOff)

        tapRow(notOn)
        assertEquals(TriState.DISABLED, pref.get())
        assertRow("MyAnimeList", null)
    }

    @Test
    fun `newUiTwoTrackersKeepTheirOwnState`() {
        setDialog(page = 0, trackers = listOf(tracker(1L, "MyAnimeList"), tracker(2L, "AniList")))

        tapRow("AniList")

        assertEquals(TriState.ENABLED_IS, libraryPreferences.filterTrackedAnime(2).get())
        assertEquals(TriState.DISABLED, libraryPreferences.filterTrackedAnime(1).get())
    }

    private fun assertTrackerRows(names: List<String>) {
        setDialog(page = 0, trackers = names.mapIndexed { index, name -> tracker(index + 1L, name) })

        composeRule.onAllNodes(isToggleable()).assertCountEquals(6 + names.size)
        listOf("MyAnimeList", "AniList").forEach {
            val expected = if (it in names) 1 else 0
            composeRule.onAllNodes(hasText(it, substring = true)).assertCountEquals(expected)
        }
        composeRule.onAllNodesWithText(text(AYMR.strings.all_trackers))
            .assertCountEquals(if (names.isEmpty()) 0 else 1)
        val rows = composeRule.onAllNodes(isToggleable()).fetchSemanticsNodes()
            .map { it.boundsInRoot }
            .sortedBy { it.top }
        val gaps = rows.zipWithNext { row, next -> next.top - row.bottom }
        if (names.isEmpty()) {
            assertTrue("gaps with no tracker: $gaps", gaps.all { it == 3f })
        } else {
            assertTrue("gap before the trackers: $gaps", gaps[5] > 17f)
            assertTrue(
                "other gaps: $gaps",
                gaps.filterIndexed { index, _ -> index != 5 }.all { it == 3f },
            )
        }
    }

    @Test
    @Config(qualifiers = "w390dp-h844dp-mdpi")
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun `newUiTrackerHeadingFollowsNoLogin`() = assertTrackerRows(emptyList())

    @Test
    @Config(qualifiers = "w390dp-h844dp-mdpi")
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun `newUiTrackerHeadingFollowsOneLogin`() = assertTrackerRows(listOf("MyAnimeList"))

    @Test
    @Config(qualifiers = "w390dp-h844dp-mdpi")
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun `newUiTrackerHeadingFollowsTwoLogins`() = assertTrackerRows(listOf("MyAnimeList", "AniList"))

    @Test
    fun `newUiFilterLineNamesTheTwoReasons`() {
        setDialog(page = 0, sheetInfo = LibrarySheetInfo(count = ShownCount(0, 48)))
        val cases = filterCases()

        cases.forEach { case ->
            val other = if (case === cases[0]) cases[1] else cases[0]
            listOf(TriState.ENABLED_IS to case.onWord, TriState.ENABLED_NOT to case.oppositeWord)
                .forEach { (state, word) ->
                    cases.forEach { it.pref.set(TriState.DISABLED) }
                    case.pref.set(state)
                    other.pref.set(TriState.ENABLED_IS)
                    composeRule.waitForIdle()

                    val words = listOf(case to word, other to other.onWord)
                        .sortedBy { cases.indexOf(it.first) }
                        .map { text(it.second) }
                    val line = context.stringResource(AYMR.strings.entry_sheet_none_match, words[0], words[1])
                    composeRule.onNodeWithText(line).assertExists()
                }
        }
    }

    @Test
    fun `newUiFilterLineGivesTheTotalForOtherCauses`() {
        setDialog(
            page = 0,
            trackers = listOf(tracker(1L, "MyAnimeList")),
            sheetInfo = LibrarySheetInfo(count = ShownCount(0, 48)),
        )
        val (first, second, third) = filterCases().map { it.pref }
        val tracked = libraryPreferences.filterTrackedAnime(1)
        fun assertTotal(vararg active: Preference<TriState>) {
            listOf(first, second, third, tracked).forEach { it.set(TriState.DISABLED) }
            active.forEach { it.set(TriState.ENABLED_IS) }
            composeRule.waitForIdle()
            composeRule.onNodeWithText("of 48 titles").assertExists()
        }

        assertTotal(first)
        assertTotal(first, second, third)
        assertTotal(first, tracked)

        dialogSheetInfo = LibrarySheetInfo(count = ShownCount(0, 48), searchActive = true)
        assertTotal(first, second)
    }

    @Test
    fun `newUiFilterLineSaysAllShown`() {
        setDialog(page = 0, sheetInfo = LibrarySheetInfo(count = ShownCount(48, 48)))

        composeRule.onNodeWithText("titles, all shown").assertExists()
    }

    @Test
    fun `newUiFilterLineSaysDownloadedOnly`() {
        BasePreferences(context, store).downloadedOnly().set(true)
        setDialog(page = 0, sheetInfo = LibrarySheetInfo(count = ShownCount(9, 48)))

        composeRule.onNodeWithText(text(AYMR.strings.entry_sheet_downloaded_only)).assertExists()
        filterReset().assertIsNotEnabled()
    }

    @Test
    fun `newUiFilterResetFollowsTheFilters`() {
        val downloadedOnly = BasePreferences(context, store).downloadedOnly()
        setDialog(page = 0, trackers = listOf(tracker(1L, "MyAnimeList")))
        val unseen = libraryPreferences.filterUnseen()
        val tracked = libraryPreferences.filterTrackedAnime(1)

        filterReset().assertIsNotEnabled()
        unseen.set(TriState.ENABLED_IS)
        filterReset().assertIsEnabled()
        unseen.set(TriState.DISABLED)
        tracked.set(TriState.ENABLED_NOT)
        filterReset().assertIsEnabled()
        tracked.set(TriState.DISABLED)
        downloadedOnly.set(true)
        filterReset().assertIsNotEnabled()
        unseen.set(TriState.ENABLED_IS)
        filterReset().assertIsEnabled()
    }

    private fun assertRowsKeepTheirPlace(scale: Float) {
        setFontScale(scale)
        setDialog(page = 0, trackers = listOf(tracker(1L, "MyAnimeList"), tracker(2L, "AniList")))
        val rows = composeRule.onAllNodes(isToggleable())
        fun places(): List<Rect> {
            val nodes = rows.fetchSemanticsNodes()
            val origin = nodes.first().positionInRoot
            return nodes.map { Rect(it.positionInRoot - origin, it.size.toSize()) }
        }
        fun windowPlaces() = rows.fetchSemanticsNodes().map { it.positionInWindow }
        val before = places()
        assertEquals(8, before.size)
        assertTrue("row height at $scale: $before", before.all { it.height >= 48f })

        repeat(before.size) { index ->
            repeat(3) { tap ->
                rows[index].performScrollTo()
                composeRule.waitForIdle()
                val windowBefore = windowPlaces()
                rows[index].performClick()
                composeRule.waitForIdle()
                assertEquals("row $index, tap ${tap + 1}", before, places())
                assertEquals("window row $index, tap ${tap + 1}", windowBefore, windowPlaces())
            }
        }
    }

    @Test
    @Config(qualifiers = "w390dp-h844dp-mdpi")
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun `newUiFilterRowsKeepTheirPlaceAt10`() = assertRowsKeepTheirPlace(1f)

    @Test
    @Config(qualifiers = "w390dp-h844dp-mdpi")
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun `newUiFilterRowsKeepTheirPlaceAt13`() = assertRowsKeepTheirPlace(1.3f)

    @Test
    @Config(qualifiers = "w390dp-h844dp-mdpi")
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun `newUiFilterRowsKeepTheirPlaceAt20`() = assertRowsKeepTheirPlace(2f)

    @Test
    @Config(qualifiers = "w320dp-h844dp-mdpi")
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun `newUiFilterRowsKeepTheirPlaceAt320Dp`() = assertRowsKeepTheirPlace(1f)

    private fun assertSheetShowsOnly(page: Int, title: StringResource, marker: StringResource) {
        setDialog(page = page)
        val titles = listOf(
            MR.strings.action_filter,
            MR.strings.action_sort,
            AYMR.strings.library_sheet_display_options,
        )
        val markers = listOf(
            MR.strings.action_filter_bookmarked,
            AYMR.strings.entry_sheet_sort_name,
            MR.strings.action_display_language_badge,
        )

        composeRule.onAllNodesWithText(text(title)).assertCountEquals(1)
        (titles - title + MR.strings.action_display).forEach {
            composeRule.onNodeWithText(text(it)).assertDoesNotExist()
        }
        fun markerNode(resource: StringResource) =
            composeRule.onNode(hasText(text(resource)) or hasContentDescription(text(resource)))

        markerNode(marker).assertExists()
        (markers - marker).forEach { markerNode(it).assertDoesNotExist() }
    }

    @Test
    fun `filterSheetHasOnlyItsContent`() =
        assertSheetShowsOnly(0, MR.strings.action_filter, MR.strings.action_filter_bookmarked)

    @Test
    fun `sortSheetHasOnlyItsContent`() =
        assertSheetShowsOnly(1, MR.strings.action_sort, AYMR.strings.entry_sheet_sort_name)

    @Test
    fun `displaySheetHasOnlyItsContent`() = assertSheetShowsOnly(
        2,
        AYMR.strings.library_sheet_display_options,
        MR.strings.action_display_language_badge,
    )

    private fun pageScrollRange(): Float = composeRule
        .onNode(SemanticsMatcher.keyIsDefined(SemanticsProperties.VerticalScrollAxisRange))
        .fetchSemanticsNode()
        .config[SemanticsProperties.VerticalScrollAxisRange]
        .maxValue()

    @Test
    @Config(qualifiers = "w390dp-h844dp-mdpi")
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun `shortSheetFitsItsContent`() {
        setDialog(page = 0)

        assertEquals(0f, pageScrollRange(), 0f)
    }

    @Test
    @Config(qualifiers = "w390dp-h844dp-mdpi")
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun `longSheetStopsAt78Percent`() {
        setFontScale(2f)
        setDialog(page = 0, trackers = listOf(tracker(1L, "MyAnimeList"), tracker(2L, "AniList")))

        val titleTop = composeRule.onNodeWithText(text(MR.strings.action_filter)).getUnclippedBoundsInRoot().top
        assertTrue("sheet height: ${844 - titleTop.value}", 844 - titleTop.value <= 658f)
        assertTrue("the page scrolls", pageScrollRange() > 0f)
    }

    @Test
    @Config(qualifiers = "w390dp-h844dp-mdpi")
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun `sortSheetStopsAt78PercentAndReachesTheLastRow`() {
        setDialog(page = 1, trackers = listOf(tracker(1L, "MyAnimeList")))
        listOf(1f, 2f).forEach { scale ->
            dialogFontScale = scale
            composeRule.waitForIdle()
            val titleTop = composeRule.onNodeWithText(text(MR.strings.action_sort)).getUnclippedBoundsInRoot().top
            assertTrue("sheet height at $scale: ${844 - titleTop.value}", 844 - titleTop.value <= 658f)
            val random = composeRule.onNode(
                isSelectable() and hasText(text(MR.strings.action_sort_random)) and
                    hasAnyAncestor(hasContentDescription(text(AYMR.strings.entry_sheet_sort_by))),
            )
            random.performScrollTo()
            random.assertIsDisplayed()
        }
    }

    // The tab row itself: scrollable, holding all three tab titles, and at the top of the sheet
    // (the pager and the old dialog content column sit lower and hold the titles too).
    private fun tabRowMatcher() = hasScrollAction() and
        hasAnyDescendant(hasText(text(MR.strings.action_filter))) and
        hasAnyDescendant(hasText(text(MR.strings.action_sort))) and
        hasAnyDescendant(hasText(text(MR.strings.action_display))) and
        SemanticsMatcher("tab row at the top") { it.boundsInRoot.top < 350f }

    private fun scrollingTabRows() = composeRule.onAllNodes(tabRowMatcher())

    // The dialog window reads the font scale from the app resources, not from an outer density.
    private fun setFontScale(scale: Float) {
        val config = Configuration(context.resources.configuration)
        config.fontScale = scale
        @Suppress("DEPRECATION")
        context.resources.updateConfiguration(config, context.resources.displayMetrics)
    }

    @Test
    @Config(qualifiers = "w411dp-h891dp-mdpi")
    fun `tabRowDoesNotScrollWithOldUiAt15`() {
        setFontScale(1.5f)
        setDialog(page = 0, newUi = false)
        scrollingTabRows().assertCountEquals(0)
    }

    @Test
    @Config(qualifiers = "w411dp-h891dp-mdpi")
    fun `tabRowDoesNotScrollWithOldUiAt14`() {
        setFontScale(1.4f)
        setDialog(page = 0, newUi = false)
        scrollingTabRows().assertCountEquals(0)
    }

    private fun assertTitleStaysWhenThePageScrolls(scale: Float) {
        setFontScale(scale)
        setDialog(page = 0)
        fun title() = composeRule.onNodeWithText(text(MR.strings.action_filter)).getUnclippedBoundsInRoot()
        fun resetNode() = composeRule.onNode(reset and inPage(text(MR.strings.action_filter_bookmarked)))
        val titleBefore = title()
        val resetBefore = resetNode().getUnclippedBoundsInRoot()

        resetNode().performTouchInput { swipeUp() }
        composeRule.waitForIdle()

        assertEquals("the title stays at $scale", titleBefore.top.value, title().top.value, 0f)
        assertTrue("Reset moves up at $scale", resetNode().getUnclippedBoundsInRoot().top < resetBefore.top)
    }

    @Test
    @Config(qualifiers = "w411dp-h480dp-mdpi")
    fun `titleStaysWhenThePageScrollsAt14`() = assertTitleStaysWhenThePageScrolls(1.4f)

    @Test
    @Config(qualifiers = "w411dp-h480dp-mdpi")
    fun `titleStaysWhenThePageScrollsAt15`() = assertTitleStaysWhenThePageScrolls(1.5f)

    @Test
    fun `newUiDisplayHeaderNamesTheLayoutAndSize`() {
        libraryPreferences.animePortraitColumns().set(3)
        setDialog(page = 2, shown = LibraryDisplayMode.ComfortableGrid)
        composeRule.onNode(hasText("Comfortable") and hasText("3 per row")).assertExists()

        libraryPreferences.animePortraitColumns().delete()
        composeRule.waitForIdle()
        composeRule.onNode(hasText("Comfortable") and hasText("automatic size")).assertExists()

        libraryPreferences.libraryListSize().set(3)
        shownMode = LibraryDisplayMode.List
        composeRule.waitForIdle()
        composeRule.onNode(hasText("List") and hasText("size 3")).assertExists()

        libraryPreferences.libraryListSize().delete()
        composeRule.waitForIdle()
        composeRule.onNode(hasText("List") and hasText("automatic size")).assertExists()
    }

    @Test
    fun `newUiFilterSheetShowsTheCount`() {
        setDialog(page = 0, sheetInfo = LibrarySheetInfo(count = ShownCount(9, 48)))
        composeRule.onNodeWithText("9").assertExists()
        composeRule.onNodeWithText("of 48 titles").assertExists()

        dialogSheetInfo = LibrarySheetInfo()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("0").assertExists()
        composeRule.onNodeWithText("of 0 titles").assertExists()
    }

    @Test
    fun `newUiSortHeaderShowsTheFirstTitle`() {
        setDialog(
            page = 1,
            sheetInfo = LibrarySheetInfo(count = ShownCount(9, 48), firstTitle = "North Road"),
        )
        composeRule.onNode(hasText("North Road") and hasText("is first in your library")).assertExists()

        dialogSheetInfo = LibrarySheetInfo()
        composeRule.waitForIdle()
        composeRule.onNode(hasText("0") and hasText("No titles to show")).assertExists()
    }

    @Test
    fun `newUiSortResetWritesNameAscending`() {
        category = category(AnimeLibrarySort.Type.Random, AnimeLibrarySort.Direction.Ascending)
        setDialog(page = 1)

        composeRule.onNode(reset and inPage(text(AYMR.strings.library_sheet_no_titles_to_show)))
            .performScrollTo().performClick()
        awaitWrites(1)

        assertEquals(
            listOf(AnimeLibrarySort.Type.Alphabetical to AnimeLibrarySort.Direction.Ascending),
            sortWrites,
        )
    }

    @Test
    fun `newUiDisplayTilesWriteEachModeAndSliderWritesSize`() {
        setDialog(page = 2)
        val tiles = listOf(
            AYMR.strings.entry_sheet_layout_compact to LibraryDisplayMode.CompactGrid,
            AYMR.strings.entry_sheet_layout_comfortable to LibraryDisplayMode.ComfortableGrid,
            AYMR.strings.entry_sheet_layout_cover_only to LibraryDisplayMode.CoverOnlyGrid,
            MR.strings.action_display_list to LibraryDisplayMode.List,
            AYMR.strings.library_sheet_layout_card to LibraryDisplayMode.CardGrid,
        )

        tiles.forEach { (name, mode) ->
            composeRule.onNode(isSelectable() and hasText(text(name))).performScrollTo().performClick()
            composeRule.waitForIdle()
            assertEquals(mode, displayModeWrites.last())
            shownMode = mode
            composeRule.waitForIdle()
        }
        assertEquals(tiles.map { it.second }, displayModeWrites)

        composeRule.onNode(SemanticsMatcher.keyIsDefined(SemanticsActions.SetProgress))
            .performSemanticsAction(SemanticsActions.SetProgress) { it(3f) }
        composeRule.waitForIdle()
        assertEquals(3, libraryPreferences.animePortraitColumns().get())
        composeRule.onNode(hasText("Card") and hasText("3 per row")).assertExists()
    }

    @Test
    @Config(qualifiers = "w411dp-h891dp-land-mdpi")
    fun `newUiDisplaySliderWritesLandscapeColumnsInLandscape`() {
        setDialog(page = 2, shown = LibraryDisplayMode.ComfortableGrid)

        composeRule.onNode(SemanticsMatcher.keyIsDefined(SemanticsActions.SetProgress))
            .performSemanticsAction(SemanticsActions.SetProgress) { it(7f) }
        composeRule.waitForIdle()

        assertEquals(7, libraryPreferences.animeLandscapeColumns().get())
        assertEquals(0, libraryPreferences.animePortraitColumns().get())
        composeRule.onNode(hasText("Comfortable") and hasText("7 per row")).assertExists()
    }

    @Test
    fun `newUiShuffleAgainWritesTheSeedTwiceWithTheRealInteractor`() = runTest {
        val seed = libraryPreferences.randomAnimeSortSeed()
        val writes = mutableListOf<Int>()
        val job = CoroutineScope(Dispatchers.Unconfined).launch { seed.changes().collect { writes += it } }
        writes.clear() // the flow first emits the current seed
        val interactor = SetSortModeForAnimeCategory(libraryPreferences, mockk(relaxed = true))

        interactor.await(1L, AnimeLibrarySort.Type.Random, AnimeLibrarySort.Direction.Ascending)
        interactor.await(1L, AnimeLibrarySort.Type.Random, AnimeLibrarySort.Direction.Ascending)
        advanceUntilIdle()
        job.cancel()

        assertEquals(2, writes.size)
    }

    @Suppress("UNCHECKED_CAST")
    private fun <T> Preference<T>.setStored(value: Any?) = set(value as T)
}
