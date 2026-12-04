package eu.kanade.tachiyomi.ui.browse.anime.source.browse

import androidx.lifecycle.ViewModelStore
import androidx.paging.AsyncPagingDataDiffer
import androidx.paging.PagingSource
import androidx.paging.PagingState
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListUpdateCallback
import eu.kanade.domain.entries.anime.interactor.UpdateAnime
import eu.kanade.domain.source.service.SourcePreferences
import eu.kanade.domain.ui.UiPreferences
import eu.kanade.tachiyomi.animesource.model.SAnime
import eu.kanade.tachiyomi.data.cache.AnimeBackgroundCache
import eu.kanade.tachiyomi.data.cache.AnimeCoverCache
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
import tachiyomi.domain.category.anime.interactor.GetAnimeCategories
import tachiyomi.domain.category.model.Category
import tachiyomi.domain.entries.anime.interactor.GetAnime
import tachiyomi.domain.entries.anime.model.Anime
import tachiyomi.domain.entries.anime.model.AnimeUpdate
import tachiyomi.domain.library.service.LibraryPreferences
import java.util.concurrent.atomic.AtomicInteger

@OptIn(ExperimentalCoroutinesApi::class)
class BrowseAnimeSourceSubscriptionTest {

    private val vt = VirtualTime()

    @BeforeEach
    fun setUp() = vt.setUpMain()

    @AfterEach
    fun tearDown() = vt.tearDownMain()

    @Test
    fun `rows release database subscriptions when no row is visible`() = runTest(vt.scheduler) {
        val persisted = Anime.create().copy(id = 7L, source = 1L, url = "/7", title = "Stored title")
        val database = MutableStateFlow(persisted)
        val active = AtomicInteger()
        val started = Channel<Unit>(Channel.UNLIMITED)
        val stopped = Channel<Unit>(Channel.UNLIMITED)
        val changes = flow<Anime?> {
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
            diffCallback = object : DiffUtil.ItemCallback<StateFlow<Anime>>() {
                override fun areItemsTheSame(oldItem: StateFlow<Anime>, newItem: StateFlow<Anime>) =
                    oldItem.value.id == newItem.value.id
                override fun areContentsTheSame(oldItem: StateFlow<Anime>, newItem: StateFlow<Anime>) =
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
            model.animePagerFlowFlow.flatMapLatest { it }.collectLatest { differ.submitData(it) }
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
    fun `removing anime keeps cached artwork until undo closes`() = runTest(vt.scheduler) {
        val anime = Anime.create().copy(id = 7L, source = 1L, url = "/7", favorite = true)
        val coverCache = mockk<AnimeCoverCache>(relaxed = true)
        val backgroundCache = mockk<AnimeBackgroundCache>(relaxed = true)
        val updateAnime = mockk<UpdateAnime>(relaxed = true)
        coEvery { updateAnime.await(any()) } returns true
        val uiPreferences = UiPreferences(InMemoryPreferenceStore()).also { it.newUi().set(true) }
        val store = ViewModelStore()
        try {
            val model = store.create {
                createModel(
                    anime,
                    emptyFlow(),
                    updateAnime = updateAnime,
                    uiPreferences = uiPreferences,
                    coverCache = coverCache,
                    backgroundCache = backgroundCache,
                )
            }
            model.artworkCleanupScopeOverride = backgroundScope
            model.artworkCleanupDispatcherOverride = StandardTestDispatcher(testScheduler)
            model.removeAnimeFromLibrary(anime)
            advanceUntilIdle()

            coVerify { updateAnime.await(match { it.favorite == false && it.dateAdded == 0L }) }
            verify(exactly = 0) { coverCache.deleteFromCache(any(), true) }
            verify(exactly = 0) { backgroundCache.deleteFromCache(any(), true) }
        } finally {
            store.clear()
        }
    }

    @Test
    fun `replacing a removed anime finalizes its artwork once`() = runTest(vt.scheduler) {
        val first = Anime.create().copy(id = 7L, source = 1L, url = "/7", favorite = true)
        val second = Anime.create().copy(id = 8L, source = 1L, url = "/8", favorite = true, dateAdded = 123L)
        val stored = mutableMapOf(first.id to first, second.id to second)
        val coverCache = mockk<AnimeCoverCache>(relaxed = true)
        val backgroundCache = mockk<AnimeBackgroundCache>(relaxed = true)
        val updateAnime = mockk<UpdateAnime>()
        coEvery { updateAnime.await(any()) } coAnswers {
            val update = firstArg<AnimeUpdate>()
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
                    updateAnime = updateAnime,
                    uiPreferences = uiPreferences,
                    coverCache = coverCache,
                    backgroundCache = backgroundCache,
                    storedAnime = stored::get,
                )
            }
            model.artworkCleanupScopeOverride = backgroundScope
            model.artworkCleanupDispatcherOverride = StandardTestDispatcher(testScheduler)

            model.removeAnimeFromLibrary(first)
            advanceUntilIdle()
            model.removeAnimeFromLibrary(second)
            advanceUntilIdle()
            runCurrent()

            verify(exactly = 1) { coverCache.deleteFromCache(match { it.id == first.id }, true) }
            verify(exactly = 1) { backgroundCache.deleteFromCache(match { it.id == first.id }, true) }
            verify(exactly = 0) { coverCache.deleteFromCache(match { it.id == second.id }, true) }

            val currentUndo = checkNotNull(model.state.value.undoAction)
            model.undoAnimeLibraryChange(currentUndo.token)
            advanceUntilIdle()
            assertEquals(second, stored[second.id])
            assertNull(model.state.value.undoAction)
        } finally {
            store.clear()
        }
    }

    @Test
    fun `screen exit clears an added anime undo action`() = runTest(vt.scheduler) {
        val anime = Anime.create().copy(id = 7L, source = 1L, url = "/7", favorite = false)
        val updateAnime = mockk<UpdateAnime>(relaxed = true)
        coEvery { updateAnime.awaitWithCategories(any(), any()) } returns true
        val uiPreferences = UiPreferences(InMemoryPreferenceStore()).also { it.newUi().set(true) }
        val store = ViewModelStore()
        try {
            val model = store.create {
                createModel(anime, emptyFlow(), updateAnime = updateAnime, uiPreferences = uiPreferences)
            }
            model.addAnimeToLibrary(anime)
            advanceUntilIdle()
            assertTrue(model.state.value.undoAction is BrowseAnimeSourceScreenModel.UndoAction.Added)

            model.onBrowseScreenExited()

            assertNull(model.state.value.undoAction)
        } finally {
            store.clear()
        }
    }

    @Test
    fun `older anime cleanup waits for the remove window on a new screen`() = runTest(vt.scheduler) {
        val anime = Anime.create().copy(id = 7L, source = 1L, url = "/7", favorite = true)
        var stored = anime
        val coverCache = mockk<AnimeCoverCache>(relaxed = true)
        val updateAnime = mockk<UpdateAnime>()
        fun persist(update: AnimeUpdate): Boolean {
            stored = stored.copy(
                favorite = update.favorite ?: stored.favorite,
                dateAdded = update.dateAdded ?: stored.dateAdded,
            )
            return true
        }
        coEvery { updateAnime.await(any()) } coAnswers { persist(firstArg()) }
        coEvery { updateAnime.awaitWithCategories(any(), any()) } coAnswers { persist(firstArg()) }
        val uiPreferences = UiPreferences(InMemoryPreferenceStore()).also { it.newUi().set(true) }
        val cleanupScheduler = TestCoroutineScheduler()
        val cleanupDispatcher = StandardTestDispatcher(cleanupScheduler)
        val cleanupScope = CoroutineScope(cleanupDispatcher)
        val firstStore = ViewModelStore()
        val reopenedStore = ViewModelStore()
        fun open(store: ViewModelStore) = store.create {
                createModel(
                    anime,
                    emptyFlow(),
                    updateAnime = updateAnime,
                    uiPreferences = uiPreferences,
                    coverCache = coverCache,
                    storedAnime = { stored },
                )
        }.also { model ->
            model.artworkCleanupScopeOverride = cleanupScope
            model.artworkCleanupDispatcherOverride = cleanupDispatcher
        }
        try {
            val firstModel = open(firstStore)
            firstModel.removeAnimeFromLibrary(stored)
            runCurrent()
            firstStore.clear()

            val model = open(reopenedStore)
            model.addAnimeToLibrary(stored)
            runCurrent()
            model.removeAnimeFromLibrary(stored)
            runCurrent()

            cleanupScheduler.runCurrent()
            assertTrue(model.state.value.undoAction is BrowseAnimeSourceScreenModel.UndoAction.Removed)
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
    fun `undo add restores stored anime categories and clears date added`() = runTest(vt.scheduler) {
        val anime = Anime.create().copy(id = 7L, source = 1L, url = "/7")
        var stored = anime
        var categoryIds = listOf(1L)
        val categories = mockk<GetAnimeCategories>()
        coEvery { categories.await(anime.id) } coAnswers {
            categoryIds.map { id -> Category(id, "Category", order = 0, flags = 0, hidden = false) }
        }
        val updateAnime = mockk<UpdateAnime>()
        coEvery { updateAnime.awaitWithCategories(any(), any()) } coAnswers {
            val update = firstArg<AnimeUpdate>()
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
                    anime,
                    emptyFlow(),
                    updateAnime = updateAnime,
                    uiPreferences = uiPreferences,
                    storedAnime = { stored },
                    getCategories = categories,
                )
            }
            model.addAnimeToLibrary(anime, listOf(2L))
            runCurrent()
            assertTrue(stored.favorite)
            assertEquals(listOf(2L), categoryIds)

            model.undoAnimeLibraryChange(checkNotNull(model.state.value.undoAction).token)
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
        val source = Anime.create().copy(source = 7L)
        val previousTime = 10L
        preferences.lastUsedAnimeSource().set(4L)
        preferences.lastUsedAnimeSourceTime().set(previousTime)

        val store = ViewModelStore()
        try {
            store.create { createModel(source, emptyFlow(), preferences, incognito = true) }
            assertEquals(4L, preferences.lastUsedAnimeSource().get())
            assertEquals(previousTime, preferences.lastUsedAnimeSourceTime().get())
        } finally {
            store.clear()
        }

        val normalStore = ViewModelStore()
        try {
            normalStore.create { createModel(source, emptyFlow(), preferences, incognito = false) }
            assertEquals(7L, preferences.lastUsedAnimeSource().get())
            assertTrue(preferences.lastUsedAnimeSourceTime().get() > previousTime)
        } finally {
            normalStore.clear()
        }
    }

    private suspend fun receiveSignal(channel: Channel<Unit>) = withContext(Dispatchers.Default) {
        withTimeout(5_000) { channel.receive() }
    }

    private fun createModel(
        persisted: Anime,
        changes: Flow<Anime?>,
        preferences: SourcePreferences = SourcePreferences(InMemoryPreferenceStore()),
        incognito: Boolean = true,
        updateAnime: UpdateAnime = mockk(relaxed = true),
        uiPreferences: UiPreferences = UiPreferences(InMemoryPreferenceStore()),
        coverCache: AnimeCoverCache = mockk(relaxed = true),
        backgroundCache: AnimeBackgroundCache = mockk(relaxed = true),
        storedAnime: (Long) -> Anime? = { id -> persisted.takeIf { it.id == id } },
        getCategories: GetAnimeCategories = mockk(relaxed = true),
    ): BrowseAnimeSourceScreenModel {
        val remote = SAnime.create().apply {
            url = persisted.url
            title = "Source title"
        }
        return BrowseAnimeSourceScreenModel(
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
            backgroundCache = backgroundCache,
            getRemoteAnime = mockk {
                every { subscribe(any(), any(), any()) } answers {
                    object : PagingSource<Long, SAnime>() {
                        override suspend fun load(params: LoadParams<Long>): LoadResult<Long, SAnime> =
                            LoadResult.Page(listOf(remote), null, null)
                        override fun getRefreshKey(state: PagingState<Long, SAnime>): Long? = null
                    }
                }
            },
            getDuplicateAnimelibAnime = mockk(relaxed = true),
            getCategories = getCategories,
            setAnimeDefaultEpisodeFlags = mockk(relaxed = true),
            getAnime = GetAnime(
                mockk {
                    every { getAnimeByUrlAndSourceIdAsFlow(persisted.url, persisted.source) } returns changes
                    coEvery { getAnimeById(any()) } coAnswers { checkNotNull(storedAnime(firstArg())) }
                },
            ),
            networkToLocalAnime = mockk {
                coEvery { await(any()) } returns persisted.copy(title = "Source title")
            },
            updateAnime = updateAnime,
            addTracks = mockk(relaxed = true),
            getIncognitoState = mockk { every { await(any()) } returns incognito },
            getFavorites = mockk { every { subscribe(any()) } returns emptyFlow() },
        )
    }
}
