package eu.kanade.presentation.entries

import android.app.Application
import android.view.View
import aniyomi.domain.anime.SeasonAnime
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import cafe.adriel.voyager.navigator.Navigator
import eu.kanade.domain.ui.UiPreferences
import eu.kanade.presentation.pixelBounds
import eu.kanade.presentation.toBitmap
import eu.kanade.tachiyomi.animesource.model.FetchType
import eu.kanade.tachiyomi.di.AppGraph
import eu.kanade.tachiyomi.di.AppGraphHolder
import eu.kanade.tachiyomi.ui.entries.anime.AnimeScreenModel
import eu.kanade.tachiyomi.ui.entries.anime.AnimeSeasonItem
import eu.kanade.tachiyomi.ui.entries.manga.MangaScreenModel
import io.mockk.mockk
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import tachiyomi.domain.entries.anime.model.Anime
import tachiyomi.domain.entries.manga.model.Manga
import tachiyomi.i18n.aniyomi.AYMR

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = Application::class, sdk = [34], qualifiers = "w390dp-h800dp-mdpi")
class EntryToolsRowScreenTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private var previousGraph: AppGraph? = null
    private lateinit var uiPreferences: UiPreferences
    private lateinit var view: View
    private var sortCalls = 0
    private var filterCalls = 0
    private var displayCalls = 0
    private var itemCalls = 0

    @Before
    fun setUp() {
        previousGraph = AppGraphHolder.graphOrNull
        uiPreferences = installEntryScreenGraph()
        uiPreferences.newUi().set(true)
        sortCalls = 0
        filterCalls = 0
        displayCalls = 0
        itemCalls = 0
    }

    @After
    fun tearDown() {
        AppGraphHolder.graphOrNull = previousGraph
    }

    @Test
    fun eachKindShowsBothButtonsAndNoFilterIcon() {
        val mode = mutableStateOf(0)
        val episodes = animeState()
        val manga = mangaState()
        val seasons = animeState(seasons = true)
        show {
            when (mode.value) {
                0 -> TestAnimeScreen(episodes.value, isTabletUi = false)
                1 -> TestMangaScreen(manga.value, isTabletUi = false)
                else -> TestAnimeScreen(seasons.value, isTabletUi = false)
            }
        }
        composeRule.onAllNodesWithContentDescription("Filter").assertCountEquals(1)
        composeRule.onNodeWithText("Filter").assertExists()
        composeRule.onNodeWithText("Sort: Number").assertExists()

        composeRule.runOnIdle { mode.value = 1 }
        composeRule.waitForIdle()
        composeRule.onAllNodesWithContentDescription("Filter").assertCountEquals(1)
        composeRule.onNodeWithText("Sort: Number").assertExists()

        composeRule.runOnIdle { mode.value = 2 }
        composeRule.waitForIdle()
        composeRule.onAllNodesWithContentDescription("Filter").assertCountEquals(1)
        composeRule.onNodeWithText("Sort: Number").assertExists()
    }

    @Test
    fun sortFilterAndDisplayCallbacksAreSeparate() {
        val state = animeState()
        show { TestAnimeScreen(state.value, isTabletUi = false, onSortButtonClicked = { sortCalls++ }, onFilterButtonClicked = { filterCalls++ }, onDisplayOptionsClicked = { displayCalls++ }) }
        composeRule.onNodeWithContentDescription("Sort: Number").performClick()
        composeRule.onNodeWithContentDescription("Filter").performClick()
        composeRule.runOnIdle {
            assertEquals(1, sortCalls)
            assertEquals(1, filterCalls)
            assertEquals(0, displayCalls)
        }
        composeRule.onNodeWithContentDescription("More options").performClick()
        composeRule.onNodeWithText("Display options").performClick()
        composeRule.runOnIdle { assertEquals(1, displayCalls) }
    }

    @Test
    fun rowPinsAtTheTitleBarAfterALongScroll() {
        val state = animeState(count = 1100)
        show { TestAnimeScreen(state.value, isTabletUi = false) }
        list().performScrollToIndex(100)
        composeRule.waitForIdle()
        val top = composeRule.onNodeWithContentDescription("Sort: Number").pixelBounds().top
        assertTrue("row top was $top", kotlin.math.abs(top - 64f) <= 1f)
        composeRule.onAllNodesWithContentDescription("Sort: Number").assertCountEquals(1)
    }

    @Test
    fun rowSoftEdgeShowsOnlyWhileAnItemIsUnderIt() {
        val state = animeState(count = 40)
        show { TestAnimeScreen(state.value, isTabletUi = false) }
        val before = shade(350, 72)
        assertTrue("before edge $before", before > 0.98f)
        list().performScrollToIndex(20)
        composeRule.waitForIdle()
        val after = shade(350, 72)
        assertTrue("after edge $after", after < 0.9f)
    }

    @Test
    fun titleBarFadeDoesNotDrawOverTheRow() {
        val state = animeState(count = 40)
        show { TestAnimeScreen(state.value, isTabletUi = false) }
        list().performScrollToIndex(20)
        composeRule.waitForIdle()
        val rowShade = shade(350, 72)
        assertEquals(0f, rowShade, 0.05f)
    }

    @Test
    fun screenThatStartsScrolledShowsThePinnedRow() {
        val state = animeState(count = 40)
        show {
            TestAnimeScreen(state.value, isTabletUi = false)
        }
        list().performScrollToIndex(20)
        composeRule.waitForIdle()
        composeRule.onNodeWithContentDescription("Sort: Number").assertExists()
    }

    @Test
    fun rowStaysWithNoMatchAndHasNoEdge() {
        val state = animeState(episodes = emptyList())
        show { TestAnimeScreen(state.value, isTabletUi = false) }
        composeRule.onNodeWithContentDescription("Sort: Number").assertExists()
        assertTrue("edge with no items", shade(350, 72) > 0.98f)
    }

    @Test
    fun selectionBlocksTapsAndKeepsRowBounds() {
        val state = animeState()
        show { TestAnimeScreen(state.value, isTabletUi = false, onSortButtonClicked = { sortCalls++ }) }
        val before = composeRule.onNodeWithContentDescription("Sort: Number").pixelBounds()
        composeRule.runOnIdle {
            state.value = state.value.copy(
                episodes = state.value.episodes.mapIndexed { index, item -> item.copy(selected = index == 0) },
            )
        }
        composeRule.waitForIdle()
        val after = composeRule.onNodeWithContentDescription("Sort: Number").pixelBounds()
        assertEquals(before, after)
        composeRule.onNodeWithContentDescription("Sort: Number").performTouchInput { click(center) }
        composeRule.runOnIdle { assertEquals(0, sortCalls) }
    }

    @Test
    @Config(qualifiers = "w840dp-h900dp-mdpi")
    fun rowIsInTheListPaneAt840dp() {
        val state = animeState()
        show { TestAnimeScreen(state.value, isTabletUi = true) }
        val bounds = composeRule.onNodeWithContentDescription("Sort: Number").pixelBounds()
        assertTrue("row left was ${bounds.left}", bounds.left > 400f)
    }

    @Test
    fun downloadedOnlyLockAloneCountsOne() {
        AppGraphHolder.graph.basePreferences.downloadedOnly().set(true)
        val state = animeState()
        show { TestAnimeScreen(state.value, isTabletUi = false) }
        composeRule.onNodeWithText("Filter · 1").assertExists()
    }

    @Test
    fun oldLookHasTheFilterIconAndNoRow() {
        uiPreferences.newUi().set(false)
        val state = animeState()
        show { TestAnimeScreen(state.value, isTabletUi = false) }
        composeRule.onAllNodesWithContentDescription("Filter").assertCountEquals(1)
        composeRule.onAllNodesWithText("Sort: Number").assertCountEquals(0)
    }

    @Test
    fun tappingSortAndFilterWhilePinnedCallsTheirCallbacks() {
        val state = mangaState(count = 1100)
        show { TestMangaScreen(state.value, isTabletUi = false, onSortButtonClicked = { sortCalls++ }, onFilterButtonClicked = { filterCalls++ }) }
        list().performScrollToIndex(100)
        composeRule.waitForIdle()
        composeRule.onNodeWithContentDescription("Sort: Number").performTouchInput { click(center) }
        composeRule.onNodeWithContentDescription("Filter").performTouchInput { click(center) }
        composeRule.runOnIdle {
            assertEquals(1, sortCalls)
            assertEquals(1, filterCalls)
        }
    }

    @Test
    fun tappingPinnedRowDoesNotReachTheItemUnderIt() {
        val state = mangaState(count = 1100)
        show { TestMangaScreen(state.value, isTabletUi = false, onChapterClicked = { itemCalls++ }) }
        list().performScrollToIndex(100)
        composeRule.waitForIdle()
        val bounds = composeRule.onNodeWithContentDescription("Sort: Number").pixelBounds()
        composeRule.onRoot().performTouchInput { click(Offset((bounds.left + bounds.right) / 2f, (bounds.top + bounds.bottom) / 2f)) }
        composeRule.runOnIdle { assertEquals(0, itemCalls) }
    }

    private fun animeState(
        count: Int = 40,
        episodes: List<eu.kanade.tachiyomi.ui.entries.anime.EpisodeList.Item>? = null,
        seasons: Boolean = false,
    ): MutableState<AnimeScreenModel.State.Success> {
        val seasonItems = if (seasons) {
            (1L..2L).map { id ->
                val seasonAnime = Anime.create().copy(id = id, title = "Season $id", seasonNumber = id.toDouble())
                AnimeSeasonItem(SeasonAnime(seasonAnime, 1, 0, 0, 0, 0, 0, 0))
            }
        } else {
            emptyList()
        }
        return mutableStateOf(
            AnimeScreenModel.State.Success(
                anime = Anime.create().copy(
                    id = 1L,
                    title = "Fixture Anime",
                    fetchType = if (seasons) FetchType.Seasons else FetchType.Episodes,
                    episodeFlags = Anime.EPISODE_SORTING_NUMBER,
                    seasonFlags = Anime.SEASON_SORT_SEASON,
                ),
                source = mockk(relaxed = true),
                isFromSource = false,
                episodes = episodes ?: (1L..count.toLong()).map { testEpisode(it) },
                seasons = seasonItems,
            ),
        )
    }

    private fun mangaState(count: Int = 40): MutableState<MangaScreenModel.State.Success> = mutableStateOf(
        MangaScreenModel.State.Success(
            manga = Manga.create().copy(
                id = 1L,
                title = "Fixture Manga",
                chapterFlags = Manga.CHAPTER_SORTING_NUMBER,
            ),
            source = mockk(relaxed = true),
            isFromSource = false,
            chapters = (1L..count.toLong()).map(::testChapter),
            availableScanlators = emptySet(),
            excludedScanlators = emptySet(),
        ),
    )

    private fun show(content: @Composable () -> Unit) {
        composeRule.setContent {
            view = LocalView.current
            MaterialTheme(
                colorScheme = lightColorScheme(
                    background = Color.White,
                    surface = Color.Black,
                    surfaceTint = Color.Black,
                ),
            ) {
                Navigator(EventlessHost(content))
            }
        }
        composeRule.waitForIdle()
    }

    private fun list() = composeRule.onNode(hasScrollToIndexAction())

    private fun SemanticsNodeInteraction.scrollDown() {
        performSemanticsAction(SemanticsActions.ScrollBy) { it(0f, 200f) }
        composeRule.waitForIdle()
        val scrolled = fetchSemanticsNode().config[SemanticsProperties.VerticalScrollAxisRange].value()
        assertTrue("the pane did not scroll", scrolled > 0f)
    }

    private fun shade(x: Int, y: Int): Float {
        val pixel = composeRule.runOnIdle { view.toBitmap() }.getPixel(x, y)
        return android.graphics.Color.red(pixel) / 255f
    }
}

private class EventlessHost(private val content: @Composable () -> Unit) : cafe.adriel.voyager.core.screen.Screen {
    override val key = "eventless-host"
    @Composable
    override fun Content() = content()
}
