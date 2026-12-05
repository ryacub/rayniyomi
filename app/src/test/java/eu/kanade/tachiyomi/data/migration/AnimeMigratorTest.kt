package eu.kanade.tachiyomi.data.migration

import eu.kanade.domain.entries.anime.interactor.UpdateAnime
import eu.kanade.domain.items.episode.interactor.SyncEpisodesWithSource
import eu.kanade.tachiyomi.animesource.AnimeSource
import eu.kanade.tachiyomi.animesource.model.FetchType
import eu.kanade.tachiyomi.animesource.model.SAnimeEpisodeUpdate
import eu.kanade.tachiyomi.data.download.anime.AnimeDownloadManager
import eu.kanade.tachiyomi.data.track.TrackerManager
import io.kotest.matchers.shouldBe
import io.kotest.matchers.types.shouldBeInstanceOf
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Test
import tachiyomi.domain.entries.anime.interactor.GetAnime
import tachiyomi.domain.entries.anime.model.Anime
import tachiyomi.domain.entries.anime.model.AnimeUpdate
import tachiyomi.domain.items.episode.interactor.GetEpisodesByAnimeId
import tachiyomi.domain.items.episode.model.Episode
import tachiyomi.domain.source.anime.service.AnimeSourceManager
import tachiyomi.domain.track.anime.interactor.GetAnimeTracks
import java.io.IOException

class AnimeMigratorTest {

    private val oldAnime = Anime.create().copy(id = 1L, source = 10L, title = "Old")
    private val newAnime = Anime.create().copy(id = 2L, source = 20L, title = "New")
    private val allFlags = Int.MAX_VALUE

    private val oldSource = mockk<AnimeSource>(relaxed = true)
    private val newSource = mockk<AnimeSource>(relaxed = true)
    private val initialized = MutableStateFlow(true)
    private val sourceManager = mockk<AnimeSourceManager> {
        every { isInitialized } returns initialized
        every { get(10L) } returns oldSource
        every { get(20L) } returns newSource
    }
    private val downloadManager = mockk<AnimeDownloadManager>(relaxed = true)
    private val updateAnime = mockk<UpdateAnime>(relaxed = true)
    private val getAnime = mockk<GetAnime> {
        coEvery { await(1L) } returns oldAnime
        coEvery { await(2L) } returns newAnime
    }
    private val getTracks = mockk<GetAnimeTracks> {
        coEvery { await(any()) } returns emptyList()
    }
    private val getEpisodes = mockk<GetEpisodesByAnimeId>(relaxed = true)
    private val syncEpisodesWithSource = mockk<SyncEpisodesWithSource>(relaxed = true)
    private val trackerManager = mockk<TrackerManager> {
        every { trackers } returns emptyList()
    }

    private val migrator = AnimeMigrator(
        sourceManager = sourceManager,
        downloadManager = downloadManager,
        updateAnime = updateAnime,
        getAnime = getAnime,
        getEpisodesByAnimeId = getEpisodes,
        syncEpisodesWithSource = syncEpisodesWithSource,
        updateEpisode = mockk(relaxed = true),
        getCategories = mockk(relaxed = true),
        setAnimeCategories = mockk(relaxed = true),
        getTracks = getTracks,
        insertTrack = mockk(relaxed = true),
        coverCache = mockk(relaxed = true),
        backgroundCache = mockk(relaxed = true),
        trackerManager = trackerManager,
    )

    private fun request(replace: Boolean, flags: Int) = AnimeMigrationRequest(
        oldId = oldAnime.id,
        newId = newAnime.id,
        replace = replace,
        flags = flags,
        oldEpisodeFlags = oldAnime.episodeFlags,
        oldViewerFlags = oldAnime.viewerFlags,
        newDateAdded = 5_000L,
    )

    @Test
    fun `failed episode fetch reports failure and leaves the new entry out of the library`() = runTest {
        coEvery { newSource.getAnimeEpisodeUpdate(any(), any(), false, true) } throws IOException("offline")

        val result = migrator.migrate(request(replace = true, flags = allFlags))

        result.shouldBeInstanceOf<MigrationResult.Failure>()
        coVerify(exactly = 0) { updateAnime.await(any()) }
        coVerify(exactly = 0) { updateAnime.awaitUpdateFavorite(oldAnime.id, false) }
    }

    @Test
    fun `failed episode sync reports failure and keeps the old entry and its downloads`() = runTest {
        coEvery { newSource.getAnimeEpisodeUpdate(any(), any(), false, true) } answers
            { SAnimeEpisodeUpdate(firstArg(), emptyList()) }
        coEvery { syncEpisodesWithSource.await(any(), any(), any(), any(), any()) } throws IllegalStateException("db")
        coEvery { updateAnime.await(any()) } returns true
        coEvery { updateAnime.awaitUpdateFavorite(any(), any()) } returns true

        val result = migrator.migrate(request(replace = true, flags = allFlags))

        result.shouldBeInstanceOf<MigrationResult.Failure>()
        coVerify(exactly = 0) { downloadManager.deleteAnimeAndAwait(any(), any(), any()) }
        coVerify(exactly = 0) { updateAnime.awaitUpdateFavorite(oldAnime.id, false) }
    }

    @Test
    fun `rejected library write keeps the old entry and its downloads`() = runTest {
        coEvery { newSource.getAnimeEpisodeUpdate(any(), any(), false, true) } answers
            { SAnimeEpisodeUpdate(firstArg(), emptyList()) }
        coEvery { updateAnime.await(any()) } returns false

        val result = migrator.migrate(request(replace = true, flags = allFlags))

        result.shouldBeInstanceOf<MigrationResult.Failure>()
        coVerify(exactly = 0) { downloadManager.deleteAnimeAndAwait(any(), any(), any()) }
        coVerify(exactly = 0) { updateAnime.awaitUpdateFavorite(oldAnime.id, false) }
    }

    @Test
    fun `rejected unfavorite of the old entry keeps its downloads`() = runTest {
        coEvery { newSource.getAnimeEpisodeUpdate(any(), any(), false, true) } answers
            { SAnimeEpisodeUpdate(firstArg(), emptyList()) }
        coEvery { updateAnime.await(any()) } returns true
        coEvery { updateAnime.awaitUpdateFavorite(any(), any()) } returns false

        val result = migrator.migrate(request(replace = true, flags = allFlags))

        result.shouldBeInstanceOf<MigrationResult.Failure>()
        coVerify(exactly = 0) { downloadManager.deleteAnimeAndAwait(any(), any(), any()) }
    }

    @Test
    fun `successful migration reports success`() = runTest {
        coEvery { newSource.getAnimeEpisodeUpdate(any(), any(), false, true) } answers
            { SAnimeEpisodeUpdate(firstArg(), emptyList()) }
        coEvery { updateAnime.await(any()) } returns true
        coEvery { updateAnime.awaitUpdateFavorite(any(), any()) } returns true

        val result = migrator.migrate(request(replace = true, flags = allFlags))

        result shouldBe MigrationResult.Success
        coVerify(exactly = 1) { downloadManager.deleteAnimeAndAwait(oldAnime, oldSource, any()) }
        coVerify(exactly = 1) { updateAnime.awaitUpdateFavorite(oldAnime.id, false) }
    }

    @Test
    fun `migration supplies cached destination episodes to incremental sources`() = runTest {
        val stored = Episode.create().copy(url = "cached", name = "Cached")
        coEvery { getEpisodes.await(newAnime.id) } returns listOf(stored)
        coEvery { newSource.getAnimeEpisodeUpdate(any(), any(), false, true) } answers
            { SAnimeEpisodeUpdate(firstArg(), secondArg()) }
        coEvery { updateAnime.await(any()) } returns true

        migrator.migrate(request(replace = false, flags = 0)) shouldBe MigrationResult.Success

        coVerify {
            syncEpisodesWithSource.await(
                match { it.map { episode -> episode.url } == listOf(stored.url) },
                newAnime,
                newSource,
                any(),
                any(),
            )
        }
    }

    @Test
    fun `cancellation propagates to the caller`() = runTest {
        coEvery { newSource.getAnimeEpisodeUpdate(any(), any(), false, true) } throws
            CancellationException("left screen")

        val error = runCatching {
            migrator.migrate(request(replace = true, flags = allFlags))
        }.exceptionOrNull()

        error.shouldBeInstanceOf<CancellationException>()
    }

    private val updates = mutableListOf<AnimeUpdate>()

    private fun libraryUpdatesAreRecorded() {
        coEvery { newSource.getAnimeEpisodeUpdate(any(), any(), false, true) } answers
            { SAnimeEpisodeUpdate(firstArg(), emptyList()) }
        coEvery { updateAnime.await(any()) } coAnswers {
            updates += firstArg<AnimeUpdate>()
            true
        }
        coEvery { updateAnime.awaitUpdateFavorite(any(), any()) } returns true
    }

    private fun savedRequest(replace: Boolean) = AnimeMigrationRequest(
        oldId = oldAnime.id,
        newId = newAnime.id,
        replace = replace,
        flags = allFlags,
        oldEpisodeFlags = 3L,
        oldViewerFlags = 5L,
        newDateAdded = if (replace) 7_000L else 9_000L,
    )

    @Test
    fun `a Migrate run twice writes the date added and flags of the request both times`() = runTest {
        libraryUpdatesAreRecorded()
        val request = savedRequest(replace = true)

        migrator.migrate(request) shouldBe MigrationResult.Success
        coEvery { getAnime.await(1L) } returns oldAnime.copy(favorite = false, dateAdded = 0L, episodeFlags = 0L)
        migrator.migrate(request) shouldBe MigrationResult.Success

        updates.map { Triple(it.dateAdded, it.episodeFlags, it.viewerFlags) } shouldBe
            List(2) { Triple(7_000L, 3L, 5L) }
    }

    @Test
    fun `a Copy run twice writes the new date added of the request`() = runTest {
        libraryUpdatesAreRecorded()
        val request = savedRequest(replace = false)

        migrator.migrate(request) shouldBe MigrationResult.Success
        migrator.migrate(request) shouldBe MigrationResult.Success

        updates.map { it.dateAdded } shouldBe listOf(9_000L, 9_000L)
    }

    @Test
    fun `entries with different fetch types give Failure and write nothing`() = runTest {
        libraryUpdatesAreRecorded()
        coEvery { getAnime.await(2L) } returns newAnime.copy(fetchType = FetchType.Seasons)

        migrator.migrate(savedRequest(replace = true)).shouldBeInstanceOf<MigrationResult.Failure>()

        updates shouldBe emptyList()
    }

    @Test
    fun `a migration waits for the sources to load before it looks up the new source`() = runTest {
        coEvery { newSource.getAnimeEpisodeUpdate(any(), any(), false, true) } answers
            { SAnimeEpisodeUpdate(firstArg(), secondArg()) }
        coEvery { updateAnime.await(any()) } returns true
        initialized.value = false
        every { sourceManager.get(20L) } returns null

        val result = async { migrator.migrate(request(replace = false, flags = 0)) }
        runCurrent()
        every { sourceManager.get(20L) } returns newSource
        initialized.value = true

        result.await() shouldBe MigrationResult.Success
    }
}
