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
import eu.kanade.presentation.entries.manga.MangaScreen
import eu.kanade.presentation.theme.TachiyomiPreviewTheme
import eu.kanade.tachiyomi.data.download.anime.model.AnimeDownload
import eu.kanade.tachiyomi.data.download.manga.model.MangaDownload
import eu.kanade.tachiyomi.di.AppGraph
import eu.kanade.tachiyomi.di.AppGraphHolder
import eu.kanade.tachiyomi.ui.entries.anime.AnimeScreenModel
import eu.kanade.tachiyomi.ui.entries.anime.EpisodeList
import eu.kanade.tachiyomi.ui.entries.common.EntryNumberRange
import eu.kanade.tachiyomi.ui.entries.manga.ChapterList
import eu.kanade.tachiyomi.ui.entries.manga.MangaScreenModel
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
import tachiyomi.domain.entries.manga.model.Manga
import tachiyomi.domain.items.chapter.model.Chapter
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
    private val mangaAllSelectedCalls = mutableListOf<Boolean>()

    private lateinit var animeState: MutableState<AnimeScreenModel.State.Success>
    private lateinit var mangaState: MutableState<MangaScreenModel.State.Success>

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
        mangaState = mutableStateOf(
            MangaScreenModel.State.Success(
                manga = Manga.create().copy(id = 1L, title = "Fixture Manga"),
                source = mockk(relaxed = true),
                isFromSource = false,
                chapters = (1L..3L).map(::chapter),
                availableScanlators = emptySet(),
                excludedScanlators = emptySet(),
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

    private fun chapter(id: Long) = ChapterList.Item(
        chapter = Chapter.create().copy(id = id, mangaId = 1L, name = "Chapter $id", chapterNumber = id.toDouble()),
        downloadState = MangaDownload.State.NOT_DOWNLOADED,
        downloadProgress = 0,
    )

    private fun continueButton() =
        composeRule.onNode(hasText("Start") or hasText("Resume", substring = true), useUnmergedTree = true)

    private fun setAnimeScreen(isTabletUi: Boolean) {
        setScreen { AnimeHost(isTabletUi) }
    }

    private fun setMangaScreen(isTabletUi: Boolean) {
        setScreen { MangaHost(isTabletUi) }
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

    private fun selectAnEpisodeThatTheRangeHides() {
        continueButton().assertExists()
        val state = animeState.value
        animeState.value = state.copy(
            episodes = state.episodes.map { it.copy(selected = it.id == 3L) },
            episodeRange = EntryNumberRange(1, 2),
        )
        assertEquals(2, animeState.value.processedEpisodes.size)
        composeRule.waitForIdle()
    }

    private fun selectAChapterThatTheRangeHides() {
        continueButton().assertExists()
        val state = mangaState.value
        mangaState.value = state.copy(
            chapters = state.chapters.map { it.copy(selected = it.id == 3L) },
            chapterRange = EntryNumberRange(1, 2),
        )
        assertEquals(2, mangaState.value.processedChapters.size)
        composeRule.waitForIdle()
    }

    private fun selectFirstChapter() {
        continueButton().assertExists()
        val state = mangaState.value
        mangaState.value = state.copy(
            chapters = state.chapters.mapIndexed { index, item -> item.copy(selected = index == 0) },
        )
        composeRule.waitForIdle()
    }

    private fun showOnlySeenEpisodesByRange() {
        val state = animeState.value
        val episodes = (1L..4L).map { id ->
            episode(id, "Episode $id").let { it.copy(episode = it.episode.copy(seen = id < 4L)) }
        }
        animeState.value = state.copy(episodes = episodes, episodeRange = EntryNumberRange(1, 3))
        assertEquals(3, animeState.value.processedEpisodes.size)
    }

    private fun showOnlyReadChaptersByRange() {
        val state = mangaState.value
        val chapters = (1L..4L).map { id ->
            chapter(id).let { it.copy(chapter = it.chapter.copy(read = id < 4L)) }
        }
        mangaState.value = state.copy(chapters = chapters, chapterRange = EntryNumberRange(1, 3))
        assertEquals(3, mangaState.value.processedChapters.size)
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
        pressBack()
        assertEquals("A second Back did not leave the screen", 1, navigateUpCalls)
    }

    @Test
    fun tabletAnimeBackClearsTheSelection() {
        setAnimeScreen(isTabletUi = true)
        selectFirstEpisode()
        pressBack()
        assertEquals("Back left the screen", 0, navigateUpCalls)
        assertEquals(listOf(false), allSelectedCalls)
        pressBack()
        assertEquals("A second Back did not leave the screen", 1, navigateUpCalls)
    }

    @Test
    fun phoneAnimeContinueHidesWhenTheRangeHidesTheSelection() {
        setAnimeScreen(isTabletUi = false)
        selectAnEpisodeThatTheRangeHides()
        continueButton().assertDoesNotExist()
    }

    @Test
    fun tabletAnimeContinueHidesWhenTheRangeHidesTheSelection() {
        setAnimeScreen(isTabletUi = true)
        selectAnEpisodeThatTheRangeHides()
        continueButton().assertDoesNotExist()
    }

    @Test
    fun phoneAnimeBackClearsASelectionThatTheRangeHides() {
        setAnimeScreen(isTabletUi = false)
        selectAnEpisodeThatTheRangeHides()
        pressBack()
        assertEquals("Back left the screen", 0, navigateUpCalls)
        assertEquals(listOf(false), allSelectedCalls)
        pressBack()
        assertEquals("A second Back did not leave the screen", 1, navigateUpCalls)
    }

    @Test
    fun tabletAnimeBackClearsASelectionThatTheRangeHides() {
        setAnimeScreen(isTabletUi = true)
        selectAnEpisodeThatTheRangeHides()
        pressBack()
        assertEquals("Back left the screen", 0, navigateUpCalls)
        assertEquals(listOf(false), allSelectedCalls)
        pressBack()
        assertEquals("A second Back did not leave the screen", 1, navigateUpCalls)
    }

    @Test
    fun phoneAnimeContinueStaysWithARangeOfSeenItems() {
        showOnlySeenEpisodesByRange()
        setAnimeScreen(isTabletUi = false)
        continueButton().assertExists()
    }

    @Test
    fun tabletAnimeContinueStaysWithARangeOfSeenItems() {
        showOnlySeenEpisodesByRange()
        setAnimeScreen(isTabletUi = true)
        continueButton().assertExists()
    }

    @Test
    fun phoneMangaContinueStaysWithARangeOfReadItems() {
        showOnlyReadChaptersByRange()
        setMangaScreen(isTabletUi = false)
        continueButton().assertExists()
    }

    @Test
    fun tabletMangaContinueStaysWithARangeOfReadItems() {
        showOnlyReadChaptersByRange()
        setMangaScreen(isTabletUi = true)
        continueButton().assertExists()
    }

    @Test
    fun phoneMangaContinueHidesDuringSelection() {
        setMangaScreen(isTabletUi = false)
        selectFirstChapter()
        continueButton().assertDoesNotExist()
    }

    @Test
    fun tabletMangaContinueHidesDuringSelection() {
        setMangaScreen(isTabletUi = true)
        selectFirstChapter()
        continueButton().assertDoesNotExist()
    }

    @Test
    fun phoneMangaContinueHidesWhenTheRangeHidesTheSelection() {
        setMangaScreen(isTabletUi = false)
        selectAChapterThatTheRangeHides()
        continueButton().assertDoesNotExist()
    }

    @Test
    fun tabletMangaContinueHidesWhenTheRangeHidesTheSelection() {
        setMangaScreen(isTabletUi = true)
        selectAChapterThatTheRangeHides()
        continueButton().assertDoesNotExist()
    }

    @Test
    fun phoneMangaBackClearsASelectionThatTheRangeHides() {
        setMangaScreen(isTabletUi = false)
        selectAChapterThatTheRangeHides()
        pressBack()
        assertEquals("Back left the screen", 0, navigateUpCalls)
        assertEquals(listOf(false), mangaAllSelectedCalls)
        pressBack()
        assertEquals("A second Back did not leave the screen", 1, navigateUpCalls)
    }

    @Test
    fun tabletMangaBackClearsASelectionThatTheRangeHides() {
        setMangaScreen(isTabletUi = true)
        selectAChapterThatTheRangeHides()
        pressBack()
        assertEquals("Back left the screen", 0, navigateUpCalls)
        assertEquals(listOf(false), mangaAllSelectedCalls)
        pressBack()
        assertEquals("A second Back did not leave the screen", 1, navigateUpCalls)
    }

    @Composable
    private fun MangaHost(isTabletUi: Boolean) {
        MangaScreen(
            state = mangaState.value,
            snackbarHostState = SnackbarHostState(),
            nextUpdate = null,
            isTabletUi = isTabletUi,
            chapterSwipeStartAction = LibraryPreferences.ChapterSwipeAction.Disabled,
            chapterSwipeEndAction = LibraryPreferences.ChapterSwipeAction.Disabled,
            navigateUp = { navigateUpCalls++ },
            onChapterClicked = { _, _ -> },
            onDownloadChapter = null,
            onAddToLibraryClicked = {},
            onWebViewClicked = null,
            onWebViewLongClicked = null,
            onTrackingClicked = {},
            onTagSearch = {},
            onFilterButtonClicked = {},
            onRefresh = {},
            onContinueReading = {},
            onSearch = { _, _ -> },
            onCoverClicked = {},
            onShareClicked = null,
            onDownloadActionClicked = null,
            onEditCategoryClicked = null,
            onEditFetchIntervalClicked = null,
            onMigrateClicked = null,
            onMultiBookmarkClicked = { _, _ -> },
            onMultiMarkAsReadClicked = { _, _ -> },
            onMarkPreviousAsReadClicked = {},
            onMultiDeleteClicked = {},
            onChapterSwipe = { _, _ -> },
            onTranslationChapter = null,
            onChapterSelected = { _, _, _, _ -> },
            onAllChapterSelected = { selected ->
                mangaAllSelectedCalls += selected
                if (!selected) {
                    val state = mangaState.value
                    mangaState.value = state.copy(
                        chapters = state.chapters.map { it.copy(selected = false) },
                    )
                }
            },
            onInvertSelection = {},
        )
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
            onAllEpisodeSelected = { selected ->
                allSelectedCalls += selected
                if (!selected) {
                    val state = animeState.value
                    animeState.value = state.copy(
                        episodes = state.episodes.map { it.copy(selected = false) },
                    )
                }
            },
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
