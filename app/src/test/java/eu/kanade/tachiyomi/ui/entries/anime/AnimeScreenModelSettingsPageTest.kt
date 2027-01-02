package eu.kanade.tachiyomi.ui.entries.anime

import android.content.Context
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.testing.TestLifecycleOwner
import aniyomi.domain.anime.SeasonAnime
import eu.kanade.domain.base.BasePreferences
import eu.kanade.domain.items.episode.interactor.SetSeenStatus
import eu.kanade.domain.track.service.TrackPreferences
import eu.kanade.tachiyomi.animesource.model.FetchType
import eu.kanade.tachiyomi.data.download.anime.AnimeDownloadManager
import eu.kanade.tachiyomi.data.track.TrackerManager
import eu.kanade.tachiyomi.di.testAppGraph
import eu.kanade.tachiyomi.test.VirtualTime
import eu.kanade.tachiyomi.test.create
import eu.kanade.tachiyomi.ui.library.all.AllSettingsPage
import eu.kanade.tachiyomi.ui.player.settings.GesturePreferences
import eu.kanade.tachiyomi.ui.player.settings.PlayerPreferences
import io.kotest.matchers.shouldBe
import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
import io.mockk.spyk
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import tachiyomi.core.common.preference.InMemoryPreferenceStore
import tachiyomi.domain.category.anime.interactor.GetAnimeCategories
import tachiyomi.domain.download.service.DownloadPreferences
import tachiyomi.domain.entries.anime.interactor.AnimeFetchInterval
import tachiyomi.domain.entries.anime.interactor.GetAnimeWithEpisodesAndSeasons
import tachiyomi.domain.entries.anime.interactor.SetAnimeEpisodeFlags
import tachiyomi.domain.entries.anime.interactor.SetAnimeSeasonFlags
import tachiyomi.domain.entries.anime.model.Anime
import tachiyomi.domain.entries.anime.model.AnimeUpdate
import tachiyomi.domain.entries.anime.repository.AnimeRepository
import tachiyomi.domain.items.episode.interactor.SetAnimeDefaultEpisodeFlags
import tachiyomi.domain.items.episode.model.Episode
import tachiyomi.domain.library.service.LibraryPreferences
import tachiyomi.domain.source.anime.service.AnimeSourceManager
import tachiyomi.domain.track.anime.interactor.GetAnimeTracks
import tachiyomi.source.local.entries.anime.LocalAnimeSource

@OptIn(ExperimentalCoroutinesApi::class)
class AnimeScreenModelSettingsPageTest {

    private val vt = VirtualTime()
    private val lifecycleOwner = TestLifecycleOwner(Lifecycle.State.RESUMED, vt.main)
    private val viewModelStore = ViewModelStore()
    private val context = mockk<Context>(relaxed = true)
    private val setSeenStatus = mockk<SetSeenStatus>(relaxed = true)
    private val episodeFlags = mockk<SetAnimeEpisodeFlags>(relaxed = true)
    private val defaultFlags = mockk<SetAnimeDefaultEpisodeFlags>(relaxed = true)
    private val libraryPreferences = spyk(LibraryPreferences(InMemoryPreferenceStore()))
    private val updates = MutableStateFlow(Triple(anime, emptyList<Episode>(), emptyList<SeasonAnime>()))
    private val downloadManager = mockk<AnimeDownloadManager>(relaxed = true) {
        every { queueState } returns MutableStateFlow(emptyList())
        every { statusFlow() } returns emptyFlow()
        every { progressFlow() } returns emptyFlow()
    }

    @BeforeEach
    fun setUp() {
        vt.setUpMain()
        every { testAppGraph.animeSourceManager } returns mockk<AnimeSourceManager>(relaxed = true)
        every { testAppGraph.basePreferences } returns BasePreferences(mockk(relaxed = true), InMemoryPreferenceStore())
    }

    @AfterEach
    fun tearDown() {
        viewModelStore.clear()
        vt.tearDownMain()
    }

    @Test
    fun `showSettingsDialog keeps the page for episodes`() = runTest(vt.scheduler) {
        for (page in AllSettingsPage.entries) {
            val model = loadedModel(anime)
            model.showSettingsDialog(page)
            model.success().dialog shouldBe AnimeScreenModel.Dialog.EpisodeSettingsSheet(page)
        }
    }

    @Test
    fun `showSettingsDialog keeps the page for seasons`() = runTest(vt.scheduler) {
        for (page in AllSettingsPage.entries) {
            val model = loadedModel(anime.copy(fetchType = FetchType.Seasons))
            model.showSettingsDialog(page)
            model.success().dialog shouldBe AnimeScreenModel.Dialog.SeasonSettingsSheet(page)
        }
    }

    @Test
    fun `showSettingsDialog opens the filter page by default`() = runTest(vt.scheduler) {
        val model = loadedModel(anime)
        model.showSettingsDialog()
        model.success().dialog shouldBe AnimeScreenModel.Dialog.EpisodeSettingsSheet(AllSettingsPage.FILTER)
    }

    private fun AnimeScreenModel.success() = state.value as AnimeScreenModel.State.Success

    private fun TestScope.loadedModel(anime: Anime): AnimeScreenModel {
        updates.value = Triple(anime, emptyList(), emptyList())
        val model = viewModelStore.create { createModel(anime) }
        advanceUntilIdle()
        return model
    }

    private fun createModel(anime: Anime): AnimeScreenModel {
        val getAnimeAndEpisodesAndSeasons = mockk<GetAnimeWithEpisodesAndSeasons> {
            coEvery { subscribe(any()) } returns updates
            coEvery { awaitAnime(anime.id) } returns anime
            coEvery { awaitEpisodes(anime.id) } returns emptyList()
            coEvery { awaitSeasons(anime.id) } returns emptyList()
        }
        return AnimeScreenModel(
            context = context,
            lifecycle = lifecycleOwner.lifecycle,
            animeId = anime.id,
            isFromSource = false,
            downloadPreferences = DownloadPreferences(InMemoryPreferenceStore()),
            libraryPreferences = libraryPreferences,
            trackPreferences = TrackPreferences(InMemoryPreferenceStore()),
            playerPreferences = PlayerPreferences(InMemoryPreferenceStore()),
            gesturePreferences = GesturePreferences(InMemoryPreferenceStore()),
            trackerManager = mockk<TrackerManager> { every { loggedInTrackersFlow() } returns emptyFlow() },
            trackEpisode = mockk(relaxed = true),
            sourceManager = testAppGraph.animeSourceManager,
            downloadManager = downloadManager,
            downloadCache = mockk(relaxed = true) { every { changes } returns MutableStateFlow(Unit) },
            getAnimeAndEpisodesAndSeasons = getAnimeAndEpisodesAndSeasons,
            getDuplicateLibraryAnime = mockk(relaxed = true),
            setAnimeEpisodeFlags = episodeFlags,
            setAnimeDefaultEpisodeFlags = defaultFlags,
            setAnimeSeasonFlags = mockk<SetAnimeSeasonFlags>(relaxed = true),
            setAnimeDefaultSeasonFlags = mockk(relaxed = true),
            setSeenStatus = setSeenStatus,
            updateEpisode = mockk(relaxed = true),
            updateAnime = mockk(relaxed = true),
            getCategories = mockk<GetAnimeCategories>(relaxed = true) {
                coEvery { await() } returns emptyList()
                coEvery { await(any<Long>()) } returns emptyList()
                every { subscribe(any()) } returns emptyFlow()
            },
            getTracks = mockk<GetAnimeTracks> { every { subscribe(any<Long>()) } returns emptyFlow() },
            addTracks = mockk(relaxed = true),
            setAnimeCategories = mockk(relaxed = true),
            animeRepository = mockk<AnimeRepository>(relaxed = true),
            getEpisodesByAnimeId = mockk(relaxed = true),
            setAnimeViewerFlags = mockk(relaxed = true),
            fetchInterval = AnimeFetchInterval(mockk()),
            getRelatedAnime = mockk { every { subscribe(any()) } returns emptyFlow() },
            syncRelatedAnimeWithSource = mockk(relaxed = true),
            entryRefresher = mockk<AnimeEntryRefresher>(relaxed = true) {
                every { running(any()) } returns null
                coEvery { fetchFromSource(any(), any(), any(), any(), any()) } returns (null to null)
            },
            ioDispatcher = vt.io,
            refreshTracksInteractor = mockk(relaxed = true),
        )
    }

    private companion object {
        val anime = Anime.create().copy(
            id = 1L,
            source = 1L,
            initialized = true,
            favorite = true,
            episodeFlags = Anime.EPISODE_SORTING_NUMBER or Anime.EPISODE_SORT_ASC,
        )
    }
}
