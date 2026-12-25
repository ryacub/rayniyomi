package eu.kanade.presentation.library.anime

import android.app.Application
import android.content.res.Configuration
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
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
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.test.swipeUp
import androidx.test.core.app.ApplicationProvider
import dev.icerock.moko.resources.StringResource
import eu.kanade.domain.base.BasePreferences
import eu.kanade.presentation.entries.components.ShownCount
import eu.kanade.presentation.library.components.LibrarySheetInfo
import eu.kanade.presentation.library.components.LibraryStripItem
import eu.kanade.presentation.library.components.SortReason
import eu.kanade.presentation.theme.TachiyomiPreviewTheme
import eu.kanade.tachiyomi.data.track.BaseTracker
import eu.kanade.tachiyomi.data.track.TrackerManager
import eu.kanade.tachiyomi.ui.library.anime.AnimeLibrarySettingsScreenModel
import eu.kanade.tachiyomi.ui.updates.InMemoryPreferenceStore
import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toPersistentList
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

    private fun word(row: String, word: String) =
        composeRule.onNode(hasText(word) and hasAnyAncestor(hasContentDescription(row)))

    @Test
    fun `newUiFilterTabShowsThreeWordsAndNoHint`() {
        libraryPreferences.filterUnseen().set(TriState.ENABLED_IS)
        setDialog(page = 0)

        composeRule.onNodeWithText(text(AYMR.strings.library_filter_hint)).assertDoesNotExist()
        composeRule.onAllNodesWithText(hide).assertCountEquals(6)
        composeRule.onAllNodesWithText("0").assertCountEquals(0)
        word(context.stringResource(AYMR.strings.action_filter_unseen), only).assertIsSelected()
    }

    @Test
    fun `newUiFilterWordsSaveTheTappedState`() {
        setDialog(page = 0)
        val filters = listOf(
            text(MR.strings.label_downloaded) to libraryPreferences.filterDownloadedAnime(),
            text(AYMR.strings.action_filter_unseen) to libraryPreferences.filterUnseen(),
            text(MR.strings.label_started) to libraryPreferences.filterStartedAnime(),
            text(MR.strings.action_filter_bookmarked) to libraryPreferences.filterBookmarkedAnime(),
            text(MR.strings.completed) to libraryPreferences.filterCompletedAnime(),
            text(MR.strings.action_filter_interval_custom) to libraryPreferences.filterIntervalCustom(),
        )

        filters.forEach { (name, pref) ->
            filters.forEach { it.second.set(TriState.DISABLED) }
            composeRule.waitForIdle()

            word(name, only).performScrollTo().performClick()

            assertEquals("$name Only", TriState.ENABLED_IS, pref.get())
            filters.filter { it.second !== pref }.forEach { (otherName, other) ->
                assertEquals("$otherName with $name on Only", TriState.DISABLED, other.get())
            }
        }

        val row = text(AYMR.strings.action_filter_unseen)
        val pref = libraryPreferences.filterUnseen()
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
                inPage(context.stringResource(MR.strings.action_filter_bookmarked)),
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
    fun `newUiFilterWordTapOnTheSetWordSavesNothing`() {
        libraryPreferences.filterUnseen().set(TriState.ENABLED_IS)
        val scope = CoroutineScope(Dispatchers.Unconfined)
        val writes = mutableListOf<TriState>()
        scope.launch { libraryPreferences.filterUnseen().changes().collect { writes += it } }
        setDialog(page = 0)

        word(text(AYMR.strings.action_filter_unseen), only).performScrollTo().performClick()
        composeRule.waitForIdle()
        scope.cancel()

        assertEquals(listOf(TriState.ENABLED_IS), writes)
    }

    @Test
    fun `newUiTrackerWordsSaveTheTappedState`() {
        setDialog(page = 0, trackers = listOf(tracker(1L, "MyAnimeList")))
        val tracked = text(MR.strings.action_filter_tracked)

        word(tracked, only).performScrollTo().performClick()
        assertEquals(TriState.ENABLED_IS, libraryPreferences.filterTrackedAnime(1).get())
        word(tracked, hide).performScrollTo().performClick()
        assertEquals(TriState.ENABLED_NOT, libraryPreferences.filterTrackedAnime(1).get())
    }

    @Test
    fun `newUiTrackerWordsOfTwoServicesUseTheServiceNames`() {
        setDialog(page = 0, trackers = listOf(tracker(1L, "MyAnimeList"), tracker(2L, "AniList")))

        word("AniList", only).performScrollTo().performClick()

        assertEquals(TriState.ENABLED_IS, libraryPreferences.filterTrackedAnime(2).get())
        assertEquals(TriState.DISABLED, libraryPreferences.filterTrackedAnime(1).get())
    }

    @Test
    fun `newUiFilterResetClearsStoredDownloadedWhileLocked`() {
        BasePreferences(context, store).downloadedOnly().set(true)
        libraryPreferences.filterDownloadedAnime().set(TriState.ENABLED_NOT)
        setDialog(page = 0)

        composeRule.onNode(reset and inPage(text(MR.strings.action_filter_bookmarked)))
            .performScrollTo()
            .performClick()

        assertFalse(libraryPreferences.filterDownloadedAnime().isSet())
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
        category = category(AnimeLibrarySort.Type.Alphabetical, AnimeLibrarySort.Direction.Ascending)
        setDialog(page = 1)

        tapSort(AYMR.strings.action_sort_total_episodes)
        awaitWrites(1)
        category = category(AnimeLibrarySort.Type.Alphabetical, AnimeLibrarySort.Direction.Descending)
        tapSort(AYMR.strings.action_sort_total_episodes)
        awaitWrites(2)

        assertEquals(
            listOf(
                AnimeLibrarySort.Type.TotalEpisodes to AnimeLibrarySort.Direction.Ascending,
                AnimeLibrarySort.Type.TotalEpisodes to AnimeLibrarySort.Direction.Descending,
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
        val sortReset = composeRule.onNode(reset and inPage(text(AYMR.strings.library_sheet_first_in_library)))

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
                    val mark = composeRule.onNode(
                        hasContentDescription(name) and
                            inPage(text(MR.strings.action_display_language_badge)),
                    )
                    if (pref.get()) mark.assertExists() else mark.assertDoesNotExist()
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

    @Test
    @Config(qualifiers = "w411dp-h891dp-mdpi")
    fun `allTabsHaveTheHeightOfTheTallest`() {
        setDialog(page = 0)
        fun tabTop() = composeRule.onNodeWithText(text(MR.strings.action_filter)).getUnclippedBoundsInRoot().top
        val filterTop = tabTop()

        composeRule.onNodeWithText(text(MR.strings.action_sort)).performClick()
        composeRule.waitForIdle()
        assertEquals(filterTop, tabTop())

        composeRule.onNodeWithText(text(MR.strings.action_display)).performClick()
        composeRule.waitForIdle()
        assertEquals(filterTop, tabTop())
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
    fun `tabRowScrollsFrom15Only`() {
        setFontScale(1.5f)
        setDialog(page = 0)
        scrollingTabRows().assertCountEquals(1)
    }

    @Test
    @Config(qualifiers = "w240dp-h891dp-mdpi")
    fun `tabRowMovesOnSwipeWhenItOverflows`() {
        // The three tabs need about 270 dp, so they overflow this window and the row can scroll.
        setFontScale(1.5f)
        setDialog(page = 0)
        val before = composeRule.onNodeWithText(text(MR.strings.action_filter)).getUnclippedBoundsInRoot()
        composeRule.onNode(tabRowMatcher()).performTouchInput { swipeLeft() }
        composeRule.waitForIdle()
        val after = composeRule.onNodeWithText(text(MR.strings.action_filter)).getUnclippedBoundsInRoot()
        assertTrue("the tab row scrolled", after.left < before.left)
    }

    @Test
    @Config(qualifiers = "w240dp-h891dp-mdpi")
    fun `tabRowDoesNotMoveOnSwipeAt14WhenItOverflows`() {
        setFontScale(1.4f)
        setDialog(page = 0)
        val before = composeRule.onNodeWithText(text(MR.strings.action_filter)).getUnclippedBoundsInRoot()
        composeRule.onNodeWithText(text(MR.strings.action_filter)).performTouchInput { swipeLeft() }
        composeRule.waitForIdle()
        val after = composeRule.onNodeWithText(text(MR.strings.action_filter)).getUnclippedBoundsInRoot()
        assertEquals("the tab row did not move at 1.4", before.left.value, after.left.value, 0f)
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

    @Test
    @Config(qualifiers = "w411dp-h891dp-mdpi")
    fun `tabRowDoesNotScrollAt14`() {
        setFontScale(1.4f)
        setDialog(page = 0)
        scrollingTabRows().assertCountEquals(0)
    }

    private fun assertTabRowStaysAtTopWhenPageScrolls(scale: Float) {
        setFontScale(scale)
        setDialog(page = 0)
        val tabBefore = composeRule.onNodeWithText(text(MR.strings.action_filter)).getUnclippedBoundsInRoot()
        val resetNode = composeRule.onNode(reset and inPage(text(MR.strings.action_filter_bookmarked)))
        val resetBefore = resetNode.getUnclippedBoundsInRoot()

        resetNode.performTouchInput { swipeUp() }
        composeRule.waitForIdle()

        val tabAfter = composeRule.onNodeWithText(text(MR.strings.action_filter)).getUnclippedBoundsInRoot()
        val resetAfter = composeRule.onNode(reset and inPage(text(MR.strings.action_filter_bookmarked)))
            .getUnclippedBoundsInRoot()
        assertEquals("the tab row stays at the top at $scale", tabBefore.top.value, tabAfter.top.value, 0f)
        assertTrue("Reset moves up with the page at $scale", resetAfter.top < resetBefore.top)
    }

    @Test
    @Config(qualifiers = "w411dp-h480dp-mdpi")
    fun `tabRowStaysAtTopWhenPageScrollsAt14`() = assertTabRowStaysAtTopWhenPageScrolls(1.4f)

    @Test
    @Config(qualifiers = "w411dp-h480dp-mdpi")
    fun `tabRowStaysAtTopWhenPageScrollsAt15`() = assertTabRowStaysAtTopWhenPageScrolls(1.5f)

    @Test
    fun `newUiDisplayHeaderNamesTheLayoutAndSize`() {
        libraryPreferences.animePortraitColumns().set(3)
        setDialog(page = 2, shown = LibraryDisplayMode.ComfortableGrid)
        composeRule.onNodeWithText("Comfortable, 3 per row").assertExists()

        libraryPreferences.animePortraitColumns().delete()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Comfortable, automatic size").assertExists()

        libraryPreferences.libraryListSize().set(3)
        shownMode = LibraryDisplayMode.List
        composeRule.waitForIdle()
        composeRule.onNodeWithText("List, size 3").assertExists()

        libraryPreferences.libraryListSize().delete()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("List, automatic size").assertExists()
    }

    @Test
    fun `newUiSheetShowsCountsAndStrip`() {
        val strip = persistentListOf(LibraryStripItem(1L, "cover", "North Road", SortReason.Score(7.5)))
        setDialog(page = 0, sheetInfo = LibrarySheetInfo(count = ShownCount(9, 48), strip = strip))
        composeRule.onNodeWithText("9 of 48 titles shown").assertExists()

        composeRule.onNodeWithText(text(MR.strings.action_sort)).performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("North Road").assertExists()

        composeRule.onNodeWithText(text(MR.strings.action_filter)).performClick()
        dialogSheetInfo = LibrarySheetInfo()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("0 of 0 titles shown").assertExists()

        composeRule.onNodeWithText(text(MR.strings.action_sort)).performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("North Road").assertDoesNotExist()
    }

    @Test
    @Config(qualifiers = "w320dp-h891dp-mdpi")
    fun `newUiSortStripScrollsToTheFifthCoverAt200Percent`() {
        setFontScale(2f)
        val strip = (1L..5L)
            .map { LibraryStripItem(it, "cover", "Title $it", SortReason.None) }
            .toPersistentList()
        setDialog(page = 1, sheetInfo = LibrarySheetInfo(count = ShownCount(5, 5), strip = strip))
        val fifth = composeRule.onNodeWithText("Title 5")
        fifth.assertIsNotDisplayed()

        fifth.performScrollTo()

        fifth.assertIsDisplayed()
    }

    @Test
    fun `newUiSortResetWritesNameAscending`() {
        category = category(AnimeLibrarySort.Type.Random, AnimeLibrarySort.Direction.Ascending)
        setDialog(page = 1)

        composeRule.onNode(reset and inPage(text(AYMR.strings.library_sheet_first_in_library)))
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
            composeRule.onNodeWithText(text(name)).performScrollTo().performClick()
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
        composeRule.onNodeWithText("Card, 3 per row").assertExists()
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
        composeRule.onNodeWithText("Comfortable, 7 per row").assertExists()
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
