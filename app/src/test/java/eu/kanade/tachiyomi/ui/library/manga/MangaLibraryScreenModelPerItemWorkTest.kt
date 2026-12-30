package eu.kanade.tachiyomi.ui.library.manga

import android.content.Context
import eu.kanade.domain.base.BasePreferences
import eu.kanade.domain.entries.manga.interactor.UpdateManga
import eu.kanade.domain.items.chapter.interactor.SetReadStatus
import eu.kanade.domain.source.service.SourcePreferences
import eu.kanade.domain.ui.UiPreferences
import eu.kanade.presentation.components.SEARCH_DEBOUNCE_MILLIS
import eu.kanade.presentation.entries.components.ShownCount
import eu.kanade.presentation.library.components.SHEET_COVERS
import eu.kanade.tachiyomi.data.cache.MangaCoverCache
import eu.kanade.tachiyomi.data.download.manga.MangaDownloadCache
import eu.kanade.tachiyomi.data.download.manga.MangaDownloadManager
import eu.kanade.tachiyomi.data.track.BaseTracker
import eu.kanade.tachiyomi.data.track.MangaTracker
import eu.kanade.tachiyomi.data.track.TrackerManager
import eu.kanade.tachiyomi.di.testAppGraph
import eu.kanade.tachiyomi.source.MangaSource
import eu.kanade.tachiyomi.test.VirtualTime
import eu.kanade.tachiyomi.test.awaitAssert
import eu.kanade.tachiyomi.ui.library.all.AllSettingsPage
import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertSame
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import tachiyomi.core.common.preference.InMemoryPreferenceStore
import tachiyomi.core.common.preference.TriState
import tachiyomi.domain.category.manga.interactor.GetVisibleMangaCategories
import tachiyomi.domain.category.manga.interactor.SetMangaCategories
import tachiyomi.domain.category.model.Category
import tachiyomi.domain.entries.manga.interactor.GetLibraryManga
import tachiyomi.domain.entries.manga.model.Manga
import tachiyomi.domain.entries.manga.model.asMangaCover
import tachiyomi.domain.history.manga.interactor.GetNextChapters
import tachiyomi.domain.items.chapter.interactor.GetChaptersByMangaId
import tachiyomi.domain.items.chapter.model.Chapter
import tachiyomi.domain.library.manga.LibraryManga
import tachiyomi.domain.library.manga.model.MangaLibrarySort
import tachiyomi.domain.library.model.LibraryDisplayMode
import tachiyomi.domain.library.model.LibraryFilter
import tachiyomi.domain.library.service.LibraryPreferences
import tachiyomi.domain.source.manga.service.MangaSourceManager
import tachiyomi.domain.track.manga.interactor.GetTracksPerManga
import tachiyomi.domain.track.manga.model.MangaTrack
import tachiyomi.source.local.entries.manga.LocalMangaSource
import java.util.concurrent.atomic.AtomicInteger

@OptIn(ExperimentalCoroutinesApi::class)
class MangaLibraryScreenModelPerItemWorkTest {

    private val vt = VirtualTime()

    private val category = Category(id = 0L, name = "Default", order = 0L, flags = 0L, hidden = false)
    private val libraryMangas = (1L..ITEM_COUNT).map { id ->
        LibraryManga(
            manga = Manga.create().copy(id = id, title = "Title $id"),
            category = 0L,
            totalChapters = 10L,
            readCount = 0L,
            bookmarkCount = 0L,
            latestUpload = 0L,
            chapterFetchedAt = 0L,
            lastRead = 0L,
        )
    }

    private val sourceManager = mockk<MangaSourceManager>()
    private val downloadChanges = MutableSharedFlow<Unit>(replay = 1).apply { tryEmit(Unit) }
    private val downloadCountCalls = AtomicInteger()
    private val newUiOn = pref("pref_new_ui", true, false)
    private var downloadCountFor: (Long) -> Int = { 1 }
    private val actions = mockk<MangaLibraryActions>(relaxed = true)

    @BeforeEach
    fun setUp() {
        vt.setUpMain()
        every { testAppGraph.sourcePreferences } returns SourcePreferences(InMemoryPreferenceStore(emptySequence()))
        val source = mockk<MangaSource>()
        every { source.name } returns "TestSource"
        every { source.lang } returns "en"
        every { sourceManager.getOrStub(any()) } returns source
        every { testAppGraph.mangaSourceManager } returns sourceManager
    }

    @AfterEach
    fun tearDown() {
        vt.tearDownMain()
    }

    @Test
    fun `one download cache change filters the library once`() = runTest(vt.scheduler) {
        val model = createModel(
            prefs = listOf(pref("pref_filter_library_downloaded_v2", TriState.ENABLED_IS, TriState.DISABLED)),
        )
        awaitAssert({ model.state.value.library[category].orEmpty() }) { it.size == ITEM_COUNT.toInt() }

        downloadCountCalls.set(0)
        downloadChanges.emit(Unit)
        advanceUntilIdle()

        assertEquals(ITEM_COUNT.toInt(), downloadCountCalls.get())
        assertEquals(ITEM_COUNT.toInt(), model.state.value.library[category].orEmpty().size)
    }

    @Test
    fun `tracker filter reads the track map once per pass, not once per item`() = runTest(vt.scheduler) {
        val tracker = mockk<BaseTracker>()
        every { tracker.id } returns TRACKER_ID
        val tracks = CountingMap(
            libraryMangas
                .filter { it.id % 2 == 0L }
                .associate { it.id to listOf(track(it.id)) },
        )
        val model = createModel(
            prefs = listOf(
                pref("pref_filter_library_tracked_${TRACKER_ID}_v2", TriState.ENABLED_IS, TriState.DISABLED),
            ),
            tracks = tracks,
            trackers = listOf(tracker),
        )

        awaitAssert({ model.state.value.library[category].orEmpty() }) { items ->
            items.map { it.libraryManga.id }.toSet() == (2L..ITEM_COUNT step 2).toSet()
        }
        assertTrue(tracks.entriesReads.get() < ITEM_COUNT) {
            "track map entries read ${tracks.entriesReads.get()} times for $ITEM_COUNT items"
        }
    }

    @Test
    fun `column states are created once per orientation`() = runTest(vt.scheduler) {
        val model = createModel()

        assertSame(
            model.getColumnsPreferenceForCurrentOrientation(isLandscape = true),
            model.getColumnsPreferenceForCurrentOrientation(isLandscape = true),
        )
        assertSame(
            model.getColumnsPreferenceForCurrentOrientation(isLandscape = false),
            model.getColumnsPreferenceForCurrentOrientation(isLandscape = false),
        )
    }

    @Test
    fun `items keep the real badge data when every badge preference is off`() = runTest(vt.scheduler) {
        val localLibrary = libraryMangas.map { it.copy(manga = it.manga.copy(source = LocalMangaSource.ID)) }
        val model = createModel(
            prefs = listOf(
                pref("display_download_badge", false, false),
                pref("display_unread_badge", false, true),
                pref("display_local_badge", false, true),
                pref("display_language_badge", false, false),
            ),
            library = localLibrary,
        )
        awaitAssert({ model.state.value.library[category].orEmpty() }) { it.size == ITEM_COUNT.toInt() }

        val item = model.state.value.library[category].orEmpty().first()
        assertEquals(1L, item.downloadCount)
        assertEquals(10L, item.unreadCount)
        assertTrue(item.isLocal)
        assertEquals("en", item.sourceLanguage)
    }

    @Test
    fun `the hero skips a title that the active filter hides`() = runTest(vt.scheduler) {
        val newest = libraryMangas[0].copy(lastRead = 100L)
        val older = libraryMangas[1].copy(lastRead = 50L)
        downloadCountFor = { id -> if (id == newest.id) 0 else 1 }
        coEvery { actions.getNextUnreadChapter(any()) } returns
            Chapter.create().copy(id = 5L, name = "Next one", chapterNumber = 2.0)
        val model = createModel(
            prefs = listOf(
                pref("pref_filter_library_downloaded_v2", TriState.ENABLED_IS, TriState.DISABLED),
                newUiOn,
            ),
            library = listOf(newest, older),
        )

        awaitAssert({ model.state.value.hero }) { it != null }

        assertEquals(older.id, model.state.value.hero?.id)
    }

    @Test
    fun `without a filter the hero is the title viewed last`() = runTest(vt.scheduler) {
        val newest = libraryMangas[0].copy(lastRead = 100L)
        val older = libraryMangas[1].copy(lastRead = 50L)
        downloadCountFor = { id -> if (id == newest.id) 0 else 1 }
        coEvery { actions.getNextUnreadChapter(any()) } returns
            Chapter.create().copy(id = 5L, name = "Next one", chapterNumber = 2.0)
        val model = createModel(prefs = listOf(newUiOn), library = listOf(newest, older))

        awaitAssert({ model.state.value.hero }) { it != null }

        assertEquals(newest.id, model.state.value.hero?.id)
    }

    @Test
    fun `a search that hides the newest title leaves it as the hero`() = runTest(vt.scheduler) {
        val newest = libraryMangas[0].copy(lastRead = 100L)
        val older = libraryMangas[1].copy(lastRead = 50L)
        coEvery { actions.getNextUnreadChapter(any()) } returns
            Chapter.create().copy(id = 5L, name = "Next one", chapterNumber = 2.0)
        val model = createModel(prefs = listOf(newUiOn), library = listOf(newest, older))
        awaitAssert({ model.state.value.hero }) { it != null }

        model.search("Title ${older.id}")
        advanceTimeBy(SEARCH_DEBOUNCE_MILLIS + 1)
        awaitAssert({ model.state.value.library[category].orEmpty() }) { it.size == 1 }
        advanceUntilIdle()

        assertEquals(newest.id, model.state.value.hero?.id)
    }

    @Test
    fun `the hero stays empty with the new interface off`() = runTest(vt.scheduler) {
        coEvery { actions.getNextUnreadChapter(any()) } returns
            Chapter.create().copy(id = 5L, name = "Next one", chapterNumber = 2.0)
        val model = createModel(library = listOf(libraryMangas[0].copy(lastRead = 100L)))
        awaitAssert({ model.state.value.library[category].orEmpty() }) { it.size == 1 }
        advanceUntilIdle()

        assertEquals(null, model.state.value.hero)
    }

    @Test
    fun `the hero is empty when no title has a next item`() = runTest(vt.scheduler) {
        coEvery { actions.getNextUnreadChapter(any()) } returns null
        val model = createModel(prefs = listOf(newUiOn), library = listOf(libraryMangas[0].copy(lastRead = 100L)))
        awaitAssert({ model.state.value.library[category].orEmpty() }) { it.size == 1 }
        advanceUntilIdle()

        assertEquals(null, model.state.value.hero)
    }

    @Test
    fun `the shown display mode follows the new interface switch`() = runTest(vt.scheduler) {
        val on = createModel(prefs = listOf(pref("pref_new_ui", true, false)))
        val off = createModel(prefs = listOf(pref("pref_new_ui", false, false)))

        assertEquals(LibraryDisplayMode.CardGrid, on.shownDisplayMode.value)
        assertEquals(LibraryDisplayMode.default, off.shownDisplayMode.value)
    }

    @Test
    fun `the settings sheet opens on the page that was asked for`() = runTest(vt.scheduler) {
        val model = createModel()

        model.showSettingsDialog()
        assertEquals(MangaLibraryScreenModel.Dialog.SettingsSheet(AllSettingsPage.FILTER), model.state.value.dialog)

        model.showSettingsDialog(AllSettingsPage.SORT)
        assertEquals(MangaLibraryScreenModel.Dialog.SettingsSheet(AllSettingsPage.SORT), model.state.value.dialog)
    }

    @Test
    fun `the settings sheet opens when the saved category index is too high`() = runTest(vt.scheduler) {
        val model = createModel(prefs = listOf(newUiOn))
        awaitAssert({ model.state.value.categories }) { it.isNotEmpty() }

        model.activeCategoryIndex = 5
        awaitAssert({ model.activeCategoryIndex }) { it == 5 }
        model.showSettingsDialog(AllSettingsPage.DISPLAY)

        val dialog = model.state.value.dialog as MangaLibraryScreenModel.Dialog.SettingsSheet
        assertEquals(model.state.value.categories.last().id, dialog.categoryId)
    }

    @Test
    fun `the settings sheet keeps the opened category after a filter empties it`() = runTest(vt.scheduler) {
        val second = Category(id = 2L, name = "Second", order = 1L, flags = 0L, hidden = false)
        val fresh = category.copy(
            flags = MangaLibrarySort(MangaLibrarySort.Type.TotalChapters, MangaLibrarySort.Direction.Descending).flag,
        )
        val secondItem = libraryMangas[1].copy(category = 2L)
        val libraryFlow = MutableStateFlow(listOf(libraryMangas[0], secondItem))
        val categoriesFlow = MutableStateFlow(listOf(category, second))
        val model = createModel(
            prefs = listOf(newUiOn),
            libraryFlow = libraryFlow,
            categoriesFlow = categoriesFlow,
        )
        awaitAssert({ model.state.value.library[category].orEmpty() }) { it.size == 1 }
        awaitAssert({ model.state.value.allCategories }) { it.size == 2 }

        model.showSettingsDialog(AllSettingsPage.SORT)
        val dialog = model.state.value.dialog as MangaLibraryScreenModel.Dialog.SettingsSheet
        assertEquals(0L, dialog.categoryId)

        // A filter drops every Default title, and the Default sort flags change.
        libraryFlow.value = listOf(secondItem)
        categoriesFlow.value = listOf(fresh, second)
        awaitAssert({ model.state.value.allCategories.firstOrNull { it.id == 0L }?.flags }) { it == fresh.flags }
        awaitAssert({ model.state.value.categories }) { list -> list.none { it.id == 0L } }

        assertEquals(fresh, model.state.value.settingsCategory(dialog))
    }

    @Test
    fun `the library count is the number of distinct titles`() = runTest(vt.scheduler) {
        val model = createModel()
        awaitAssert({ model.state.value.library[category].orEmpty() }) { it.size == ITEM_COUNT.toInt() }

        assertEquals(ITEM_COUNT.toInt(), model.state.value.libraryCount)
    }

    @Test
    fun `the hero next chapter is asked for again and can be gone`() = runTest(vt.scheduler) {
        coEvery { actions.getNextUnreadChapter(any()) } returns nextChapter
        val model = createModel(prefs = listOf(newUiOn), library = listOf(libraryMangas[0].copy(lastRead = 100L)))
        awaitAssert({ model.state.value.hero }) { it != null }

        assertEquals(nextChapter, model.heroNextChapter())

        coEvery { actions.getNextUnreadChapter(any()) } returns null
        assertEquals(null, model.heroNextChapter())
    }

    @Test
    fun `totals ignore the filters and the search`() = runTest(vt.scheduler) {
        val model = createModel(
            prefs = listOf(newUiOn, pref("pref_filter_library_unread_v2", TriState.ENABLED_IS, TriState.DISABLED)),
            library = libraryMangas.take(4),
            unfiltered = libraryMangas,
        )
        awaitAssert({ model.state.value.categoryTotals }) { it.isNotEmpty() }
        awaitAssert({ model.state.value.library[category].orEmpty() }) { it.size == 4 }

        assertEquals(ShownCount(4, 10), model.state.value.sheetInfo(category).count)
        assertEquals(libraryMangas.take(SHEET_COVERS).map { it.manga.asMangaCover() }, model.state.value.covers)
        val covers = model.state.value.covers

        model.search("Title 2")
        advanceTimeBy(SEARCH_DEBOUNCE_MILLIS + 1)
        awaitAssert({ model.state.value.library[category].orEmpty() }) { it.size == 1 }

        assertEquals(ShownCount(1, 10), model.state.value.sheetInfo(category).count)
        assertEquals(covers, model.state.value.covers)

        val small = createModel(
            prefs = listOf(newUiOn),
            library = libraryMangas.take(3),
            unfiltered = libraryMangas.take(3),
        )
        awaitAssert({ small.state.value.covers.size }) { it == 3 }
    }

    @Test
    fun `without the new interface there are no totals or covers`() = runTest(vt.scheduler) {
        val model = createModel(
            tracks = mapOf(1L to listOf(track(1L).copy(score = 8.0))),
            trackers = listOf(scoringTracker()),
        )
        awaitAssert({ model.state.value.library[category].orEmpty() }) { it.size == ITEM_COUNT.toInt() }
        advanceUntilIdle()

        assertEquals(emptyMap<Long, Int>(), model.state.value.categoryTotals)
        assertEquals(emptyList<Any>(), model.state.value.covers)
    }

    @Test
    fun `each sort order matches its words`() = runTest(vt.scheduler) {
        // Title 1 has no unread chapter, Title 2 has no chapter, and only Title 3 has a score.
        val library = listOf(
            libraryMangas[0].copy(totalChapters = 5L, readCount = 5L),
            libraryMangas[1].copy(totalChapters = 0L, readCount = 0L),
            libraryMangas[2].copy(totalChapters = 8L, readCount = 1L),
        )

        suspend fun firstAndLast(type: MangaLibrarySort.Type): Pair<Long, Long> {
            val sorted = category.copy(flags = MangaLibrarySort(type, MangaLibrarySort.Direction.Ascending).flag)
            val model = createModel(
                prefs = listOf(newUiOn),
                tracks = mapOf(3L to listOf(track(3L).copy(score = 8.0))),
                trackers = listOf(scoringTracker()),
                library = library,
                category = sorted,
            )
            awaitAssert({ model.state.value.library[sorted].orEmpty() }) { it.size == 3 }
            advanceUntilIdle()
            val items = model.state.value.library[sorted].orEmpty()
            return items.first().libraryManga.id to items.last().libraryManga.id
        }

        // Titles with no unread chapter go last under "Fewest first".
        assertEquals(3L, firstAndLast(MangaLibrarySort.Type.UnreadCount).first)
        // A title with no chapter comes first under "Fewest first".
        assertEquals(2L to 3L, firstAndLast(MangaLibrarySort.Type.TotalChapters))
        // An unscored title comes first under "Lowest first".
        assertEquals(3L, firstAndLast(MangaLibrarySort.Type.TrackerMean).second)
    }

    private fun scoringTracker(): BaseTracker {
        val service = mockk<MangaTracker>()
        every { service.get10PointScore(any()) } answers { firstArg<MangaTrack>().score }
        return mockk<BaseTracker> {
            every { id } returns TRACKER_ID
            every { mangaService } returns service
        }
    }

    private val nextChapter = Chapter.create().copy(id = 5L, mangaId = 1L, name = "Next one", chapterNumber = 2.0)

    private class CountingMap<K, V>(private val delegate: Map<K, V>) : Map<K, V> by delegate {
        val entriesReads = AtomicInteger()
        override val entries: Set<Map.Entry<K, V>>
            get() {
                entriesReads.incrementAndGet()
                return delegate.entries
            }
    }

    private fun pref(key: String, value: TriState, default: TriState) =
        InMemoryPreferenceStore.InMemoryPreference(key = key, data = value, defaultValue = default)

    private fun pref(key: String, value: Boolean, default: Boolean) =
        InMemoryPreferenceStore.InMemoryPreference(key = key, data = value, defaultValue = default)

    private fun track(mangaId: Long) = MangaTrack(
        id = mangaId,
        mangaId = mangaId,
        trackerId = TRACKER_ID,
        remoteId = 0L,
        libraryId = null,
        title = "",
        lastChapterRead = 0.0,
        totalChapters = 0L,
        status = 0L,
        score = 0.0,
        remoteUrl = "",
        startDate = 0L,
        finishDate = 0L,
        private = false,
    )

    private fun createModel(
        prefs: List<InMemoryPreferenceStore.InMemoryPreference<*>> = emptyList(),
        tracks: Map<Long, List<MangaTrack>> = emptyMap(),
        trackers: List<BaseTracker> = emptyList(),
        library: List<LibraryManga> = libraryMangas,
        unfiltered: List<LibraryManga> = library,
        category: Category = this.category,
        libraryFlow: Flow<List<LibraryManga>>? = null,
        categoriesFlow: Flow<List<Category>> = flowOf(listOf(category)),
    ): MangaLibraryScreenModel {
        val getLibraryManga = mockk<GetLibraryManga>()
        every { getLibraryManga.subscribe(any()) } returns (libraryFlow ?: flowOf(library))
        every { getLibraryManga.subscribe(LibraryFilter()) } returns (libraryFlow ?: flowOf(unfiltered))

        val getCategories = mockk<GetVisibleMangaCategories>()
        every { getCategories.subscribe() } returns categoriesFlow

        val getTracksPerManga = mockk<GetTracksPerManga>()
        every { getTracksPerManga.subscribe() } returns flowOf(tracks)

        val trackerManager = mockk<TrackerManager>()
        every { trackerManager.loggedInTrackersFlow() } returns flowOf(trackers)
        every { trackerManager.getAll(any()) } returns trackers

        val downloadCache = mockk<MangaDownloadCache>()
        every { downloadCache.changes } returns downloadChanges

        val downloadManager = mockk<MangaDownloadManager>()
        every { downloadManager.getDownloadCount(any()) } answers {
            downloadCountCalls.incrementAndGet()
            downloadCountFor(firstArg<Manga>().id)
        }

        val store = InMemoryPreferenceStore(prefs.asSequence())
        return MangaLibraryScreenModel(
            getLibraryManga = getLibraryManga,
            getCategories = getCategories,
            actions = actions,
            getTracksPerManga = getTracksPerManga,
            preferences = BasePreferences(mockk<Context>(relaxed = true), store),
            libraryPreferences = LibraryPreferences(store),
            uiPreferences = UiPreferences(store),
            sourceManager = sourceManager,
            downloadManager = downloadManager,
            downloadCache = downloadCache,
            trackerManager = trackerManager,
            ioDispatcher = vt.io,
        )
    }

    private companion object {
        const val ITEM_COUNT = 10L
        const val TRACKER_ID = 1L
    }
}
