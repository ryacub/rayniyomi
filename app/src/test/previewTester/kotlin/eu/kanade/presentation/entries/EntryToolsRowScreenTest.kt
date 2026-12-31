package eu.kanade.presentation.entries

import android.app.Application
import android.view.View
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
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.isFocused
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.requestFocus
import androidx.compose.ui.unit.dp
import aniyomi.domain.anime.SeasonAnime
import cafe.adriel.voyager.navigator.Navigator
import eu.kanade.domain.ui.UiPreferences
import eu.kanade.presentation.pixelBounds
import eu.kanade.presentation.toBitmap
import eu.kanade.tachiyomi.animesource.model.FetchType
import eu.kanade.tachiyomi.di.AppGraph
import eu.kanade.tachiyomi.di.AppGraphHolder
import eu.kanade.tachiyomi.ui.entries.anime.AnimeScreenModel
import eu.kanade.tachiyomi.ui.entries.anime.AnimeSeasonItem
import eu.kanade.tachiyomi.ui.entries.common.EntryNumberRange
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
        show {
            TestAnimeScreen(state.value, isTabletUi = false, onSortButtonClicked = {
                sortCalls++
            }, onFilterButtonClicked = { filterCalls++ }, onDisplayOptionsClicked = { displayCalls++ })
        }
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
        assertTrue(shade(2, sortBounds().bottom + 1) >= 0.98f)

        list().performScrollToIndex(20)
        composeRule.waitForIdle()

        val bottom = sortBounds().bottom
        assertEquals(112, bottom)
        assertTrue(shade(2, bottom) <= 0.1f)
        assertTrue(shade(2, bottom + 10) in 0.425f..0.625f)
        assertTrue(shade(2, bottom + 21) >= 0.98f)
    }

    @Test
    fun titleBarFadeDoesNotDrawOverTheRow() {
        val state = animeState(count = 40)
        show { TestAnimeScreen(state.value, isTabletUi = false) }
        assertPinnedRowKeepsItsPixels()
    }

    @Test
    fun mangaTitleBarFadeDoesNotDrawOverTheRow() {
        val state = mangaState()
        show { TestMangaScreen(state.value, isTabletUi = false) }
        assertPinnedRowKeepsItsPixels()
    }

    @Test
    @Config(qualifiers = "w1000dp-h600dp-mdpi")
    fun tabletAnimeFadeDoesNotDrawOverTheRow() {
        val state = animeState(count = 40)
        show { TestAnimeScreen(state.value, isTabletUi = true) }
        assertPinnedRowKeepsItsPixels()
    }

    @Test
    @Config(qualifiers = "w1000dp-h600dp-mdpi")
    fun tabletMangaFadeDoesNotDrawOverTheRow() {
        val state = mangaState()
        show { TestMangaScreen(state.value, isTabletUi = true) }
        assertPinnedRowKeepsItsPixels()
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
        assertTrue(shade(2, sortBounds().bottom + 1) >= 0.98f)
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
        show {
            TestMangaScreen(state.value, isTabletUi = false, onSortButtonClicked = {
                sortCalls++
            }, onFilterButtonClicked = { filterCalls++ })
        }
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
        composeRule.onRoot().performTouchInput {
            click(
                Offset(
                    (bounds.left + bounds.right) / 2f,
                    (bounds.top + bounds.bottom) / 2f,
                ),
            )
        }
        composeRule.runOnIdle { assertEquals(0, itemCalls) }
    }

    @Test
    fun mangaSortFilterAndDisplayCallbacksAreSeparate() {
        val state = mangaState()
        show {
            TestMangaScreen(state.value, isTabletUi = false, onSortButtonClicked = {
                sortCalls++
            }, onFilterButtonClicked = { filterCalls++ }, onDisplayOptionsClicked = { displayCalls++ })
        }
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
    fun mangaRowPinsAtTheTitleBarAfterALongScroll() {
        val state = mangaState(count = 1100)
        show { TestMangaScreen(state.value, isTabletUi = false) }
        list().performScrollToIndex(100)
        composeRule.waitForIdle()
        assertEquals(64, composeRule.onNodeWithContentDescription("Sort: Number").pixelBounds().top)
        composeRule.onAllNodesWithContentDescription("Sort: Number").assertCountEquals(1)
    }

    @Test
    fun mangaRowSoftEdgeShowsOnlyWhileAnItemIsUnderIt() {
        val state = mangaState(count = 40)
        show { TestMangaScreen(state.value, isTabletUi = false) }
        assertTrue(shade(2, sortBounds().bottom + 1) >= 0.98f)
        list().performScrollToIndex(20)
        composeRule.waitForIdle()
        val bottom = sortBounds().bottom
        assertEquals(112, bottom)
        assertTrue(shade(2, bottom) <= 0.1f)
        assertTrue(shade(2, bottom + 10) in 0.425f..0.625f)
        assertTrue(shade(2, bottom + 21) >= 0.98f)
    }

    @Test
    fun mangaScreenThatStartsScrolledShowsThePinnedRow() {
        val state = mangaState(count = 40)
        show { TestMangaScreen(state.value, isTabletUi = false) }
        list().performScrollToIndex(20)
        composeRule.waitForIdle()
        composeRule.onNodeWithContentDescription("Sort: Number").assertExists()
    }

    @Test
    fun rowStaysDuringRefresh() {
        val state = animeState()
        show { TestAnimeScreen(state.value, isTabletUi = false) }
        composeRule.runOnIdle { state.value = state.value.copy(isRefreshingData = true) }
        composeRule.waitForIdle()
        composeRule.onNodeWithContentDescription("Sort: Number").assertExists()
        composeRule.onNodeWithText("Filter").assertExists()
    }

    @Test
    fun mangaRowStaysDuringRefresh() {
        val state = mangaState()
        show { TestMangaScreen(state.value, isTabletUi = false) }
        composeRule.runOnIdle { state.value = state.value.copy(isRefreshingData = true) }
        composeRule.waitForIdle()
        composeRule.onNodeWithContentDescription("Sort: Number").assertExists()
        composeRule.onNodeWithText("Filter").assertExists()
    }

    @Test
    fun mangaRowStaysWithAnEmptyListAndHasNoEdge() {
        val state = mangaState(count = 0)
        show { TestMangaScreen(state.value, isTabletUi = false) }
        composeRule.onNodeWithContentDescription("Sort: Number").assertExists()
        assertTrue(shade(2, sortBounds().bottom + 1) >= 0.98f)
    }

    @Test
    fun mangaSelectionBlocksTapsAndKeepsRowBounds() {
        val state = mangaState()
        show { TestMangaScreen(state.value, isTabletUi = false, onSortButtonClicked = { sortCalls++ }) }
        val before = composeRule.onNodeWithContentDescription("Sort: Number").pixelBounds()
        composeRule.runOnIdle {
            state.value = state.value.copy(
                chapters = state.value.chapters.mapIndexed { index, item -> item.copy(selected = index == 0) },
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
    fun mangaRowIsInTheListPaneAt840dp() {
        val state = mangaState()
        show { TestMangaScreen(state.value, isTabletUi = true) }
        val bounds = composeRule.onNodeWithContentDescription("Sort: Number").pixelBounds()
        assertTrue("row left was ${bounds.left}", bounds.left > 400f)
    }

    @Test
    fun mangaDownloadedOnlyLockAloneCountsOne() {
        AppGraphHolder.graph.basePreferences.downloadedOnly().set(true)
        val state = mangaState()
        show { TestMangaScreen(state.value, isTabletUi = false) }
        composeRule.onNodeWithText("Filter · 1").assertExists()
    }

    @Test
    fun mangaOldLookHasTheFilterIconAndNoRow() {
        uiPreferences.newUi().set(false)
        val state = mangaState()
        show { TestMangaScreen(state.value, isTabletUi = false) }
        composeRule.onAllNodesWithContentDescription("Filter").assertCountEquals(1)
        composeRule.onAllNodesWithText("Sort: Number").assertCountEquals(0)
    }

    @Test
    fun animeTappingSortAndFilterWhilePinnedCallsTheirCallbacks() {
        val state = animeState(count = 1100)
        show {
            TestAnimeScreen(state.value, isTabletUi = false, onSortButtonClicked = {
                sortCalls++
            }, onFilterButtonClicked = { filterCalls++ })
        }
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
    @Config(qualifiers = "w840dp-h900dp-mdpi")
    fun tabletAnimeTappingSortAndFilterWhilePinnedCallsTheirCallbacks() {
        val state = animeState(count = 1100)
        show {
            TestAnimeScreen(state.value, isTabletUi = true, onSortButtonClicked = {
                sortCalls++
            }, onFilterButtonClicked = { filterCalls++ })
        }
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
    @Config(qualifiers = "w840dp-h900dp-mdpi")
    fun tabletMangaTappingSortAndFilterWhilePinnedCallsTheirCallbacks() {
        val state = mangaState(count = 1100)
        show {
            TestMangaScreen(state.value, isTabletUi = true, onSortButtonClicked = {
                sortCalls++
            }, onFilterButtonClicked = { filterCalls++ })
        }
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
    fun animeTappingPinnedRowDoesNotReachTheItemUnderIt() {
        val state = animeState(count = 1100)
        show { TestAnimeScreen(state.value, isTabletUi = false, onEpisodeClicked = { itemCalls++ }) }
        list().performScrollToIndex(100)
        composeRule.waitForIdle()
        val bounds = composeRule.onNodeWithContentDescription("Sort: Number").pixelBounds()
        composeRule.onRoot().performTouchInput {
            click(
                Offset(
                    (bounds.left + bounds.right) / 2f,
                    (bounds.top + bounds.bottom) / 2f,
                ),
            )
        }
        composeRule.runOnIdle { assertEquals(0, itemCalls) }
    }

    @Test
    @Config(qualifiers = "w840dp-h900dp-mdpi")
    fun tabletAnimeTappingPinnedRowDoesNotReachTheItemUnderIt() {
        val state = animeState(count = 1100)
        show { TestAnimeScreen(state.value, isTabletUi = true, onEpisodeClicked = { itemCalls++ }) }
        list().performScrollToIndex(100)
        composeRule.waitForIdle()
        val bounds = composeRule.onNodeWithContentDescription("Sort: Number").pixelBounds()
        composeRule.onRoot().performTouchInput {
            click(
                Offset(
                    (bounds.left + bounds.right) / 2f,
                    (bounds.top + bounds.bottom) / 2f,
                ),
            )
        }
        composeRule.runOnIdle { assertEquals(0, itemCalls) }
    }

    @Test
    @Config(qualifiers = "w840dp-h900dp-mdpi")
    fun tabletMangaTappingPinnedRowDoesNotReachTheItemUnderIt() {
        val state = mangaState(count = 1100)
        show { TestMangaScreen(state.value, isTabletUi = true, onChapterClicked = { itemCalls++ }) }
        list().performScrollToIndex(100)
        composeRule.waitForIdle()
        val bounds = composeRule.onNodeWithContentDescription("Sort: Number").pixelBounds()
        composeRule.onRoot().performTouchInput {
            click(
                Offset(
                    (bounds.left + bounds.right) / 2f,
                    (bounds.top + bounds.bottom) / 2f,
                ),
            )
        }
        composeRule.runOnIdle { assertEquals(0, itemCalls) }
    }

    @Test
    fun fastScrollerStartsBelowThePinnedRow() {
        val state = animeState(count = 1100)
        show { TestAnimeScreen(state.value, isTabletUi = false) }
        composeRule.mainClock.autoAdvance = false
        try {
            list().performSemanticsAction(SemanticsActions.ScrollBy) { it(0f, 400f) }
            composeRule.mainClock.advanceTimeBy(250)
            val bitmap = composeRule.runOnIdle { view.toBitmap() }
            var firstThumbY: Int? = null
            for (y in 60 until 220) {
                for (x in 360 until bitmap.width) {
                    val pixel = bitmap.getPixel(x, y)
                    val red = android.graphics.Color.red(pixel)
                    val blue = android.graphics.Color.blue(pixel)
                    if (blue - red > 25 && blue > 120) {
                        firstThumbY = y
                        break
                    }
                }
                if (firstThumbY != null) break
            }
            assertTrue("no scroller thumb found", firstThumbY != null)
            assertTrue("thumb started at $firstThumbY, row bottom 112", firstThumbY!! >= 112)
        } finally {
            composeRule.mainClock.autoAdvance = true
        }
    }

    @Test
    fun keyboardFocusLeavesNoItemUnderTheRow() {
        val state = animeState(count = 1100)
        show { TestAnimeScreen(state.value, isTabletUi = false) }
        list().performScrollToIndex(100)
        composeRule.waitForIdle()
        val rowBottom = sortBounds().bottom
        composeRule.onAllNodesWithText("Episode ", substring = true)[0].requestFocus()
        composeRule.waitForIdle()
        repeat(30) {
            composeRule.onRoot().performKeyInput { pressKey(Key.DirectionUp) }
            composeRule.waitForIdle()
            composeRule.onAllNodes(isFocused()).fetchSemanticsNodes().forEach { node ->
                val texts = node.config.getOrNull(SemanticsProperties.Text)?.map { it.text }.orEmpty()
                if (texts.any { it.startsWith("Episode ") }) {
                    assertTrue(
                        "focused item top ${node.boundsInRoot.top} under row $rowBottom",
                        node.boundsInRoot.top >= rowBottom - 1f,
                    )
                }
            }
        }
    }

    @Test
    fun mangaFastScrollerStartsBelowThePinnedRow() {
        val state = mangaState(count = 1100)
        show { TestMangaScreen(state.value, isTabletUi = false) }
        composeRule.mainClock.autoAdvance = false
        try {
            list().performSemanticsAction(SemanticsActions.ScrollBy) { it(0f, 400f) }
            composeRule.mainClock.advanceTimeBy(250)
            val bitmap = composeRule.runOnIdle { view.toBitmap() }
            var firstThumbY: Int? = null
            for (y in 60 until 220) {
                for (x in 360 until bitmap.width) {
                    val pixel = bitmap.getPixel(x, y)
                    val red = android.graphics.Color.red(pixel)
                    val blue = android.graphics.Color.blue(pixel)
                    if (blue - red > 25 && blue > 120) {
                        firstThumbY = y
                        break
                    }
                }
                if (firstThumbY != null) break
            }
            assertTrue("no scroller thumb found", firstThumbY != null)
            assertTrue("thumb started at $firstThumbY, row bottom 112", firstThumbY!! >= 112)
        } finally {
            composeRule.mainClock.autoAdvance = true
        }
    }

    @Test
    fun mangaKeyboardFocusLeavesNoItemUnderTheRow() {
        val state = mangaState(count = 1100)
        show { TestMangaScreen(state.value, isTabletUi = false) }
        list().performScrollToIndex(100)
        composeRule.waitForIdle()
        val rowBottom = sortBounds().bottom
        composeRule.onAllNodesWithText("Chapter ", substring = true)[0].requestFocus()
        composeRule.waitForIdle()
        repeat(30) {
            composeRule.onRoot().performKeyInput { pressKey(Key.DirectionUp) }
            composeRule.waitForIdle()
            composeRule.onAllNodes(isFocused()).fetchSemanticsNodes().forEach { node ->
                val texts = node.config.getOrNull(SemanticsProperties.Text)?.map { it.text }.orEmpty()
                if (texts.any { it.startsWith("Chapter ") }) {
                    assertTrue(
                        "focused item top ${node.boundsInRoot.top} under row $rowBottom",
                        node.boundsInRoot.top >= rowBottom - 1f,
                    )
                }
            }
        }
    }

    @Test
    fun rowStaysWhenFiltersHideEveryItem() {
        val state = animeState()
        show { TestAnimeScreen(state.value, isTabletUi = false) }
        composeRule.runOnIdle { state.value = state.value.copy(episodes = emptyList()) }
        composeRule.waitForIdle()
        composeRule.onNodeWithContentDescription("Sort: Number").assertExists()
        assertTrue(shade(2, sortBounds().bottom + 1) >= 0.98f)
    }

    @Test
    fun mangaRowStaysWhenFiltersHideEveryItem() {
        val state = mangaState()
        show { TestMangaScreen(state.value, isTabletUi = false) }
        composeRule.runOnIdle { state.value = state.value.copy(chapters = emptyList()) }
        composeRule.waitForIdle()
        composeRule.onNodeWithContentDescription("Sort: Number").assertExists()
        assertTrue(shade(2, sortBounds().bottom + 1) >= 0.98f)
    }

    @Test
    fun focusOnPinnedButtonDoesNotScrollTheList() {
        val state = animeState(count = 1100)
        show { TestAnimeScreen(state.value, isTabletUi = false) }
        list().performScrollToIndex(100)
        composeRule.waitForIdle()
        val before = list().fetchSemanticsNode().config[SemanticsProperties.VerticalScrollAxisRange].value()
        composeRule.onNodeWithContentDescription("Sort: Number").requestFocus()
        composeRule.waitForIdle()
        val after = list().fetchSemanticsNode().config[SemanticsProperties.VerticalScrollAxisRange].value()
        assertTrue("scroll changed from $before to $after", kotlin.math.abs(before - after) < 1f)
    }

    @Test
    fun chapterFilterBadgeShowsTwoFiltersRangeAndHiddenScanlator() {
        val state = mangaState()
        val tablet = mutableStateOf(false)
        show { TestMangaScreen(state.value, isTabletUi = tablet.value) }
        listOf(false, true).forEach { isTablet ->
            composeRule.runOnIdle {
                tablet.value = isTablet
                state.value = state.value.copy(
                    manga = state.value.manga.copy(
                        chapterFlags = Manga.CHAPTER_SORTING_NUMBER or
                            Manga.CHAPTER_SHOW_UNREAD or
                            Manga.CHAPTER_SHOW_DOWNLOADED,
                    ),
                    chapterRange = null,
                    availableScanlators = emptySet(),
                    excludedScanlators = emptySet(),
                )
            }
            composeRule.waitForIdle()
            assertFilterBadge(2)

            composeRule.runOnIdle {
                state.value = state.value.copy(
                    manga = state.value.manga.copy(
                        chapterFlags = Manga.CHAPTER_SORTING_NUMBER or Manga.CHAPTER_SHOW_UNREAD,
                    ),
                    chapterRange = EntryNumberRange.of(1, 10),
                )
            }
            composeRule.waitForIdle()
            assertFilterBadge(2)

            composeRule.runOnIdle {
                state.value = state.value.copy(
                    manga = state.value.manga.copy(chapterFlags = Manga.CHAPTER_SORTING_NUMBER),
                    chapterRange = null,
                    availableScanlators = setOf("Alpha"),
                    excludedScanlators = setOf("Alpha"),
                )
            }
            composeRule.waitForIdle()
            assertFilterBadge(1)
        }
    }

    @Test
    fun episodeFilterBadgeShowsFilterAndRange() {
        val state = animeState()
        val tablet = mutableStateOf(false)
        show { TestAnimeScreen(state.value, isTabletUi = tablet.value) }
        listOf(false, true).forEach { isTablet ->
            composeRule.runOnIdle {
                tablet.value = isTablet
                state.value = state.value.copy(
                    anime = state.value.anime.copy(
                        episodeFlags = state.value.anime.episodeFlags or Anime.EPISODE_SHOW_UNSEEN,
                    ),
                    episodeRange = EntryNumberRange.of(1, 10),
                )
            }
            composeRule.waitForIdle()
            assertFilterBadge(2)
        }
    }

    @Test
    fun seasonFilterBadgeShowsTwoFiltersAndDownloadedOnly() {
        val state = animeState(seasons = true)
        val baseSeasonFlags = state.value.anime.seasonFlags
        val tablet = mutableStateOf(false)
        show { TestAnimeScreen(state.value, isTabletUi = tablet.value) }
        listOf(false, true).forEach { isTablet ->
            composeRule.runOnIdle {
                tablet.value = isTablet
                AppGraphHolder.graph.basePreferences.downloadedOnly().set(false)
                state.value = state.value.copy(
                    anime = state.value.anime.copy(
                        seasonFlags = baseSeasonFlags or
                            Anime.SEASON_SHOW_DOWNLOADED or
                            Anime.SEASON_SHOW_UNSEEN,
                    ),
                )
            }
            composeRule.waitForIdle()
            assertFilterBadge(2)

            composeRule.runOnIdle {
                state.value = state.value.copy(
                    anime = state.value.anime.copy(
                        seasonFlags = baseSeasonFlags,
                    ),
                )
                AppGraphHolder.graph.basePreferences.downloadedOnly().set(true)
            }
            composeRule.waitForIdle()
            assertFilterBadge(1)
            composeRule.runOnIdle {
                AppGraphHolder.graph.basePreferences.downloadedOnly().set(false)
            }
        }
    }

    @Test
    fun listHeaderHasNoFilterClickInNewLook() {
        val mode = mutableStateOf(0)
        val tablet = mutableStateOf(false)
        val episodes = animeState()
        val manga = mangaState()
        val seasons = animeState(seasons = true)
        show {
            when (mode.value) {
                0 -> TestAnimeScreen(episodes.value, isTabletUi = tablet.value)
                1 -> TestMangaScreen(manga.value, isTabletUi = tablet.value)
                else -> TestAnimeScreen(seasons.value, isTabletUi = tablet.value)
            }
        }
        listOf(false, true).forEach { isTablet ->
            listOf(0, 1, 2).forEach { kind ->
                composeRule.runOnIdle {
                    tablet.value = isTablet
                    mode.value = kind
                }
                composeRule.waitForIdle()
                val label = when (kind) {
                    0 -> "40 episodes"
                    1 -> "40 chapters"
                    else -> "2 seasons"
                }
                composeRule.onNodeWithText(label)
                    .assert(SemanticsMatcher.keyNotDefined(SemanticsActions.OnClick))
            }
        }
    }

    @Test
    fun selectionDisablesBothButtonsAndMenuHasDisplayOptions() {
        val anime = animeState()
        val manga = mangaState()
        val mode = mutableStateOf(0)
        val tablet = mutableStateOf(false)
        show {
            when (mode.value) {
                0 -> TestAnimeScreen(
                    anime.value,
                    isTabletUi = tablet.value,
                    onDisplayOptionsClicked = { displayCalls++ },
                )
                else -> TestMangaScreen(
                    manga.value,
                    isTabletUi = tablet.value,
                    onDisplayOptionsClicked = { displayCalls++ },
                )
            }
        }
        listOf(0, 1).forEach { kind ->
            listOf(false, true).forEach { isTablet ->
                composeRule.runOnIdle {
                    displayCalls = 0
                    tablet.value = isTablet
                    mode.value = kind
                    if (kind == 0) {
                        anime.value = anime.value.copy(
                            episodes = anime.value.episodes.mapIndexed { index, item ->
                                item.copy(selected = index == 0)
                            },
                        )
                    } else {
                        manga.value = manga.value.copy(
                            chapters = manga.value.chapters.mapIndexed { index, item ->
                                item.copy(selected = index == 0)
                            },
                        )
                    }
                }
                composeRule.waitForIdle()
                composeRule.onNodeWithContentDescription("Sort: Number").assertIsNotEnabled()
                composeRule.onNodeWithContentDescription("Filter").assertIsNotEnabled()

                composeRule.runOnIdle {
                    if (kind == 0) {
                        anime.value = anime.value.copy(
                            episodes = anime.value.episodes.map { it.copy(selected = false) },
                        )
                    } else {
                        manga.value = manga.value.copy(
                            chapters = manga.value.chapters.map { it.copy(selected = false) },
                        )
                    }
                }
                composeRule.waitForIdle()
                composeRule.onNodeWithContentDescription("More options").performClick()
                composeRule.waitForIdle()
                composeRule.onNodeWithText("Display options").assertExists().performClick()
                composeRule.runOnIdle {
                    assertTrue("Display options was not called for kind=$kind tablet=$isTablet", displayCalls >= 1)
                }
            }
        }
    }

    private fun assertFilterBadge(count: Int) {
        composeRule.onNodeWithContentDescription("Filter, $count active").assertExists()
        composeRule.onNodeWithText("Filter · $count").assertExists()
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

    private fun sortBounds() = composeRule.onNodeWithContentDescription("Sort: Number").pixelBounds()

    private fun assertPinnedRowKeepsItsPixels() {
        val before = rowPixels()
        val width = before.size / sortBounds().height()
        assertTrue(
            "the fade band has no outline pixel",
            before.take(width * 20).any { android.graphics.Color.red(it) >= 100 },
        )

        list().performScrollToIndex(20)
        composeRule.waitForIdle()

        assertEquals(64, sortBounds().top)
        val after = rowPixels()
        assertEquals(before.size, after.size)
        val largest = before.indices.maxOf { channelDifference(before[it], after[it]) }
        // Glyph pixels can differ by 1 between two positions. The fade changes the button outline by about 80.
        assertTrue("largest channel difference was $largest", largest <= 2)
    }

    private fun channelDifference(first: Int, second: Int): Int =
        listOf(16, 8, 0).maxOf { shift ->
            kotlin.math.abs(((first shr shift) and 0xFF) - ((second shr shift) and 0xFF))
        }

    private fun rowPixels(): IntArray {
        val sort = sortBounds()
        val filter = composeRule.onNodeWithContentDescription("Filter").pixelBounds()
        val width = filter.right - sort.left
        val pixels = IntArray(width * sort.height())
        composeRule.runOnIdle { view.toBitmap() }
            .getPixels(pixels, 0, width, sort.left, sort.top, width, sort.height())
        return pixels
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
