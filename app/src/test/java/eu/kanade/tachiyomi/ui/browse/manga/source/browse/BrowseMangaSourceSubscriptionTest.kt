package eu.kanade.tachiyomi.ui.browse.manga.source.browse

import androidx.lifecycle.ViewModelStore
import androidx.paging.AsyncPagingDataDiffer
import androidx.paging.PagingSource
import androidx.paging.PagingState
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListUpdateCallback
import eu.kanade.domain.entries.manga.interactor.UpdateManga
import eu.kanade.domain.source.service.SourcePreferences
import eu.kanade.domain.ui.UiPreferences
import eu.kanade.tachiyomi.data.cache.MangaCoverCache
import eu.kanade.tachiyomi.source.model.SManga
import eu.kanade.tachiyomi.test.VirtualTime
import eu.kanade.tachiyomi.test.create
import eu.kanade.tachiyomi.ui.updates.InMemoryPreferenceStore
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestCoroutineScheduler
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import tachiyomi.domain.category.manga.interactor.GetMangaCategories
import tachiyomi.domain.category.model.Category
import tachiyomi.domain.entries.manga.interactor.GetManga
import tachiyomi.domain.entries.manga.model.Manga
import tachiyomi.domain.entries.manga.model.MangaUpdate
import tachiyomi.domain.library.service.LibraryPreferences
import java.util.concurrent.atomic.AtomicInteger

@OptIn(ExperimentalCoroutinesApi::class)
class BrowseMangaSourceSubscriptionTest {

    private val vt = VirtualTime()

    @BeforeEach
    fun setUp() = vt.setUpMain()

    @AfterEach
    fun tearDown() = vt.tearDownMain()

    @Test
    fun `rows release database subscriptions when no row is visible`() = runTest(vt.scheduler) {
        val persisted = Manga.create().copy(id = 7L, source = 1L, url = "/7", title = "Stored title")
        val database = MutableStateFlow(persisted)
        val active = AtomicInteger()
        val started = Channel<Unit>(Channel.UNLIMITED)
        val stopped = Channel<Unit>(Channel.UNLIMITED)
        val changes = flow<Manga?> {
            active.incrementAndGet()
            started.send(Unit)
            try {
                database.collect { emit(it) }
            } finally {
                active.decrementAndGet()
                stopped.trySend(Unit)
            }
        }
        val store = ViewModelStore()
        val model = store.create { createModel(persisted, changes) }
        val differ = AsyncPagingDataDiffer(
            diffCallback = object : DiffUtil.ItemCallback<StateFlow<Manga>>() {
                override fun areItemsTheSame(oldItem: StateFlow<Manga>, newItem: StateFlow<Manga>) =
                    oldItem.value.id == newItem.value.id
                override fun areContentsTheSame(oldItem: StateFlow<Manga>, newItem: StateFlow<Manga>) =
                    oldItem.value == newItem.value
            },
            updateCallback = object : ListUpdateCallback {
                override fun onInserted(position: Int, count: Int) = Unit
                override fun onRemoved(position: Int, count: Int) = Unit
                override fun onMoved(fromPosition: Int, toPosition: Int) = Unit
                override fun onChanged(position: Int, count: Int, payload: Any?) = Unit
            },
            mainDispatcher = Dispatchers.Unconfined,
            workerDispatcher = Dispatchers.Unconfined,
        )
        val presented = CompletableDeferred<Unit>()
        val presentationJob = backgroundScope.launch(Dispatchers.Unconfined) {
            differ.onPagesUpdatedFlow.collect {
                if (differ.itemCount > 0) presented.complete(Unit)
            }
        }
        val pagingJob = backgroundScope.launch(Dispatchers.Unconfined) {
            model.mangaPagerFlowFlow.flatMapLatest { it }.collectLatest { differ.submitData(it) }
        }
        var rowJob: Job? = null
        try {
            withContext(Dispatchers.Default) { withTimeout(5_000) { presented.await() } }
            receiveSignal(started)
            val row = differ.snapshot().items.single()
            assertEquals("Stored title", row.value.title)
            assertEquals(false, row.value.favorite)
            assertEquals(0, active.get(), "An offscreen row must not hold a database subscription")
            receiveSignal(stopped)

            rowJob = backgroundScope.launch(Dispatchers.Unconfined) { row.collect {} }
            receiveSignal(started)
            assertEquals(1, active.get())
            database.value = persisted.copy(favorite = true, title = "Library title")
            withContext(Dispatchers.Default) {
                withTimeout(5_000) { row.first { it.favorite && it.title == "Library title" } }
            }

            rowJob.cancelAndJoin()
            receiveSignal(stopped)
            assertEquals(0, active.get())
        } finally {
            rowJob?.cancelAndJoin()
            pagingJob.cancelAndJoin()
            presentationJob.cancelAndJoin()
            store.clear()
        }
    }

    @Test
    fun `removing manga keeps cached artwork until undo closes`() = runTest(vt.scheduler) {
        val manga = Manga.create().copy(id = 7L, source = 1L, url = "/7", favorite = true)
        val coverCache = mockk<MangaCoverCache>(relaxed = true)
        val updateManga = mockk<UpdateManga>(relaxed = true)
        coEvery { updateManga.await(any()) } returns true
        val uiPreferences = UiPreferences(InMemoryPreferenceStore()).also { it.newUi().set(true) }
        val store = ViewModelStore()
        try {
            val model = store.create {
                createModel(
                    manga,
                    emptyFlow(),
                    updateManga = updateManga,
                    uiPreferences = uiPreferences,
                    coverCache = coverCache,
                )
            }
            model.artworkCleanupScopeOverride = backgroundScope
            model.artworkCleanupDispatcherOverride = StandardTestDispatcher(testScheduler)
            model.removeMangaFromLibrary(manga)
            advanceUntilIdle()

            coVerify { updateManga.await(match { it.favorite == false && it.dateAdded == 0L }) }
            verify(exactly = 0) { coverCache.deleteFromCache(any(), true) }
        } finally {
            store.clear()
        }
    }

    @Test
    fun `replacing a removed manga finalizes its artwork once`() = runTest(vt.scheduler) {
        val first = Manga.create().copy(id = 7L, source = 1L, url = "/7", favorite = true)
        val second = Manga.create().copy(id = 8L, source = 1L, url = "/8", favorite = true, dateAdded = 123L)
        val stored = mutableMapOf(first.id to first, second.id to second)
        val coverCache = mockk<MangaCoverCache>(relaxed = true)
        val updateManga = mockk<UpdateManga>()
        coEvery { updateManga.await(any()) } coAnswers {
            val update = firstArg<MangaUpdate>()
            val current = checkNotNull(stored[update.id])
            stored[update.id] = current.copy(
                favorite = update.favorite ?: current.favorite,
                dateAdded = update.dateAdded ?: current.dateAdded,
            )
            true
        }
        val uiPreferences = UiPreferences(InMemoryPreferenceStore()).also { it.newUi().set(true) }
        val store = ViewModelStore()
        try {
            val model = store.create {
                createModel(
                    first,
                    emptyFlow(),
                    updateManga = updateManga,
                    uiPreferences = uiPreferences,
                    coverCache = coverCache,
                    storedManga = stored::get,
                )
            }
            model.artworkCleanupScopeOverride = backgroundScope
            model.artworkCleanupDispatcherOverride = StandardTestDispatcher(testScheduler)

            model.removeMangaFromLibrary(first)
            advanceUntilIdle()
            model.removeMangaFromLibrary(second)
            advanceUntilIdle()
            runCurrent()

            verify(exactly = 1) { coverCache.deleteFromCache(match { it.id == first.id }, true) }
            verify(exactly = 0) { coverCache.deleteFromCache(match { it.id == second.id }, true) }

            val currentUndo = checkNotNull(model.state.value.undoAction)
            model.undoMangaLibraryChange(currentUndo.token)
            advanceUntilIdle()
            assertEquals(second, stored[second.id])
            assertNull(model.state.value.undoAction)
        } finally {
            store.clear()
        }
    }

    @Test
    fun `screen exit clears an added manga undo action`() = runTest(vt.scheduler) {
        val manga = Manga.create().copy(id = 7L, source = 1L, url = "/7", favorite = false)
        val updateManga = mockk<UpdateManga>(relaxed = true)
        coEvery { updateManga.awaitWithCategories(any(), any()) } returns true
        val uiPreferences = UiPreferences(InMemoryPreferenceStore()).also { it.newUi().set(true) }
        val store = ViewModelStore()
        try {
            val model = store.create {
                createModel(manga, emptyFlow(), updateManga = updateManga, uiPreferences = uiPreferences)
            }
            model.addMangaToLibrary(manga)
            advanceUntilIdle()
            assertTrue(model.state.value.undoAction is BrowseMangaSourceScreenModel.UndoAction.Added)

            model.onBrowseScreenExited()

            assertNull(model.state.value.undoAction)
        } finally {
            store.clear()
        }
    }

    @Test
    fun `older manga cleanup waits for the remove window on a new screen`() = runTest(vt.scheduler) {
        val manga = Manga.create().copy(id = 7L, source = 1L, url = "/7", favorite = true)
        var stored = manga
        val coverCache = mockk<MangaCoverCache>(relaxed = true)
        val updateManga = mockk<UpdateManga>()
        fun persist(update: MangaUpdate): Boolean {
            stored = stored.copy(
                favorite = update.favorite ?: stored.favorite,
                dateAdded = update.dateAdded ?: stored.dateAdded,
            )
            return true
        }
        coEvery { updateManga.await(any()) } coAnswers { persist(firstArg()) }
        coEvery { updateManga.awaitWithCategories(any(), any()) } coAnswers { persist(firstArg()) }
        val uiPreferences = UiPreferences(InMemoryPreferenceStore()).also { it.newUi().set(true) }
        val cleanupScheduler = TestCoroutineScheduler()
        val cleanupDispatcher = StandardTestDispatcher(cleanupScheduler)
        val cleanupScope = CoroutineScope(cleanupDispatcher)
        val firstStore = ViewModelStore()
        val reopenedStore = ViewModelStore()
        fun open(store: ViewModelStore) = store.create {
                createModel(
                    manga,
                    emptyFlow(),
                    updateManga = updateManga,
                    uiPreferences = uiPreferences,
                    coverCache = coverCache,
                    storedManga = { stored },
                )
        }.also { model ->
            model.artworkCleanupScopeOverride = cleanupScope
            model.artworkCleanupDispatcherOverride = cleanupDispatcher
        }
        try {
            val firstModel = open(firstStore)
            firstModel.removeMangaFromLibrary(stored)
            runCurrent()
            firstStore.clear()

            val model = open(reopenedStore)
            model.addMangaToLibrary(stored)
            runCurrent()
            model.removeMangaFromLibrary(stored)
            runCurrent()

            cleanupScheduler.runCurrent()
            assertTrue(model.state.value.undoAction is BrowseMangaSourceScreenModel.UndoAction.Removed)
            verify(exactly = 0) { coverCache.deleteFromCache(any(), true) }

            model.onBrowseScreenExited()
            cleanupScheduler.runCurrent()
            assertNull(model.state.value.undoAction)
            verify(exactly = 1) { coverCache.deleteFromCache(any(), true) }
        } finally {
            firstStore.clear()
            reopenedStore.clear()
            cleanupScope.cancel()
        }
    }

    @Test
    fun `undo add restores stored manga categories and clears date added`() = runTest(vt.scheduler) {
        val manga = Manga.create().copy(id = 7L, source = 1L, url = "/7")
        var stored = manga
        var categoryIds = listOf(1L)
        val categories = mockk<GetMangaCategories>()
        coEvery { categories.await(manga.id) } coAnswers {
            categoryIds.map { id -> Category(id, "Category", order = 0, flags = 0, hidden = false) }
        }
        val updateManga = mockk<UpdateManga>()
        coEvery { updateManga.awaitWithCategories(any(), any()) } coAnswers {
            val update = firstArg<MangaUpdate>()
            stored = stored.copy(
                favorite = checkNotNull(update.favorite),
                dateAdded = checkNotNull(update.dateAdded),
            )
            categoryIds = secondArg()
            true
        }
        val uiPreferences = UiPreferences(InMemoryPreferenceStore()).also { it.newUi().set(true) }
        val store = ViewModelStore()
        try {
            val model = store.create {
                createModel(
                    manga,
                    emptyFlow(),
                    updateManga = updateManga,
                    uiPreferences = uiPreferences,
                    storedManga = { stored },
                    getCategories = categories,
                )
            }
            model.addMangaToLibrary(manga, listOf(2L))
            runCurrent()
            assertTrue(stored.favorite)
            assertEquals(listOf(2L), categoryIds)

            model.undoMangaLibraryChange(checkNotNull(model.state.value.undoAction).token)
            runCurrent()
            assertEquals(false, stored.favorite)
            assertEquals(0L, stored.dateAdded)
            assertEquals(listOf(1L), categoryIds)
        } finally {
            store.clear()
        }
    }

    @Test
    fun `only a non-incognito visit updates the last used source time`() {
        val preferences = SourcePreferences(InMemoryPreferenceStore())
        val source = Manga.create().copy(source = 7L)
        val previousTime = 10L
        preferences.lastUsedMangaSource().set(4L)
        preferences.lastUsedMangaSourceTime().set(previousTime)

        val store = ViewModelStore()
        try {
            store.create { createModel(source, emptyFlow(), preferences, incognito = true) }
            assertEquals(4L, preferences.lastUsedMangaSource().get())
            assertEquals(previousTime, preferences.lastUsedMangaSourceTime().get())
        } finally {
            store.clear()
        }

        val normalStore = ViewModelStore()
        try {
            normalStore.create { createModel(source, emptyFlow(), preferences, incognito = false) }
            assertEquals(7L, preferences.lastUsedMangaSource().get())
            assertTrue(preferences.lastUsedMangaSourceTime().get() > previousTime)
        } finally {
            normalStore.clear()
        }
    }

    private suspend fun receiveSignal(channel: Channel<Unit>) = withContext(Dispatchers.Default) {
        withTimeout(5_000) { channel.receive() }
    }

    private fun createModel(
        persisted: Manga,
        changes: Flow<Manga?>,
        preferences: SourcePreferences = SourcePreferences(InMemoryPreferenceStore()),
        incognito: Boolean = true,
        updateManga: UpdateManga = mockk(relaxed = true),
        uiPreferences: UiPreferences = UiPreferences(InMemoryPreferenceStore()),
        coverCache: MangaCoverCache = mockk(relaxed = true),
        storedManga: (Long) -> Manga? = { id -> persisted.takeIf { it.id == id } },
        getCategories: GetMangaCategories = mockk(relaxed = true),
    ): BrowseMangaSourceScreenModel {
        val remote = SManga.create().apply {
            url = persisted.url
            title = "Source title"
        }
        return BrowseMangaSourceScreenModel(
            sourceId = persisted.source,
            listingQuery = "query",
            sourceManager = mockk(relaxed = true) {
                every { getOrStub(any()) } returns
                    mockk(relaxed = true) { every { id } returns persisted.source }
            },
            sourcePreferences = preferences,
            libraryPreferences = LibraryPreferences(InMemoryPreferenceStore()),
            uiPreferences = uiPreferences,
            coverCache = coverCache,
            getRemoteManga = mockk {
                every { subscribe(any(), any(), any()) } answers {
                    object : PagingSource<Long, SManga>() {
                        override suspend fun load(params: LoadParams<Long>): LoadResult<Long, SManga> =
                            LoadResult.Page(listOf(remote), null, null)
                        override fun getRefreshKey(state: PagingState<Long, SManga>): Long? = null
                    }
                }
            },
            getDuplicateLibraryManga = mockk(relaxed = true),
            getCategories = getCategories,
            setMangaDefaultChapterFlags = mockk(relaxed = true),
            getManga = GetManga(
                mockk {
                    every { getMangaByUrlAndSourceIdAsFlow(persisted.url, persisted.source) } returns changes
                    coEvery { getMangaById(any()) } coAnswers { checkNotNull(storedManga(firstArg())) }
                },
            ),
            networkToLocalManga = mockk {
                coEvery { await(any()) } returns persisted.copy(title = "Source title")
            },
            updateManga = updateManga,
            addTracks = mockk(relaxed = true),
            getIncognitoState = mockk { every { await(any()) } returns incognito },
            getFavorites = mockk { every { subscribe(any()) } returns emptyFlow() },
        )
    }
}
