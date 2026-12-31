package eu.kanade.presentation.entries.components

import android.app.Application
import android.view.View
import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.Density
import cafe.adriel.voyager.navigator.Navigator
import eu.kanade.domain.ui.UiPreferences
import eu.kanade.presentation.entries.EntryHostScreen
import eu.kanade.presentation.entries.TestAnimeScreen
import eu.kanade.presentation.entries.TestMangaScreen
import eu.kanade.presentation.entries.installEntryScreenGraph
import eu.kanade.presentation.entries.testChapter
import eu.kanade.presentation.entries.testEpisode
import eu.kanade.presentation.pixelBounds
import eu.kanade.presentation.toBitmap
import eu.kanade.tachiyomi.di.AppGraph
import eu.kanade.tachiyomi.di.AppGraphHolder
import eu.kanade.tachiyomi.ui.entries.anime.AnimeScreenModel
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

private const val TOOLBAR_HEIGHT = 64
private const val START_PANE_X = 2
private const val LIST_PANE_X = 452
private const val TABLET = "w1000dp-h600dp-mdpi"
private const val TOOLBAR_TAG = "toolbar"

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

    @Test
    fun phoneHasNoFadeWithTheOldInterface() {
        uiPreferences.newUi().set(false)
        val state = animeState()
        show { TestAnimeScreen(state.value, isTabletUi = false) }

        list().scrollDown()

        assertShade(0f..0.1f, START_PANE_X, TOOLBAR_HEIGHT - 1)
        assertNoFade(START_PANE_X)
    }

    @Test
    @Config(qualifiers = TABLET)
    fun tabletHasNoFadeWithTheOldInterface() {
        uiPreferences.newUi().set(false)
        val state = mangaState()
        show { TestMangaScreen(state.value, isTabletUi = true) }

        list().scrollDown()
        infoPane().scrollDown()

        assertNoFade(START_PANE_X)
        assertNoFade(LIST_PANE_X)
    }

    @Test
    @Config(qualifiers = TABLET)
    fun tabletAnimeHasNoFadeWithTheOldInterface() {
        uiPreferences.newUi().set(false)
        val state = animeState()
        show { TestAnimeScreen(state.value, isTabletUi = true) }

        list().scrollDown()
        infoPane().scrollDown()

        assertNoFade(START_PANE_X)
        assertNoFade(LIST_PANE_X)
    }

    @Test
    @Config(qualifiers = TABLET)
    fun tabletAnimeSelectionAtTopHasNoPaneFade() {
        val state = animeState()
        show { TestAnimeScreen(state.value, isTabletUi = true) }

        composeRule.runOnIdle {
            val episodes = state.value.episodes
            state.value = state.value.copy(
                episodes = episodes.mapIndexed { index, item -> item.copy(selected = index == 0) },
            )
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithText("1").assertExists()
        assertNoFade(START_PANE_X)
        assertNoFade(LIST_PANE_X)

        list().scrollDown()
        assertPinnedRowFade(LIST_PANE_X)
        assertNoFade(START_PANE_X)
    }

    @Test
    @Config(qualifiers = TABLET)
    fun tabletMangaSelectionAtTopHasNoPaneFade() {
        val state = mangaState()
        show { TestMangaScreen(state.value, isTabletUi = true) }

        composeRule.runOnIdle {
            val chapters = state.value.chapters
            state.value = state.value.copy(
                chapters = chapters.mapIndexed { index, item -> item.copy(selected = index == 0) },
            )
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithText("1").assertExists()
        assertNoFade(START_PANE_X)
        assertNoFade(LIST_PANE_X)

        list().scrollDown()
        assertPinnedRowFade(LIST_PANE_X)
        assertNoFade(START_PANE_X)
    }

    @Test
    fun turningTheNewInterfaceOffRemovesTheFade() {
        val state = mangaState()
        show { TestMangaScreen(state.value, isTabletUi = false) }
        list().scrollDown()
        assertFade(START_PANE_X)

        composeRule.runOnIdle { uiPreferences.newUi().set(false) }
        composeRule.waitForIdle()

        assertNoFade(START_PANE_X)
    }

    @Test
    fun tapInTheFadeOpensTheChapter() {
        var chapterClicks = 0
        val state = mangaState()
        show { TestMangaScreen(state.value, isTabletUi = false, onChapterClicked = { chapterClicks++ }) }
        list().performScrollToIndex(10)
        composeRule.waitForIdle()
        val rowBottom = assertPinnedRowFade(START_PANE_X)

        composeRule.onRoot().performTouchInput { click(Offset(200f, rowBottom + 10f)) }

        composeRule.runOnIdle { assertEquals(1, chapterClicks) }
    }

    @Test
    fun toolbarAtZeroAlphaDrawsNothing() {
        showToolbar(backgroundAlpha = { 0f })

        assertShade(0.98f..1f, START_PANE_X, TOOLBAR_HEIGHT - 1)
        assertShade(0.98f..1f, START_PANE_X, TOOLBAR_HEIGHT)
    }

    @Test
    fun toolbarAtHalfAlphaHasNoStep() {
        showToolbar(backgroundAlpha = { 0.5f })

        assertShade(0.45f..0.55f, START_PANE_X, TOOLBAR_HEIGHT - 1)
        assertShade(0.46f..0.56f, START_PANE_X, TOOLBAR_HEIGHT)
        assertShade(0.71f..0.81f, START_PANE_X, TOOLBAR_HEIGHT + 10)
    }

    @Test
    fun toolbarSelectionAtZeroAlphaFades() {
        showToolbar(backgroundAlpha = { 0f }, actionModeCounter = 1)

        assertFade(START_PANE_X)
    }

    @Test
    fun softEdgeKeepsTheToolbarHeight() {
        val softEdge = mutableStateOf(false)
        showToolbar(backgroundAlpha = { 1f }, softEdge = { softEdge.value })
        val hardEdgeHeight = composeRule.onNodeWithTag(TOOLBAR_TAG).pixelBounds().height()

        composeRule.runOnIdle { softEdge.value = true }
        composeRule.waitForIdle()

        assertFade(START_PANE_X)
        assertEquals(hardEdgeHeight, composeRule.onNodeWithTag(TOOLBAR_TAG).pixelBounds().height())
    }

    @Test
    fun fadeStopsAtTheLimit() {
        showToolbar(backgroundAlpha = { 1f }, softEdgeLimit = { 74f })
        assertShade(0f..0.1f, START_PANE_X, TOOLBAR_HEIGHT)
        assertShade(0.98f..1f, START_PANE_X, 76)
    }

    @Test
    fun fadeStartsAtTheToolbarBottomAtDoubleFontScale() {
        showToolbar(backgroundAlpha = { 1f }, density = Density(density = 1f, fontScale = 2f))
        val bottom = composeRule.onNodeWithTag(TOOLBAR_TAG).pixelBounds().bottom

        assertShade(0f..0.1f, START_PANE_X, bottom - 1)
        assertShade(0f..0.1f, START_PANE_X, bottom)
        assertShade(0.98f..1f, START_PANE_X, bottom + 21)
    }

    @Test
    fun fillAndFadeStartTogether() {
        val backgroundAlpha = mutableFloatStateOf(0f)
        showToolbar(backgroundAlpha = { backgroundAlpha.floatValue })
        composeRule.mainClock.autoAdvance = false

        composeRule.runOnUiThread {
            backgroundAlpha.floatValue = 1f
            // With the clock stopped, nothing else sends this write to the recomposer.
            Snapshot.sendApplyNotifications()
        }
        repeat(2) { composeRule.mainClock.advanceTimeByFrame() }

        val fill = shade(START_PANE_X, TOOLBAR_HEIGHT - 1)
        val fade = shade(START_PANE_X, TOOLBAR_HEIGHT)
        assertTrue("fill was $fill", fill <= 0.1f)
        assertTrue("fill $fill and fade $fade differ", kotlin.math.abs(fill - fade) <= 0.06f)
    }

    private fun showToolbar(
        backgroundAlpha: () -> Float,
        softEdge: () -> Boolean = { true },
        actionModeCounter: Int = 0,
        density: Density? = null,
        softEdgeLimit: () -> Float = { Float.POSITIVE_INFINITY },
    ) {
        show {
            CompositionLocalProvider(LocalDensity provides (density ?: LocalDensity.current)) {
                Box(Modifier.fillMaxSize().background(Color.White)) {
                    EntryToolbar(
                        title = "Fixture title",
                        hasFilters = false,
                        navigateUp = {},
                        onClickFilter = {},
                        onClickShare = null,
                        onClickDownload = null,
                        onClickEditCategory = null,
                        onClickRefresh = {},
                        onClickMigrate = null,
                        onClickSettings = null,
                        changeAnimeSkipIntro = null,
                        actionModeCounter = actionModeCounter,
                        onCancelActionMode = {},
                        onSelectAll = {},
                        onInvertSelection = {},
                        titleAlphaProvider = { 1f },
                        backgroundAlphaProvider = backgroundAlpha,
                        isManga = true,
                        modifier = Modifier.testTag(TOOLBAR_TAG),
                        softEdge = softEdge(),
                        softEdgeLimit = softEdgeLimit,
                    )
                }
            }
        }
    }

    private fun assertOnlyTheScrolledPaneFades() {
        assertNoFade(START_PANE_X)
        assertNoFade(LIST_PANE_X)

        list().scrollDown(4f)
        assertFade(LIST_PANE_X)
        assertNoFade(START_PANE_X)

        list().scrollDown()
        assertPinnedRowFade(LIST_PANE_X)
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

    private fun SemanticsNodeInteraction.scrollDown(distance: Float = 200f) {
        performSemanticsAction(SemanticsActions.ScrollBy) { it(0f, distance) }
        composeRule.waitForIdle()
        val scrolled = fetchSemanticsNode().config[SemanticsProperties.VerticalScrollAxisRange].value()
        assertTrue("the pane did not scroll", scrolled > 0f)
    }

    private fun shade(x: Int, y: Int): Float {
        val pixel = composeRule.runOnIdle { view.toBitmap() }.getPixel(x, y)
        return android.graphics.Color.red(pixel) / 255f
    }

    private fun assertShade(expected: ClosedFloatingPointRange<Float>, x: Int, y: Int) {
        val actual = shade(x, y)
        assertTrue("shade at ($x, $y) was $actual, expected $expected", actual in expected)
    }

    private fun assertFade(x: Int, top: Int = TOOLBAR_HEIGHT) {
        assertShade(0f..0.1f, x, top - 1)
        assertShade(0f..0.1f, x, top)
        assertShade(0.425f..0.625f, x, top + 10)
        assertShade(0.98f..1f, x, top + 21)
    }

    /** The pinned row covers the title bar fade and draws the only soft edge. Returns the row's bottom. */
    private fun assertPinnedRowFade(x: Int): Int {
        val row = composeRule.onNodeWithContentDescription("Sort: ", substring = true).pixelBounds()
        assertEquals(TOOLBAR_HEIGHT, row.top)
        assertEquals(TOOLBAR_HEIGHT + 48, row.bottom)
        assertShade(0f..0.1f, x, TOOLBAR_HEIGHT + 10)
        assertFade(x, row.bottom)
        return row.bottom
    }

    private fun assertNoFade(x: Int) {
        assertShade(0.98f..1f, x, TOOLBAR_HEIGHT)
    }

    private companion object {
        val DESCRIPTION = "Fixture description. ".repeat(80)
    }
}
