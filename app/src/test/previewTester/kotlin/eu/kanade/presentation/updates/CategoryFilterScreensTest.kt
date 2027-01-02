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
import eu.kanade.domain.items.chapter.interactor.SetReadStatus
import eu.kanade.domain.items.episode.interactor.SetSeenStatus
import eu.kanade.domain.ui.UiPreferences
import eu.kanade.presentation.components.TabbedScreen
import eu.kanade.presentation.theme.TachiyomiPreviewTheme
import eu.kanade.presentation.updates.anime.AnimeUpdateScreen
import eu.kanade.presentation.updates.manga.MangaUpdateScreen
import eu.kanade.presentation.util.Screen
import eu.kanade.tachiyomi.data.download.anime.AnimeDownloadCache
import eu.kanade.tachiyomi.data.download.anime.AnimeDownloadManager
import eu.kanade.tachiyomi.data.download.anime.model.AnimeDownload
import eu.kanade.tachiyomi.data.download.manga.MangaDownloadCache
import eu.kanade.tachiyomi.data.download.manga.MangaDownloadManager
import eu.kanade.tachiyomi.data.download.manga.model.MangaDownload
import eu.kanade.tachiyomi.di.AppGraph
import eu.kanade.tachiyomi.di.AppGraphHolder
import eu.kanade.tachiyomi.ui.player.settings.PlayerPreferences
import eu.kanade.tachiyomi.ui.updates.InMemoryPreferenceStore
import eu.kanade.tachiyomi.ui.updates.anime.AnimeUpdatesScreenModel
import eu.kanade.tachiyomi.ui.updates.anime.animeUpdatesTabContent
import eu.kanade.tachiyomi.ui.updates.manga.MangaUpdatesScreenModel
import eu.kanade.tachiyomi.ui.updates.manga.mangaUpdatesTabContent
import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import mihon.domain.upcoming.anime.interactor.GetUpcomingAnime
import mihon.domain.upcoming.manga.interactor.GetUpcomingManga
import mihon.feature.upcoming.anime.UpcomingAnimeScreenBody
import mihon.feature.upcoming.anime.UpcomingAnimeScreenContent
import mihon.feature.upcoming.anime.UpcomingAnimeScreenModel
import mihon.feature.upcoming.manga.UpcomingMangaScreenBody
import mihon.feature.upcoming.manga.UpcomingMangaScreenContent
import mihon.feature.upcoming.manga.UpcomingMangaScreenModel
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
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
import tachiyomi.domain.category.anime.interactor.GetAnimeCategories
import tachiyomi.domain.category.manga.interactor.GetMangaCategories
import tachiyomi.domain.category.model.Category
import tachiyomi.domain.entries.anime.interactor.GetAnime
import tachiyomi.domain.entries.anime.model.Anime
import tachiyomi.domain.entries.manga.interactor.GetManga
import tachiyomi.domain.entries.manga.model.Manga
import tachiyomi.domain.items.chapter.interactor.GetChapter
import tachiyomi.domain.items.chapter.interactor.UpdateChapter
import tachiyomi.domain.items.episode.interactor.GetEpisode
import tachiyomi.domain.items.episode.interactor.UpdateEpisode
import tachiyomi.domain.library.service.LibraryPreferences
import tachiyomi.domain.source.anime.service.AnimeSourceManager
import tachiyomi.domain.source.manga.service.MangaSourceManager
import tachiyomi.domain.updates.anime.interactor.GetAnimeUpdates
import tachiyomi.domain.updates.anime.model.AnimeUpdatesWithRelations
import tachiyomi.domain.updates.manga.interactor.GetMangaUpdates
import tachiyomi.domain.updates.manga.model.MangaUpdatesWithRelations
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

    private fun category(id: Long, name: String) = Category(
        id = id,
        name = name,
        order = 0,
        flags = 0,
        hidden = false,
        parentId = null,
    )

    private fun animeUpdatesModel(
        preferences: InMemoryPreferenceStore,
        included: Set<String>,
        excluded: Set<String>,
    ): AnimeUpdatesScreenModel {
        val library = LibraryPreferences(preferences)
        library.filterAnimeUpdatesCategories().set(included)
        library.filterAnimeUpdatesCategoriesExclude().set(excluded)
        val getCategories = mockk<GetAnimeCategories> {
            every { subscribe() } returns MutableStateFlow(
                listOf(category(1, "Alpha"), category(2, "Beta")),
            )
        }
        val downloadCache = mockk<AnimeDownloadCache> {
            every { changes } returns MutableSharedFlow<Unit>(replay = 1).also { it.tryEmit(Unit) }
        }
        val downloadManager = mockk<AnimeDownloadManager> {
            every { queueState } returns MutableStateFlow(emptyList<AnimeDownload>())
            every { statusFlow() } returns emptyFlow()
            every { progressFlow() } returns emptyFlow()
            every { getQueuedDownloadOrNull(any()) } returns null
            every { isEpisodeDownloaded(any(), any(), any(), any()) } returns false
        }
        val getUpdates = mockk<GetAnimeUpdates> {
            every { subscribe(any(), any(), any()) } returns flowOf(emptyList<AnimeUpdatesWithRelations>())
        }
        return AnimeUpdatesScreenModel(
            application = mockk(relaxed = true),
            sourceManager = mockk<AnimeSourceManager>(relaxed = true),
            downloadManager = downloadManager,
            downloadCache = downloadCache,
            updateEpisode = mockk<UpdateEpisode>(relaxed = true),
            setSeenStatus = mockk<SetSeenStatus>(relaxed = true),
            getUpdates = getUpdates,
            getAnime = mockk<GetAnime>(relaxed = true),
            getEpisode = mockk<GetEpisode>(relaxed = true),
            getCategories = getCategories,
            libraryPreferences = library,
            downloadPreferences = tachiyomi.domain.download.service.DownloadPreferences(preferences),
            ioDispatcher = Dispatchers.Unconfined,
        )
    }

    private fun mangaUpdatesModel(
        preferences: InMemoryPreferenceStore,
        included: Set<String>,
        excluded: Set<String>,
    ): MangaUpdatesScreenModel {
        val library = LibraryPreferences(preferences)
        library.filterMangaUpdatesCategories().set(included)
        library.filterMangaUpdatesCategoriesExclude().set(excluded)
        val getCategories = mockk<GetMangaCategories> {
            every { subscribe() } returns MutableStateFlow(
                listOf(category(1, "Alpha"), category(2, "Beta")),
            )
        }
        val downloadCache = mockk<MangaDownloadCache> {
            every { changes } returns MutableSharedFlow<Unit>(replay = 1).also { it.tryEmit(Unit) }
        }
        val downloadManager = mockk<MangaDownloadManager> {
            every { queueState } returns MutableStateFlow(emptyList<MangaDownload>())
            every { statusFlow() } returns emptyFlow()
            every { progressFlow() } returns emptyFlow()
            every { getQueuedDownloadOrNull(any()) } returns null
            every { isChapterDownloaded(any(), any(), any(), any()) } returns false
        }
        val getUpdates = mockk<GetMangaUpdates> {
            every { subscribe(any(), any(), any()) } returns flowOf(emptyList<MangaUpdatesWithRelations>())
        }
        return MangaUpdatesScreenModel(
            application = mockk(relaxed = true),
            sourceManager = mockk<MangaSourceManager>(relaxed = true),
            downloadManager = downloadManager,
            downloadCache = downloadCache,
            updateChapter = mockk<UpdateChapter>(relaxed = true),
            setReadStatus = mockk<SetReadStatus>(relaxed = true),
            getUpdates = getUpdates,
            getManga = mockk<GetManga>(relaxed = true),
            getChapter = mockk<GetChapter>(relaxed = true),
            getCategories = getCategories,
            libraryPreferences = library,
            ioDispatcher = Dispatchers.Unconfined,
        )
    }

    private fun upcomingAnimeModel(
        preferences: InMemoryPreferenceStore,
        included: Set<String>,
        excluded: Set<String>,
    ): UpcomingAnimeScreenModel {
        val library = LibraryPreferences(preferences)
        library.filterAnimeUpcomingCategories().set(included)
        library.filterAnimeUpcomingCategoriesExclude().set(excluded)
        val getUpcoming = mockk<GetUpcomingAnime> {
            coEvery { subscribe(any(), any()) } returns flowOf(emptyList<Anime>())
        }
        val getCategories = mockk<GetAnimeCategories> {
            every { subscribe() } returns MutableStateFlow(
                listOf(category(1, "Alpha"), category(2, "Beta")),
            )
        }
        return UpcomingAnimeScreenModel(getUpcoming, getCategories, library)
    }

    private fun upcomingMangaModel(
        preferences: InMemoryPreferenceStore,
        included: Set<String>,
        excluded: Set<String>,
    ): UpcomingMangaScreenModel {
        val library = LibraryPreferences(preferences)
        library.filterMangaUpcomingCategories().set(included)
        library.filterMangaUpcomingCategoriesExclude().set(excluded)
        val getUpcoming = mockk<GetUpcomingManga> {
            coEvery { subscribe(any(), any()) } returns flowOf(emptyList<Manga>())
        }
        val getCategories = mockk<GetMangaCategories> {
            every { subscribe() } returns MutableStateFlow(
                listOf(category(1, "Alpha"), category(2, "Beta")),
            )
        }
        return UpcomingMangaScreenModel(getUpcoming, getCategories, library)
    }

    private fun upcomingAnimeScreen(model: UpcomingAnimeScreenModel) {
        composeRule.setContent {
            TachiyomiPreviewTheme {
                Navigator(Host) { navigator ->
                    run { UpcomingAnimeScreenBody(model, true, navigator) }
                }
            }
        }
    }

    private fun upcomingMangaScreen(model: UpcomingMangaScreenModel) {
        composeRule.setContent {
            TachiyomiPreviewTheme {
                Navigator(Host) { navigator ->
                    run { UpcomingMangaScreenBody(model, true, navigator) }
                }
            }
        }
    }

    private fun updatesAnimeTab(model: AnimeUpdatesScreenModel) {
        composeRule.setContent {
            TachiyomiPreviewTheme {
                Navigator(Host) {
                    run {
                        TabbedScreen(
                            titleRes = AYMR.strings.label_anime_updates,
                            tabs = persistentListOf(
                                with(Host) { animeUpdatesTabContent(context, false, true, model) },
                            ),
                        )
                    }
                }
            }
        }
    }

    private fun updatesMangaTab(model: MangaUpdatesScreenModel) {
        composeRule.setContent {
            TachiyomiPreviewTheme {
                Navigator(Host) {
                    run {
                        TabbedScreen(
                            titleRes = AYMR.strings.label_updates,
                            tabs = persistentListOf(
                                with(Host) { mangaUpdatesTabContent(context, false, true, model) },
                            ),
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

    @Test
    fun `new anime updates tab shows the count and clears filters`() {
        val prefs = InMemoryPreferenceStore()
        val model = animeUpdatesModel(prefs, setOf("1"), setOf("2"))
        updatesAnimeTab(model)
        composeRule.onNodeWithContentDescription(
            context.pluralStringResource(AYMR.plurals.filter_sheet_action_filters_on, 2, 2),
        ).assertIsDisplayed()
        composeRule.onNodeWithText("2", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithText(context.stringResource(AYMR.strings.filter_sheet_clear_filters)).performClick()
        composeRule.waitForIdle()
        assertTrue(model.includedCategories.isEmpty())
        assertTrue(model.excludedCategories.isEmpty())
        composeRule.onNodeWithText("0", useUnmergedTree = true).assertDoesNotExist()
    }

    @Test
    fun `new manga updates tab shows the count and clears filters`() {
        val prefs = InMemoryPreferenceStore()
        val model = mangaUpdatesModel(prefs, setOf("1"), setOf("2"))
        updatesMangaTab(model)
        composeRule.onNodeWithContentDescription(
            context.pluralStringResource(AYMR.plurals.filter_sheet_action_filters_on, 2, 2),
        ).assertIsDisplayed()
        composeRule.onNodeWithText("2", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithText(context.stringResource(AYMR.strings.filter_sheet_clear_filters)).performClick()
        composeRule.waitForIdle()
        assertTrue(model.includedCategories.isEmpty())
        assertTrue(model.excludedCategories.isEmpty())
        composeRule.onNodeWithText("0", useUnmergedTree = true).assertDoesNotExist()
    }

    @Test
    fun `new anime updates tab sheet Reset clears filters`() {
        val prefs = InMemoryPreferenceStore()
        val model = animeUpdatesModel(prefs, setOf("1"), setOf("2"))
        runBlocking { model.categories.first { it.isNotEmpty() } }
        updatesAnimeTab(model)
        composeRule.onNodeWithContentDescription(
            context.pluralStringResource(AYMR.plurals.filter_sheet_action_filters_on, 2, 2),
        ).performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Only Alpha").performClick()
        composeRule.waitForIdle()
        assertTrue(model.includedCategories.none { it == "1" })
        assertTrue(model.excludedCategories.any { it == "1" })
        composeRule.onNodeWithText(context.stringResource(MR.strings.action_reset)).performClick()
        composeRule.waitForIdle()
        assertTrue(model.includedCategories.isEmpty())
        assertTrue(model.excludedCategories.isEmpty())
    }

    @Test
    fun `new manga updates tab sheet Reset clears filters`() {
        val prefs = InMemoryPreferenceStore()
        val model = mangaUpdatesModel(prefs, setOf("1"), setOf("2"))
        runBlocking { model.categories.first { it.isNotEmpty() } }
        updatesMangaTab(model)
        composeRule.onNodeWithContentDescription(
            context.pluralStringResource(AYMR.plurals.filter_sheet_action_filters_on, 2, 2),
        ).performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Only Alpha").performClick()
        composeRule.waitForIdle()
        assertTrue(model.includedCategories.none { it == "1" })
        assertTrue(model.excludedCategories.any { it == "1" })
        composeRule.onNodeWithText(context.stringResource(MR.strings.action_reset)).performClick()
        composeRule.waitForIdle()
        assertTrue(model.includedCategories.isEmpty())
        assertTrue(model.excludedCategories.isEmpty())
    }

    @Test
    fun `new upcoming anime screen clears filters from the empty page`() {
        val prefs = InMemoryPreferenceStore()
        val model = upcomingAnimeModel(prefs, setOf("1"), setOf("2"))
        upcomingAnimeScreen(model)
        composeRule.onNodeWithContentDescription(
            context.pluralStringResource(AYMR.plurals.filter_sheet_action_filters_on, 2, 2),
        ).assertIsDisplayed()
        composeRule.onNodeWithText("2", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithText(context.stringResource(AYMR.strings.filter_sheet_clear_filters)).performClick()
        composeRule.waitForIdle()
        assertTrue(model.includedCategories.isEmpty())
        assertTrue(model.excludedCategories.isEmpty())
        composeRule.onNodeWithText("0", useUnmergedTree = true).assertDoesNotExist()
    }

    @Test
    fun `new upcoming manga screen clears filters from the empty page`() {
        val prefs = InMemoryPreferenceStore()
        val model = upcomingMangaModel(prefs, setOf("1"), setOf("2"))
        upcomingMangaScreen(model)
        composeRule.onNodeWithContentDescription(
            context.pluralStringResource(AYMR.plurals.filter_sheet_action_filters_on, 2, 2),
        ).assertIsDisplayed()
        composeRule.onNodeWithText("2", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithText(context.stringResource(AYMR.strings.filter_sheet_clear_filters)).performClick()
        composeRule.waitForIdle()
        assertTrue(model.includedCategories.isEmpty())
        assertTrue(model.excludedCategories.isEmpty())
        composeRule.onNodeWithText("0", useUnmergedTree = true).assertDoesNotExist()
    }

    @Test
    fun `new upcoming anime screen sheet Reset clears filters`() {
        val prefs = InMemoryPreferenceStore()
        val model = upcomingAnimeModel(prefs, setOf("1"), setOf("2"))
        runBlocking { model.categories.first { it.isNotEmpty() } }
        upcomingAnimeScreen(model)
        composeRule.onNodeWithContentDescription(
            context.pluralStringResource(AYMR.plurals.filter_sheet_action_filters_on, 2, 2),
        ).performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Only Alpha").performClick()
        composeRule.waitForIdle()
        assertTrue(model.includedCategories.none { it == "1" })
        assertTrue(model.excludedCategories.any { it == "1" })
        composeRule.onNodeWithText(context.stringResource(MR.strings.action_reset)).performClick()
        composeRule.waitForIdle()
        assertTrue(model.includedCategories.isEmpty())
        assertTrue(model.excludedCategories.isEmpty())
    }

    @Test
    fun `new upcoming manga screen sheet Reset clears filters`() {
        val prefs = InMemoryPreferenceStore()
        val model = upcomingMangaModel(prefs, setOf("1"), setOf("2"))
        runBlocking { model.categories.first { it.isNotEmpty() } }
        upcomingMangaScreen(model)
        composeRule.onNodeWithContentDescription(
            context.pluralStringResource(AYMR.plurals.filter_sheet_action_filters_on, 2, 2),
        ).performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Only Alpha").performClick()
        composeRule.waitForIdle()
        assertTrue(model.includedCategories.none { it == "1" })
        assertTrue(model.excludedCategories.any { it == "1" })
        composeRule.onNodeWithText(context.stringResource(MR.strings.action_reset)).performClick()
        composeRule.waitForIdle()
        assertTrue(model.includedCategories.isEmpty())
        assertTrue(model.excludedCategories.isEmpty())
    }
}
