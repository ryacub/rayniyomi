package eu.kanade.tachiyomi.ui.entries.anime

import android.content.Context
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.testing.TestLifecycleOwner
import aniyomi.domain.anime.SeasonAnime
import aniyomi.domain.anime.SeasonDisplayMode
import eu.kanade.domain.base.BasePreferences
import eu.kanade.domain.items.episode.interactor.SetSeenStatus
import eu.kanade.domain.track.service.TrackPreferences
import eu.kanade.presentation.entries.DownloadAction
import eu.kanade.tachiyomi.data.download.anime.AnimeDownloadManager
import eu.kanade.tachiyomi.data.track.TrackerManager
import eu.kanade.tachiyomi.di.testAppGraph
import eu.kanade.tachiyomi.test.VirtualTime
import eu.kanade.tachiyomi.test.create
import eu.kanade.tachiyomi.ui.entries.common.EntryNumberRange
import eu.kanade.tachiyomi.ui.player.settings.GesturePreferences
import eu.kanade.tachiyomi.ui.player.settings.PlayerPreferences
import io.kotest.matchers.collections.shouldContainExactlyInAnyOrder
import io.kotest.matchers.shouldBe
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import io.mockk.spyk
import io.mockk.verify
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.yield
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import tachiyomi.core.common.preference.InMemoryPreferenceStore
import tachiyomi.core.common.preference.InMemoryPreferenceStore.InMemoryPreference
import tachiyomi.core.common.preference.TriState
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
import java.util.concurrent.CopyOnWriteArrayList

@OptIn(ExperimentalCoroutinesApi::class)
class AnimeScreenModelRangeTest {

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

    private val oneToHundred = EntryNumberRange(1, 100)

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
    fun `the range limits the list and marks the filter active`() = runTest(vt.scheduler) {
        val model = loadedModel(listOf(episode(1), episode(100), episode(101)))
        model.success().filterActive shouldBe false

        model.setEpisodeRange(oneToHundred)

        model.success().processedEpisodes.map { it.id } shouldBe listOf(1L, 100L)
        model.success().episodesBeforeRange.map { it.id } shouldBe listOf(1L, 100L, 101L)
        model.success().filterActive shouldBe true
    }

    @Test
    fun `an item without a number returns with the range off`() = runTest(vt.scheduler) {
        val model = loadedModel(listOf(episode(1), episode(2, number = -1.0)))

        model.setEpisodeRange(oneToHundred)
        model.success().processedEpisodes.map { it.id } shouldBe listOf(1L)

        model.setEpisodeRange(null)
        model.success().processedEpisodes.map { it.id } shouldContainExactlyInAnyOrder listOf(1L, 2L)
    }

    @Test
    fun `a list update keeps the range`() = runTest(vt.scheduler) {
        val first = listOf(episode(1), episode(101))
        val model = loadedModel(first)
        model.setEpisodeRange(oneToHundred)

        updates.value = Triple(anime, first + listOf(episode(2), episode(102)), emptyList())
        advanceUntilIdle()

        model.success().episodeRange shouldBe oneToHundred
        model.success().processedEpisodes.map { it.id } shouldBe listOf(1L, 2L)
    }

    @Test
    fun `reset clears the range and writes once`() = runTest(vt.scheduler) {
        val writes = mutableListOf<AnimeUpdate>()
        val kept = Anime.EPISODE_SORTING_NUMBER or Anime.EPISODE_SORT_ASC or Anime.EPISODE_DISPLAY_NUMBER
        val title = anime.copy(episodeFlags = kept or Anime.EPISODE_SHOW_UNSEEN)
        val repository = mockk<AnimeRepository>(relaxed = true) {
            coEvery { getAnimeById(any()) } returns title
            coEvery { updateAnime(capture(writes)) } returns true
        }
        val model = loadedModel(
            episodes = listOf(episode(1), episode(101)),
            anime = title,
            episodeFlags = SetAnimeEpisodeFlags(repository),
        )
        model.setEpisodeRange(oneToHundred)

        model.resetEpisodeFilters(keepDownloaded = false)
        advanceUntilIdle()

        model.success().episodeRange shouldBe null
        writes.map { it.episodeFlags } shouldBe listOf(kept)
    }

    @Test
    fun `reset sort writes the saved sort and direction once and keeps the range`() = runTest(vt.scheduler) {
        val writes = mutableListOf<AnimeUpdate>()
        val start = Anime.EPISODE_SORTING_ALPHABET or Anime.EPISODE_SORT_DESC or
            Anime.EPISODE_SHOW_UNSEEN or Anime.EPISODE_DISPLAY_NUMBER
        val title = anime.copy(episodeFlags = start)
        val repository = mockk<AnimeRepository>(relaxed = true) {
            coEvery { getAnimeById(any()) } returns title
            coEvery { updateAnime(capture(writes)) } returns true
        }
        every { libraryPreferences.sortEpisodeBySourceOrNumber() } returns InMemoryPreference(
            "default_episode_sort_by_source_or_number",
            Anime.EPISODE_SORTING_NUMBER,
            Anime.EPISODE_SORTING_SOURCE,
        )
        every { libraryPreferences.sortEpisodeByAscendingOrDescending() } returns InMemoryPreference(
            "default_chapter_sort_by_ascending_or_descending",
            Anime.EPISODE_SORT_ASC,
            Anime.EPISODE_SORT_DESC,
        )
        val model = loadedModel(
            episodes = listOf(episode(1), episode(101)),
            anime = title,
            episodeFlags = SetAnimeEpisodeFlags(repository),
        )
        model.setEpisodeRange(oneToHundred)

        model.resetEpisodeSort()
        advanceUntilIdle()

        writes.map { it.episodeFlags } shouldBe listOf(
            (start and (Anime.EPISODE_SORTING_MASK or Anime.EPISODE_SORT_DIR_MASK).inv()) or
                Anime.EPISODE_SORTING_NUMBER or Anime.EPISODE_SORT_ASC,
        )
        model.success().episodeRange shouldBe oneToHundred
    }

    private val keptSeasonBits = Anime.SEASON_SORT_UPLOAD or Anime.SEASON_SORT_ASC or
        Anime.SEASON_GRID_DISPLAY_MODE_MASK or Anime.SEASON_GRID_DISPLAY_SIZE_MASK or
        Anime.SEASON_OVERLAY_DOWNLOADED_MASK or Anime.SEASON_DISPLAY_MODE_NUMBER
    private val chosenSeasonFilters = Anime.SEASON_SHOW_UNSEEN or Anime.SEASON_SHOW_NOT_DOWNLOADED

    @Test
    fun `season reset clears the filters and keeps sort, grid, overlay and name bits`() = runTest(vt.scheduler) {
        val title = anime.copy(seasonFlags = keptSeasonBits or chosenSeasonFilters)
        val store = StoredTitle(title)
        val model = loadedModel(listOf(episode(1)), title, seasonFlags = SetAnimeSeasonFlags(store.repository))

        model.resetSeasonFilters(keepDownloaded = false)
        advanceUntilIdle()

        store.title.seasonFlags shouldBe keptSeasonBits
        store.title.episodeFlags shouldBe title.episodeFlags
    }

    @Test
    fun `season reset keeps the downloaded bits with downloaded only on`() = runTest(vt.scheduler) {
        val title = anime.copy(seasonFlags = keptSeasonBits or chosenSeasonFilters)
        val store = StoredTitle(title)
        val model = loadedModel(listOf(episode(1)), title, seasonFlags = SetAnimeSeasonFlags(store.repository))

        model.resetSeasonFilters(keepDownloaded = true)
        advanceUntilIdle()

        store.title.seasonFlags shouldBe (keptSeasonBits or Anime.SEASON_SHOW_NOT_DOWNLOADED)
    }

    @Test
    fun `season sort reset writes the saved default in one update`() = runTest(vt.scheduler) {
        val writes = mutableListOf<AnimeUpdate>()
        val start = keptSeasonBits or chosenSeasonFilters
        val title = anime.copy(seasonFlags = start)
        val repository = mockk<AnimeRepository>(relaxed = true) {
            coEvery { getAnimeById(any()) } returns title
            coEvery { updateAnime(capture(writes)) } returns true
        }
        val model = loadedModel(listOf(episode(1)), title, seasonFlags = SetAnimeSeasonFlags(repository))

        model.resetSeasonSort()
        advanceUntilIdle()

        // A new install saves Source order, descending.
        writes.map { it.seasonFlags } shouldBe listOf(
            (start and (Anime.SEASON_SORT_MASK or Anime.SEASON_SORT_DIR_MASK).inv()) or
                Anime.SEASON_SORT_SOURCE or Anime.SEASON_SORT_DESC,
        )
    }

    @Test
    fun `set as default writes nothing about the range`() = runTest(vt.scheduler) {
        val model = loadedModel(listOf(episode(1), episode(101)))
        val loaded = model.success().anime

        model.setCurrentSettingsAsDefault(applyToExisting = true)
        advanceUntilIdle()
        coVerify(exactly = 1) { defaultFlags.awaitAll() }
        model.setEpisodeRange(oneToHundred)
        model.setCurrentSettingsAsDefault(applyToExisting = true)
        advanceUntilIdle()
        coVerify(exactly = 2) { defaultFlags.awaitAll() }

        verify(exactly = 2) { libraryPreferences.setEpisodeSettingsDefault(loaded) }
        verify(exactly = 2) { libraryPreferences.setEpisodeSettingsDefault(any()) }
        coVerify(exactly = 0) {
            episodeFlags.awaitSetAllFlags(any(), any(), any(), any(), any(), any(), any(), any(), any(), any())
        }
        model.success().episodeRange shouldBe oneToHundred
    }

    @Test
    fun `each unseen state saves its own flag`() = runTest(vt.scheduler) {
        val model = loadedModel(listOf(episode(1)))

        model.setUnseenFilter(TriState.ENABLED_IS)
        model.setUnseenFilter(TriState.ENABLED_NOT)
        model.setUnseenFilter(TriState.DISABLED)
        advanceUntilIdle()

        coVerify(exactly = 1) { episodeFlags.awaitSetUnseenFilter(any(), Anime.EPISODE_SHOW_UNSEEN) }
        coVerify(exactly = 1) { episodeFlags.awaitSetUnseenFilter(any(), Anime.EPISODE_SHOW_SEEN) }
        coVerify(exactly = 1) { episodeFlags.awaitSetUnseenFilter(any(), Anime.SHOW_ALL) }
    }

    @Test
    fun `continue ignores the range`() = runTest(vt.scheduler) {
        val model = loadedModel(listOf(episode(1), episode(2), episode(3)))

        model.setEpisodeRange(EntryNumberRange(2, 3))

        model.getNextUnseenEpisode()?.id shouldBe 1L
    }

    @Test
    fun `mark previous touches only items in the range`() = runTest(vt.scheduler) {
        val episodes = (1L..5L).map { episode(it) }
        val model = loadedModel(episodes)
        model.setEpisodeRange(EntryNumberRange(2, 5))

        model.markPreviousEpisodeSeen(episodes[3])
        advanceUntilIdle()

        coVerify(exactly = 1) { setSeenStatus.await(true, episodes[1], episodes[2]) }
    }

    @Test
    fun `bulk download takes only items in the range`() = runTest(vt.scheduler) {
        val episodes = listOf(episode(1), episode(2), episode(101))
        val model = loadedModel(episodes)
        model.setEpisodeRange(oneToHundred)

        model.runDownloadAction(DownloadAction.UNVIEWED_ITEMS)
        advanceUntilIdle()

        verify(exactly = 1) {
            downloadManager.downloadEpisodes(any(), episodes.take(2), any(), any(), any())
        }
    }

    @Test
    fun `contiguous selection stays in the range`() = runTest(vt.scheduler) {
        val model = loadedModel(
            episodes = listOf(episode(1), episode(500), episode(2), episode(3)),
            anime = anime.copy(episodeFlags = Anime.EPISODE_SORTING_SOURCE),
        )
        model.setEpisodeRange(oneToHundred)
        val rows = model.success().processedEpisodes

        for (row in listOf(rows.first(), rows.last())) {
            model.toggleSelection(row, selected = true, userSelected = true, fromLongPress = true)
        }

        model.selectedIds() shouldContainExactlyInAnyOrder listOf(1L, 2L, 3L)
    }

    @Test
    fun `select all and invert use the full list`() = runTest(vt.scheduler) {
        val model = loadedModel(listOf(episode(1), episode(2), episode(101)))
        model.setEpisodeRange(oneToHundred)

        model.toggleAllSelection(true)
        model.selectedIds() shouldContainExactlyInAnyOrder listOf(1L, 2L, 101L)

        model.toggleAllSelection(false)
        model.toggleSelection(model.success().processedEpisodes.first(), selected = true)
        model.invertSelection()
        model.selectedIds() shouldContainExactlyInAnyOrder listOf(2L, 101L)
    }

    @Test
    fun `the first load runs on the injected dispatcher`() = runTest(vt.scheduler) {
        val threads = CopyOnWriteArrayList<Thread>()
        every { downloadManager.isEpisodeDownloaded(any(), any(), any(), any(), any()) } answers {
            threads += Thread.currentThread()
            false
        }

        loadedModel(listOf(episode(1)))

        threads.distinct() shouldBe listOf(Thread.currentThread())
    }

    @Test
    fun `a flag write runs on the injected dispatcher`() = runTest(vt.scheduler) {
        val written = CompletableDeferred<Thread>()
        coEvery { episodeFlags.awaitSetUnseenFilter(any(), any()) } coAnswers {
            written.complete(Thread.currentThread())
            true
        }
        val model = loadedModel(listOf(episode(1)))

        model.setUnseenFilter(TriState.ENABLED_IS)

        written.await() shouldBe Thread.currentThread()
    }

    @Test
    fun `invert is right when the list changes at the same moment`() = runTest(vt.scheduler) {
        val first = listOf(episode(1), episode(2), episode(101))
        val model = loadedModel(first)
        model.toggleSelection(model.success().processedEpisodes.first(), selected = true)
        whenTheStateIsNextBuilt {
            updates.value = Triple(anime, first + episode(3), emptyList())
            testScheduler.runCurrent()
        }

        model.invertSelection()

        model.selectedIds() shouldContainExactlyInAnyOrder listOf(2L, 3L, 101L)
    }

    @Test
    fun `a long press range is right when the list changes at the same moment`() = runTest(vt.scheduler) {
        val first = listOf(episode(1), episode(2), episode(3))
        val model = loadedModel(first)
        model.toggleSelection(
            model.success().processedEpisodes.first(),
            selected = true,
            userSelected = true,
            fromLongPress = true,
        )
        whenTheStateIsNextBuilt {
            updates.value = Triple(anime, first + episode(101), emptyList())
            testScheduler.runCurrent()
        }

        model.toggleSelection(
            model.success().processedEpisodes[2],
            selected = true,
            userSelected = true,
            fromLongPress = true,
        )

        model.selectedIds() shouldContainExactlyInAnyOrder listOf(1L, 2L, 3L)
    }

    private fun whenTheStateIsNextBuilt(action: () -> Unit) {
        val preferences = testAppGraph.basePreferences
        var armed = true
        every { testAppGraph.basePreferences } answers {
            if (armed) {
                armed = false
                action()
            }
            preferences
        }
    }

    @Test
    fun `a display tap and a reset both stay`() = runTest(vt.scheduler) {
        val kept = Anime.EPISODE_SORTING_NUMBER or Anime.EPISODE_SORT_ASC
        val title = anime.copy(episodeFlags = kept or Anime.EPISODE_SHOW_UNSEEN)
        val store = StoredTitle(title)
        val model = loadedModel(listOf(episode(1)), title, SetAnimeEpisodeFlags(store.repository))

        model.setDisplayMode(Anime.EPISODE_DISPLAY_NUMBER)
        model.resetEpisodeFilters(keepDownloaded = false)
        advanceUntilIdle()

        store.title.episodeFlags shouldBe (kept or Anime.EPISODE_DISPLAY_NUMBER)
    }

    @Test
    fun `season changes in a row all stay`() = runTest(vt.scheduler) {
        val title = anime.copy(
            seasonFlags = Anime.SEASON_SHOW_DOWNLOADED or
                Anime.SEASON_OVERLAY_UNSEEN_MASK or
                Anime.SEASON_OVERLAY_LOCAL_MASK or
                Anime.SEASON_OVERLAY_CONT_MASK,
        )
        val store = StoredTitle(title)
        val model = loadedModel(listOf(episode(1)), title, seasonFlags = SetAnimeSeasonFlags(store.repository))

        model.setSeasonDownloadedFilter(TriState.ENABLED_NOT)
        model.setSeasonUnseenFilter(TriState.ENABLED_IS)
        model.setSeasonStartedFilter(TriState.ENABLED_IS)
        model.setSeasonCompletedFilter(TriState.ENABLED_IS)
        model.setSeasonBookmarkedFilter(TriState.ENABLED_NOT)
        model.setSeasonFillermarkedFilter(TriState.ENABLED_NOT)
        model.setSeasonSorting(Anime.SEASON_SORT_ALPHABET)
        model.setSeasonDisplayGridMode(SeasonDisplayMode.List)
        model.setSeasonDisplayGridSize(5)
        model.setSeasonDownloadOverlay(true)
        model.setSeasonUnseenOverlay(false)
        model.setSeasonLocalOverlay(false)
        model.setSeasonLangOverlay(true)
        model.setSeasonContinueOverlay(false)
        model.setSeasonDisplayMode(Anime.SEASON_DISPLAY_MODE_NUMBER)
        advanceUntilIdle()

        store.title.seasonFlags shouldBe (
            Anime.SEASON_SHOW_NOT_DOWNLOADED or
                Anime.SEASON_SHOW_UNSEEN or
                Anime.SEASON_SHOW_STARTED or
                Anime.SEASON_SHOW_COMPLETED or
                Anime.SEASON_SHOW_NOT_BOOKMARKED or
                Anime.SEASON_SHOW_NOT_FILLERMARKED or
                Anime.SEASON_SORT_ALPHABET or
                Anime.SEASON_SORT_ASC or
                (3L shl Anime.SEASON_GRID_DISPLAY_MODE_BIT_OFFSET) or
                (5L shl Anime.SEASON_GRID_DISPLAY_SIZE_BIT_OFFSET) or
                Anime.SEASON_OVERLAY_DOWNLOADED_MASK or
                Anime.SEASON_OVERLAY_LANG_MASK or
                Anime.SEASON_DISPLAY_MODE_NUMBER
            )
    }

    @Test
    fun `a season reset and the taps around it all stay`() = runTest(vt.scheduler) {
        val title = anime.copy(seasonFlags = keptSeasonBits or chosenSeasonFilters)
        val store = StoredTitle(title)
        val model = loadedModel(listOf(episode(1)), title, seasonFlags = SetAnimeSeasonFlags(store.repository))

        model.setSeasonStartedFilter(TriState.ENABLED_IS)
        model.resetSeasonFilters(keepDownloaded = false)
        model.setSeasonBookmarkedFilter(TriState.ENABLED_IS)
        model.setSeasonSorting(Anime.SEASON_SORT_ALPHABET)
        model.resetSeasonSort()
        model.setSeasonDisplayGridSize(7)
        advanceUntilIdle()

        // A new install saves Source order, descending.
        val changed = Anime.SEASON_SORT_MASK or Anime.SEASON_SORT_DIR_MASK or Anime.SEASON_GRID_DISPLAY_SIZE_MASK
        store.title.seasonFlags shouldBe (
            (keptSeasonBits and changed.inv()) or
                Anime.SEASON_SORT_SOURCE or
                Anime.SEASON_SORT_DESC or
                (7L shl Anime.SEASON_GRID_DISPLAY_SIZE_BIT_OFFSET) or
                Anime.SEASON_SHOW_BOOKMARKED
            )
    }

    @Test
    fun `a grid tap before a season filter reset stays`() = runTest(vt.scheduler) {
        val store = StoredTitle(anime.copy(seasonFlags = keptSeasonBits or chosenSeasonFilters))
        val model = loadedModel(listOf(episode(1)), store.title, seasonFlags = SetAnimeSeasonFlags(store.repository))

        model.setSeasonDisplayGridSize(7)
        model.resetSeasonFilters(keepDownloaded = false)
        advanceUntilIdle()

        store.title.seasonFlags shouldBe (
            (keptSeasonBits and Anime.SEASON_GRID_DISPLAY_SIZE_MASK.inv()) or
                (7L shl Anime.SEASON_GRID_DISPLAY_SIZE_BIT_OFFSET)
            )
    }

    @Test
    fun `a filter tap after a reset stays alone`() = runTest(vt.scheduler) {
        val kept = Anime.EPISODE_SORTING_NUMBER or Anime.EPISODE_SORT_ASC
        val title = anime.copy(episodeFlags = kept or Anime.EPISODE_SHOW_UNSEEN)
        val store = StoredTitle(title)
        val model = loadedModel(listOf(episode(1)), title, SetAnimeEpisodeFlags(store.repository))

        model.resetEpisodeFilters(keepDownloaded = false)
        model.setBookmarkedFilter(TriState.ENABLED_IS)
        advanceUntilIdle()

        store.title.episodeFlags shouldBe (kept or Anime.EPISODE_SHOW_BOOKMARKED)
    }

    @Test
    fun `invert selects only items outside the range`() = runTest(vt.scheduler) {
        val model = loadedModel(listOf(episode(1), episode(2), episode(101)))
        model.setEpisodeRange(oneToHundred)
        model.success().processedEpisodes.forEach { row ->
            model.toggleSelection(row, selected = true)
        }

        model.invertSelection()

        model.selectedIds() shouldContainExactlyInAnyOrder listOf(101L)
        model.success().processedEpisodes.none { it.selected } shouldBe true
        model.success().isAnySelected shouldBe true
    }

    @Test
    fun `a long press after invert selects only that row`() = runTest(vt.scheduler) {
        val model = loadedModel(listOf(episode(1), episode(2), episode(3), episode(101)))
        model.setEpisodeRange(oneToHundred)
        model.success().processedEpisodes.forEach { row ->
            model.toggleSelection(row, selected = true)
        }
        model.invertSelection()

        model.toggleSelection(
            model.success().processedEpisodes[2],
            selected = true,
            userSelected = true,
            fromLongPress = true,
        )

        model.selectedIds() shouldContainExactlyInAnyOrder listOf(3L, 101L)
    }

    private fun AnimeScreenModel.success() = state.value as AnimeScreenModel.State.Success

    private fun AnimeScreenModel.selectedIds() = success().episodes.filter { it.selected }.map { it.id }

    private fun TestScope.loadedModel(
        episodes: List<Episode>,
        anime: Anime = Companion.anime,
        episodeFlags: SetAnimeEpisodeFlags = this@AnimeScreenModelRangeTest.episodeFlags,
        seasonFlags: SetAnimeSeasonFlags = mockk(relaxed = true),
    ): AnimeScreenModel {
        updates.value = Triple(anime, episodes, emptyList())
        val model = viewModelStore.create { createModel(anime, episodes, episodeFlags, seasonFlags) }
        advanceUntilIdle()
        return model
    }

    private fun createModel(
        anime: Anime,
        episodes: List<Episode>,
        episodeFlags: SetAnimeEpisodeFlags,
        seasonFlags: SetAnimeSeasonFlags,
    ): AnimeScreenModel {
        val getAnimeAndEpisodesAndSeasons = mockk<GetAnimeWithEpisodesAndSeasons> {
            coEvery { subscribe(any()) } returns updates
            coEvery { awaitAnime(anime.id) } returns anime
            coEvery { awaitEpisodes(anime.id) } returns episodes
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
            setAnimeSeasonFlags = seasonFlags,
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
            animeRepository = mockk(relaxed = true),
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

    private var nextSourceOrder = 0L

    private fun episode(id: Long, number: Double = id.toDouble()) = Episode.create().copy(
        id = id,
        animeId = 1L,
        name = "Episode $id",
        episodeNumber = number,
        sourceOrder = nextSourceOrder++,
    )

    /** Suspends between the read and the write, as a database does. */
    private class StoredTitle(var title: Anime) {
        val repository = mockk<AnimeRepository>(relaxed = true) {
            coEvery { getAnimeById(any()) } answers { title }
            coEvery { updateAnime(any()) } coAnswers {
                yield()
                val update = firstArg<AnimeUpdate>()
                title = title.copy(
                    episodeFlags = update.episodeFlags ?: title.episodeFlags,
                    seasonFlags = update.seasonFlags ?: title.seasonFlags,
                )
                true
            }
        }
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
