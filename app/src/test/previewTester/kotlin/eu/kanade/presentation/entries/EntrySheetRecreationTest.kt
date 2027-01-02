package eu.kanade.presentation.entries

import android.app.Application
import android.os.SystemClock
import android.view.KeyEvent
import androidx.activity.ComponentActivity
import androidx.activity.ComponentDialog
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import eu.kanade.presentation.entries.manga.components.ScanlatorPage
import eu.kanade.presentation.theme.TachiyomiPreviewTheme
import eu.kanade.tachiyomi.data.download.anime.model.AnimeDownload
import eu.kanade.tachiyomi.di.AppGraph
import eu.kanade.tachiyomi.di.AppGraphHolder
import eu.kanade.tachiyomi.ui.entries.anime.EpisodeList
import eu.kanade.tachiyomi.ui.entries.common.EntryNumberRange
import eu.kanade.tachiyomi.ui.library.all.AllSettingsPage
import eu.kanade.tachiyomi.ui.updates.InMemoryPreferenceStore
import io.mockk.every
import io.mockk.mockk
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowDialog
import tachiyomi.core.common.i18n.stringResource
import tachiyomi.core.common.preference.TriState
import tachiyomi.domain.entries.anime.model.Anime
import tachiyomi.domain.entries.manga.model.Manga
import tachiyomi.domain.items.episode.model.Episode
import tachiyomi.i18n.MR
import tachiyomi.i18n.aniyomi.AYMR

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [34], qualifiers = "w411dp-h891dp")
class EntrySheetRecreationTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private val context get() = ApplicationProvider.getApplicationContext<Application>()
    private var previousGraph: AppGraph? = null

    private val anime = Anime.create().copy(
        title = "Fixture Anime",
        episodeFlags = Anime.EPISODE_SHOW_UNSEEN or Anime.EPISODE_SHOW_NOT_DOWNLOADED,
        seasonFlags = Anime.SEASON_SHOW_UNSEEN or Anime.SEASON_SHOW_NOT_DOWNLOADED,
    )
    private val manga = Manga.create().copy(
        title = "Fixture Manga",
        chapterFlags = Manga.CHAPTER_SHOW_UNREAD or Manga.CHAPTER_SHOW_NOT_DOWNLOADED,
    )

    @Before
    fun setUp() {
        composeRule.activity.setTheme(eu.kanade.tachiyomi.R.style.Theme_Tachiyomi)
        previousGraph = AppGraphHolder.graphOrNull
        val prefs = eu.kanade.domain.base.BasePreferences(context, InMemoryPreferenceStore())
        val graph = mockk<AppGraph>(relaxed = true)
        every { graph.basePreferences } returns prefs
        every { graph.uiPreferences } returns eu.kanade.domain.ui.UiPreferences(InMemoryPreferenceStore())
        AppGraphHolder.graph = graph
    }

    @After
    fun tearDown() {
        AppGraphHolder.graphOrNull = previousGraph
    }

    private fun text(res: dev.icerock.moko.resources.StringResource) = context.stringResource(res)

    private fun episode(id: Long) = EpisodeList.Item(
        episode = Episode.create().copy(id = id, name = "Episode $id", episodeNumber = id.toDouble()),
        downloadState = AnimeDownload.State.NOT_DOWNLOADED,
        downloadProgress = 0,
    )

    @Composable
    private fun EpisodeDialog(
        episodes: List<EpisodeList.Item>,
        range: EntryNumberRange?,
        page: AllSettingsPage,
        onDismissRequest: () -> Unit = {},
    ) {
        eu.kanade.presentation.entries.anime.EpisodeSettingsDialog(
            onDismissRequest = onDismissRequest,
            anime = anime,
            onDownloadFilterChanged = {},
            onUnseenFilterChanged = {},
            onBookmarkedFilterChanged = {},
            onFillermarkedFilterChanged = {},
            onSortModeChanged = {},
            onDisplayModeChanged = {},
            onShowPreviewsEnabled = {},
            onShowSummariesEnabled = {},
            onSetAsDefault = {},
            episodes = episodes,
            visibleEpisodes = episodes,
            range = range,
            newUi = true,
            page = page,
        )
    }

    @Composable
    private fun ChapterDialog(
        scanlators: Set<String>,
        excluded: Set<String> = emptySet(),
        onDismissRequest: () -> Unit = {},
    ) {
        eu.kanade.presentation.entries.manga.ChapterSettingsDialog(
            onDismissRequest = onDismissRequest,
            manga = manga,
            onDownloadFilterChanged = {},
            onUnreadFilterChanged = {},
            onBookmarkedFilterChanged = {},
            scanlatorFilterActive = false,
            onScanlatorFilterClicked = {},
            onSortModeChanged = {},
            onDisplayModeChanged = {},
            onSetAsDefault = {},
            onResetToDefault = {},
            availableScanlators = scanlators,
            excludedScanlators = excluded,
            newUi = true,
            page = AllSettingsPage.FILTER,
        )
    }

    @Composable
    private fun SeasonDialog(onDismissRequest: () -> Unit) {
        eu.kanade.presentation.entries.anime.SeasonSettingsDialog(
            onDismissRequest = onDismissRequest,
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
            onSetAsDefault = {},
            newUi = true,
            page = AllSettingsPage.FILTER,
        )
    }

    private fun title(page: AllSettingsPage) = text(
        when (page) {
            AllSettingsPage.FILTER -> MR.strings.action_filter
            AllSettingsPage.SORT -> MR.strings.action_sort
            else -> AYMR.strings.library_sheet_display_options
        },
    )

    @Test
    fun `filter, sort and display sheets survive recreation with an empty list`() {
        var page by mutableStateOf(AllSettingsPage.FILTER)
        val restoration = StateRestorationTester(composeRule)
        restoration.setContent {
            TachiyomiPreviewTheme { EpisodeDialog(emptyList(), null, page) }
        }
        listOf(AllSettingsPage.FILTER, AllSettingsPage.SORT, AllSettingsPage.DISPLAY).forEach { current ->
            page = current
            composeRule.waitForIdle()
            restoration.emulateSavedInstanceStateRestore()
            composeRule.waitForIdle()
            composeRule.onNodeWithText(title(current)).assertExists()
        }
    }

    @Test
    fun `range page stays open after recreation`() {
        val restoration = StateRestorationTester(composeRule)
        val episodes = (1L..101L).map { episode(it) }
        restoration.setContent {
            TachiyomiPreviewTheme { EpisodeDialog(episodes, null, AllSettingsPage.FILTER) }
        }
        composeRule.onNodeWithContentDescription(text(AYMR.strings.episodes)).performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithContentDescription(text(AYMR.strings.entry_sheet_range_from_label)).assertExists()
        restoration.emulateSavedInstanceStateRestore()
        composeRule.waitForIdle()
        composeRule.onNodeWithContentDescription(text(AYMR.strings.entry_sheet_range_from_label)).assertExists()
    }

    @Test
    fun `range page stays open with an empty list that loads later`() {
        var episodes by mutableStateOf(emptyList<EpisodeList.Item>())
        val restoration = StateRestorationTester(composeRule)
        restoration.setContent {
            TachiyomiPreviewTheme {
                EpisodeDialog(episodes, EntryNumberRange.of(1, 5), AllSettingsPage.FILTER)
            }
        }
        composeRule.onNodeWithContentDescription(text(AYMR.strings.episodes)).performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithContentDescription(text(AYMR.strings.entry_sheet_range_from_label)).assertExists()
        restoration.emulateSavedInstanceStateRestore()
        composeRule.waitForIdle()
        composeRule.onNodeWithContentDescription(text(AYMR.strings.entry_sheet_range_from_label)).assertExists()
        episodes = (1L..101L).map { episode(it) }
        composeRule.waitForIdle()
        composeRule.onNodeWithContentDescription(text(AYMR.strings.entry_sheet_range_from_label)).assertExists()
        composeRule.onNodeWithText("1–100").assertExists()
    }

    @Test
    fun `scanlator page stays open after recreation`() {
        val restoration = StateRestorationTester(composeRule)
        restoration.setContent {
            TachiyomiPreviewTheme { ChapterDialog(setOf("Alpha", "Beta")) }
        }
        composeRule.onNodeWithText(text(MR.strings.scanlator)).performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Alpha").assertExists()
        restoration.emulateSavedInstanceStateRestore()
        composeRule.waitForIdle()
        composeRule.onNodeWithText(text(AYMR.strings.entry_sheet_show_all)).assertExists()
        composeRule.onNodeWithText("Alpha").assertExists()
    }

    @Test
    fun `scanlator page stays open with an empty list that loads later`() {
        var scanlators by mutableStateOf(emptySet<String>())
        val restoration = StateRestorationTester(composeRule)
        restoration.setContent {
            TachiyomiPreviewTheme { ChapterDialog(scanlators) }
        }
        composeRule.onNodeWithText(text(MR.strings.scanlator)).performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText(text(MR.strings.no_scanlators_found)).assertExists()
        restoration.emulateSavedInstanceStateRestore()
        composeRule.waitForIdle()
        composeRule.onNodeWithText(text(AYMR.strings.entry_sheet_show_all)).assertExists()
        scanlators = setOf("Alpha", "Beta")
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Alpha").assertExists()
        composeRule.onNodeWithText("Beta").assertExists()
        composeRule.onNodeWithText(text(MR.strings.no_scanlators_found)).assertDoesNotExist()
    }

    @Test
    fun `Escape and Back close each sheet`() {
        var show by mutableStateOf(true)
        var kind by mutableStateOf(0)
        composeRule.setContent {
            TachiyomiPreviewTheme {
                if (show) {
                    when (kind) {
                        0 -> EpisodeDialog(emptyList(), null, AllSettingsPage.FILTER) { show = false }
                        1 -> SeasonDialog(onDismissRequest = { show = false })
                        else -> ChapterDialog(emptySet(), onDismissRequest = { show = false })
                    }
                }
            }
        }
        waitSheet()
        pressEscape()
        assertFalse(show)
        show = true
        kind = 1
        waitSheet()
        pressEscape()
        assertFalse(show)
        show = true
        kind = 0
        waitSheet()
        pressBack()
        assertFalse(show)
        show = true
        kind = 1
        waitSheet()
        pressBack()
        assertFalse(show)
        show = true
        kind = 2
        waitSheet()
        pressBack()
        assertFalse(show)
    }

    @Test
    fun `Escape and Back close the inner page, then the sheet`() {
        val episodes = (1L..101L).map { episode(it) }
        var show by mutableStateOf(true)
        var page by mutableStateOf(AllSettingsPage.FILTER)
        composeRule.setContent {
            TachiyomiPreviewTheme {
                if (show) {
                    eu.kanade.presentation.entries.anime.EpisodeSettingsDialog(
                        onDismissRequest = { show = false },
                        anime = anime,
                        onDownloadFilterChanged = {},
                        onUnseenFilterChanged = {},
                        onBookmarkedFilterChanged = {},
                        onFillermarkedFilterChanged = {},
                        onSortModeChanged = {},
                        onDisplayModeChanged = {},
                        onShowPreviewsEnabled = {},
                        onShowSummariesEnabled = {},
                        onSetAsDefault = {},
                        episodes = episodes,
                        visibleEpisodes = episodes,
                        newUi = true,
                        page = page,
                    )
                }
            }
        }
        composeRule.onNodeWithContentDescription(text(AYMR.strings.episodes)).performClick()
        composeRule.waitForIdle()
        pressEscape()
        composeRule.onNodeWithContentDescription(text(AYMR.strings.entry_sheet_range_from_label)).assertDoesNotExist()
        composeRule.onNodeWithText(title(AllSettingsPage.FILTER)).assertExists()

        composeRule.onNodeWithContentDescription(text(AYMR.strings.episodes)).performClick()
        composeRule.waitForIdle()
        pressBack()
        composeRule.onNodeWithContentDescription(text(AYMR.strings.entry_sheet_range_from_label)).assertDoesNotExist()
        composeRule.onNodeWithText(title(AllSettingsPage.FILTER)).assertExists()
        pressBack()
        composeRule.waitForIdle()
        assertFalse(show)
    }

    @Test
    fun `held Escape closes one level only`() {
        val episodes = (1L..101L).map { episode(it) }
        var show by mutableStateOf(true)
        composeRule.setContent {
            TachiyomiPreviewTheme {
                if (show) {
                    eu.kanade.presentation.entries.anime.EpisodeSettingsDialog(
                        onDismissRequest = { show = false },
                        anime = anime,
                        onDownloadFilterChanged = {},
                        onUnseenFilterChanged = {},
                        onBookmarkedFilterChanged = {},
                        onFillermarkedFilterChanged = {},
                        onSortModeChanged = {},
                        onDisplayModeChanged = {},
                        onShowPreviewsEnabled = {},
                        onShowSummariesEnabled = {},
                        onSetAsDefault = {},
                        episodes = episodes,
                        visibleEpisodes = episodes,
                        newUi = true,
                        page = AllSettingsPage.FILTER,
                    )
                }
            }
        }
        composeRule.onNodeWithContentDescription(text(AYMR.strings.episodes)).performClick()
        composeRule.waitForIdle()
        pressEscape(held = true)
        composeRule.onNodeWithContentDescription(text(AYMR.strings.entry_sheet_range_from_label)).assertDoesNotExist()
        composeRule.onNodeWithText(title(AllSettingsPage.FILTER)).assertExists()
        assertTrue(show)
        pressEscape()
        composeRule.waitForIdle()
        assertFalse(show)
    }

    @Test
    fun `two quick scanlator taps report both names`() {
        val calls = mutableListOf<Pair<String, Boolean>>()
        composeRule.setContent {
            TachiyomiPreviewTheme {
                ScanlatorPage(
                    availableScanlators = setOf("Alpha", "Beta"),
                    excludedScanlators = emptySet(),
                    onBack = {},
                    onHiddenChanged = { name, hidden -> calls += name to hidden },
                    onShowAll = {},
                )
            }
        }
        composeRule.onNode(hasText("Alpha") and isToggleable()).performClick()
        composeRule.onNode(hasText("Beta") and isToggleable()).performClick()
        assertEquals(listOf("Alpha" to true, "Beta" to true), calls)
    }

    @Test
    fun `unknown saved scanlator stays until show all`() {
        var shownAll = 0
        composeRule.setContent {
            TachiyomiPreviewTheme {
                ScanlatorPage(
                    availableScanlators = setOf("Alpha", "Beta"),
                    excludedScanlators = setOf("Unknown"),
                    onBack = {},
                    onHiddenChanged = { _, _ -> },
                    onShowAll = { shownAll++ },
                )
            }
        }
        composeRule.onNodeWithText("Unknown").assertDoesNotExist()
        composeRule.onNodeWithText(text(AYMR.strings.entry_sheet_show_all)).performClick()
        assertEquals(1, shownAll)
    }

    private fun waitSheet() {
        composeRule.waitForIdle()
        composeRule.onNodeWithText(title(AllSettingsPage.FILTER), useUnmergedTree = true).assertExists()
    }

    private fun pressEscape(held: Boolean = false) {
        val dialog = ShadowDialog.getLatestDialog() as ComponentDialog
        composeRule.runOnIdle {
            val now = SystemClock.uptimeMillis()
            dialog.dispatchKeyEvent(KeyEvent(now, now, KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_ESCAPE, 0))
            if (held) {
                dialog.dispatchKeyEvent(KeyEvent(now, now + 50, KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_ESCAPE, 1))
            }
            dialog.dispatchKeyEvent(KeyEvent(now, now + 100, KeyEvent.ACTION_UP, KeyEvent.KEYCODE_ESCAPE, 0))
        }
        composeRule.waitForIdle()
    }

    private fun pressBack() {
        val dialog = ShadowDialog.getLatestDialog() as ComponentDialog
        composeRule.runOnIdle {
            val now = SystemClock.uptimeMillis()
            dialog.dispatchKeyEvent(KeyEvent(now, now, KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_BACK, 0))
            dialog.dispatchKeyEvent(KeyEvent(now, now + 50, KeyEvent.ACTION_UP, KeyEvent.KEYCODE_BACK, 0))
        }
        composeRule.waitForIdle()
    }
}
