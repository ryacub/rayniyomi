package eu.kanade.tachiyomi.data.migration

import eu.kanade.domain.entries.manga.interactor.UpdateManga
import eu.kanade.domain.source.manga.interactor.UpdateMangaFromRemote
import eu.kanade.tachiyomi.data.cache.MangaCoverCache
import eu.kanade.tachiyomi.data.download.manga.MangaDownloadManager
import eu.kanade.tachiyomi.data.track.TrackerManager
import eu.kanade.tachiyomi.source.MangaSource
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
import tachiyomi.domain.entries.manga.interactor.GetManga
import tachiyomi.domain.entries.manga.model.LinkMangaSourcesResult
import tachiyomi.domain.entries.manga.model.Manga
import tachiyomi.domain.entries.manga.model.MangaUpdate
import tachiyomi.domain.entries.manga.repository.MangaSourceLinkRepository
import tachiyomi.domain.source.manga.service.MangaSourceManager
import tachiyomi.domain.track.manga.interactor.GetMangaTracks
import java.io.IOException

class MangaMigratorTest {

    private val oldManga = Manga.create().copy(id = 1L, source = 10L, title = "Old")
    private val newManga = Manga.create().copy(id = 2L, source = 20L, title = "New")
    private val allFlags = Int.MAX_VALUE

    private val oldSource = mockk<MangaSource>(relaxed = true)
    private val newSource = mockk<MangaSource>(relaxed = true)
    private val initialized = MutableStateFlow(true)
    private val sourceManager = mockk<MangaSourceManager> {
        every { isInitialized } returns initialized
        every { get(10L) } returns oldSource
        every { get(20L) } returns newSource
    }
    private val downloadManager = mockk<MangaDownloadManager>(relaxed = true)
    private val updateManga = mockk<UpdateManga>(relaxed = true)
    private val getManga = mockk<GetManga> {
        coEvery { await(1L) } returns oldManga
        coEvery { await(2L) } returns newManga
    }
    private val linkRepository = mockk<MangaSourceLinkRepository>(relaxed = true)
    private val updateMangaFromRemote = mockk<UpdateMangaFromRemote>()
    private val getTracks = mockk<GetMangaTracks> {
        coEvery { await(any()) } returns emptyList()
    }
    private val trackerManager = mockk<TrackerManager> {
        every { trackers } returns emptyList()
    }

    private val migrator = MangaMigrator(
        sourceManager = sourceManager,
        downloadManager = downloadManager,
        updateManga = updateManga,
        getManga = getManga,
        getChaptersByMangaId = mockk(relaxed = true),
        updateMangaFromRemote = updateMangaFromRemote,
        updateChapter = mockk(relaxed = true),
        getCategories = mockk(relaxed = true),
        setMangaCategories = mockk(relaxed = true),
        getTracks = getTracks,
        insertTrack = mockk(relaxed = true),
        coverCache = mockk<MangaCoverCache>(relaxed = true),
        trackerManager = trackerManager,
        sourceLinkRepository = linkRepository,
    )

    private fun request(replace: Boolean, flags: Int) = MangaMigrationRequest(
        oldId = oldManga.id,
        newId = newManga.id,
        replace = replace,
        flags = flags,
        oldChapterFlags = oldManga.chapterFlags,
        oldViewerFlags = oldManga.viewerFlags,
        newDateAdded = 5_000L,
        link = null,
    )

    private fun remoteFetchSucceeds() {
        coEvery { updateMangaFromRemote(any<Manga>(), any(), any(), any(), any()) } returns Result.success(mockk())
    }

    @Test
    fun `failed remote fetch reports failure and leaves the new entry out of the library`() = runTest {
        coEvery {
            updateMangaFromRemote(any<Manga>(), any(), any(), any(), any())
        } returns Result.failure(IOException("offline"))

        val result = migrator.migrate(request(replace = true, flags = allFlags))

        result.shouldBeInstanceOf<MigrationResult.Failure>()
        coVerify(exactly = 0) { updateManga.await(any()) }
        coVerify(exactly = 0) { updateManga.awaitUpdateFavorite(oldManga.id, false) }
    }

    @Test
    fun `rejected library write keeps the old entry and its downloads`() = runTest {
        remoteFetchSucceeds()
        coEvery { updateManga.await(any()) } returns false

        val result = migrator.migrate(request(replace = true, flags = allFlags))

        result.shouldBeInstanceOf<MigrationResult.Failure>()
        coVerify(exactly = 0) { downloadManager.deleteMangaAndAwait(any(), any(), any()) }
        coVerify(exactly = 0) { updateManga.awaitUpdateFavorite(oldManga.id, false) }
    }

    @Test
    fun `rejected unfavorite of the old entry keeps its downloads`() = runTest {
        remoteFetchSucceeds()
        coEvery { updateManga.await(any()) } returns true
        coEvery { updateManga.awaitUpdateFavorite(any(), any()) } returns false

        val result = migrator.migrate(request(replace = true, flags = allFlags))

        result.shouldBeInstanceOf<MigrationResult.Failure>()
        coVerify(exactly = 0) { downloadManager.deleteMangaAndAwait(any(), any(), any()) }
    }

    @Test
    fun `successful migration reports success`() = runTest {
        remoteFetchSucceeds()
        coEvery { updateManga.await(any()) } returns true
        coEvery { updateManga.awaitUpdateFavorite(any(), any()) } returns true

        val result = migrator.migrate(request(replace = true, flags = allFlags))

        result shouldBe MigrationResult.Success
        coVerify(exactly = 1) { downloadManager.deleteMangaAndAwait(oldManga, oldSource, any()) }
        coVerify(exactly = 1) { updateManga.awaitUpdateFavorite(oldManga.id, false) }
    }

    @Test
    fun `cancellation propagates to the caller`() = runTest {
        coEvery {
            updateMangaFromRemote(any<Manga>(), any(), any(), any(), any())
        } throws CancellationException("left screen")

        val error = runCatching {
            migrator.migrate(request(replace = true, flags = allFlags))
        }.exceptionOrNull()

        error.shouldBeInstanceOf<CancellationException>()
    }

    private val updates = mutableListOf<MangaUpdate>()

    private fun libraryUpdatesAreRecorded() {
        coEvery { updateMangaFromRemote(any<Manga>(), any(), any(), any(), any()) } returns Result.success(mockk())
        coEvery { updateManga.await(any()) } coAnswers {
            updates += firstArg<MangaUpdate>()
            true
        }
        coEvery { updateManga.awaitUpdateFavorite(any(), any()) } returns true
    }

    private fun savedRequest(replace: Boolean, link: LinkMove? = null) = MangaMigrationRequest(
        oldId = oldManga.id,
        newId = newManga.id,
        replace = replace,
        flags = allFlags,
        oldChapterFlags = 3L,
        oldViewerFlags = 5L,
        newDateAdded = if (replace) 7_000L else 9_000L,
        link = link,
    )

    private fun entryAfterFirstRun() = oldManga.copy(favorite = false, dateAdded = 0L, chapterFlags = 0L)

    @Test
    fun `a Migrate run twice writes the date added and flags of the request both times`() = runTest {
        libraryUpdatesAreRecorded()
        val request = savedRequest(replace = true)

        migrator.migrate(request) shouldBe MigrationResult.Success
        coEvery { getManga.await(1L) } returns entryAfterFirstRun()
        migrator.migrate(request) shouldBe MigrationResult.Success

        updates.map { Triple(it.dateAdded, it.chapterFlags, it.viewerFlags) } shouldBe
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
    fun `a Migrate with a link move moves the link of the old entry to the new entry`() = runTest {
        libraryUpdatesAreRecorded()
        coEvery { linkRepository.moveLink(1L, 2L, 9L) } returns LinkMangaSourcesResult.Linked

        migrator.migrate(savedRequest(replace = true, link = LinkMove(otherId = 9L))) shouldBe MigrationResult.Success

        coVerify(exactly = 1) { linkRepository.moveLink(1L, 2L, 9L) }
    }

    @Test
    fun `a failed link move still gives Success`() = runTest {
        libraryUpdatesAreRecorded()
        coEvery { linkRepository.moveLink(any(), any(), any()) } returns LinkMangaSourcesResult.Conflict

        migrator.migrate(savedRequest(replace = true, link = LinkMove(otherId = 9L))) shouldBe MigrationResult.Success

        coVerify(exactly = 1) { linkRepository.moveLink(1L, 2L, 9L) }
    }

    @Test
    fun `a Copy with a link move calls no link method`() = runTest {
        libraryUpdatesAreRecorded()

        migrator.migrate(savedRequest(replace = false, link = LinkMove(otherId = 9L))) shouldBe MigrationResult.Success

        coVerify(exactly = 0) { linkRepository.moveLink(any(), any(), any()) }
        coVerify(exactly = 0) { linkRepository.link(any(), any()) }
    }

    @Test
    fun `a Migrate without a link move calls no link method`() = runTest {
        libraryUpdatesAreRecorded()

        migrator.migrate(savedRequest(replace = true)) shouldBe MigrationResult.Success

        coVerify(exactly = 0) { linkRepository.moveLink(any(), any(), any()) }
        coVerify(exactly = 0) { linkRepository.link(any(), any()) }
    }

    @Test
    fun `a migration waits for the sources to load before it looks up the new source`() = runTest {
        remoteFetchSucceeds()
        coEvery { updateManga.await(any()) } returns true
        coEvery { updateManga.awaitUpdateFavorite(any(), any()) } returns true
        initialized.value = false
        every { sourceManager.get(20L) } returns null

        val result = async { migrator.migrate(request(replace = true, flags = allFlags)) }
        runCurrent()
        every { sourceManager.get(20L) } returns newSource
        initialized.value = true

        result.await() shouldBe MigrationResult.Success
    }
}
