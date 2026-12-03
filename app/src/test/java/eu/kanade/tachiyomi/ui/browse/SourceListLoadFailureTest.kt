package eu.kanade.tachiyomi.ui.browse

import eu.kanade.domain.source.anime.interactor.GetEnabledAnimeSources
import eu.kanade.domain.source.manga.interactor.GetEnabledMangaSources
import eu.kanade.domain.source.service.SourcePreferences
import eu.kanade.tachiyomi.test.VirtualTimeExtension
import eu.kanade.tachiyomi.ui.browse.anime.source.AnimeSourcesScreenModel
import eu.kanade.tachiyomi.ui.browse.manga.source.MangaSourcesScreenModel
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.RegisterExtension
import tachiyomi.core.common.preference.InMemoryPreferenceStore
import java.io.IOException

@OptIn(ExperimentalCoroutinesApi::class)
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
            ioDispatcher = virtualTime.virtualTime.io,
            toggleSourcePin = mockk(),
        )

        val events = mutableListOf<AnimeSourcesScreenModel.Event>()
        val loadingAtEvent = mutableListOf<Boolean>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            model.events.collect {
                loadingAtEvent += model.state.value.isLoading
                assertFalse(
                    model.state.value.isLoading,
                    "The anime source list must stop loading after a query failure",
                )
                assertTrue(model.state.value.hasLoadError)
                events += it
            }
        }
        runCurrent()

        assertEquals(listOf(AnimeSourcesScreenModel.Event.FailedFetchingSources), events)
        assertEquals(listOf(false), loadingAtEvent)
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
            ioDispatcher = virtualTime.virtualTime.io,
            toggleSourcePin = mockk(),
            toggleExcludeFromMangaDataSaver = mockk(),
        )

        val events = mutableListOf<MangaSourcesScreenModel.Event>()
        val loadingAtEvent = mutableListOf<Boolean>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            model.events.collect {
                loadingAtEvent += model.state.value.isLoading
                assertFalse(
                    model.state.value.isLoading,
                    "The manga source list must stop loading after a query failure",
                )
                assertTrue(model.state.value.hasLoadError)
                events += it
            }
        }
        runCurrent()

        assertEquals(listOf(MangaSourcesScreenModel.Event.FailedFetchingSources), events)
        assertEquals(listOf(false), loadingAtEvent)
        assertTrue(model.state.value.isEmpty)
    }
}
