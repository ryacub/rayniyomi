package eu.kanade.presentation.library.all

import android.app.Application
import android.content.Context
import android.content.SharedPreferences
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ApplicationProvider
import eu.kanade.domain.base.BasePreferences
import eu.kanade.domain.ui.UiPreferences
import eu.kanade.presentation.theme.TachiyomiPreviewTheme
import eu.kanade.tachiyomi.data.track.AnimeTracker
import eu.kanade.tachiyomi.data.track.BaseTracker
import eu.kanade.tachiyomi.data.track.MangaTracker
import eu.kanade.tachiyomi.data.track.TrackerManager
import eu.kanade.tachiyomi.ui.library.all.AllLibrarySettingsScreenModel
import eu.kanade.tachiyomi.ui.library.all.AllLibrarySort
import eu.kanade.tachiyomi.ui.library.all.AllLibrarySortType
import eu.kanade.tachiyomi.ui.library.all.AllSettingsPage
import eu.kanade.tachiyomi.ui.updates.InMemoryPreferenceStore
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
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
import tachiyomi.core.common.preference.AndroidPreferenceStore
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
    fun `all mixed tracker pairs show mismatch and enable both media filters`() {
        val tracker = mockk<BaseTracker>(moreInterfaces = arrayOf(AnimeTracker::class, MangaTracker::class))
        every { tracker.id } returns 42L
        every { tracker.name } returns "AniList"
        setDialog(AllSettingsPage.FILTER, listOf(tracker))

        composeRule.onNodeWithText(context.stringResource(MR.strings.action_filter)).assertExists()
        composeRule.onAllNodesWithText("Anime").assertCountEquals(0)
        composeRule.onAllNodesWithText("Manga").assertCountEquals(0)
        val mismatch = context.stringResource(AYMR.strings.library_sheet_tracker_mismatch, "AniList")
        val differentPairs = listOf(
            TriState.DISABLED to TriState.ENABLED_IS,
            TriState.DISABLED to TriState.ENABLED_NOT,
            TriState.ENABLED_IS to TriState.DISABLED,
            TriState.ENABLED_IS to TriState.ENABLED_NOT,
            TriState.ENABLED_NOT to TriState.DISABLED,
            TriState.ENABLED_NOT to TriState.ENABLED_IS,
        )
        differentPairs.forEach { (anime, manga) ->
            uiPreferences.allFilterTrackedAnime(42).set(anime)
            uiPreferences.allFilterTrackedManga(42).set(manga)
            composeRule.waitForIdle()

            composeRule.onNodeWithText(mismatch).assertExists()
            assertEquals(
                ToggleableState.Indeterminate,
                composeRule.onNodeWithText("AniList").fetchSemanticsNode().config[SemanticsProperties.ToggleableState],
            )
            composeRule.onNodeWithText(context.stringResource(MR.strings.action_reset)).assertIsEnabled()
            composeRule.onNodeWithText("AniList").performScrollTo().performClick()

            assertEquals(TriState.ENABLED_IS, uiPreferences.allFilterTrackedAnime(42).get())
            assertEquals(TriState.ENABLED_IS, uiPreferences.allFilterTrackedManga(42).get())
        }
    }

    @Test
    fun `matching tracker filters cycle together`() {
        val tracker = mockk<BaseTracker>(moreInterfaces = arrayOf(AnimeTracker::class, MangaTracker::class))
        every { tracker.id } returns 45L
        every { tracker.name } returns "AniList"
        uiPreferences.allFilterTrackedAnime(45).set(TriState.DISABLED)
        uiPreferences.allFilterTrackedManga(45).set(TriState.DISABLED)
        setDialog(AllSettingsPage.FILTER, listOf(tracker))

        composeRule.onNodeWithText("AniList").performScrollTo().performClick()
        assertEquals(TriState.ENABLED_IS, uiPreferences.allFilterTrackedAnime(45).get())
        assertEquals(TriState.ENABLED_IS, uiPreferences.allFilterTrackedManga(45).get())

        composeRule.onNodeWithText(context.stringResource(AYMR.strings.library_sheet_on_tracker, "AniList"))
            .performScrollTo().performClick()
        assertEquals(TriState.ENABLED_NOT, uiPreferences.allFilterTrackedAnime(45).get())
        assertEquals(TriState.ENABLED_NOT, uiPreferences.allFilterTrackedManga(45).get())

        composeRule.onNodeWithText(context.stringResource(AYMR.strings.library_sheet_not_on_tracker, "AniList"))
            .performScrollTo().performClick()
        assertEquals(TriState.DISABLED, uiPreferences.allFilterTrackedAnime(45).get())
        assertEquals(TriState.DISABLED, uiPreferences.allFilterTrackedManga(45).get())
    }

    @Test
    fun `dual tracker writes and reset expose only final preference pairs`() {
        val sharedPreferences = context.getSharedPreferences("r1297_tracker_atomicity", Context.MODE_PRIVATE)
        sharedPreferences.edit().clear().commit()
        val store = AndroidPreferenceStore(context, sharedPreferences)
        val preferences = UiPreferences(store)
        val tracker = mockk<BaseTracker>(moreInterfaces = arrayOf(AnimeTracker::class, MangaTracker::class))
        every { tracker.id } returns 46L
        every { tracker.name } returns "AniList"
        val trackerManager = mockk<TrackerManager> {
            every { loggedInTrackersFlow() } returns flowOf(listOf(tracker))
            every { loggedInTrackers() } returns listOf(tracker)
        }
        val screenModel = AllLibrarySettingsScreenModel(
            preferences = BasePreferences(context, store),
            libraryPreferences = LibraryPreferences(store),
            uiPreferences = preferences,
            trackerManager = trackerManager,
        )
        val anime = preferences.allFilterTrackedAnime(46)
        val manga = preferences.allFilterTrackedManga(46)
        val animeKey = anime.key()
        val mangaKey = manga.key()
        val observedPairs = mutableListOf<Pair<TriState, TriState>>()
        val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
            if (key == animeKey || key == mangaKey) observedPairs += anime.get() to manga.get()
        }
        sharedPreferences.registerOnSharedPreferenceChangeListener(listener)
        try {
            screenModel.toggleTrackerFilter(tracker)
            assertTrue("tracker writes must notify", observedPairs.isNotEmpty())
            assertTrue(
                "every tracker notification must expose both final values: $observedPairs",
                observedPairs.all { it == (TriState.ENABLED_IS to TriState.ENABLED_IS) },
            )

            observedPairs.clear()
            screenModel.resetFilters()
            assertTrue("reset must notify", observedPairs.isNotEmpty())
            assertTrue(
                "every reset notification must expose both defaults: $observedPairs",
                observedPairs.all { it == (TriState.DISABLED to TriState.DISABLED) },
            )
        } finally {
            sharedPreferences.unregisterOnSharedPreferenceChangeListener(listener)
            sharedPreferences.edit().clear().commit()
        }
    }

    @Test
    fun `single media trackers cycle from off without a mismatch`() {
        val anime = mockk<BaseTracker>(moreInterfaces = arrayOf(AnimeTracker::class))
        every { anime.id } returns 43L
        every { anime.name } returns "Simkl"
        val manga = mockk<BaseTracker>(moreInterfaces = arrayOf(MangaTracker::class))
        every { manga.id } returns 44L
        every { manga.name } returns "Komga"
        setDialog(AllSettingsPage.FILTER, listOf(anime, manga))

        for (tracker in listOf(anime, manga)) {
            val id = tracker.id.toInt()
            val name = tracker.name
            val taps = listOf(
                name to TriState.ENABLED_IS,
                context.stringResource(AYMR.strings.library_sheet_on_tracker, name) to TriState.ENABLED_NOT,
                context.stringResource(AYMR.strings.library_sheet_not_on_tracker, name) to TriState.DISABLED,
            )
            for ((label, state) in taps) {
                composeRule.onNodeWithText(label).performScrollTo().performClick()
                val pair = uiPreferences.allTrackedFilterPair(id)
                assertEquals(if (tracker is AnimeTracker) state else TriState.DISABLED, pair.anime)
                assertEquals(if (tracker is MangaTracker) state else TriState.DISABLED, pair.manga)
                composeRule.onNodeWithText(
                    context.stringResource(AYMR.strings.library_sheet_tracker_mismatch, name),
                ).assertDoesNotExist()
            }
        }
    }

    @Test
    fun `Komga clears the unsupported filter even when both values are on`() {
        val tracker = mockk<BaseTracker>(moreInterfaces = arrayOf(MangaTracker::class))
        every { tracker.id } returns 44L
        every { tracker.name } returns "Komga"
        uiPreferences.allFilterTrackedAnime(44).set(TriState.ENABLED_IS)
        uiPreferences.allFilterTrackedManga(44).set(TriState.ENABLED_IS)
        setDialog(AllSettingsPage.FILTER, listOf(tracker))

        composeRule.onNodeWithText(
            context.stringResource(AYMR.strings.library_sheet_tracker_mismatch, "Komga"),
        ).assertExists()
        composeRule.onNodeWithText("Komga").performScrollTo().performClick()
        assertEquals(TriState.DISABLED, uiPreferences.allFilterTrackedAnime(44).get())
        assertEquals(TriState.ENABLED_IS, uiPreferences.allFilterTrackedManga(44).get())
    }

    @Test
    fun `each filter shows both labels and writes one state per tap`() {
        setDialog(AllSettingsPage.FILTER)
        val cases = with(uiPreferences) {
            listOf(
                Triple(AYMR.strings.all_filter_unviewed, AYMR.strings.all_filter_viewed, allFilterUnviewed()),
                Triple(MR.strings.label_downloaded, AYMR.strings.entry_sheet_not_downloaded, allFilterDownloaded()),
                Triple(MR.strings.label_started, AYMR.strings.entry_sheet_not_started, allFilterStarted()),
                Triple(MR.strings.completed, AYMR.strings.entry_sheet_not_completed, allFilterCompleted()),
                Triple(
                    MR.strings.action_filter_bookmarked,
                    AYMR.strings.entry_sheet_not_bookmarked,
                    allFilterBookmarked(),
                ),
                Triple(
                    AYMR.strings.library_sheet_custom_schedule,
                    AYMR.strings.library_sheet_auto_schedule,
                    allFilterIntervalCustom(),
                ),
            )
        }
        for ((label, opposite, preference) in cases) {
            val states = mutableListOf<TriState>()
            val scope = CoroutineScope(Dispatchers.Unconfined)
            try {
                scope.launch { preference.changes().collect(states::add) }
                for (title in listOf(label, label, opposite)) {
                    composeRule.onNodeWithText(context.stringResource(title)).performScrollTo().performClick()
                }
                assertEquals(
                    listOf(TriState.DISABLED, TriState.ENABLED_IS, TriState.ENABLED_NOT, TriState.DISABLED),
                    states,
                )
            } finally {
                scope.cancel()
            }
        }
    }

    @Test
    fun `anime only tracker clears a saved manga filter`() {
        val tracker = mockk<BaseTracker>(moreInterfaces = arrayOf(AnimeTracker::class))
        every { tracker.id } returns 43L
        every { tracker.name } returns "Simkl"
        uiPreferences.allFilterTrackedAnime(43).set(TriState.DISABLED)
        uiPreferences.allFilterTrackedManga(43).set(TriState.ENABLED_NOT)
        setDialog(AllSettingsPage.FILTER, listOf(tracker))

        composeRule.onNodeWithText(
            context.stringResource(AYMR.strings.library_sheet_tracker_mismatch, "Simkl"),
        ).assertExists()
        composeRule.onNodeWithText("Simkl").performScrollTo().performClick()

        assertEquals(TriState.ENABLED_IS, uiPreferences.allFilterTrackedAnime(43).get())
        assertEquals(TriState.DISABLED, uiPreferences.allFilterTrackedManga(43).get())

        composeRule.onNodeWithText(context.stringResource(AYMR.strings.library_sheet_on_tracker, "Simkl"))
            .performScrollTo().performClick()
        assertEquals(TriState.ENABLED_NOT, uiPreferences.allFilterTrackedAnime(43).get())
        assertEquals(TriState.DISABLED, uiPreferences.allFilterTrackedManga(43).get())
        composeRule.onNodeWithText(context.stringResource(AYMR.strings.library_sheet_not_on_tracker, "Simkl"))
            .performScrollTo().performClick()
        assertEquals(TriState.DISABLED, uiPreferences.allFilterTrackedAnime(43).get())
        assertEquals(TriState.DISABLED, uiPreferences.allFilterTrackedManga(43).get())
    }

    @Test
    fun `manga only tracker clears a saved anime filter`() {
        val tracker = mockk<BaseTracker>(moreInterfaces = arrayOf(MangaTracker::class))
        every { tracker.id } returns 44L
        every { tracker.name } returns "Komga"
        uiPreferences.allFilterTrackedAnime(44).set(TriState.ENABLED_IS)
        uiPreferences.allFilterTrackedManga(44).set(TriState.DISABLED)
        setDialog(AllSettingsPage.FILTER, listOf(tracker))

        composeRule.onNodeWithText(
            context.stringResource(AYMR.strings.library_sheet_tracker_mismatch, "Komga"),
        ).assertExists()
        composeRule.onNodeWithText("Komga").performScrollTo().performClick()

        assertEquals(TriState.DISABLED, uiPreferences.allFilterTrackedAnime(44).get())
        assertEquals(TriState.ENABLED_IS, uiPreferences.allFilterTrackedManga(44).get())

        composeRule.onNodeWithText(context.stringResource(AYMR.strings.library_sheet_on_tracker, "Komga"))
            .performScrollTo().performClick()
        assertEquals(TriState.DISABLED, uiPreferences.allFilterTrackedAnime(44).get())
        assertEquals(TriState.ENABLED_NOT, uiPreferences.allFilterTrackedManga(44).get())
        composeRule.onNodeWithText(context.stringResource(AYMR.strings.library_sheet_not_on_tracker, "Komga"))
            .performScrollTo().performClick()
        assertEquals(TriState.DISABLED, uiPreferences.allFilterTrackedAnime(44).get())
        assertEquals(TriState.DISABLED, uiPreferences.allFilterTrackedManga(44).get())
    }

    @Test
    fun `compact selection and reset update the shown display mode`() {
        setDialog(AllSettingsPage.DISPLAY)
        val compact = context.stringResource(AYMR.strings.entry_sheet_layout_compact)
        val card = context.stringResource(AYMR.strings.library_sheet_layout_card)

        composeRule.onNodeWithText(context.stringResource(AYMR.strings.library_sheet_display_options)).assertExists()
        composeRule.onAllNodesWithText("Anime").assertCountEquals(0)
        composeRule.onAllNodesWithText("Manga").assertCountEquals(0)
        composeRule.onNode(isSelectable() and hasText(compact)).performScrollTo().performClick()

        composeRule.onNode(isSelectable() and hasText(compact)).assertIsSelected()
        composeRule.onAllNodesWithText(compact, useUnmergedTree = true).assertCountEquals(2)
        composeRule.onNodeWithText(context.stringResource(AYMR.strings.library_sheet_automatic_size)).assertExists()
        val reset = composeRule.onNodeWithText(context.stringResource(MR.strings.action_reset))
        reset.assertIsEnabled()
        reset.performClick()
        composeRule.onNode(isSelectable() and hasText(card)).assertIsSelected()
        composeRule.onNode(isSelectable() and hasText(compact)).assertIsNotSelected()
        composeRule.onAllNodesWithText(card, useUnmergedTree = true).assertCountEquals(2)
        composeRule.onNodeWithText(context.stringResource(AYMR.strings.library_sheet_automatic_size)).assertExists()
        composeRule.onNodeWithText(context.stringResource(MR.strings.action_reset)).assertIsNotEnabled()
    }

    @Test
    fun `filterShowsViewedStateDetail`() {
        uiPreferences.allFilterUnviewed().set(TriState.ENABLED_IS)
        setDialog(AllSettingsPage.FILTER)

        composeRule.onNodeWithText(
            context.stringResource(
                AYMR.strings.library_sheet_tap_again,
                context.stringResource(AYMR.strings.all_filter_viewed),
            ),
        ).assertExists()
    }

    @Test
    fun `sortMarksAlphabeticalSelected`() {
        setDialog(AllSettingsPage.SORT)

        composeRule.onNodeWithText(context.stringResource(AYMR.strings.all_sort_sheet_alphabetical)).assertIsSelected()
    }

    @Test
    fun `sort choices follow All order without tracker or airing`() {
        setDialog(AllSettingsPage.SORT)
        val choices = listOf(
            context.stringResource(AllLibrarySortType.LAST_VIEWED.shortLabelRes),
            context.stringResource(AllLibrarySortType.UNVIEWED.shortLabelRes),
            context.stringResource(AllLibrarySortType.LATEST.shortLabelRes),
            context.stringResource(AllLibrarySortType.FETCH_DATE.shortLabelRes),
            context.stringResource(AllLibrarySortType.LAST_UPDATE.shortLabelRes),
            context.stringResource(AYMR.strings.all_sort_sheet_alphabetical),
            context.stringResource(AllLibrarySortType.TOTAL.shortLabelRes),
            context.stringResource(AllLibrarySortType.DATE_ADDED.shortLabelRes),
            context.stringResource(AllLibrarySortType.RANDOM.shortLabelRes),
        )

        val tops = choices.map { name ->
            composeRule.onNodeWithText(name).getUnclippedBoundsInRoot().top
        }
        assertTrue("Sort row positions: ${choices.zip(tops)}", tops.zipWithNext().all { (first, next) -> first < next })
        composeRule.onAllNodesWithText(
            context.stringResource(AllLibrarySortType.TRACKER.shortLabelRes),
        ).assertCountEquals(0)
    }

    @Test
    fun `sort tracker choice appears when a tracker is logged in`() {
        val tracker = mockk<BaseTracker>()
        every { tracker.id } returns 5L
        every { tracker.name } returns "AniList"
        setDialog(AllSettingsPage.SORT, listOf(tracker))

        composeRule.onNodeWithText(context.stringResource(AllLibrarySortType.TRACKER.shortLabelRes)).assertExists()
    }

    @Test
    fun `sortTapOnActiveReversesDirection`() {
        setDialog(AllSettingsPage.SORT)
        val reset = composeRule.onNodeWithText(context.stringResource(MR.strings.action_reset))
        reset.assertIsNotEnabled()
        composeRule.onNodeWithText(context.stringResource(MR.strings.action_sort)).assertExists()
        composeRule.onAllNodesWithText("Anime").assertCountEquals(0)
        composeRule.onAllNodesWithText("Manga").assertCountEquals(0)

        composeRule.onNodeWithText(context.stringResource(AYMR.strings.all_sort_sheet_alphabetical))
            .performScrollTo()
            .performClick()

        reset.assertIsEnabled()
        assertEquals(
            AllLibrarySort(AllLibrarySortType.ALPHABETICAL, isAscending = false),
            uiPreferences.allSorting().get(),
        )
    }

    @Test
    fun `random sort shows shuffle again after selection`() {
        val seedPreference = uiPreferences.allRandomSortSeed()
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val seedEmissions = mutableListOf<Int>()
        val collection = scope.launch { seedPreference.changes().collect(seedEmissions::add) }
        try {
            setDialog(AllSettingsPage.SORT)

            composeRule.onNodeWithText(context.stringResource(AllLibrarySortType.RANDOM.shortLabelRes))
                .performScrollTo()
                .performClick()

            assertEquals(
                AllLibrarySort(AllLibrarySortType.RANDOM, isAscending = true),
                uiPreferences.allSorting().get(),
            )
            composeRule.onNodeWithText(context.stringResource(MR.strings.action_reset)).assertIsEnabled()
            assertEquals(2, seedEmissions.size)
            composeRule.onNodeWithText(
                context.stringResource(AYMR.strings.library_sheet_shuffle_again),
                useUnmergedTree = true,
            ).performScrollTo().assertIsDisplayed()

            composeRule.onNodeWithText(context.stringResource(AllLibrarySortType.RANDOM.shortLabelRes))
                .performScrollTo()
                .performClick()
            assertEquals(
                AllLibrarySort(AllLibrarySortType.RANDOM, isAscending = true),
                uiPreferences.allSorting().get(),
            )
            assertEquals(3, seedEmissions.size)
            composeRule.onNodeWithText(
                context.stringResource(AYMR.strings.library_sheet_shuffle_again),
                useUnmergedTree = true,
            ).performScrollTo().assertIsDisplayed()
        } finally {
            collection.cancel()
            scope.cancel()
        }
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
    fun `Display Reset follows each individual setting`() {
        setDialog(AllSettingsPage.DISPLAY)
        val reset = composeRule.onNodeWithText(context.stringResource(MR.strings.action_reset))
        fun checkChange(change: () -> Unit) {
            reset.assertIsNotEnabled()
            change()
            composeRule.waitForIdle()
            reset.assertIsEnabled().performScrollTo().performClick()
            reset.assertIsNotEnabled()
        }

        checkChange { libraryPreferences.displayMode().set(LibraryDisplayMode.List) }
        checkChange { libraryPreferences.libraryListSize().set(4) }
        checkChange { uiPreferences.allPortraitColumns().set(3) }
        checkChange { uiPreferences.allLandscapeColumns().set(5) }
        with(libraryPreferences) {
            listOf(
                downloadBadge(),
                unreadBadge(),
                localBadge(),
                languageBadge(),
                showContinueViewingButton(),
                categoryTabs(),
                categoryNumberOfItems(),
            ).forEach { preference ->
                checkChange { preference.set(!preference.get()) }
            }
        }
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

    @Test
    fun `display page writes category chip and item count preferences`() {
        setDialog(AllSettingsPage.DISPLAY)
        val categoryChips = context.stringResource(AYMR.strings.library_sheet_category_chips)
        val itemCounts = context.stringResource(AYMR.strings.library_sheet_item_counts)

        composeRule.onNodeWithText(categoryChips).performScrollTo().performClick()
        composeRule.onNodeWithText(itemCounts).performScrollTo().performClick()

        assertFalse(libraryPreferences.categoryTabs().get())
        assertTrue(libraryPreferences.categoryNumberOfItems().get())
    }
}
