package eu.kanade.tachiyomi.ui.browse

import eu.kanade.domain.source.anime.interactor.GetAnimeSourcesWithFavoriteCount
import eu.kanade.domain.source.interactor.SetMigrateSorting
import eu.kanade.domain.source.manga.interactor.GetMangaSourcesWithFavoriteCount
import eu.kanade.domain.source.service.SourcePreferences
import eu.kanade.tachiyomi.ui.browse.anime.migration.sources.MigrateAnimeSourceScreenModel
import eu.kanade.tachiyomi.ui.browse.manga.migration.sources.MigrateMangaSourceScreenModel
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import tachiyomi.core.common.preference.InMemoryPreferenceStore
import java.io.IOException

@OptIn(ExperimentalCoroutinesApi::class)
class MigrateLoadErrorTest {

    private val preferences = SourcePreferences(InMemoryPreferenceStore())

    @BeforeEach
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
    }

    @AfterEach
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `manga source load error clears loading state`() = runBlocking {
        val model = MigrateMangaSourceScreenModel(
            preferences = preferences,
            getSourcesWithFavoriteCount = mockk {
                every { subscribe() } returns flow { throw IOException("source count query failed") }
            },
            setMigrateSorting = SetMigrateSorting(preferences),
        )

        assertEquals(MigrateMangaSourceScreenModel.Event.FailedFetchingSourcesWithCount, model.channel.first())

        assertFalse(model.state.value.isLoading)
        assertTrue(model.state.value.hasLoadError)
        assertTrue(model.state.value.items.isEmpty())
    }

    @Test
    fun `anime source load error clears loading state`() = runBlocking {
        val model = MigrateAnimeSourceScreenModel(
            preferences = preferences,
            getSourcesWithFavoriteCount = mockk {
                every { subscribe() } returns flow { throw IOException("source count query failed") }
            },
            setMigrateSorting = SetMigrateSorting(preferences),
        )

        assertEquals(MigrateAnimeSourceScreenModel.Event.FailedFetchingSourcesWithCount, model.channel.first())

        assertFalse(model.state.value.isLoading)
        assertTrue(model.state.value.hasLoadError)
        assertTrue(model.state.value.items.isEmpty())
    }
}
