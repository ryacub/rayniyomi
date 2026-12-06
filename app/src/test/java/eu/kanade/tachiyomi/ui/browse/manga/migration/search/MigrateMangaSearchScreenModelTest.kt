package eu.kanade.tachiyomi.ui.browse.manga.migration.search

import eu.kanade.domain.source.service.SourcePreferences
import eu.kanade.tachiyomi.extension.manga.MangaExtensionManager
import eu.kanade.tachiyomi.source.CatalogueSource
import eu.kanade.tachiyomi.source.model.FilterList
import eu.kanade.tachiyomi.source.model.MangasPage
import eu.kanade.tachiyomi.source.model.SManga
import eu.kanade.tachiyomi.test.VirtualTime
import eu.kanade.tachiyomi.ui.browse.manga.source.globalsearch.MangaSourceFilter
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
import tachiyomi.domain.entries.manga.interactor.GetManga
import tachiyomi.domain.entries.manga.interactor.NetworkToLocalManga
import tachiyomi.domain.entries.manga.model.Manga
import tachiyomi.domain.source.manga.service.MangaSourceManager

@OptIn(ExperimentalCoroutinesApi::class)
class MigrateMangaSearchScreenModelTest {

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
            model.setSourceFilter(MangaSourceFilter.All)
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
    ): CatalogueSource = mockk {
        every { id } returns sourceId
        every { name } returns sourceName
        every { this@mockk.lang } returns lang
        every { supportsLatest } returns true
        every { getFilterList() } returns FilterList()
        coEvery { getSearchManga(1, any(), any()) } coAnswers {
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
        origin: CatalogueSource,
        others: List<CatalogueSource>,
        pinned: Set<String> = emptySet(),
        disabled: Set<String> = emptySet(),
    ): MigrateMangaSearchScreenModel {
        val store = InMemoryPreferenceStore(
            sequenceOf(
                InMemoryPreferenceStore.InMemoryPreference("source_languages", setOf("en"), emptySet<String>()),
                InMemoryPreferenceStore.InMemoryPreference("pinned_catalogues", pinned, emptySet<String>()),
                InMemoryPreferenceStore.InMemoryPreference("hidden_catalogues", disabled, emptySet<String>()),
                InMemoryPreferenceStore.InMemoryPreference(
                    Preference.appStateKey("has_filters_toggle_state"),
                    false,
                    false,
                ),
            ),
        )
        val sourcePreferences = SourcePreferences(store)
        val sourceManager = mockk<MangaSourceManager> {
            every { getAll() } returns listOf(origin) + others
        }
        val networkToLocalManga = mockk<NetworkToLocalManga> {
            coEvery { await(any()) } coAnswers { firstArg<Manga>().copy(id = 1L) }
        }
        val getManga = mockk<GetManga> {
            coEvery { await(OLD_MANGA_ID) } returns Manga.create().copy(
                id = OLD_MANGA_ID,
                source = origin.id,
                title = "Old title",
            )
        }
        return MigrateMangaSearchScreenModel(
            mangaId = OLD_MANGA_ID,
            sourcePreferences = sourcePreferences,
            sourceManager = sourceManager,
            extensionManager = mockk<MangaExtensionManager>(relaxed = true),
            networkToLocalManga = networkToLocalManga,
            getManga = getManga,
            preferences = sourcePreferences,
            searchDispatcher = vt.io,
        )
    }

    private companion object {
        const val OLD_MANGA_ID = 100L
    }
}
