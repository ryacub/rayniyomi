package eu.kanade.tachiyomi.ui.browse.globalsearch

import eu.kanade.domain.base.BasePreferences
import eu.kanade.domain.source.anime.interactor.GetAnimeIncognitoState
import eu.kanade.domain.source.model.RecentSearch
import eu.kanade.domain.source.service.SourcePreferences
import eu.kanade.tachiyomi.animesource.AnimeCatalogueSource
import eu.kanade.tachiyomi.animesource.AnimeSource
import eu.kanade.tachiyomi.animesource.model.AnimeFilterList
import eu.kanade.tachiyomi.animesource.model.AnimesPage
import eu.kanade.tachiyomi.animesource.model.SAnime
import eu.kanade.tachiyomi.animesource.online.AnimeHttpSource
import eu.kanade.tachiyomi.extension.anime.AnimeExtensionManager
import eu.kanade.tachiyomi.extension.anime.model.AnimeExtension
import eu.kanade.tachiyomi.extension.manga.MangaExtensionManager
import eu.kanade.tachiyomi.extension.manga.model.MangaExtension
import eu.kanade.tachiyomi.source.CatalogueSource
import eu.kanade.tachiyomi.source.model.FilterList
import eu.kanade.tachiyomi.source.model.MangasPage
import eu.kanade.tachiyomi.source.model.SManga
import eu.kanade.tachiyomi.test.VirtualTime
import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
import io.mockk.spyk
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertInstanceOf
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import tachiyomi.core.common.preference.InMemoryPreferenceStore
import tachiyomi.core.common.preference.Preference
import tachiyomi.domain.entries.anime.interactor.GetAnime
import tachiyomi.domain.entries.anime.interactor.NetworkToLocalAnime
import tachiyomi.domain.entries.anime.model.Anime
import tachiyomi.domain.entries.manga.interactor.GetManga
import tachiyomi.domain.entries.manga.interactor.NetworkToLocalManga
import tachiyomi.domain.entries.manga.model.Manga
import tachiyomi.domain.source.anime.model.StubAnimeSource
import tachiyomi.domain.source.anime.service.AnimeSourceManager
import tachiyomi.domain.source.manga.service.MangaSourceManager
import java.io.IOException
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger

@OptIn(ExperimentalCoroutinesApi::class)
class GlobalSearchScreenModelTest {

    private val vt = VirtualTime()

    private var clock = 1_000L
    private var savesRecentSearches = true
    private var globalIncognito = false
    private var extensionIncognito = false
    private val recentSearches = InMemoryPreferenceStore.InMemoryPreference("recent", null, emptyList<RecentSearch>())
    private val animeCalls = mutableListOf<String>()
    private val mangaCalls = mutableListOf<String>()

    @BeforeEach
    fun setUp() {
        vt.setUpMain()
    }

    @AfterEach
    fun tearDown() {
        vt.tearDownMain()
    }

    @Test
    fun `under All an anime and a manga source with the same name both show with media before id`() =
        runTest(vt.scheduler) {
            val model = createModel(
                animeSources = listOf(animeSource(9L, "Same")),
                mangaSources = listOf(mangaSource(1L, "Same")),
            )

            model.searchFor("query", GlobalSearchSourceFilter.All)

            assertEquals(
                listOf(GlobalSearchMedia.ANIME to 9L, GlobalSearchMedia.MANGA to 1L),
                model.state.value.items.keys.map { it.media to it.id },
            )
        }

    @Test
    fun `two sources of one media with the same name and language both show on each chip`() =
        runTest(vt.scheduler) {
            val model = createModel(
                animeSources = listOf(animeSource(1L, "Same"), animeSource(2L, "Same")),
                mangaSources = listOf(mangaSource(1L, "Same"), mangaSource(2L, "Same")),
                start = GlobalSearchMedia.ANIME,
            )
            model.searchFor("query", GlobalSearchSourceFilter.All)
            assertEquals(listOf(1L, 2L), model.state.value.items.keys.map { it.id })

            model.setMedia(GlobalSearchMedia.MANGA)
            advanceUntilIdle()

            assertEquals(listOf(1L, 2L), model.state.value.items.keys.map { it.id })
        }

    @Test
    fun `a search that selects no source still counts as a search`() = runTest(vt.scheduler) {
        val model = createModel(animeSources = listOf(animeSource(1L, "A")))
        assertFalse(model.state.value.hasSearched)

        model.searchFor("query", GlobalSearchSourceFilter.PinnedOnly)

        assertTrue(model.state.value.items.isEmpty())
        assertTrue(model.state.value.hasSearched)
    }

    @Test
    fun `a newer search result wins when an older retry completes late`() = runTest(vt.scheduler) {
        val releaseOldRetry = CompletableDeferred<Unit>()
        var oldCalls = 0
        val source = mockk<AnimeCatalogueSource> {
            every { id } returns 1L
            every { name } returns "Slow"
            every { lang } returns "en"
            every { supportsLatest } returns true
            every { getFilterList() } returns AnimeFilterList()
            coEvery { getSearchAnime(1, any(), any()) } coAnswers {
                when (val query = secondArg<String>()) {
                    "old" -> {
                        if (++oldCalls == 1) throw IOException("blocked")
                        withContext(NonCancellable) { releaseOldRetry.await() }
                        AnimesPage(
                            listOf(
                                SAnime.create().apply {
                                    title = "Old title"
                                    url = "/old"
                                },
                            ),
                            false,
                        )
                    }
                    "new" -> AnimesPage(
                        listOf(
                            SAnime.create().apply {
                                title = "New title"
                                url = "/new"
                            },
                        ),
                        false,
                    )
                    else -> error("Unexpected query: $query")
                }
            }
        }
        val model = createModel(animeSources = listOf(source))
        model.searchFor("old", GlobalSearchSourceFilter.All)
        val searchSource = model.state.value.items.keys.single()
        model.retrySource(searchSource)
        vt.scheduler.advanceUntilIdle()
        model.searchFor("new", GlobalSearchSourceFilter.All)

        releaseOldRetry.complete(Unit)
        advanceUntilIdle()

        val result = assertInstanceOf(SearchResult.AnimeSuccess::class.java, model.state.value.items.values.single())
        assertEquals("New title", result.result.single().title)
    }

    @Test
    fun `Has results hides the sources without results`() = runTest(vt.scheduler) {
        val model = createModel(
            animeSources = listOf(animeSource(1L, "A empty", results = 0)),
            mangaSources = listOf(mangaSource(2L, "M found", results = 1)),
            onlyShowHasResults = true,
        )

        model.searchFor("query", GlobalSearchSourceFilter.All)

        assertEquals(2, model.state.value.items.size)
        assertEquals(listOf("M found"), model.state.value.filteredItems.keys.map { it.name })
    }

    @Test
    fun `a manga extension filter searches only that extension's sources`() = runTest(vt.scheduler) {
        val inExtension = mangaSource(1L, "In extension")
        val model = createModel(
            initialQuery = "query",
            mangaSources = listOf(inExtension, mangaSource(2L, "Other")),
            extensionFilter = "pkg",
            mangaExtensionSources = listOf(inExtension),
            start = GlobalSearchMedia.MANGA,
        )
        advanceUntilIdle()

        assertEquals(listOf("In extension"), model.state.value.items.keys.map { it.name })
        assertEquals(GlobalSearchSourceFilter.All, model.state.value.sourceFilter)
    }

    @Test
    fun `a second start does not search again or reset the user's choices`() = runTest(vt.scheduler) {
        val source = animeSource(1L, "A")
        val model = createModel(
            initialQuery = "query",
            animeSources = listOf(source),
            extensionFilter = "pkg",
            extensionSources = listOf(source),
        )
        advanceUntilIdle()
        model.setMedia(GlobalSearchMedia.ANIME)
        model.setSourceFilter(GlobalSearchSourceFilter.PinnedOnly)
        advanceUntilIdle()

        model.start()
        advanceUntilIdle()

        assertEquals(GlobalSearchMedia.ANIME, model.state.value.media)
        assertEquals(GlobalSearchSourceFilter.PinnedOnly, model.state.value.sourceFilter)
        assertEquals(1, animeCalls.size)
        assertEquals(1, recentSearches.get().single().count)
    }

    @Test
    fun `the Anime and Manga chips search one media`() = runTest(vt.scheduler) {
        val model = createModel(
            animeSources = listOf(animeSource(1L, "A")),
            mangaSources = listOf(mangaSource(2L, "M")),
            start = GlobalSearchMedia.ANIME,
        )
        model.searchFor("query", GlobalSearchSourceFilter.All)
        assertEquals(listOf(GlobalSearchMedia.ANIME), model.state.value.items.keys.map { it.media })

        model.setMedia(GlobalSearchMedia.MANGA)
        advanceUntilIdle()

        assertEquals(listOf(GlobalSearchMedia.MANGA), model.state.value.items.keys.map { it.media })
    }

    @Test
    fun `the Pinned filter applies to each media with its own pinned set`() = runTest(vt.scheduler) {
        val model = createModel(
            animeSources = listOf(animeSource(1L, "A pinned"), animeSource(2L, "A other")),
            mangaSources = listOf(mangaSource(1L, "M other"), mangaSource(2L, "M pinned")),
            pinnedAnime = setOf("1"),
            pinnedManga = setOf("2"),
        )

        model.searchFor("query", GlobalSearchSourceFilter.PinnedOnly)
        assertEquals(listOf("A pinned", "M pinned"), model.state.value.items.keys.map { it.name })

        model.setSourceFilter(GlobalSearchSourceFilter.All)
        advanceUntilIdle()
        assertEquals(4, model.state.value.items.size)
    }

    @Test
    fun `an extension filter sets All and does not search without a query`() = runTest(vt.scheduler) {
        val source = animeSource(1L, "A")
        val model = createModel(
            animeSources = listOf(source, animeSource(2L, "B")),
            extensionFilter = "pkg",
            extensionSources = listOf(source),
            start = GlobalSearchMedia.ANIME,
        )
        advanceUntilIdle()

        assertEquals(GlobalSearchSourceFilter.All, model.state.value.sourceFilter)
        assertTrue(model.state.value.items.isEmpty())
        assertTrue(animeCalls.isEmpty())
    }

    @Test
    fun `an extension filter with a query searches only that extension`() = runTest(vt.scheduler) {
        val source = animeSource(1L, "A")
        val model = createModel(
            initialQuery = "query",
            animeSources = listOf(source, animeSource(2L, "B")),
            extensionFilter = "pkg",
            extensionSources = listOf(source),
            start = GlobalSearchMedia.ANIME,
        )
        advanceUntilIdle()

        assertEquals(listOf(1L), model.state.value.items.keys.map { it.id })
    }

    @Test
    fun `sources with results come first`() = runTest(vt.scheduler) {
        val model = createModel(
            animeSources = listOf(animeSource(1L, "A empty", results = 0)),
            mangaSources = listOf(mangaSource(2L, "M found", results = 1)),
        )

        model.searchFor("query", GlobalSearchSourceFilter.All)

        assertEquals(listOf("M found", "A empty"), model.state.value.items.keys.map { it.name })
    }

    @Test
    fun `the same query filter and chip does not search again`() = runTest(vt.scheduler) {
        val model = createModel(
            animeSources = listOf(animeSource(1L, "A")),
            mangaSources = listOf(mangaSource(2L, "M")),
        )
        model.searchFor("query", GlobalSearchSourceFilter.All)

        model.search()
        advanceUntilIdle()

        assertEquals(1, animeCalls.size)
        assertEquals(1, mangaCalls.size)
    }

    @Test
    fun `a chip change keeps the results of the sources that stay selected`() = runTest(vt.scheduler) {
        val model = createModel(
            animeSources = listOf(animeSource(1L, "A")),
            mangaSources = listOf(mangaSource(2L, "M")),
        )
        model.searchFor("query", GlobalSearchSourceFilter.All)

        model.setMedia(GlobalSearchMedia.MANGA)
        advanceUntilIdle()

        assertEquals(1, mangaCalls.size)
        assertInstanceOf(SearchResult.MangaSuccess::class.java, model.state.value.items.values.single())
    }

    @Test
    fun `a search on open with a query saves the term once`() = runTest(vt.scheduler) {
        createModel(initialQuery = "naruto", animeSources = listOf(animeSource(1L, "A")))
        advanceUntilIdle()

        assertEquals(listOf(RecentSearch("naruto", 1, 1_000L)), recentSearches.get())
    }

    @Test
    fun `a submit saves the trimmed term`() = runTest(vt.scheduler) {
        val model = createModel(animeSources = listOf(animeSource(1L, "A")))

        model.searchFor("  bleach  ", GlobalSearchSourceFilter.PinnedOnly)

        assertEquals(listOf(RecentSearch("bleach", 1, 1_000L)), recentSearches.get())
    }

    @Test
    fun `a chip or filter change updates only the last used time`() = runTest(vt.scheduler) {
        val model = createModel(
            initialQuery = "naruto",
            animeSources = listOf(animeSource(1L, "A")),
            mangaSources = listOf(mangaSource(2L, "M")),
        )
        advanceUntilIdle()
        clock = 2_000L

        model.setMedia(GlobalSearchMedia.ANIME)
        advanceUntilIdle()
        clock = 3_000L
        model.setSourceFilter(GlobalSearchSourceFilter.All)
        advanceUntilIdle()

        assertEquals(listOf(RecentSearch("naruto", 1, 3_000L)), recentSearches.get())
    }

    @Test
    fun `a term counts once per opening and a later search keeps the newest spelling`() = runTest(vt.scheduler) {
        val model = createModel(initialQuery = "naruto", animeSources = listOf(animeSource(1L, "A")))
        advanceUntilIdle()
        model.searchFor("bleach", GlobalSearchSourceFilter.PinnedOnly)
        clock = 5_000L

        model.searchFor("NARUTO", GlobalSearchSourceFilter.PinnedOnly)

        assertEquals(1, recentSearches.get().single { it.term == "NARUTO" }.count)
        assertEquals(5_000L, recentSearches.get().single { it.term == "NARUTO" }.lastUsed)
        assertEquals(2, recentSearches.get().size)
    }

    @Test
    fun `a new opening adds one to the count`() = runTest(vt.scheduler) {
        createModel(initialQuery = "naruto", animeSources = listOf(animeSource(1L, "A")))
        advanceUntilIdle()
        createModel(initialQuery = "naruto", animeSources = listOf(animeSource(1L, "A")))
        advanceUntilIdle()

        assertEquals(2, recentSearches.get().single().count)
    }

    @Test
    fun `a blank query and a skipped repeat save nothing`() = runTest(vt.scheduler) {
        val model = createModel(animeSources = listOf(animeSource(1L, "A")))
        model.searchFor("   ", GlobalSearchSourceFilter.PinnedOnly)
        assertTrue(recentSearches.get().isEmpty())

        model.searchFor("naruto", GlobalSearchSourceFilter.PinnedOnly)
        clock = 9_000L
        model.search()

        assertEquals(1_000L, recentSearches.get().single().lastUsed)
    }

    @Test
    fun `global incognito blocks the save`() = runTest(vt.scheduler) {
        globalIncognito = true

        createModel(initialQuery = "naruto", animeSources = listOf(animeSource(1L, "A")))
        advanceUntilIdle()

        assertTrue(recentSearches.get().isEmpty())
    }

    @Test
    fun `an extension incognito switch alone does not block the save`() = runTest(vt.scheduler) {
        extensionIncognito = true

        createModel(initialQuery = "naruto", animeSources = listOf(animeSource(1L, "A")))
        advanceUntilIdle()

        assertEquals(1, recentSearches.get().size)
    }

    @Test
    fun `a subclass hook that reads its own field sees it set on the search on open`() = runTest(vt.scheduler) {
        createModel(
            initialQuery = "naruto",
            animeSources = listOf(animeSource(1L, "A")),
            hookReadsOwnField = true,
        )
        advanceUntilIdle()

        assertEquals(listOf("naruto"), recentSearches.get().map { it.term })
    }

    @Test
    fun `a subclass that turns the save hook off saves nothing`() = runTest(vt.scheduler) {
        savesRecentSearches = false

        createModel(initialQuery = "naruto", animeSources = listOf(animeSource(1L, "A")), pinnedAnime = setOf("1"))
        advanceUntilIdle()

        assertTrue(recentSearches.get().isEmpty())
        assertFalse(animeCalls.isEmpty())
    }

    @Test
    fun `All runs at most five searches at once across both media`() = runTest(vt.scheduler) {
        val release = CountDownLatch(1)
        val firstFiveStarted = CountDownLatch(5)
        val allFinished = CountDownLatch(12)
        val inFlight = AtomicInteger()
        val maxInFlight = AtomicInteger()
        val blocking: (Long) -> Unit = {
            maxInFlight.accumulateAndGet(inFlight.incrementAndGet(), ::maxOf)
            firstFiveStarted.countDown()
            release.await(30, TimeUnit.SECONDS)
            inFlight.decrementAndGet()
            allFinished.countDown()
        }
        val model = createModel(
            animeSources = List(6) { animeSource(it.toLong(), "A$it", onSearch = blocking) },
            mangaSources = List(6) { mangaSource(it.toLong(), "M$it", onSearch = blocking) },
            dispatcher = Dispatchers.IO.limitedParallelism(5),
        )
        model.updateSearchQuery("query")
        model.setSourceFilter(GlobalSearchSourceFilter.All)

        try {
            assertTrue(firstFiveStarted.await(30, TimeUnit.SECONDS))
        } finally {
            release.countDown()
        }
        assertTrue(allFinished.await(30, TimeUnit.SECONDS))

        assertEquals(5, maxInFlight.get())
    }

    private fun GlobalSearchScreenModel.searchFor(query: String, filter: GlobalSearchSourceFilter) {
        updateSearchQuery(query)
        setSourceFilter(filter)
        vt.scheduler.advanceUntilIdle()
    }

    private fun animeSource(
        sourceId: Long,
        sourceName: String,
        results: Int = 1,
        onSearch: (Long) -> Unit = {},
    ): AnimeCatalogueSource = mockk {
        every { id } returns sourceId
        every { name } returns sourceName
        every { lang } returns "en"
        every { supportsLatest } returns true
        every { getFilterList() } returns AnimeFilterList()
        coEvery { getSearchAnime(1, any(), any()) } coAnswers {
            animeCalls += secondArg<String>()
            onSearch(sourceId)
            AnimesPage(
                List(results) {
                    SAnime.create().apply {
                        title = "$sourceName $it"
                        url = "/$sourceId/$it"
                    }
                },
                false,
            )
        }
    }

    private fun mangaSource(
        sourceId: Long,
        sourceName: String,
        results: Int = 1,
        onSearch: (Long) -> Unit = {},
    ): CatalogueSource = mockk {
        every { id } returns sourceId
        every { name } returns sourceName
        every { lang } returns "en"
        every { supportsLatest } returns true
        every { getFilterList() } returns FilterList()
        coEvery { getSearchManga(1, any(), any()) } coAnswers {
            mangaCalls += secondArg<String>()
            onSearch(sourceId)
            MangasPage(
                List(results) {
                    SManga.create().apply {
                        title = "$sourceName $it"
                        url = "/$sourceId/$it"
                    }
                },
                false,
            )
        }
    }

    private fun createModel(
        initialQuery: String = "",
        animeSources: List<AnimeCatalogueSource> = emptyList(),
        mangaSources: List<CatalogueSource> = emptyList(),
        pinnedAnime: Set<String> = emptySet(),
        pinnedManga: Set<String> = emptySet(),
        extensionFilter: String? = null,
        extensionSources: List<AnimeCatalogueSource> = emptyList(),
        start: GlobalSearchMedia = GlobalSearchMedia.ALL,
        dispatcher: CoroutineDispatcher = vt.io,
        hookReadsOwnField: Boolean = false,
        mangaExtensionSources: List<CatalogueSource> = emptyList(),
        onlyShowHasResults: Boolean = false,
    ): GlobalSearchScreenModel {
        val store = InMemoryPreferenceStore(
            sequenceOf(
                InMemoryPreferenceStore.InMemoryPreference("source_languages", setOf("en"), emptySet<String>()),
                InMemoryPreferenceStore.InMemoryPreference("pinned_anime_catalogues", pinnedAnime, emptySet<String>()),
                InMemoryPreferenceStore.InMemoryPreference("pinned_catalogues", pinnedManga, emptySet<String>()),
                InMemoryPreferenceStore.InMemoryPreference(
                    Preference.appStateKey("has_filters_toggle_state"),
                    onlyShowHasResults,
                    false,
                ),
                InMemoryPreferenceStore.InMemoryPreference(
                    "incognito_anime_extensions",
                    if (extensionIncognito) setOf("pkg") else emptySet(),
                    emptySet<String>(),
                ),
            ),
        )
        val sourcePreferences = spyk(SourcePreferences(store)) {
            every { recentGlobalSearches() } returns recentSearches
        }
        val animeSourceManager = object : AnimeSourceManager {
            override val isInitialized: StateFlow<Boolean> = MutableStateFlow(true)
            override val catalogueSources: Flow<List<AnimeSource>> = flowOf(animeSources)
            override fun get(sourceKey: Long): AnimeSource? = null
            override fun getOrStub(sourceKey: Long): AnimeSource = error("Not used in this test")
            override fun getOnlineSources(): List<AnimeHttpSource> = emptyList()
            override fun getCatalogueSources(): List<AnimeSource> = animeSources
            override fun getStubSources(): List<StubAnimeSource> = emptyList()
        }
        val mangaSourceManager = mockk<MangaSourceManager> {
            every { getAll() } returns mangaSources
        }
        val installed = mockk<AnimeExtension.Installed> {
            every { pkgName } returns "pkg"
            every { sources } returns extensionSources
        }
        val animeExtensionManager = mockk<AnimeExtensionManager> {
            every { installedExtensionsFlow } returns MutableStateFlow(listOf(installed))
            every { getExtensionPackage(any()) } returns "pkg"
        }
        val installedManga = mockk<MangaExtension.Installed> {
            every { pkgName } returns "pkg"
            every { sources } returns mangaExtensionSources
        }
        val mangaExtensionManager = mockk<MangaExtensionManager>(relaxed = true) {
            every { installedExtensionsFlow } returns MutableStateFlow(listOf(installedManga))
        }
        val networkToLocalAnime = mockk<NetworkToLocalAnime> {
            coEvery { await(any()) } coAnswers { firstArg<Anime>().copy(id = 1L) }
        }
        val networkToLocalManga = mockk<NetworkToLocalManga> {
            coEvery { await(any()) } coAnswers { firstArg<Manga>().copy(id = 1L) }
        }
        val basePreferences = mockk<BasePreferences> {
            every { incognitoMode() } returns InMemoryPreferenceStore.InMemoryPreference("i", globalIncognito, false)
        }
        return object : GlobalSearchScreenModel(
            initialQuery = initialQuery,
            initialExtensionFilter = extensionFilter,
            startMedia = start,
            sourcePreferences = sourcePreferences,
            animeSourceManager = animeSourceManager,
            mangaSourceManager = mangaSourceManager,
            animeExtensionManager = animeExtensionManager,
            mangaExtensionManager = mangaExtensionManager,
            networkToLocalAnime = networkToLocalAnime,
            networkToLocalManga = networkToLocalManga,
            getAnime = mockk<GetAnime>(relaxed = true),
            getManga = mockk<GetManga>(relaxed = true),
            getIncognitoState = GetAnimeIncognitoState(basePreferences, sourcePreferences, animeExtensionManager),
            searchDispatcher = dispatcher,
        ) {
            private val ownSaves = hookReadsOwnField

            override fun now(): Long = clock

            override fun savesRecentSearches(): Boolean = if (hookReadsOwnField) ownSaves else savesRecentSearches
        }.also { it.start() }
    }
}
