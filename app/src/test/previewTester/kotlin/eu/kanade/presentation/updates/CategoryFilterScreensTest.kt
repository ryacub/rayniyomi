package eu.kanade.presentation.updates

import android.app.Application
import android.content.Context
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import cafe.adriel.voyager.navigator.Navigator
import eu.kanade.domain.base.BasePreferences
import eu.kanade.domain.ui.UiPreferences
import eu.kanade.presentation.theme.TachiyomiPreviewTheme
import eu.kanade.presentation.updates.anime.AnimeUpdateScreen
import eu.kanade.presentation.updates.manga.MangaUpdateScreen
import eu.kanade.presentation.util.Screen
import eu.kanade.tachiyomi.di.AppGraph
import eu.kanade.tachiyomi.di.AppGraphHolder
import eu.kanade.tachiyomi.ui.player.settings.PlayerPreferences
import eu.kanade.tachiyomi.ui.updates.InMemoryPreferenceStore
import eu.kanade.tachiyomi.ui.updates.anime.AnimeUpdatesScreenModel
import eu.kanade.tachiyomi.ui.updates.manga.MangaUpdatesScreenModel
import io.mockk.every
import io.mockk.mockk
import mihon.feature.upcoming.anime.UpcomingAnimeScreenContent
import mihon.feature.upcoming.anime.UpcomingAnimeScreenModel
import mihon.feature.upcoming.manga.UpcomingMangaScreenContent
import mihon.feature.upcoming.manga.UpcomingMangaScreenModel
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import tachiyomi.core.common.i18n.pluralStringResource
import tachiyomi.core.common.i18n.stringResource
import tachiyomi.i18n.MR
import tachiyomi.i18n.aniyomi.AYMR

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [34])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class CategoryFilterScreensTest {
    @get:Rule
    val composeRule = createComposeRule()
    private val context: Context get() = ApplicationProvider.getApplicationContext()
    private var previousGraph: AppGraph? = null

    @Before
    fun setUp() {
        previousGraph = AppGraphHolder.graphOrNull
        val store = InMemoryPreferenceStore()
        val base = BasePreferences(RuntimeEnvironment.getApplication(), store)
        AppGraphHolder.graph = mockk<AppGraph>(relaxed = true) {
            every { basePreferences } returns base
            every { uiPreferences } returns UiPreferences(store)
            every { playerPreferences } returns PlayerPreferences(store)
        }
    }

    @After
    fun tearDown() {
        AppGraphHolder.graphOrNull = previousGraph
    }

    private object Host : Screen() {
        @Composable
        override fun Content() = Unit
    }

    private fun updatesAnime(newLayout: Boolean, hasFilters: Boolean, onClear: () -> Unit = {}) {
        composeRule.setContent {
            TachiyomiPreviewTheme {
                AnimeUpdateScreen(
                    state = AnimeUpdatesScreenModel.State(isLoading = false),
                    snackbarHostState = SnackbarHostState(),
                    lastUpdated = 0L,
                    hasActiveFilters = hasFilters,
                    onClickCover = {},
                    onSelectAll = {},
                    onInvertSelection = {},
                    onUpdateLibrary = { false },
                    onDownloadEpisode = { _, _ -> },
                    onMultiBookmarkClicked = { _, _ -> },
                    onMultiFillermarkClicked = { _, _ -> },
                    onMultiMarkAsSeenClicked = { _, _ -> },
                    onMultiDeleteClicked = {},
                    onUpdateSelected = { _, _, _, _ -> },
                    onOpenEpisode = { _, _ -> },
                    newLayout = newLayout,
                    onClearFilters = onClear,
                )
            }
        }
    }

    private fun updatesManga(newLayout: Boolean, hasFilters: Boolean, onClear: () -> Unit = {}) {
        composeRule.setContent {
            TachiyomiPreviewTheme {
                MangaUpdateScreen(
                    state = MangaUpdatesScreenModel.State(isLoading = false),
                    snackbarHostState = SnackbarHostState(),
                    lastUpdated = 0L,
                    hasActiveFilters = hasFilters,
                    onClickCover = {},
                    onSelectAll = {},
                    onInvertSelection = {},
                    onUpdateLibrary = { false },
                    onDownloadChapter = { _, _ -> },
                    onMultiBookmarkClicked = { _, _ -> },
                    onMultiMarkAsReadClicked = { _, _ -> },
                    onMultiDeleteClicked = {},
                    onUpdateSelected = { _, _, _, _ -> },
                    onOpenChapter = {},
                    newLayout = newLayout,
                    onClearFilters = onClear,
                )
            }
        }
    }

    private fun upcomingAnime(newUi: Boolean, hasFilters: Boolean, filterCount: Int = 0, onClear: () -> Unit = {}) {
        composeRule.setContent {
            TachiyomiPreviewTheme {
                Navigator(Host) {
                    run {
                        UpcomingAnimeScreenContent(
                            state = UpcomingAnimeScreenModel.State(),
                            hasActiveFilters = hasFilters,
                            setSelectedYearMonth = {},
                            onClickUpcoming = {},
                            onShowFilterDialog = {},
                            newUi = newUi,
                            filterCount = filterCount,
                            onClearFilters = onClear,
                        )
                    }
                }
            }
        }
    }

    private fun upcomingManga(newUi: Boolean, hasFilters: Boolean, filterCount: Int = 0, onClear: () -> Unit = {}) {
        composeRule.setContent {
            TachiyomiPreviewTheme {
                Navigator(Host) {
                    run {
                        UpcomingMangaScreenContent(
                            state = UpcomingMangaScreenModel.State(),
                            hasActiveFilters = hasFilters,
                            setSelectedYearMonth = {},
                            onClickUpcoming = {},
                            onShowFilterDialog = {},
                            newUi = newUi,
                            filterCount = filterCount,
                            onClearFilters = onClear,
                        )
                    }
                }
            }
        }
    }

    @Test
    fun `new updates anime empty page offers clear filters`() {
        var clears = 0
        updatesAnime(newLayout = true, hasFilters = true, onClear = { clears++ })
        composeRule.onNodeWithText(context.stringResource(AYMR.strings.updates_filter_empty)).assertIsDisplayed()
        composeRule.onNodeWithText(context.stringResource(AYMR.strings.filter_sheet_clear_filters)).performClick()
        assertEquals(1, clears)
    }

    @Test
    fun `new updates manga empty page offers clear filters`() {
        var clears = 0
        updatesManga(newLayout = true, hasFilters = true, onClear = { clears++ })
        composeRule.onNodeWithText(context.stringResource(AYMR.strings.updates_filter_empty)).assertIsDisplayed()
        composeRule.onNodeWithText(context.stringResource(AYMR.strings.filter_sheet_clear_filters)).performClick()
        assertEquals(1, clears)
    }

    @Test
    fun `new upcoming anime empty page offers clear filters`() {
        var clears = 0
        upcomingAnime(newUi = true, hasFilters = true, onClear = { clears++ })
        composeRule.onNodeWithText(context.stringResource(AYMR.strings.upcoming_filter_empty)).assertIsDisplayed()
        composeRule.onNodeWithText(context.stringResource(AYMR.strings.filter_sheet_clear_filters)).performClick()
        assertEquals(1, clears)
    }

    @Test
    fun `new upcoming manga empty page offers clear filters`() {
        var clears = 0
        upcomingManga(newUi = true, hasFilters = true, onClear = { clears++ })
        composeRule.onNodeWithText(context.stringResource(AYMR.strings.upcoming_filter_empty)).assertIsDisplayed()
        composeRule.onNodeWithText(context.stringResource(AYMR.strings.filter_sheet_clear_filters)).performClick()
        assertEquals(1, clears)
    }

    @Test
    fun `new updates without filters keeps the normal empty page`() {
        updatesAnime(newLayout = true, hasFilters = false)
        composeRule.onNodeWithText(context.stringResource(MR.strings.information_no_recent)).assertIsDisplayed()
        composeRule.onNodeWithText(context.stringResource(AYMR.strings.filter_sheet_clear_filters)).assertDoesNotExist()
    }

    @Test
    fun `new upcoming filter button shows the count description`() {
        upcomingAnime(newUi = true, hasFilters = true, filterCount = 2)
        composeRule.onNodeWithContentDescription(
            context.pluralStringResource(AYMR.plurals.filter_sheet_action_filters_on, 2, 2),
        ).assertIsDisplayed()
        composeRule.onNodeWithText("2", useUnmergedTree = true).assertIsDisplayed()
    }

    @Test
    fun `new upcoming manga filter button shows the count description`() {
        upcomingManga(newUi = true, hasFilters = true, filterCount = 2)
        composeRule.onNodeWithContentDescription(
            context.pluralStringResource(AYMR.plurals.filter_sheet_action_filters_on, 2, 2),
        ).assertIsDisplayed()
        composeRule.onNodeWithText("2", useUnmergedTree = true).assertIsDisplayed()
    }

    @Test
    fun `old updates anime keeps the old empty page`() {
        updatesAnime(newLayout = false, hasFilters = true)
        composeRule.onNodeWithText(context.stringResource(MR.strings.error_no_match)).assertIsDisplayed()
        composeRule.onNodeWithText(context.stringResource(AYMR.strings.filter_sheet_clear_filters)).assertDoesNotExist()
    }

    @Test
    fun `old updates manga keeps the old empty page`() {
        updatesManga(newLayout = false, hasFilters = true)
        composeRule.onNodeWithText(context.stringResource(MR.strings.error_no_match)).assertIsDisplayed()
        composeRule.onNodeWithText(context.stringResource(AYMR.strings.filter_sheet_clear_filters)).assertDoesNotExist()
    }

    @Test
    fun `old upcoming anime keeps the old empty page and has no badge`() {
        upcomingAnime(newUi = false, hasFilters = true, filterCount = 2)
        composeRule.onNodeWithText(context.stringResource(MR.strings.error_no_match)).assertIsDisplayed()
        composeRule.onNodeWithText(context.stringResource(AYMR.strings.filter_sheet_clear_filters)).assertDoesNotExist()
        composeRule.onNodeWithText("2", useUnmergedTree = true).assertDoesNotExist()
    }

    @Test
    fun `old upcoming manga keeps the old empty page and has no badge`() {
        upcomingManga(newUi = false, hasFilters = true, filterCount = 2)
        composeRule.onNodeWithText(context.stringResource(MR.strings.error_no_match)).assertIsDisplayed()
        composeRule.onNodeWithText(context.stringResource(AYMR.strings.filter_sheet_clear_filters)).assertDoesNotExist()
        composeRule.onNodeWithText("2", useUnmergedTree = true).assertDoesNotExist()
    }
}
