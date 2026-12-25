package eu.kanade.presentation.library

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
import eu.kanade.presentation.library.anime.AnimeLibrarySettingsDialog
import eu.kanade.presentation.library.manga.MangaLibrarySettingsDialog
import eu.kanade.presentation.theme.TachiyomiPreviewTheme
import eu.kanade.tachiyomi.data.track.BaseTracker
import eu.kanade.tachiyomi.data.track.TrackerManager
import eu.kanade.tachiyomi.di.AppGraph
import eu.kanade.tachiyomi.di.AppGraphHolder
import eu.kanade.tachiyomi.ui.library.anime.AnimeLibrarySettingsScreenModel
import eu.kanade.tachiyomi.ui.library.manga.MangaLibrarySettingsScreenModel
import eu.kanade.tachiyomi.ui.updates.InMemoryPreferenceStore
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.flow.flowOf
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import tachiyomi.core.common.i18n.stringResource
import tachiyomi.domain.library.model.LibraryDisplayMode
import tachiyomi.domain.library.service.LibraryPreferences
import tachiyomi.i18n.MR

@RunWith(RobolectricTestRunner::class)
@Config(
    application = Application::class,
    sdk = [34],
    qualifiers = "w411dp-h891dp-420dpi",
)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class OldLookLibrarySheetsRoborazziPreviewParameterizedTests {

    @get:Rule
    val composeRule = createComposeRule()

    private val context get() = ApplicationProvider.getApplicationContext<Application>()

    private val store = InMemoryPreferenceStore()
    private val libraryPreferences = LibraryPreferences(store)

    private var previousGraph: AppGraph? = null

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

    private fun trackerManager(): TrackerManager {
        val tracker = mockk<BaseTracker> {
            every { id } returns 1L
            every { name } returns "Tracker"
        }
        return mockk {
            every { loggedInTrackersFlow() } returns flowOf(listOf(tracker))
            every { loggedInTrackers() } returns listOf(tracker)
        }
    }

    private fun setMangaSheetOldLook() {
        val screenModel = MangaLibrarySettingsScreenModel(
            preferences = BasePreferences(context, store),
            libraryPreferences = libraryPreferences,
            setMangaDisplayMode = mockk(relaxed = true),
            setSortModeForCategory = mockk(relaxed = true),
            trackerManager = trackerManager(),
        )
        setSheet {
            MangaLibrarySettingsDialog(
                onDismissRequest = {},
                screenModel = screenModel,
                category = null,
                shownDisplayMode = LibraryDisplayMode.ComfortableGrid,
                initialPage = 0,
                newUi = false,
            )
        }
    }

    private fun setAnimeSheetOldLook() {
        val screenModel = AnimeLibrarySettingsScreenModel(
            preferences = BasePreferences(context, store),
            libraryPreferences = libraryPreferences,
            setAnimeDisplayMode = mockk(relaxed = true),
            setSortModeForCategory = mockk(relaxed = true),
            trackerManager = trackerManager(),
        )
        setSheet {
            AnimeLibrarySettingsDialog(
                onDismissRequest = {},
                screenModel = screenModel,
                category = null,
                shownDisplayMode = LibraryDisplayMode.ComfortableGrid,
                initialPage = 0,
                newUi = false,
            )
        }
    }

    private fun captureTabs(sheet: String, mode: String) {
        composeRule.waitForIdle()
        composeRule.onNode(isDialog()).captureRoboImage(
            "src/test/screenshots/OldLookLibrarySheets.$sheet.Filter.$mode.png",
        )

        composeRule.onNodeWithText(context.stringResource(MR.strings.action_sort)).performClick()
        composeRule.waitForIdle()
        composeRule.onNode(isDialog()).captureRoboImage(
            "src/test/screenshots/OldLookLibrarySheets.$sheet.Sort.$mode.png",
        )

        composeRule.onNodeWithText(context.stringResource(MR.strings.action_display)).performClick()
        composeRule.waitForIdle()
        composeRule.onNode(isDialog()).captureRoboImage(
            "src/test/screenshots/OldLookLibrarySheets.$sheet.Display.$mode.png",
        )
    }

    @Test
    fun mangaLight() {
        setMangaSheetOldLook()
        captureTabs("Manga", "Light")
    }

    @Test
    @Config(application = Application::class, sdk = [34], qualifiers = "+night")
    fun mangaDark() {
        setMangaSheetOldLook()
        captureTabs("Manga", "Dark")
    }

    @Test
    fun animeLight() {
        setAnimeSheetOldLook()
        captureTabs("Anime", "Light")
    }

    @Test
    @Config(application = Application::class, sdk = [34], qualifiers = "+night")
    fun animeDark() {
        setAnimeSheetOldLook()
        captureTabs("Anime", "Dark")
    }
}
