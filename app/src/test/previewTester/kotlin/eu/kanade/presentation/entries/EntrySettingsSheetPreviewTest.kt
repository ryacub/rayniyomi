package eu.kanade.presentation.entries

import android.app.Application
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import dev.icerock.moko.resources.StringResource
import eu.kanade.domain.base.BasePreferences
import eu.kanade.presentation.components.TabbedSettingsSheetContent
import eu.kanade.presentation.entries.anime.EpisodeSettingsDialog
import eu.kanade.presentation.entries.anime.SeasonSettingsDialog
import eu.kanade.presentation.entries.manga.ChapterSettingsDialog
import eu.kanade.presentation.theme.TachiyomiPreviewTheme
import eu.kanade.tachiyomi.di.AppGraph
import eu.kanade.tachiyomi.di.AppGraphHolder
import eu.kanade.tachiyomi.ui.updates.InMemoryPreferenceStore
import io.mockk.every
import io.mockk.mockk
import kotlinx.collections.immutable.persistentListOf
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import tachiyomi.core.common.i18n.stringResource
import tachiyomi.core.common.preference.TriState
import tachiyomi.domain.entries.anime.model.Anime
import tachiyomi.domain.entries.manga.model.Manga
import tachiyomi.i18n.MR
import tachiyomi.i18n.aniyomi.AYMR

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [34])
class EntrySettingsSheetPreviewTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val context get() = ApplicationProvider.getApplicationContext<Application>()

    private var previousGraph: AppGraph? = null

    private val anime = Anime.create().copy(
        title = "Fixture Anime",
        // One row included, one excluded: Unseen is included, Downloaded is excluded.
        episodeFlags = Anime.EPISODE_SHOW_UNSEEN or Anime.EPISODE_SHOW_NOT_DOWNLOADED,
        seasonFlags = Anime.SEASON_SHOW_UNSEEN or Anime.SEASON_SHOW_NOT_DOWNLOADED,
    )
    private val manga = Manga.create().copy(
        title = "Fixture Manga",
        chapterFlags = Manga.CHAPTER_SHOW_UNREAD or Manga.CHAPTER_SHOW_NOT_DOWNLOADED,
    )

    @Before
    fun setUp() {
        previousGraph = AppGraphHolder.graphOrNull
        val basePreferences = BasePreferences(context, InMemoryPreferenceStore())
        AppGraphHolder.graph = mockk<AppGraph>(relaxed = true) {
            every { this@mockk.basePreferences } returns basePreferences
        }
    }

    @After
    fun tearDown() {
        AppGraphHolder.graphOrNull = previousGraph
    }

    private fun text(res: StringResource) = context.stringResource(res)

    private fun word(row: String, word: String) =
        composeRule.onNode(hasText(word) and hasAnyAncestor(hasContentDescription(row)))

    private fun setEpisodeSheet(
        newUi: Boolean = true,
        onUnseenFilterChanged: (TriState) -> Unit = {},
        onSetAsDefault: (Boolean) -> Unit = {},
    ) {
        composeRule.setContent {
            TachiyomiPreviewTheme {
                EpisodeSettingsDialog(
                    onDismissRequest = {},
                    anime = anime,
                    onDownloadFilterChanged = {},
                    onUnseenFilterChanged = onUnseenFilterChanged,
                    onBookmarkedFilterChanged = {},
                    onFillermarkedFilterChanged = {},
                    onSortModeChanged = {},
                    onDisplayModeChanged = {},
                    onShowPreviewsEnabled = {},
                    onShowSummariesEnabled = {},
                    onSetAsDefault = onSetAsDefault,
                    newUi = newUi,
                )
            }
        }
        composeRule.waitForIdle()
    }

    private fun setSeasonSheet(newUi: Boolean = true, onSetAsDefault: (Boolean) -> Unit = {}) {
        composeRule.setContent {
            TachiyomiPreviewTheme {
                SeasonSettingsDialog(
                    onDismissRequest = {},
                    anime = anime,
                    onDownloadFilterChanged = {},
                    onUnseenFilterChanged = {},
                    onStartedFilterChanged = {},
                    onCompletedFilterChanged = {},
                    onBookmarkedFilterChanged = {},
                    onFillermarkedFilterChanged = {},
                    onSortModeChanged = {},
                    onDisplayGridModeChanged = {},
                    onDisplayGridSizeChanged = {},
                    onOverlayDownloadedChanged = {},
                    onOverlayUnseenChanged = {},
                    onOverlayLocalChanged = {},
                    onOverlayLangChanged = {},
                    onOverlayContinueChanged = {},
                    onDisplayModeChanged = {},
                    onSetAsDefault = onSetAsDefault,
                    newUi = newUi,
                )
            }
        }
        composeRule.waitForIdle()
    }

    private fun setChapterSheet(
        newUi: Boolean = true,
        scanlatorFilterActive: Boolean = false,
        onUnreadFilterChanged: (TriState) -> Unit = {},
        onSetAsDefault: (Boolean) -> Unit = {},
        onResetToDefault: () -> Unit = {},
    ) {
        composeRule.setContent {
            TachiyomiPreviewTheme {
                ChapterSettingsDialog(
                    onDismissRequest = {},
                    manga = manga,
                    onDownloadFilterChanged = {},
                    onUnreadFilterChanged = onUnreadFilterChanged,
                    onBookmarkedFilterChanged = {},
                    scanlatorFilterActive = scanlatorFilterActive,
                    onScanlatorFilterClicked = {},
                    onSortModeChanged = {},
                    onDisplayModeChanged = {},
                    onSetAsDefault = onSetAsDefault,
                    onResetToDefault = onResetToDefault,
                    newUi = newUi,
                )
            }
        }
        composeRule.waitForIdle()
    }

    @Test
    @Config(qualifiers = "w411dp-h891dp")
    fun `newUiEpisodeSheetHasNoTitleRow`() {
        setEpisodeSheet()
        composeRule.onNodeWithText(text(AYMR.strings.episode_settings)).assertDoesNotExist()
    }

    @Test
    fun `newUiSeasonSheetShowsItsTitle`() {
        setSeasonSheet()
        composeRule.onNodeWithText(text(AYMR.strings.season_settings)).assertExists()
    }

    @Test
    @Config(qualifiers = "w411dp-h891dp")
    fun `newUiChapterSheetHasNoTitleRow`() {
        setChapterSheet()
        composeRule.onNodeWithText(text(MR.strings.chapter_settings)).assertDoesNotExist()
    }

    @Test
    fun `newUiEpisodeSheetSetAsDefaultActionOpensTheDialogAndConfirmSaves`() {
        var saved: Boolean? = null
        setEpisodeSheet(onSetAsDefault = { saved = it })

        composeRule.onNodeWithText(text(MR.strings.set_chapter_settings_as_default)).performClick()
        composeRule.onNodeWithText(text(MR.strings.confirm_set_chapter_settings)).assertExists()
        composeRule.onNodeWithText(text(MR.strings.action_ok)).performClick()

        assertEquals(false, saved)
    }

    @Test
    fun `newUiSeasonSheetSetAsDefaultChipOpensTheDialogAndConfirmSaves`() {
        var saved: Boolean? = null
        setSeasonSheet(onSetAsDefault = { saved = it })

        composeRule.onNodeWithText(text(MR.strings.set_chapter_settings_as_default)).performClick()
        composeRule.onNodeWithText(text(MR.strings.confirm_set_chapter_settings)).assertExists()
        composeRule.onNodeWithText(text(MR.strings.action_ok)).performClick()

        assertEquals(false, saved)
    }

    @Test
    fun `newUiChapterSheetSetAsDefaultActionOpensTheDialogAndConfirmSaves`() {
        var saved: Boolean? = null
        setChapterSheet(onSetAsDefault = { saved = it })

        composeRule.onNodeWithText(text(MR.strings.set_chapter_settings_as_default)).performClick()
        composeRule.onNodeWithText(text(MR.strings.confirm_set_chapter_settings)).assertExists()
        composeRule.onNodeWithText(text(MR.strings.action_ok)).performClick()

        assertEquals(false, saved)
    }

    @Test
    @Config(qualifiers = "w411dp-h891dp")
    fun `newUiFootersNameTheEntryTheSettingsApplyTo`() {
        setEpisodeSheet()
        composeRule.onNodeWithText("Only for Fixture Anime").assertExists()
    }

    @Test
    fun `newUiSeasonFooterNamesTheAnime`() {
        setSeasonSheet()
        composeRule.onNodeWithText("Applies to Fixture Anime only").assertExists()
    }

    @Test
    @Config(qualifiers = "w411dp-h891dp")
    fun `newUiChapterFooterNamesTheManga`() {
        setChapterSheet()
        composeRule.onNodeWithText("Only for Fixture Manga").assertExists()
    }

    @Test
    @Config(qualifiers = "w411dp-h891dp")
    fun `newUiChapterFooterResetCallsOnResetToDefault`() {
        var resets = 0
        setChapterSheet(onResetToDefault = { resets++ })

        composeRule.onNodeWithText("Reset to defaults").performClick()

        assertEquals(1, resets)
    }

    @Test
    @Config(qualifiers = "w411dp-h891dp")
    fun `newUiEpisodeSheetOffersToResetItsFilters`() {
        setEpisodeSheet()
        composeRule.onNodeWithText("Reset").assertExists()
    }

    @Test
    fun `newUiSeasonSheetHasNoReset`() {
        setSeasonSheet()
        composeRule.onNodeWithText(text(MR.strings.action_reset)).assertDoesNotExist()
    }

    @Test
    @Config(qualifiers = "w411dp-h891dp")
    fun `newUiFooterStaysOnTheSortTab`() {
        setChapterSheet()

        composeRule.onNodeWithText(text(MR.strings.action_sort)).performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithText("Only for Fixture Manga").assertExists()
        composeRule.onNodeWithText("Set as default").assertExists()
        composeRule.onNodeWithText("Reset to defaults").assertExists()
    }

    @Test
    @Config(qualifiers = "w411dp-h891dp")
    fun `newUiEpisodeFilterTabIsBadgedWithTheActiveFilterCount`() {
        setEpisodeSheet()

        composeRule.onNodeWithText("2").assertExists()
    }

    @Test
    @Config(qualifiers = "w411dp-h891dp")
    fun `newUiEpisodeFilterTabSelectsOneWordPerRowAndHasNoHint`() {
        setEpisodeSheet()

        word("Unseen", "Only").assertIsSelected()
        word("Downloaded", "Hide").assertIsSelected()
        word("Bookmarked", "Any").assertIsSelected()
        composeRule.onNodeWithText(text(AYMR.strings.library_filter_hint)).assertDoesNotExist()
    }

    @Test
    fun `newUiSeasonFilterTabShowsBadgesAndHint`() {
        setSeasonSheet()

        composeRule.onNodeWithText(text(AYMR.strings.library_filter_hint)).assertExists()
        composeRule.onNodeWithText(text(MR.strings.updates_filter_state_included)).assertExists()
        composeRule.onNodeWithText(text(MR.strings.updates_filter_state_excluded)).assertExists()
    }

    @Test
    @Config(qualifiers = "w411dp-h891dp")
    fun `newUiChapterFilterTabIsBadgedWithTheActiveFilterCount`() {
        setChapterSheet(scanlatorFilterActive = true)

        composeRule.onNodeWithText("3").assertExists()
    }

    @Test
    @Config(qualifiers = "w411dp-h891dp")
    fun `newUiChapterFilterTabSelectsOneWordPerRowAndHasNoHint`() {
        setChapterSheet()

        word("Unread", "Only").assertIsSelected()
        word("Downloaded", "Hide").assertIsSelected()
        word("Bookmarked", "Any").assertIsSelected()
        composeRule.onNodeWithText(text(AYMR.strings.library_filter_hint)).assertDoesNotExist()
    }

    @Test
    @Config(qualifiers = "w411dp-h891dp")
    fun `newUiEpisodeFilterWordSetsThatState`() {
        val changes = mutableListOf<TriState>()
        setEpisodeSheet(onUnseenFilterChanged = { changes += it })

        word("Unseen", "Hide").performClick()
        assertEquals(listOf(TriState.ENABLED_NOT), changes)

        word("Unseen", "Only").performClick()
        composeRule.onNode(hasContentDescription("Unseen")).performClick()
        assertEquals(listOf(TriState.ENABLED_NOT), changes)
    }

    @Test
    @Config(qualifiers = "w411dp-h891dp")
    fun `newUiChapterFilterWordSetsThatState`() {
        val changes = mutableListOf<TriState>()
        setChapterSheet(onUnreadFilterChanged = { changes += it })

        word("Unread", "Hide").performClick()
        assertEquals(listOf(TriState.ENABLED_NOT), changes)

        word("Unread", "Only").performClick()
        composeRule.onNode(hasContentDescription("Unread")).performClick()
        assertEquals(listOf(TriState.ENABLED_NOT), changes)
    }

    @Test
    @Config(qualifiers = "w411dp-h891dp")
    fun `newUiEpisodeSortTabOffersChipsAndAnOrderPair`() {
        setEpisodeSheet()

        composeRule.onNodeWithText(text(MR.strings.action_sort)).performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithText("Source order").assertExists()
        composeRule.onNodeWithText("First to last").assertExists()
        composeRule.onNodeWithText("Last to first").assertExists()
    }

    @Test
    @Config(qualifiers = "w411dp-h891dp")
    fun `newUiChapterSortTabOffersChipsAndAnOrderPair`() {
        setChapterSheet()

        composeRule.onNodeWithText(text(MR.strings.action_sort)).performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithText("Source order").assertExists()
        composeRule.onNodeWithText("First to last").assertExists()
        composeRule.onNodeWithText("Last to first").assertExists()
    }

    @Test
    fun `newUiScanlatorRowHasNoBadge`() {
        setChapterSheet(scanlatorFilterActive = true)

        composeRule.onNodeWithText(text(MR.strings.scanlator)).assertExists()
        composeRule.onAllNodesWithText(text(MR.strings.updates_filter_state_included)).assertCountEquals(1)
        composeRule.onAllNodesWithText(text(MR.strings.updates_filter_state_excluded)).assertCountEquals(1)
    }

    @Test
    fun `newUiOffKeepsTheOverflowMenuAndHasNoChip`() {
        var resets = 0
        setChapterSheet(newUi = false, onResetToDefault = { resets++ })

        composeRule.onNodeWithText(text(MR.strings.set_chapter_settings_as_default)).assertDoesNotExist()
        composeRule.onNodeWithText(text(AYMR.strings.library_filter_hint)).assertDoesNotExist()
        composeRule.onNodeWithText("Applies to Fixture Manga only").assertDoesNotExist()

        composeRule.onNodeWithContentDescription(text(MR.strings.label_more)).performClick()
        composeRule.onNodeWithText(text(MR.strings.set_chapter_settings_as_default)).assertExists()
        composeRule.onNodeWithText(text(MR.strings.action_reset)).performClick()

        assertEquals(1, resets)
    }

    @Test
    fun `newUiOffEpisodeSheetKeepsTheOverflowMenu`() {
        setEpisodeSheet(newUi = false)

        composeRule.onNodeWithText(text(MR.strings.set_chapter_settings_as_default)).assertDoesNotExist()
        composeRule.onNodeWithContentDescription(text(MR.strings.label_more)).performClick()
        composeRule.onNodeWithText(text(MR.strings.set_chapter_settings_as_default)).assertExists()
    }

    @Test
    fun `newUiOffSeasonSheetKeepsTheOverflowMenu`() {
        setSeasonSheet(newUi = false)

        composeRule.onNodeWithText(text(MR.strings.set_chapter_settings_as_default)).assertDoesNotExist()
        composeRule.onNodeWithContentDescription(text(MR.strings.label_more)).performClick()
        composeRule.onNodeWithText(text(MR.strings.set_chapter_settings_as_default)).assertExists()
    }

    private fun bodyHeightDp(): Dp = with(composeRule.density) {
        composeRule.onNodeWithTag("body", useUnmergedTree = true)
            .fetchSemanticsNode().boundsInRoot.height.toDp()
    }

    private fun assertHeightNear(actual: Dp, expected: Dp) {
        assertTrue(
            "expected $expected but was $actual",
            kotlin.math.abs(actual.value - expected.value) <= 1f,
        )
    }

    @Test
    @Config(qualifiers = "w411dp-h891dp")
    fun `fixedHeightKeepsTheTallestTabHeightOnEveryTab`() {
        val heights = listOf(100.dp, 200.dp, 50.dp)
        composeRule.setContent {
            TachiyomiPreviewTheme {
                val pagerState = rememberPagerState { 3 }
                Column(Modifier.testTag("body").heightIn(max = 400.dp)) {
                    TabbedSettingsSheetContent(
                        tabTitles = persistentListOf("Filter", "Sort", "Display"),
                        pagerState = pagerState,
                        hasFooter = false,
                        fixedHeight = true,
                    ) { page ->
                        Column(Modifier.verticalScroll(rememberScrollState())) {
                            Spacer(Modifier.height(heights[page]))
                        }
                    }
                }
            }
        }
        composeRule.waitForIdle()

        val firstHeight = bodyHeightDp()
        val spaceBelowTabs = with(composeRule.density) {
            val bodyBottom = composeRule.onNodeWithTag("body", useUnmergedTree = true)
                .fetchSemanticsNode().boundsInRoot.bottom
            val tabBottom = composeRule.onNodeWithText("Filter")
                .fetchSemanticsNode().boundsInRoot.bottom
            (bodyBottom - tabBottom).toDp()
        }
        assertTrue(
            "space below tabs was $spaceBelowTabs",
            spaceBelowTabs >= 200.dp && spaceBelowTabs <= 203.dp,
        )

        composeRule.onNodeWithText("Sort").performClick()
        composeRule.waitForIdle()
        assertHeightNear(bodyHeightDp(), firstHeight)

        composeRule.onNodeWithText("Display").performClick()
        composeRule.waitForIdle()
        assertHeightNear(bodyHeightDp(), firstHeight)
    }

    @Test
    @Config(qualifiers = "w411dp-h891dp")
    fun `fixedHeightStopsAtTheMaximumHeight`() {
        composeRule.setContent {
            TachiyomiPreviewTheme {
                val pagerState = rememberPagerState { 3 }
                Column(Modifier.testTag("body").heightIn(max = 400.dp)) {
                    TabbedSettingsSheetContent(
                        tabTitles = persistentListOf("Filter", "Sort", "Display"),
                        pagerState = pagerState,
                        hasFooter = false,
                        fixedHeight = true,
                    ) { page ->
                        Column(Modifier.verticalScroll(rememberScrollState())) {
                            Spacer(Modifier.height(600.dp))
                            Text("last$page")
                        }
                    }
                }
            }
        }
        composeRule.waitForIdle()
        assertHeightNear(bodyHeightDp(), 400.dp)

        composeRule.onNodeWithText("Display").performClick()
        composeRule.waitForIdle()
        assertHeightNear(bodyHeightDp(), 400.dp)

        composeRule.onNodeWithText("last2").performScrollTo().assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = "w411dp-h891dp")
    fun `fixedHeightFollowsAContentChange`() {
        var grown by mutableStateOf(false)
        composeRule.setContent {
            TachiyomiPreviewTheme {
                val pagerState = rememberPagerState { 3 }
                Column(Modifier.testTag("body").heightIn(max = 400.dp)) {
                    TabbedSettingsSheetContent(
                        tabTitles = persistentListOf("Filter", "Sort", "Display"),
                        pagerState = pagerState,
                        hasFooter = false,
                        fixedHeight = true,
                    ) { page ->
                        Column(Modifier.verticalScroll(rememberScrollState())) {
                            Spacer(Modifier.height(if (page == 0 && grown) 250.dp else 100.dp))
                            Text("page$page")
                        }
                    }
                }
            }
        }
        composeRule.waitForIdle()
        val before = bodyHeightDp()

        grown = true
        composeRule.waitForIdle()

        assertTrue("body did not grow: $before -> ${bodyHeightDp()}", bodyHeightDp() > before)
    }

    @Test
    @Config(qualifiers = "w411dp-h891dp")
    fun `tabsWithoutFixedHeightResizePerTab`() {
        val heights = listOf(100.dp, 200.dp, 50.dp)
        composeRule.setContent {
            TachiyomiPreviewTheme {
                val pagerState = rememberPagerState { 3 }
                Column(Modifier.testTag("body").heightIn(max = 400.dp)) {
                    TabbedSettingsSheetContent(
                        tabTitles = persistentListOf("Filter", "Sort", "Display"),
                        pagerState = pagerState,
                        hasFooter = false,
                        fixedHeight = false,
                    ) { page ->
                        Column(Modifier.verticalScroll(rememberScrollState())) {
                            Spacer(Modifier.height(heights[page]))
                            Text("page$page")
                        }
                    }
                }
            }
        }
        composeRule.waitForIdle()
        val before = bodyHeightDp()

        composeRule.onNodeWithText("Sort").performClick()
        composeRule.waitForIdle()

        assertTrue("body did not resize: $before -> ${bodyHeightDp()}", bodyHeightDp() > before)
    }
}
