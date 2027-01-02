package eu.kanade.tachiyomi.ui.library

import android.content.Context
import androidx.lifecycle.viewModelScope
import eu.kanade.domain.base.BasePreferences
import eu.kanade.domain.ui.UiPreferences
import eu.kanade.presentation.entries.components.ShownCount
import eu.kanade.tachiyomi.data.download.anime.AnimeDownloadCache
import eu.kanade.tachiyomi.data.download.anime.AnimeDownloadManager
import eu.kanade.tachiyomi.data.download.manga.MangaDownloadCache
import eu.kanade.tachiyomi.data.download.manga.MangaDownloadManager
import eu.kanade.tachiyomi.data.track.TrackerManager
import eu.kanade.tachiyomi.test.VirtualTime
import eu.kanade.tachiyomi.ui.library.all.ALL_DEFAULT_CATEGORY_KEY
import eu.kanade.tachiyomi.ui.library.all.AllCategory
import eu.kanade.tachiyomi.ui.library.all.AllLibrary
import eu.kanade.tachiyomi.ui.library.all.AllLibraryItem
import eu.kanade.tachiyomi.ui.library.all.AllLibraryScreenModel
import eu.kanade.tachiyomi.ui.library.all.AllLibrarySort
import eu.kanade.tachiyomi.ui.library.all.AllLibrarySortType
import eu.kanade.tachiyomi.ui.library.all.AllSettingsPage
import eu.kanade.tachiyomi.ui.library.all.animeItem
import eu.kanade.tachiyomi.ui.library.all.category
import eu.kanade.tachiyomi.ui.library.all.mangaItem
import eu.kanade.tachiyomi.ui.library.anime.AnimeLibraryActions
import eu.kanade.tachiyomi.ui.library.manga.MangaLibraryActions
import eu.kanade.tachiyomi.ui.updates.InMemoryPreferenceStore
import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import tachiyomi.domain.category.anime.interactor.GetVisibleAnimeCategories
import tachiyomi.domain.category.manga.interactor.GetVisibleMangaCategories
import tachiyomi.domain.category.model.Category
import tachiyomi.domain.entries.anime.interactor.GetLibraryAnime
import tachiyomi.domain.entries.anime.model.asAnimeCover
import tachiyomi.domain.entries.manga.interactor.GetLibraryManga
import tachiyomi.domain.entries.manga.model.asMangaCover
import tachiyomi.domain.library.anime.LibraryAnime
import tachiyomi.domain.library.manga.LibraryManga
import tachiyomi.domain.library.service.LibraryPreferences
import tachiyomi.domain.source.anime.service.AnimeSourceManager
import tachiyomi.domain.source.manga.service.MangaSourceManager
import tachiyomi.domain.track.anime.interactor.GetTracksPerAnime
import tachiyomi.domain.track.manga.interactor.GetTracksPerManga

class AllLibrarySheetInfoTest {

    private val virtualTime = VirtualTime()

    private var screenModel: AllLibraryScreenModel? = null

    @BeforeEach
    fun setUp() = virtualTime.setUpMain()

    @AfterEach
    fun tearDown() {
        screenModel?.viewModelScope?.cancel()
        virtualTime.tearDownMain()
    }

    @Test
    fun `default sheet uses unfiltered uncategorized totals and covers`() {
        val covers = persistentListOf<Any>("anime-cover", "manga-cover")
        val state = AllLibraryScreenModel.State(
            library = AllLibrary(
                categories = listOf(
                    AllCategory(
                        key = ALL_DEFAULT_CATEGORY_KEY,
                        name = "Default",
                        animeCategoryId = null,
                        mangaCategoryId = null,
                    ),
                ),
                itemsByCategory = mapOf(ALL_DEFAULT_CATEGORY_KEY to emptyList()),
            ),
            unfilteredAnimeCategoryCounts = mapOf(Category.UNCATEGORIZED_ID to 4),
            unfilteredMangaCategoryCounts = mapOf(Category.UNCATEGORIZED_ID to 3),
            unfilteredCoversByCategory = mapOf(ALL_DEFAULT_CATEGORY_KEY to covers),
        )

        val sheetInfo = state.allSheetInfo(0)

        assertEquals(ShownCount(shown = 0, total = 7), sheetInfo.count)
        assertEquals(covers, sheetInfo.covers)
    }

    @Test
    fun `named search result count and first title follow visible item order`() {
        val anime = animeItem(1, title = "Matched anime", categoryId = 11)
        val manga = mangaItem(2, title = "Matched manga", categoryId = 12)
        val covers = persistentListOf<Any>("anime-cover", "manga-cover")
        val state = sheetState(
            items = listOf(anime, manga),
            searchQuery = "matched",
            covers = covers,
        )

        val beforeReverse = state.allSheetInfo(0)
        val afterReverse = state.copy(
            library = state.library.copy(itemsByCategory = mapOf("Books" to listOf(manga, anime))),
        ).allSheetInfo(0)
        val noMatches = state.copy(
            library = state.library.copy(itemsByCategory = mapOf("Books" to emptyList())),
        ).allSheetInfo(0)

        assertEquals(ShownCount(shown = 2, total = 11), beforeReverse.count)
        assertEquals("Matched anime", beforeReverse.firstTitle)
        assertTrue(beforeReverse.searchActive)
        assertEquals(covers, beforeReverse.covers)

        assertEquals(ShownCount(shown = 2, total = 11), afterReverse.count)
        assertEquals("Matched manga", afterReverse.firstTitle)
        assertTrue(afterReverse.searchActive)

        assertEquals(ShownCount(shown = 0, total = 11), noMatches.count)
        assertNull(noMatches.firstTitle)
        assertTrue(noMatches.searchActive)
        assertEquals(covers, noMatches.covers)
    }

    private fun sheetState(
        items: List<AllLibraryItem>,
        searchQuery: String?,
        covers: ImmutableList<Any>,
    ): AllLibraryScreenModel.State = AllLibraryScreenModel.State(
        library = AllLibrary(
            categories = listOf(
                AllCategory(
                    key = "Books",
                    name = "Books",
                    animeCategoryId = 11,
                    mangaCategoryId = 12,
                ),
            ),
            itemsByCategory = mapOf("Books" to items),
        ),
        searchQuery = searchQuery,
        unfilteredAnimeCategoryCounts = mapOf(11L to 5, 13L to 9),
        unfilteredMangaCategoryCounts = mapOf(12L to 6, 14L to 8),
        unfilteredCoversByCategory = mapOf("Books" to covers),
    )

    @Test
    fun `covers follow category sort before search`() = runTest(virtualTime.scheduler) {
        val actionAnime = listOf(
            animeItem(1, title = "Zulu anime", categoryId = 11, lastSeen = 100),
            animeItem(2, title = "Beta anime", categoryId = 11, lastSeen = 20),
            animeItem(6, title = "Gamma anime", categoryId = 11, lastSeen = 15),
            animeItem(7, title = "Delta anime", categoryId = 11, lastSeen = 14),
            animeItem(8, title = "Epsilon anime", categoryId = 11, lastSeen = 13),
            animeItem(9, title = "Eta anime", categoryId = 11, lastSeen = 12),
        )
        val actionManga = listOf(mangaItem(3, title = "Alpha manga", categoryId = 12, lastRead = 10))
        val comedyAnime = listOf(animeItem(4, title = "Comedy anime", categoryId = 13, lastSeen = 30))
        val comedyManga = listOf(mangaItem(5, title = "Comedy manga", categoryId = 14, lastRead = 40))
        val uncategorized = animeItem(10, title = "Solo", categoryId = Category.UNCATEGORIZED_ID)
        val preferenceStore = InMemoryPreferenceStore()
        val libraryPreferences = LibraryPreferences(preferenceStore)
        val uiPreferences = UiPreferences(preferenceStore)
        val trackUpdates = MutableSharedFlow<Unit>(replay = 1)
        val model = createScreenModel(
            trackUpdates = trackUpdates,
            anime = (actionAnime + comedyAnime + uncategorized).map { it.item.libraryAnime },
            manga = (actionManga + comedyManga).map { it.item.libraryManga },
            animeCategories = listOf(
                category(Category.UNCATEGORIZED_ID, "Default"),
                category(11, "Action"),
                category(13, "Comedy"),
                category(15, "Empty"),
            ),
            mangaCategories = listOf(category(12, "Action"), category(14, "Comedy")),
            preferenceStore = preferenceStore,
            libraryPreferences = libraryPreferences,
            uiPreferences = uiPreferences,
        )
        screenModel = model
        advanceUntilIdle()

        assertEquals(10, model.state.value.counts[LibraryMedia.ALL])
        trackUpdates.emit(Unit)
        advanceUntilIdle()
        assertTrue(model.state.value.unfilteredCoversByCategory.isEmpty())
        model.showSettingsDialog(AllSettingsPage.DISPLAY)
        advanceUntilIdle()

        val actionIndex = model.state.value.categories.indexOfFirst { it.key == "Action" }
        val defaultIndex = model.state.value.categories.indexOfFirst { it.key == ALL_DEFAULT_CATEGORY_KEY }
        assertEquals(ShownCount(shown = 1, total = 1), model.state.value.allSheetInfo(defaultIndex).count)
        assertEquals(ShownCount(shown = 7, total = 7), model.state.value.allSheetInfo(actionIndex).count)
        model.activeCategoryIndex = actionIndex
        val alphabetical = listOf(actionManga.single(), actionAnime[1], actionAnime[3], actionAnime[4], actionAnime[5])
            .map(::sheetCover)
        assertEquals(alphabetical, model.state.value.allSheetInfo(actionIndex).covers)

        val byRecent = AllLibrarySort(AllLibrarySortType.LAST_VIEWED, isAscending = false)
        uiPreferences.allSorting().set(byRecent)
        advanceUntilIdle()
        val recentCovers = actionAnime.take(5).map(::sheetCover)
        assertEquals(recentCovers, model.state.value.allSheetInfo(actionIndex).covers)

        model.search("title:Zulu")
        advanceUntilIdle()
        val searched = model.state.value.allSheetInfo(actionIndex)
        assertEquals(ShownCount(shown = 1, total = 7), searched.count)
        assertEquals(ShownCount(shown = 0, total = 1), model.state.value.allSheetInfo(defaultIndex).count)
        assertEquals(recentCovers, searched.covers)

        val comedyIndex = model.state.value.categories.indexOfFirst { it.key == "Comedy" }
        model.activeCategoryIndex = comedyIndex
        advanceUntilIdle()
        assertEquals(
            (comedyManga + comedyAnime).map(::sheetCover),
            model.state.value.allSheetInfo(comedyIndex).covers,
        )

        val emptyIndex = model.state.value.categories.indexOfFirst { it.key == "Empty" }
        assertTrue(emptyIndex >= 0)
        model.activeCategoryIndex = emptyIndex
        advanceUntilIdle()
        assertTrue(model.state.value.allSheetInfo(emptyIndex).covers.isEmpty())
        model.closeDialog()
        advanceUntilIdle()
        assertTrue(model.state.value.unfilteredCoversByCategory.isEmpty())
    }

    private fun sheetCover(item: AllLibraryItem): Any = when (item) {
        is AllLibraryItem.Anime -> item.item.libraryAnime.anime.asAnimeCover()
        is AllLibraryItem.Manga -> item.item.libraryManga.manga.asMangaCover()
    }

    private fun createScreenModel(
        trackUpdates: MutableSharedFlow<Unit>,
        anime: List<LibraryAnime>,
        manga: List<LibraryManga>,
        animeCategories: List<Category>,
        mangaCategories: List<Category>,
        preferenceStore: InMemoryPreferenceStore,
        libraryPreferences: LibraryPreferences,
        uiPreferences: UiPreferences,
    ): AllLibraryScreenModel {
        val getAnime = mockk<GetLibraryAnime>()
        every { getAnime.subscribe() } returns flowOf(anime)
        every { getAnime.subscribe(any()) } returns flowOf(anime)
        val getManga = mockk<GetLibraryManga>()
        every { getManga.subscribe() } returns flowOf(manga)
        every { getManga.subscribe(any()) } returns flowOf(manga)
        val getAnimeCategories = mockk<GetVisibleAnimeCategories>()
        every { getAnimeCategories.subscribe() } returns flowOf(animeCategories)
        val getMangaCategories = mockk<GetVisibleMangaCategories>()
        every { getMangaCategories.subscribe() } returns flowOf(mangaCategories)
        val getAnimeTracks = mockk<GetTracksPerAnime>()
        every { getAnimeTracks.subscribe() } returns trackUpdates.map { emptyMap() }
        val getMangaTracks = mockk<GetTracksPerManga>()
        every { getMangaTracks.subscribe() } returns flowOf(emptyMap())
        val animeCache = mockk<AnimeDownloadCache>()
        every { animeCache.changes } returns MutableSharedFlow<Unit>(replay = 1).apply { tryEmit(Unit) }
        val mangaCache = mockk<MangaDownloadCache>()
        every { mangaCache.changes } returns MutableSharedFlow<Unit>(replay = 1).apply { tryEmit(Unit) }
        val trackerManager = mockk<TrackerManager>()
        every { trackerManager.loggedInTrackersFlow() } returns flowOf(emptyList())
        every { trackerManager.loggedInTrackers() } returns emptyList()
        val animeActions = mockk<AnimeLibraryActions>()
        coEvery { animeActions.getNextUnseenEpisode(any()) } returns null
        val mangaActions = mockk<MangaLibraryActions>()
        coEvery { mangaActions.getNextUnreadChapter(any()) } returns null

        return AllLibraryScreenModel(
            getLibraryAnime = getAnime,
            getLibraryManga = getManga,
            getAnimeCategories = getAnimeCategories,
            getMangaCategories = getMangaCategories,
            getTracksPerAnime = getAnimeTracks,
            getTracksPerManga = getMangaTracks,
            animeActions = animeActions,
            mangaActions = mangaActions,
            preferences = BasePreferences(mockk<Context>(), preferenceStore),
            libraryPreferences = libraryPreferences,
            uiPreferences = uiPreferences,
            animeSourceManager = mockk<AnimeSourceManager>(),
            mangaSourceManager = mockk<MangaSourceManager>(),
            animeDownloadManager = mockk<AnimeDownloadManager>(),
            mangaDownloadManager = mockk<MangaDownloadManager>(),
            animeDownloadCache = animeCache,
            mangaDownloadCache = mangaCache,
            trackerManager = trackerManager,
            ioDispatcher = virtualTime.io,
        )
    }
}
