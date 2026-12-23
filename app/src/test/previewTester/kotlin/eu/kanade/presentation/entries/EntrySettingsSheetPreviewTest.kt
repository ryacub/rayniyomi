package eu.kanade.presentation.entries

import android.app.Application
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material3.Text
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsNotSelected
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
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import dev.icerock.moko.resources.StringResource
import eu.kanade.domain.base.BasePreferences
import eu.kanade.presentation.components.ConnectedPair
import eu.kanade.presentation.components.FilterRow3
import eu.kanade.presentation.components.SingleChoiceChips
import eu.kanade.presentation.components.TabbedSettingsSheetContent
import eu.kanade.presentation.components.filterTrack
import eu.kanade.presentation.entries.anime.EpisodeSettingsDialog
import eu.kanade.presentation.entries.anime.SeasonSettingsDialog
import eu.kanade.presentation.entries.components.entrySheetScheme
import eu.kanade.presentation.entries.manga.ChapterSettingsDialog
import eu.kanade.presentation.theme.TachiyomiPreviewTheme
import eu.kanade.presentation.theme.colorscheme.DoomColorScheme
import eu.kanade.presentation.theme.colorscheme.MatrixColorScheme
import eu.kanade.presentation.theme.colorscheme.NordColorScheme
import eu.kanade.presentation.theme.colorscheme.TachiyomiColorScheme
import eu.kanade.presentation.theme.colorscheme.contrastRatio
import eu.kanade.presentation.theme.cover.CoverThemeColorUtils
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

    private fun setFilterRow(
        label: String = "Unseen",
        initial: TriState = TriState.DISABLED,
        fontScale: Float = 1f,
        fontScaleState: MutableState<Float>? = null,
        onSelect: ((TriState) -> Unit)? = {},
    ) {
        composeRule.setContent {
            TachiyomiPreviewTheme {
                val scale = fontScaleState?.value ?: fontScale
                CompositionLocalProvider(
                    LocalDensity provides Density(LocalDensity.current.density, scale),
                ) {
                    var state by remember { mutableStateOf(initial) }
                    FilterRow3(
                        label = label,
                        icon = Icons.Outlined.Visibility,
                        state = state,
                        onSelect = onSelect?.let { handler ->
                            { newState ->
                                state = newState
                                handler(newState)
                            }
                        },
                    )
                }
            }
        }
        composeRule.waitForIdle()
    }

    private data class TestBounds(val left: Dp, val top: Dp, val right: Dp, val bottom: Dp) {
        val width: Dp get() = right - left
        val height: Dp get() = bottom - top
    }

    private fun boundsDp(matcher: SemanticsMatcher): TestBounds {
        val bounds = composeRule.onNode(matcher).fetchSemanticsNode().boundsInRoot
        return with(composeRule.density) {
            TestBounds(bounds.left.toDp(), bounds.top.toDp(), bounds.right.toDp(), bounds.bottom.toDp())
        }
    }

    private fun wordBoundsDp(row: String, wordText: String): TestBounds {
        val bounds = word(row, wordText).fetchSemanticsNode().boundsInRoot
        return with(composeRule.density) {
            TestBounds(bounds.left.toDp(), bounds.top.toDp(), bounds.right.toDp(), bounds.bottom.toDp())
        }
    }

    private fun groupBoundsDp(row: String): TestBounds = boundsDp(hasContentDescription(row))

    private fun hasRadioRole() = SemanticsMatcher("hasRadioRole") { node ->
        node.config.contains(SemanticsProperties.Role) &&
            node.config[SemanticsProperties.Role] == Role.RadioButton
    }

    @Test
    @Config(qualifiers = "w411dp-h891dp")
    fun `filterRowPassesEachPickedStateOnce`() {
        val changes = mutableListOf<TriState>()
        setFilterRow(onSelect = { changes += it })

        word("Unseen", "Hide").performClick()
        word("Unseen", "Only").performClick()
        word("Unseen", "Any").performClick()
        word("Unseen", "Any").performClick()

        assertEquals(
            listOf(TriState.ENABLED_NOT, TriState.ENABLED_IS, TriState.DISABLED),
            changes,
        )
    }

    @Test
    @Config(qualifiers = "w411dp-h891dp")
    fun `filterRowIsOneNamedGroupWithThreeSingleChoiceOptions`() {
        setFilterRow(initial = TriState.ENABLED_IS)

        composeRule.onNode(hasContentDescription("Unseen")).assertExists()
        word("Unseen", "Only").assertIsSelected()
        word("Unseen", "Any").assertIsNotSelected()
        word("Unseen", "Hide").assertIsNotSelected()

        val radios = composeRule.onAllNodes(
            hasRadioRole() and hasAnyAncestor(hasContentDescription("Unseen")),
        ).fetchSemanticsNodes().size
        assertEquals(3, radios)
    }

    @Test
    @Config(qualifiers = "w411dp-h891dp")
    fun `lockedFilterRowKeepsOnlySelectedAndDisablesEveryOption`() {
        setFilterRow(initial = TriState.ENABLED_IS, onSelect = null)

        word("Unseen", "Only").assertIsSelected().assertIsNotEnabled()
        word("Unseen", "Any").assertIsNotSelected().assertIsNotEnabled()
        word("Unseen", "Hide").assertIsNotSelected().assertIsNotEnabled()
    }

    @Test
    @Config(qualifiers = "w411dp-h891dp")
    fun `filterSwitchSitsBesideTheNameBelowLargeText`() {
        val scaleState = mutableStateOf(1f)
        setFilterRow(fontScaleState = scaleState)
        for (scale in listOf(1f, 1.2f)) {
            scaleState.value = scale
            composeRule.waitForIdle()
            val group = groupBoundsDp("Unseen")
            for (wordText in listOf("Any", "Only", "Hide")) {
                val bounds = wordBoundsDp("Unseen", wordText)
                assertTrue(
                    "scale $scale word $wordText is ${bounds.width} x ${bounds.height}",
                    bounds.width >= 48.dp && bounds.height >= 48.dp,
                )
                val topOffset = bounds.top - group.top
                assertTrue(
                    "scale $scale word $wordText top offset $topOffset is not in the first row",
                    topOffset >= 0.dp && topOffset < 48.dp,
                )
            }
        }
    }

    @Test
    @Config(qualifiers = "w411dp-h891dp")
    fun `filterSwitchMovesBelowTheNameFromLargeText`() {
        val scaleState = mutableStateOf(1.3f)
        setFilterRow(fontScaleState = scaleState)
        for (scale in listOf(1.3f, 2f)) {
            scaleState.value = scale
            composeRule.waitForIdle()
            assertSwitchBelowName(scale.toString())
        }
    }

    @Test
    @Config(qualifiers = "w300dp-h891dp")
    fun `filterSwitchMovesBelowANarrowName`() {
        setFilterRow(fontScale = 1f)
        assertSwitchBelowName("narrow")
    }

    private fun assertSwitchBelowName(label: String) {
        val group = groupBoundsDp("Unseen")
        val allBounds = listOf("Any", "Only", "Hide").map { wordBoundsDp("Unseen", it) }
        allBounds.forEachIndexed { index, bounds ->
            assertTrue(
                "$label word $index is ${bounds.width} x ${bounds.height}",
                bounds.width >= 48.dp && bounds.height >= 48.dp,
            )
            val topOffset = bounds.top - group.top
            assertTrue(
                "$label word $index top offset $topOffset is not below the name",
                topOffset >= 24.dp,
            )
        }
        val firstLeft = allBounds.first().left - group.left - 24.dp
        assertTrue(
            "$label first word left from content start $firstLeft is not 40dp",
            kotlin.math.abs(firstLeft.value - 40f) <= 1f,
        )
    }

    @Test
    @Config(qualifiers = "w411dp-h891dp")
    fun `singleChoiceChipsAreRadioButtonsAndIgnoreTheActiveChip`() {
        val selections = mutableListOf<Int>()
        composeRule.setContent {
            TachiyomiPreviewTheme {
                var selectedIndex by remember { mutableStateOf(1) }
                SingleChoiceChips(
                    label = "Sort by",
                    options = persistentListOf("Source order", "Episode number", "Name"),
                    selectedIndex = selectedIndex,
                    onSelect = {
                        selectedIndex = it
                        selections += it
                    },
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithText("Episode number").assertIsSelected()
        composeRule.onNodeWithText("Source order").assertIsNotSelected()
        val radios = composeRule.onAllNodes(
            hasRadioRole() and hasAnyAncestor(hasContentDescription("Sort by")),
        ).fetchSemanticsNodes().size
        assertEquals(3, radios)

        composeRule.onNodeWithText("Episode number").performClick()
        composeRule.waitForIdle()
        assertEquals(emptyList<Int>(), selections)

        composeRule.onNodeWithText("Name").performClick()
        composeRule.waitForIdle()
        assertEquals(listOf(2), selections)
    }

    @Test
    @Config(qualifiers = "w411dp-h891dp")
    fun `connectedPairIgnoresTheSelectedHalf`() {
        val selections = mutableListOf<Boolean>()
        composeRule.setContent {
            TachiyomiPreviewTheme {
                var firstSelected by remember { mutableStateOf(true) }
                ConnectedPair(
                    label = "Order",
                    first = "First to last",
                    second = "Last to first",
                    firstSelected = firstSelected,
                    onSelect = {
                        firstSelected = it
                        selections += it
                    },
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithText("First to last").assertIsSelected()
        composeRule.onNodeWithText("Last to first").assertIsNotSelected()

        composeRule.onNodeWithText("First to last").performClick()
        composeRule.waitForIdle()
        assertEquals(emptyList<Boolean>(), selections)

        composeRule.onNodeWithText("Last to first").performClick()
        composeRule.waitForIdle()
        assertEquals(listOf(false), selections)
    }

    @Test
    fun `coverSheetBlendsTheTwoSheetSurfaces`() {
        val app = TachiyomiColorScheme.getColorScheme(isDark = false, isAmoled = false)
        val cover = TachiyomiColorScheme.getColorScheme(isDark = true, isAmoled = false)

        val merged = entrySheetScheme(app, cover, isDark = false)

        assertEquals(
            CoverThemeColorUtils.blend(app.surfaceContainer, cover.primary, 0.08f),
            merged.surfaceContainer,
        )
        assertEquals(
            CoverThemeColorUtils.blend(app.surfaceContainerHigh, cover.primary, 0.08f),
            merged.surfaceContainerHigh,
        )
        assertEquals(app.surfaceContainerHighest, merged.surfaceContainerHighest)
        assertEquals(app.outlineVariant, merged.outlineVariant)
    }

    @Test
    fun `coverSheetKeepsAReadableCoverPrimary`() {
        val app = lightColorScheme(
            surfaceContainer = Color.White,
            surfaceContainerHigh = Color.White,
            primary = Color.Red,
            onPrimary = Color.White,
        )
        val cover = lightColorScheme(primary = Color.Black, onPrimary = Color.White)

        val merged = entrySheetScheme(app, cover, isDark = false)

        assertEquals(Color.Black, merged.primary)
        assertEquals(Color.White, merged.onPrimary)
    }

    @Test
    fun `coverSheetFallsBackToTheAppPrimary`() {
        val app = lightColorScheme(
            surfaceContainer = Color.White,
            surfaceContainerHigh = Color.White,
            primary = Color.Black,
            onPrimary = Color.White,
        )
        val cover = lightColorScheme(primary = Color.White, onPrimary = Color.Black)

        val merged = entrySheetScheme(app, cover, isDark = false)

        assertEquals(app.primary, merged.primary)
        assertEquals(app.onPrimary, merged.onPrimary)
    }

    @Test
    fun `coverSheetAdjustsThePrimaryWhenTheAppPrimaryFailsToo`() {
        val app = lightColorScheme(
            surfaceContainer = Color.White,
            surfaceContainerHigh = Color.White,
            primary = Color.White,
            onPrimary = Color.Black,
        )
        val cover = lightColorScheme(primary = Color.White, onPrimary = Color.Black)

        val merged = entrySheetScheme(app, cover, isDark = false)

        val tinted = CoverThemeColorUtils.blend(app.surfaceContainer, cover.primary, 0.08f)
        assertEquals(CoverThemeColorUtils.ensureReadable(app.primary, tinted), merged.primary)
        assertEquals(CoverThemeColorUtils.bestOnColor(merged.primary), merged.onPrimary)
    }

    @Test
    fun `coverSheetTextStaysReadable`() {
        val bases = listOf(TachiyomiColorScheme, NordColorScheme, DoomColorScheme, MatrixColorScheme)
        for (base in bases) {
            for ((isDark, isAmoled) in listOf(false to false, true to false, true to true)) {
                val app = base.getColorScheme(isDark = isDark, isAmoled = isAmoled)
                val cover = CoverThemeColorUtils.buildTokens(
                    seed = app.surfaceContainer,
                    isDark = isDark,
                ).applyTo(app)
                val merged = entrySheetScheme(app, cover, isDark)
                val track = filterTrack(merged.surfaceContainer, merged, isDark).color
                val pairs = listOf(
                    Triple("primary on sheet", merged.primary, merged.surfaceContainer),
                    Triple("primary on tab row", merged.primary, merged.surfaceContainerHigh),
                    Triple("onSurface on sheet", merged.onSurface, merged.surfaceContainer),
                    Triple("onSurface on unselected half", merged.onSurface, merged.surfaceContainerHighest),
                    Triple("onSurfaceVariant on sheet", merged.onSurfaceVariant, merged.surfaceContainer),
                    Triple("onSurfaceVariant on tab row", merged.onSurfaceVariant, merged.surfaceContainerHigh),
                    Triple("onSurfaceVariant on track", merged.onSurfaceVariant, track),
                    Triple("text on selected half", merged.onSecondaryContainer, merged.secondaryContainer),
                )
                for ((name, text, background) in pairs) {
                    val ratio = contrastRatio(background, text.compositeOver(background))
                    assertTrue(
                        "${base::class.simpleName} dark=$isDark amoled=$isAmoled $name is $ratio",
                        ratio >= 4.5,
                    )
                }
            }
        }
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
