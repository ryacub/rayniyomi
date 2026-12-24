package eu.kanade.presentation.entries

import android.app.Application
import androidx.activity.ComponentActivity
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.core.app.ApplicationProvider
import cafe.adriel.voyager.core.screen.Screen
import cafe.adriel.voyager.navigator.Navigator
import eu.kanade.domain.base.BasePreferences
import eu.kanade.domain.source.service.SourcePreferences
import eu.kanade.domain.ui.UiPreferences
import eu.kanade.presentation.entries.anime.AnimeScreen
import eu.kanade.presentation.theme.TachiyomiPreviewTheme
import eu.kanade.tachiyomi.data.download.anime.model.AnimeDownload
import eu.kanade.tachiyomi.di.AppGraph
import eu.kanade.tachiyomi.di.AppGraphHolder
import eu.kanade.tachiyomi.ui.entries.anime.AnimeScreenModel
import eu.kanade.tachiyomi.ui.entries.anime.EpisodeList
import eu.kanade.tachiyomi.ui.player.settings.PlayerPreferences
import eu.kanade.tachiyomi.ui.updates.InMemoryPreferenceStore
import io.mockk.every
import io.mockk.mockk
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import tachiyomi.domain.entries.anime.model.Anime
import tachiyomi.domain.items.episode.model.Episode
import tachiyomi.domain.library.service.LibraryPreferences

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [34], qualifiers = "w411dp-h891dp")
class ContinueButtonTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private var previousGraph: AppGraph? = null

    private var navigateUpCalls = 0
    private val allSelectedCalls = mutableListOf<Boolean>()

    private lateinit var animeState: MutableState<AnimeScreenModel.State.Success>

    @Before
    fun setUp() {
        previousGraph = AppGraphHolder.graphOrNull
        val store = InMemoryPreferenceStore()
        val context = ApplicationProvider.getApplicationContext<Application>()
        val basePreferences = BasePreferences(context, store)
        val uiPreferences = UiPreferences(store).apply { dynamicEntryCoverTheming().set(false) }
        val playerPreferences = PlayerPreferences(store)
        val sourcePreferences = SourcePreferences(store)
        AppGraphHolder.graph = mockk<AppGraph>(relaxed = true) {
            every { this@mockk.basePreferences } returns basePreferences
            every { this@mockk.uiPreferences } returns uiPreferences
            every { this@mockk.playerPreferences } returns playerPreferences
            every { this@mockk.sourcePreferences } returns sourcePreferences
        }
        animeState = mutableStateOf(
            AnimeScreenModel.State.Success(
                anime = Anime.create().copy(id = 1L, title = "Fixture Anime"),
                source = mockk(relaxed = true),
                isFromSource = false,
                episodes = listOf("One", "Two", "Three").mapIndexed { index, name -> episode(index + 1L, name) },
                seasons = emptyList(),
            ),
        )
    }

    @After
    fun tearDown() {
        AppGraphHolder.graphOrNull = previousGraph
    }

    private fun episode(id: Long, name: String) = EpisodeList.Item(
        episode = Episode.create().copy(id = id, animeId = 1L, name = name, episodeNumber = id.toDouble()),
        downloadState = AnimeDownload.State.NOT_DOWNLOADED,
        downloadProgress = 0,
    )

    private fun continueButton() =
        composeRule.onNode(hasText("Start") or hasText("Resume", substring = true), useUnmergedTree = true)

    private fun setAnimeScreen(isTabletUi: Boolean) {
        setScreen { AnimeHost(isTabletUi) }
    }

    private fun setScreen(content: @Composable () -> Unit) {
        composeRule.setContent {
            TachiyomiPreviewTheme {
                Navigator(HostScreen(content))
            }
        }
        composeRule.waitForIdle()
    }

    private fun selectFirstEpisode() {
        continueButton().assertExists()
        val state = animeState.value
        animeState.value = state.copy(
            episodes = state.episodes.mapIndexed { index, item -> item.copy(selected = index == 0) },
        )
        composeRule.waitForIdle()
    }

    private fun pressBack() {
        composeRule.runOnUiThread { composeRule.activity.onBackPressedDispatcher.onBackPressed() }
        composeRule.waitForIdle()
    }

    @Test
    fun phoneAnimeContinueHidesWhenAnEpisodeIsSelected() {
        setAnimeScreen(isTabletUi = false)
        selectFirstEpisode()
        continueButton().assertDoesNotExist()
    }

    @Test
    fun tabletAnimeContinueHidesWhenAnEpisodeIsSelected() {
        setAnimeScreen(isTabletUi = true)
        selectFirstEpisode()
        continueButton().assertDoesNotExist()
    }

    @Test
    fun phoneAnimeBackClearsTheSelection() {
        setAnimeScreen(isTabletUi = false)
        selectFirstEpisode()
        pressBack()
        assertEquals("Back left the screen", 0, navigateUpCalls)
        assertEquals(listOf(false), allSelectedCalls)
    }

    @Test
    fun tabletAnimeBackClearsTheSelection() {
        setAnimeScreen(isTabletUi = true)
        selectFirstEpisode()
        pressBack()
        assertEquals("Back left the screen", 0, navigateUpCalls)
        assertEquals(listOf(false), allSelectedCalls)
    }

    @Composable
    private fun AnimeHost(isTabletUi: Boolean) {
        AnimeScreen(
            state = animeState.value,
            relatedAnime = emptyList(),
            onRelatedClick = {},
            onRelatedLongClick = {},
            snackbarHostState = SnackbarHostState(),
            nextUpdate = null,
            isTabletUi = isTabletUi,
            episodeSwipeStartAction = LibraryPreferences.EpisodeSwipeAction.Disabled,
            episodeSwipeEndAction = LibraryPreferences.EpisodeSwipeAction.Disabled,
            showNextEpisodeAirTime = false,
            alwaysUseExternalPlayer = false,
            navigateUp = { navigateUpCalls++ },
            onEpisodeClicked = { _, _ -> },
            onDownloadEpisode = null,
            onAddToLibraryClicked = {},
            onWebViewClicked = null,
            onWebViewLongClicked = null,
            onTrackingClicked = null,
            onTagSearch = {},
            onFilterButtonClicked = {},
            onRefresh = {},
            onContinueWatching = {},
            onSearch = { _, _ -> },
            onCoverClicked = {},
            onShareClicked = null,
            onDownloadActionClicked = null,
            onEditCategoryClicked = null,
            onEditFetchIntervalClicked = null,
            onMigrateClicked = null,
            changeAnimeSkipIntro = null,
            onMultiBookmarkClicked = { _, _ -> },
            onMultiFillermarkClicked = { _, _ -> },
            onMultiMarkAsSeenClicked = { _, _ -> },
            onMarkPreviousAsSeenClicked = {},
            onMultiDeleteClicked = {},
            onEpisodeSwipe = { _, _ -> },
            onEpisodeSelected = { _, _, _, _ -> },
            onAllEpisodeSelected = { allSelectedCalls += it },
            onInvertSelection = {},
            onSeasonClicked = {},
            onContinueWatchingClicked = null,
        )
    }

    private class HostScreen(private val content: @Composable () -> Unit) : Screen {
        override val key = "host"

        @Composable
        override fun Content() = content()
    }
}
