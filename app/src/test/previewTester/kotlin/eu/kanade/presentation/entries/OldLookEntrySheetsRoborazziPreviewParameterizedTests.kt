package eu.kanade.presentation.entries

import android.app.Application
import androidx.compose.material3.LocalRippleConfiguration
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import com.github.takahirom.roborazzi.captureRoboImage
import eu.kanade.domain.base.BasePreferences
import eu.kanade.presentation.entries.anime.EpisodeSettingsDialog
import eu.kanade.presentation.entries.anime.SeasonSettingsDialog
import eu.kanade.presentation.entries.manga.ChapterSettingsDialog
import eu.kanade.presentation.theme.TachiyomiPreviewTheme
import eu.kanade.tachiyomi.di.AppGraph
import eu.kanade.tachiyomi.di.AppGraphHolder
import eu.kanade.tachiyomi.ui.updates.InMemoryPreferenceStore
import io.mockk.every
import io.mockk.mockk
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import tachiyomi.core.common.i18n.stringResource
import tachiyomi.domain.entries.anime.model.Anime
import tachiyomi.domain.entries.manga.model.Manga
import tachiyomi.i18n.MR

@RunWith(RobolectricTestRunner::class)
@Config(
    application = Application::class,
    sdk = [34],
    qualifiers = "w411dp-h891dp-420dpi",
)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class OldLookEntrySheetsRoborazziPreviewParameterizedTests {

    @get:Rule
    val composeRule = createComposeRule()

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

    // Ripples run on the platform clock, so waitForIdle does not wait for them.
    private fun setSheet(content: @Composable () -> Unit) {
        composeRule.setContent {
            TachiyomiPreviewTheme {
                CompositionLocalProvider(LocalRippleConfiguration provides null, content = content)
            }
        }
        composeRule.waitForIdle()
    }

    private fun setEpisodeSheetOldLook() {
        setSheet {
            EpisodeSettingsDialog(
                onDismissRequest = {},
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
                newUi = false,
            )
        }
    }

    private fun setSeasonSheetOldLook() {
        setSheet {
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
                onSetAsDefault = {},
                newUi = false,
            )
        }
    }

    private fun setChapterSheetOldLook() {
        setSheet {
            ChapterSettingsDialog(
                onDismissRequest = {},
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
                newUi = false,
            )
        }
    }

    private fun captureTabs(sheet: String, mode: String) {
        composeRule.waitForIdle()
        composeRule.onNode(isDialog()).captureRoboImage(
            "src/test/screenshots/OldLookEntrySheets.$sheet.Filter.$mode.png",
        )

        composeRule.onNodeWithText(context.stringResource(MR.strings.action_sort)).performClick()
        composeRule.waitForIdle()
        composeRule.onNode(isDialog()).captureRoboImage(
            "src/test/screenshots/OldLookEntrySheets.$sheet.Sort.$mode.png",
        )

        composeRule.onNodeWithText(context.stringResource(MR.strings.action_display)).performClick()
        composeRule.waitForIdle()
        composeRule.onNode(isDialog()).captureRoboImage(
            "src/test/screenshots/OldLookEntrySheets.$sheet.Display.$mode.png",
        )
    }

    @Test
    fun episodeLight() {
        setEpisodeSheetOldLook()
        captureTabs("Episode", "Light")
    }

    @Test
    @Config(application = Application::class, sdk = [34], qualifiers = "+night")
    fun episodeDark() {
        setEpisodeSheetOldLook()
        captureTabs("Episode", "Dark")
    }

    @Test
    fun seasonLight() {
        setSeasonSheetOldLook()
        captureTabs("Season", "Light")
    }

    @Test
    @Config(application = Application::class, sdk = [34], qualifiers = "+night")
    fun seasonDark() {
        setSeasonSheetOldLook()
        captureTabs("Season", "Dark")
    }

    @Test
    fun chapterLight() {
        setChapterSheetOldLook()
        captureTabs("Chapter", "Light")
    }

    @Test
    @Config(application = Application::class, sdk = [34], qualifiers = "+night")
    fun chapterDark() {
        setChapterSheetOldLook()
        captureTabs("Chapter", "Dark")
    }
}
