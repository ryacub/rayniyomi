package eu.kanade.tachiyomi.ui.browse

import eu.kanade.domain.source.anime.interactor.GetEnabledAnimeSources
import eu.kanade.domain.source.manga.interactor.GetEnabledMangaSources
import eu.kanade.domain.source.service.SourcePreferences
import eu.kanade.tachiyomi.test.VirtualTimeExtension
import eu.kanade.tachiyomi.ui.browse.anime.source.AnimeSourcesScreenModel
import eu.kanade.tachiyomi.ui.browse.manga.source.MangaSourcesScreenModel
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.RegisterExtension
import tachiyomi.core.common.preference.InMemoryPreferenceStore
import java.io.IOException

class SourceListLoadFailureTest {

    @RegisterExtension
    val virtualTime = VirtualTimeExtension()

    @Test
    fun `anime query failure clears loading before it reports the error`() = runTest(virtualTime.scheduler) {
        val getSources = mockk<GetEnabledAnimeSources> {
            every { subscribe() } returns flow { throw IOException("Source query failed") }
        }
        val model = AnimeSourcesScreenModel(
            preferences = mockk(),
            sourcePreferences = SourcePreferences(InMemoryPreferenceStore()),
            getEnabledAnimeSources = getSources,
            toggleSource = mockk(),
            toggleSourcePin = mockk(),
        )

        assertEquals(AnimeSourcesScreenModel.Event.FailedFetchingSources, model.events.first())
        assertFalse(model.state.value.isLoading, "The anime source list must stop loading after a query failure")
        assertTrue(model.state.value.isEmpty)
    }

    @Test
    fun `manga query failure clears loading before it reports the error`() = runTest(virtualTime.scheduler) {
        val getSources = mockk<GetEnabledMangaSources> {
            every { subscribe() } returns flow { throw IOException("Source query failed") }
        }
        val model = MangaSourcesScreenModel(
            preferences = mockk(),
            sourcePreferences = SourcePreferences(InMemoryPreferenceStore()),
            getEnabledSources = getSources,
            toggleSource = mockk(),
            toggleSourcePin = mockk(),
            toggleExcludeFromMangaDataSaver = mockk(),
        )

        assertEquals(MangaSourcesScreenModel.Event.FailedFetchingSources, model.events.first())
        assertFalse(model.state.value.isLoading, "The manga source list must stop loading after a query failure")
        assertTrue(model.state.value.isEmpty)
    }
}
