package eu.kanade.tachiyomi.ui.browse.common.migration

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
import eu.kanade.tachiyomi.data.migration.MigrationMedia
import eu.kanade.tachiyomi.extension.anime.AnimeExtensionManager
import eu.kanade.tachiyomi.extension.manga.MangaExtensionManager
import eu.kanade.tachiyomi.source.CatalogueSource
import eu.kanade.tachiyomi.source.model.FilterList
import eu.kanade.tachiyomi.source.model.MangasPage
import eu.kanade.tachiyomi.source.model.SManga
import eu.kanade.tachiyomi.test.VirtualTime
import eu.kanade.tachiyomi.ui.browse.globalsearch.GlobalSearchMedia
import eu.kanade.tachiyomi.ui.browse.globalsearch.GlobalSearchSourceFilter
import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
import io.mockk.spyk
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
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

@OptIn(ExperimentalCoroutinesApi::class)
class MigrateSearchScreenModelTest {

    private val vt = VirtualTime()
    private val recentSearches = InMemoryPreferenceStore.InMemoryPreference("recent", null, emptyList<RecentSearch>())
    private val mangaQueries = mutableListOf<String>()
    private val animeQueries = mutableListOf<String>()

    @BeforeEach
    fun setUp() {
        vt.setUpMain()
    }

    @AfterEach
    fun tearDown() {
        vt.tearDownMain()
    }

    @Test
    fun `a manga migration searches manga sources only`() = runTest(vt.scheduler) {
        val model = createModel(
            media = MigrationMedia.Manga,
            animeSources = listOf(animeSource(5L, "Anime")),
            mangaSources = listOf(mangaSource(1L, "Origin"), mangaSource(2L, "Other")),
            pinned = setOf("1", "2", "5"),
        )
        advanceUntilIdle()

        assertEquals(setOf(GlobalSearchMedia.MANGA), model.state.value.items.keys.map { it.media }.toSet())
    }

    @Test
    fun `an anime migration searches anime sources only`() = runTest(vt.scheduler) {
        val model = createModel(
            media = MigrationMedia.Anime,
            animeSources = listOf(animeSource(1L, "Origin"), animeSource(2L, "Other")),
            mangaSources = listOf(mangaSource(5L, "Manga")),
            pinned = setOf("1", "2", "5"),
        )
        advanceUntilIdle()

        assertEquals(setOf(GlobalSearchMedia.ANIME), model.state.value.items.keys.map { it.media }.toSet())
    }

    @Test
    fun `the query is the entry title and the search runs`() = runTest(vt.scheduler) {
        val model = createModel(
            media = MigrationMedia.Manga,
            mangaSources = listOf(mangaSource(1L, "Origin"), mangaSource(2L, "Other")),
            pinned = setOf("1", "2"),
        )
        advanceUntilIdle()

        assertEquals("Old title", model.state.value.searchQuery)
        assertEquals(listOf("Old title", "Old title"), mangaQueries)
    }

    @Test
    fun `an anime title is searched through the anime sources`() = runTest(vt.scheduler) {
        createModel(
            media = MigrationMedia.Anime,
            animeSources = listOf(animeSource(1L, "Origin")),
            pinned = setOf("1"),
        )
        advanceUntilIdle()

        assertEquals(listOf("Old title"), animeQueries)
    }

    @Test
    fun `an origin that is not pinned shows under Pinned`() = runTest(vt.scheduler) {
        val model = createModel(
            media = MigrationMedia.Manga,
            mangaSources = listOf(mangaSource(1L, "Origin"), mangaSource(2L, "Other")),
            pinned = setOf("2"),
        )
        advanceUntilIdle()

        assertEquals(GlobalSearchSourceFilter.PinnedOnly, model.state.value.sourceFilter)
        assertEquals(listOf(1L, 2L), model.state.value.items.keys.map { it.id }.sorted())
    }

    @Test
    fun `an anime origin that is not pinned shows under Pinned`() = runTest(vt.scheduler) {
        val model = createModel(
            media = MigrationMedia.Anime,
            animeSources = listOf(animeSource(1L, "Origin"), animeSource(2L, "Other")),
            pinned = setOf("2"),
        )
        advanceUntilIdle()

        assertEquals(listOf(1L, 2L), model.state.value.items.keys.map { it.id }.sorted())
    }

    @Test
    fun `a disabled origin does not show`() = runTest(vt.scheduler) {
        val model = createModel(
            media = MigrationMedia.Manga,
            mangaSources = listOf(mangaSource(1L, "Origin"), mangaSource(2L, "Other")),
            pinned = setOf("1", "2"),
            disabled = setOf("1"),
        )
        advanceUntilIdle()

        assertEquals(listOf(2L), model.state.value.items.keys.map { it.id })
    }

    @Test
    fun `an origin in a disabled language does not show`() = runTest(vt.scheduler) {
        val model = createModel(
            media = MigrationMedia.Manga,
            mangaSources = listOf(mangaSource(1L, "Origin", lang = "fr"), mangaSource(2L, "Other")),
            pinned = setOf("1", "2"),
        )
        advanceUntilIdle()

        assertEquals(listOf(2L), model.state.value.items.keys.map { it.id })
    }

    @Test
    fun `the origin is first even when it has no results and another source has`() = runTest(vt.scheduler) {
        val model = createModel(
            media = MigrationMedia.Manga,
            mangaSources = listOf(mangaSource(1L, "Origin", results = 0), mangaSource(2L, "Other", results = 1)),
            pinned = setOf("2"),
        )
        advanceUntilIdle()
        model.setSourceFilter(GlobalSearchSourceFilter.All)
        advanceUntilIdle()

        assertEquals(listOf(1L, 2L), model.state.value.items.keys.map { it.id })
    }

    @Test
    fun `an anime origin is first even when it has no results and another source has`() = runTest(vt.scheduler) {
        val model = createModel(
            media = MigrationMedia.Anime,
            animeSources = listOf(animeSource(1L, "Origin", results = 0), animeSource(2L, "Other", results = 1)),
            pinned = setOf("2"),
        )
        advanceUntilIdle()
        model.setSourceFilter(GlobalSearchSourceFilter.All)
        advanceUntilIdle()

        assertEquals(listOf(1L, 2L), model.state.value.items.keys.map { it.id })
    }

    @Test
    fun `the origin source id is exposed once the entry loads`() = runTest(vt.scheduler) {
        val model = createModel(
            media = MigrationMedia.Manga,
            mangaSources = listOf(mangaSource(1L, "Origin")),
            pinned = setOf("1"),
        )
        advanceUntilIdle()

        assertEquals(1L, model.originSource.value)
    }

    @Test
    fun `a search writes no recent search`() = runTest(vt.scheduler) {
        createModel(
            media = MigrationMedia.Manga,
            mangaSources = listOf(mangaSource(1L, "Origin")),
            pinned = setOf("1"),
        )
        advanceUntilIdle()

        assertTrue(mangaQueries.isNotEmpty())
        assertEquals(emptyList<RecentSearch>(), recentSearches.get())
    }

    private fun animeSource(
        sourceId: Long,
        sourceName: String,
        results: Int = 1,
        lang: String = "en",
    ): AnimeCatalogueSource = mockk {
        every { id } returns sourceId
        every { name } returns sourceName
        every { this@mockk.lang } returns lang
        every { supportsLatest } returns true
        every { getFilterList() } returns AnimeFilterList()
        coEvery { getSearchAnime(1, any(), any()) } coAnswers {
            animeQueries += secondArg<String>()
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
        lang: String = "en",
    ): CatalogueSource = mockk {
        every { id } returns sourceId
        every { name } returns sourceName
        every { this@mockk.lang } returns lang
        every { supportsLatest } returns true
        every { getFilterList() } returns FilterList()
        coEvery { getSearchManga(1, any(), any()) } coAnswers {
            mangaQueries += secondArg<String>()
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
        media: MigrationMedia,
        animeSources: List<AnimeCatalogueSource> = emptyList(),
        mangaSources: List<CatalogueSource> = emptyList(),
        pinned: Set<String> = emptySet(),
        disabled: Set<String> = emptySet(),
    ): MigrateSearchScreenModel {
        val store = InMemoryPreferenceStore(
            sequenceOf(
                InMemoryPreferenceStore.InMemoryPreference("source_languages", setOf("en"), emptySet<String>()),
                InMemoryPreferenceStore.InMemoryPreference("pinned_anime_catalogues", pinned, emptySet<String>()),
                InMemoryPreferenceStore.InMemoryPreference("pinned_catalogues", pinned, emptySet<String>()),
                InMemoryPreferenceStore.InMemoryPreference("hidden_anime_catalogues", disabled, emptySet<String>()),
                InMemoryPreferenceStore.InMemoryPreference("hidden_catalogues", disabled, emptySet<String>()),
                InMemoryPreferenceStore.InMemoryPreference(
                    Preference.appStateKey("has_filters_toggle_state"),
                    false,
                    false,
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
        val animeExtensionManager = mockk<AnimeExtensionManager>(relaxed = true)
        val mangaExtensionManager = mockk<MangaExtensionManager>(relaxed = true)
        val networkToLocalAnime = mockk<NetworkToLocalAnime> {
            coEvery { await(any()) } coAnswers { firstArg<Anime>().copy(id = 1L) }
        }
        val networkToLocalManga = mockk<NetworkToLocalManga> {
            coEvery { await(any()) } coAnswers { firstArg<Manga>().copy(id = 1L) }
        }
        val basePreferences = mockk<BasePreferences> {
            every { incognitoMode() } returns InMemoryPreferenceStore.InMemoryPreference("i", false, false)
        }
        val getAnime = mockk<GetAnime> {
            coEvery { await(ENTRY_ID) } returns Anime.create().copy(id = ENTRY_ID, source = 1L, title = "Old title")
        }
        val getManga = mockk<GetManga> {
            coEvery { await(ENTRY_ID) } returns Manga.create().copy(id = ENTRY_ID, source = 1L, title = "Old title")
        }
        return MigrateSearchScreenModel(
            migrationMedia = media,
            entryId = ENTRY_ID,
            sourcePreferences = sourcePreferences,
            animeSourceManager = animeSourceManager,
            mangaSourceManager = mangaSourceManager,
            animeExtensionManager = animeExtensionManager,
            mangaExtensionManager = mangaExtensionManager,
            networkToLocalAnime = networkToLocalAnime,
            networkToLocalManga = networkToLocalManga,
            getAnime = getAnime,
            getManga = getManga,
            getIncognitoState = GetAnimeIncognitoState(basePreferences, sourcePreferences, animeExtensionManager),
            searchDispatcher = vt.io,
        )
    }

    private companion object {
        const val ENTRY_ID = 100L
    }
}
