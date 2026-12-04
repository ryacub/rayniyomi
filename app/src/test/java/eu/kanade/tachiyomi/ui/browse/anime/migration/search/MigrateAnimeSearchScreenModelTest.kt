package eu.kanade.tachiyomi.ui.browse.anime.migration.search

import eu.kanade.domain.source.service.SourcePreferences
import eu.kanade.tachiyomi.animesource.AnimeCatalogueSource
import eu.kanade.tachiyomi.animesource.model.AnimeFilterList
import eu.kanade.tachiyomi.animesource.model.AnimesPage
import eu.kanade.tachiyomi.animesource.model.SAnime
import eu.kanade.tachiyomi.extension.anime.AnimeExtensionManager
import eu.kanade.tachiyomi.test.VirtualTime
import eu.kanade.tachiyomi.ui.browse.anime.source.globalsearch.AnimeSourceFilter
import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import tachiyomi.core.common.preference.InMemoryPreferenceStore
import tachiyomi.core.common.preference.Preference
import tachiyomi.domain.entries.anime.interactor.GetAnime
import tachiyomi.domain.entries.anime.interactor.NetworkToLocalAnime
import tachiyomi.domain.entries.anime.model.Anime
import tachiyomi.domain.source.anime.service.AnimeSourceManager

@OptIn(ExperimentalCoroutinesApi::class)
class MigrateAnimeSearchScreenModelTest {

    private val vt = VirtualTime()

    @BeforeEach
    fun setUp() {
        vt.setUpMain()
    }

    @AfterEach
    fun tearDown() {
        vt.tearDownMain()
    }

    @Test
    fun `an origin source that is not pinned shows under Pinned`() = runTest(vt.scheduler) {
        val model = createModel(
            origin = source(1L, "Origin"),
            others = listOf(source(2L, "Pinned other")),
            pinned = setOf("2"),
        )
        advanceUntilIdle()

        assertEquals(listOf(1L, 2L), model.state.value.items.keys.map { it.id }.sorted())
    }

    @Test
    fun `the origin source is first even when it has no results and another source has`() =
        runTest(vt.scheduler) {
            val model = createModel(
                origin = source(1L, "Origin", results = 0),
                others = listOf(source(2L, "Other", results = 1)),
                pinned = setOf("2"),
            )
            advanceUntilIdle()
            model.setSourceFilter(AnimeSourceFilter.All)
            advanceUntilIdle()

            assertEquals(listOf(1L, 2L), model.state.value.items.keys.map { it.id })
        }

    @Test
    fun `a disabled origin source does not show`() = runTest(vt.scheduler) {
        val model = createModel(
            origin = source(1L, "Origin"),
            others = listOf(source(2L, "Other")),
            pinned = setOf("1", "2"),
            disabled = setOf("1"),
        )
        advanceUntilIdle()

        assertEquals(listOf(2L), model.state.value.items.keys.map { it.id })
    }

    @Test
    fun `an origin source in a disabled language does not show`() = runTest(vt.scheduler) {
        val model = createModel(
            origin = source(1L, "Origin", lang = "fr"),
            others = listOf(source(2L, "Other")),
            pinned = setOf("1", "2"),
        )
        advanceUntilIdle()

        assertEquals(listOf(2L), model.state.value.items.keys.map { it.id })
    }

    private fun source(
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

    private fun createModel(
        origin: AnimeCatalogueSource,
        others: List<AnimeCatalogueSource>,
        pinned: Set<String> = emptySet(),
        disabled: Set<String> = emptySet(),
    ): MigrateAnimeSearchScreenModel {
        val store = InMemoryPreferenceStore(
            sequenceOf(
                InMemoryPreferenceStore.InMemoryPreference("source_languages", setOf("en"), emptySet<String>()),
                InMemoryPreferenceStore.InMemoryPreference("pinned_anime_catalogues", pinned, emptySet<String>()),
                InMemoryPreferenceStore.InMemoryPreference("hidden_anime_catalogues", disabled, emptySet<String>()),
                InMemoryPreferenceStore.InMemoryPreference(
                    Preference.appStateKey("has_filters_toggle_state"),
                    false,
                    false,
                ),
            ),
        )
        val sourcePreferences = SourcePreferences(store)
        val sourceManager = mockk<AnimeSourceManager> {
            every { getCatalogueSources() } returns listOf(origin) + others
        }
        val networkToLocalAnime = mockk<NetworkToLocalAnime> {
            coEvery { await(any()) } coAnswers { firstArg<Anime>().copy(id = 1L) }
        }
        val getAnime = mockk<GetAnime> {
            coEvery { await(OLD_MANGA_ID) } returns Anime.create().copy(
                id = OLD_MANGA_ID,
                source = origin.id,
                title = "Old title",
            )
        }
        return MigrateAnimeSearchScreenModel(
            animeId = OLD_MANGA_ID,
            sourcePreferences = sourcePreferences,
            sourceManager = sourceManager,
            extensionManager = mockk<AnimeExtensionManager>(relaxed = true),
            networkToLocalAnime = networkToLocalAnime,
            getAnime = getAnime,
            preferences = sourcePreferences,
            searchDispatcher = vt.io,
        )
    }

    private companion object {
        const val OLD_MANGA_ID = 100L
    }
}
