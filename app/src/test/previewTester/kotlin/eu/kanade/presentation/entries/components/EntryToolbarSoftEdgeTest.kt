package eu.kanade.presentation.entries.components

import android.app.Application
import android.view.View
import androidx.activity.ComponentActivity
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performSemanticsAction
import cafe.adriel.voyager.navigator.Navigator
import eu.kanade.domain.ui.UiPreferences
import eu.kanade.presentation.entries.EntryHostScreen
import eu.kanade.presentation.entries.TestAnimeScreen
import eu.kanade.presentation.entries.TestMangaScreen
import eu.kanade.presentation.entries.installEntryScreenGraph
import eu.kanade.presentation.entries.testChapter
import eu.kanade.presentation.entries.testEpisode
import eu.kanade.presentation.toBitmap
import eu.kanade.tachiyomi.di.AppGraph
import eu.kanade.tachiyomi.di.AppGraphHolder
import eu.kanade.tachiyomi.ui.entries.anime.AnimeScreenModel
import eu.kanade.tachiyomi.ui.entries.manga.MangaScreenModel
import io.mockk.mockk
import org.junit.After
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

private const val TOOLBAR_HEIGHT = 64
private const val START_PANE_X = 2
private const val LIST_PANE_X = 452
private const val TABLET = "w1000dp-h600dp-mdpi"

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = Application::class, sdk = [34], qualifiers = "w390dp-h800dp-mdpi")
class EntryToolbarSoftEdgeTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private var previousGraph: AppGraph? = null
    private lateinit var uiPreferences: UiPreferences
    private lateinit var view: View

    @Before
    fun setUp() {
        previousGraph = AppGraphHolder.graphOrNull
        uiPreferences = installEntryScreenGraph()
        uiPreferences.newUi().set(true)
    }

    @After
    fun tearDown() {
        AppGraphHolder.graphOrNull = previousGraph
    }

    @Test
    fun phoneAnimeHeaderFadesAfterScroll() {
        val state = animeState()
        show { TestAnimeScreen(state.value, isTabletUi = false) }

        assertNoFade(START_PANE_X)
        list().scrollDown()

        assertFade(START_PANE_X)
    }

    @Test
    fun phoneMangaHeaderFadesAfterScroll() {
        val state = mangaState()
        show { TestMangaScreen(state.value, isTabletUi = false) }

        assertNoFade(START_PANE_X)
        list().scrollDown()

        assertFade(START_PANE_X)
    }

    @Test
    fun phoneAnimeSelectionAtTopFades() {
        val state = animeState()
        show { TestAnimeScreen(state.value, isTabletUi = false) }

        assertNoFade(START_PANE_X)
        composeRule.runOnIdle {
            val episodes = state.value.episodes
            state.value = state.value.copy(
                episodes = episodes.mapIndexed { index, item -> item.copy(selected = index == 0) },
            )
        }

        assertFade(START_PANE_X)
    }

    @Test
    fun phoneMangaSelectionAtTopFades() {
        val state = mangaState()
        show { TestMangaScreen(state.value, isTabletUi = false) }

        assertNoFade(START_PANE_X)
        composeRule.runOnIdle {
            val chapters = state.value.chapters
            state.value = state.value.copy(
                chapters = chapters.mapIndexed { index, item -> item.copy(selected = index == 0) },
            )
        }

        assertFade(START_PANE_X)
    }

    @Test
    @Config(qualifiers = TABLET)
    fun tabletAnimeFadesOnlyOverTheScrolledPane() {
        val state = animeState()
        show { TestAnimeScreen(state.value, isTabletUi = true) }

        assertOnlyTheScrolledPaneFades()
    }

    @Test
    @Config(qualifiers = TABLET)
    fun tabletMangaFadesOnlyOverTheScrolledPane() {
        val state = mangaState()
        show { TestMangaScreen(state.value, isTabletUi = true) }

        assertOnlyTheScrolledPaneFades()
    }

    private fun assertOnlyTheScrolledPaneFades() {
        assertNoFade(START_PANE_X)
        assertNoFade(LIST_PANE_X)

        list().scrollDown()
        assertFade(LIST_PANE_X)
        assertNoFade(START_PANE_X)

        list().performScrollToIndex(0)
        composeRule.waitForIdle()
        infoPane().scrollDown()
        assertFade(START_PANE_X)
        assertNoFade(LIST_PANE_X)
    }

    private fun animeState(): MutableState<AnimeScreenModel.State.Success> = mutableStateOf(
        AnimeScreenModel.State.Success(
            anime = Anime.create().copy(id = 1L, title = "Fixture Anime", description = DESCRIPTION),
            source = mockk(relaxed = true),
            isFromSource = false,
            episodes = (1L..40L).map { testEpisode(it) },
            seasons = emptyList(),
        ),
    )

    private fun mangaState(): MutableState<MangaScreenModel.State.Success> = mutableStateOf(
        MangaScreenModel.State.Success(
            manga = Manga.create().copy(id = 1L, title = "Fixture Manga", description = DESCRIPTION),
            source = mockk(relaxed = true),
            isFromSource = false,
            chapters = (1L..40L).map(::testChapter),
            availableScanlators = emptySet(),
            excludedScanlators = emptySet(),
        ),
    )

    /** A black header over white content, so a red channel value tells how much header color a pixel has. */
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
                Navigator(EntryHostScreen(content))
            }
        }
        composeRule.waitForIdle()
    }

    private fun list() = composeRule.onNode(hasScrollToIndexAction())

    private fun infoPane() = composeRule.onNode(hasScrollAction() and !hasScrollToIndexAction())

    private fun SemanticsNodeInteraction.scrollDown() = scrollBy(200f)

    private fun SemanticsNodeInteraction.scrollBy(pixels: Float) {
        performSemanticsAction(SemanticsActions.ScrollBy) { it(0f, pixels) }
        composeRule.waitForIdle()
    }

    private fun shade(x: Int, y: Int): Float {
        val pixel = composeRule.runOnIdle { view.toBitmap() }.getPixel(x, y)
        return android.graphics.Color.red(pixel) / 255f
    }

    private fun assertShade(expected: ClosedFloatingPointRange<Float>, x: Int, y: Int) {
        val actual = shade(x, y)
        assertTrue("shade at ($x, $y) was $actual, expected $expected", actual in expected)
    }

    private fun assertFade(x: Int) {
        assertShade(0f..0.1f, x, TOOLBAR_HEIGHT - 1)
        assertShade(0f..0.1f, x, TOOLBAR_HEIGHT)
        assertShade(0.425f..0.625f, x, TOOLBAR_HEIGHT + 10)
        assertShade(0.98f..1f, x, TOOLBAR_HEIGHT + 21)
    }

    private fun assertNoFade(x: Int) {
        assertShade(0.98f..1f, x, TOOLBAR_HEIGHT)
    }

    private companion object {
        val DESCRIPTION = "Fixture description. ".repeat(80)
    }
}
