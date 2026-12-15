package eu.kanade.tachiyomi.data.download.anime

import android.app.Notification
import android.content.Context
import androidx.core.app.NotificationCompat
import com.hippo.unifile.UniFile
import eu.kanade.tachiyomi.analytics.disabledUsageAnalytics
import eu.kanade.tachiyomi.animesource.model.Video
import eu.kanade.tachiyomi.animesource.online.AnimeHttpSource
import eu.kanade.tachiyomi.data.download.anime.model.AnimeDownload
import eu.kanade.tachiyomi.data.download.anime.resume.DownloadProgress
import eu.kanade.tachiyomi.data.download.anime.resume.DownloadStateStore
import eu.kanade.tachiyomi.data.download.anime.strategy.DownloadStrategySelector
import eu.kanade.tachiyomi.data.download.core.LowStorageException
import eu.kanade.tachiyomi.data.download.model.DownloadBlockedReason
import eu.kanade.tachiyomi.data.download.model.DownloadDisplayStatus
import eu.kanade.tachiyomi.data.notification.NotificationHandler
import eu.kanade.tachiyomi.data.notification.NotificationReceiver
import eu.kanade.tachiyomi.di.testAppGraph
import eu.kanade.tachiyomi.ui.player.loader.EpisodeLoader
import eu.kanade.tachiyomi.util.storage.DiskUtil
import eu.kanade.tachiyomi.util.system.notificationBuilder
import eu.kanade.tachiyomi.util.system.notify
import io.mockk.coEvery
import io.mockk.every
import io.mockk.just
import io.mockk.mockk
import io.mockk.mockkConstructor
import io.mockk.mockkObject
import io.mockk.mockkStatic
import io.mockk.runs
import io.mockk.unmockkConstructor
import io.mockk.unmockkObject
import io.mockk.unmockkStatic
import io.mockk.verify
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import kotlinx.serialization.json.Json
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import tachiyomi.core.common.i18n.stringResource
import tachiyomi.domain.download.service.DownloadPreferences
import tachiyomi.domain.entries.anime.interactor.GetAnime
import tachiyomi.domain.entries.anime.model.Anime
import tachiyomi.domain.items.episode.interactor.GetEpisode
import tachiyomi.domain.items.episode.model.Episode
import tachiyomi.domain.source.anime.service.AnimeSourceManager
import java.io.FileNotFoundException
import java.io.IOException
import java.util.Collections
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean

class AnimeDownloaderTest {

    private lateinit var downloader: AnimeDownloader
    private lateinit var testContext: Context
    private val testDispatcher = StandardTestDispatcher()
    private val strategySelector = mockk<DownloadStrategySelector>()
    private val resumeFileEvents = Collections.synchronizedList(mutableListOf<String>())
    private val stateStore = mockk<DownloadStateStore> {
        every { saveProgress(any()) } answers { resumeFileEvents += "save ${firstArg<DownloadProgress>().episodeId}" }
        every { deleteProgress(any()) } answers { resumeFileEvents += "delete ${firstArg<Long>()}" }
    }
    private val partialEpisodeDir = mockk<UniFile> {
        every { delete() } answers {
            resumeFileEvents += "delete partial dir"
            true
        }
    }
    private val provider = mockk<AnimeDownloadProvider>(relaxed = true) {
        every { getEpisodeDirName(any(), any()) } answers { firstArg() }
        every { findAnimeDir(any(), any()) } returns mockk {
            every { findFile(any()) } answers {
                partialEpisodeDir.takeIf { firstArg<String>() == "Ch1${AnimeDownloader.TMP_DIR_SUFFIX}" }
            }
        }
    }

    @BeforeEach
    fun setUp() {
        Dispatchers.setMain(testDispatcher)

        val downloadPreferences = mockk<DownloadPreferences>(relaxed = true)
        every { downloadPreferences.useExternalDownloader().get() } returns false
        every { downloadPreferences.multiThreadDownloads().get() } returns false
        every { downloadPreferences.numberOfDownloads().get() } returns 1
        every { downloadPreferences.multiThreadConnections().get() } returns 2

        every { testAppGraph.downloadPreferences } returns downloadPreferences
        every { testAppGraph.animeSourceManager } returns mockk(relaxed = true) {
            every { isInitialized } returns MutableStateFlow(true)
        }
        every { testAppGraph.json } returns Json { ignoreUnknownKeys = true }
        every { testAppGraph.getAnime } returns mockk(relaxed = true)
        every { testAppGraph.getEpisode } returns mockk(relaxed = true)

        mockkObject(DiskUtil)
        every { DiskUtil.getAvailableStorageSpace(any<UniFile>()) } returns 1_000_000_000L

        mockkStatic("tachiyomi.core.common.i18n.LocalizeKt")
        mockkStatic("eu.kanade.tachiyomi.util.system.NotificationExtensionsKt")
        mockkObject(AnimeDownloadJob.Companion)
        every { AnimeDownloadJob.stop(any()) } just runs
        mockkConstructor(AnimeDownloadNotifier::class)
        mockkObject(NotificationHandler)
        every { anyConstructed<AnimeDownloadNotifier>().onError(any(), any(), any(), any()) } just runs
        every { anyConstructed<AnimeDownloadNotifier>().onWarning(any(), any(), any(), any()) } just runs
        every { anyConstructed<AnimeDownloadNotifier>().onQueueStatusSummary(any()) } just runs
        every { anyConstructed<AnimeDownloadNotifier>().onProgressChange(any()) } just runs
        every { anyConstructed<AnimeDownloadNotifier>().onPaused() } just runs
        every { anyConstructed<AnimeDownloadNotifier>().onComplete() } just runs
        every { anyConstructed<AnimeDownloadNotifier>().dismissProgress() } just runs
        every { NotificationHandler.openDownloadManagerPendingActivity(any()) } returns mockk(relaxed = true)
        mockkObject(NotificationReceiver.Companion)
        every { NotificationReceiver.openAnimeEntryPendingActivity(any(), any()) } returns mockk(relaxed = true)

        testContext = mockk<Context>(relaxed = true)
        val context = testContext
        every { context.getSharedPreferences(any(), Context.MODE_PRIVATE) } returns mockk(relaxed = true) {
            every { all } returns emptyMap()
            every { getBoolean(any(), any()) } returns true
            every { edit() } returns mockk(relaxed = true) {
                every { commit() } returns true
            }
        }
        val notificationBuilder = mockk<NotificationCompat.Builder>(relaxed = true)
        every { context.notificationBuilder(any(), any()) } returns notificationBuilder
        every { context.notify(any<Int>(), any<Notification>()) } just runs
        every { context.stringResource(any()) } returns "mocked"

        downloader = AnimeDownloader(
            context = context,
            provider = provider,
            cache = mockk(relaxed = true),
            sourceManager = mockk(relaxed = true),
            stateStore = stateStore,
            strategySelector = strategySelector,
            multiThreadDownloader = mockk(relaxed = true),
        )
        runBlocking { withTimeout(5_000) { downloader.awaitQueueRestore() } }
    }

    @AfterEach
    fun tearDown() {
        every { testAppGraph.downloadPreferences.useExternalDownloader().get() } returns false
        unmockkStatic("tachiyomi.core.common.i18n.LocalizeKt")
        unmockkStatic("eu.kanade.tachiyomi.util.system.NotificationExtensionsKt")
        unmockkObject(NotificationHandler)
        unmockkConstructor(AnimeDownloadNotifier::class)
        unmockkObject(AnimeDownloadJob.Companion)
        unmockkObject(NotificationReceiver.Companion)
        unmockkObject(DiskUtil)
        unmockkObject(EpisodeLoader.Companion)
        Dispatchers.resetMain()
    }

    private val source = mockk<AnimeHttpSource>(relaxed = true)

    private fun testDownload(
        video: Video? = null,
        episodeId: Long = 1L,
        episodeName: String = "Ch$episodeId",
    ): AnimeDownload =
        AnimeDownload(
            source = source,
            anime = Anime.create().copy(id = 1L, title = "Test"),
            episode = Episode.create().copy(id = episodeId, name = episodeName),
        ).apply { this.video = video }

    @Test
    fun `removing an episode from the queue deletes its resume progress and partial files`() = runTest {
        downloader.addToStartOfQueue(listOf(testDownload()))

        downloader.removeFromQueueByEpisodeIds(listOf(1L))

        verify(timeout = 2_000) { stateStore.deleteProgress(1L) }
        verify(timeout = 2_000) { partialEpisodeDir.delete() }
    }

    @Test
    fun `clearing the queue deletes resume progress and partial files`() = runTest {
        downloader.addToStartOfQueue(listOf(testDownload()))

        downloader.clearQueue()

        verify(timeout = 2_000) { stateStore.deleteProgress(1L) }
        verify(timeout = 2_000) { partialEpisodeDir.delete() }
    }

    @Test
    fun `removing an episode keeps partial files that a queued episode with the same directory uses`() = runTest {
        downloader.addToStartOfQueue(
            listOf(testDownload(episodeId = 1L), testDownload(episodeId = 2L, episodeName = "Ch1")),
        )

        downloader.removeFromQueueByEpisodeIds(listOf(1L))

        verify(timeout = 2_000) { stateStore.deleteProgress(1L) }
        Thread.sleep(200)
        verify(exactly = 0) { partialEpisodeDir.delete() }
    }

    @Test
    fun `reordering the queue keeps resume progress and partial files`() = runTest {
        val first = testDownload(episodeId = 1L)
        val second = testDownload(episodeId = 2L)
        downloader.addToStartOfQueue(listOf(first, second))

        downloader.updateQueue(listOf(second.episode.id, first.episode.id))
        assertEquals(listOf(2L, 1L), downloader.queueState.value.map { it.episode.id })
        Thread.sleep(200)

        verify(exactly = 0) { stateStore.deleteProgress(any()) }
        verify(exactly = 0) { partialEpisodeDir.delete() }
    }

    @Test
    fun `reordering active same-source downloads requeues the displaced item after cancellation`() = runTest {
        val first = testDownload(episodeId = 1L)
        val second = testDownload(episodeId = 2L)
        val firstRequest = AtomicBoolean(true)
        val firstStarted = CountDownLatch(1)
        val firstCancelled = CountDownLatch(1)
        val secondStarted = CountDownLatch(1)
        val allowFirstCleanup = CompletableDeferred<Unit>()
        mockHosters {
            if (firstRequest.getAndSet(false)) {
                firstStarted.countDown()
                try {
                    awaitCancellation()
                } finally {
                    withContext(NonCancellable) {
                        firstCancelled.countDown()
                        allowFirstCleanup.await()
                    }
                }
            } else {
                secondStarted.countDown()
                awaitCancellation()
            }
        }

        try {
            downloader.addToStartOfQueue(listOf(first, second))
            assertTrue(downloader.start())
            assertTrue(firstStarted.await(5, TimeUnit.SECONDS))
            first.status = AnimeDownload.State.DOWNLOADING
            first.displayStatus = DownloadDisplayStatus.DOWNLOADING

            downloader.updateQueue(listOf(2L, 1L))

            assertTrue(firstCancelled.await(5, TimeUnit.SECONDS))
            assertEquals(AnimeDownload.State.DOWNLOADING, first.status)
            assertEquals(1L, secondStarted.count)
            allowFirstCleanup.complete(Unit)
            assertTrue(secondStarted.await(5, TimeUnit.SECONDS))
            assertEquals(AnimeDownload.State.QUEUE, first.status)
            assertEquals(DownloadDisplayStatus.WAITING_FOR_SLOT, first.displayStatus)
        } finally {
            allowFirstCleanup.complete(Unit)
            downloader.pause()
        }
    }

    @Test
    fun `removing a running episode deletes resume progress after the cancelled download saves it`() = runTest {
        val download = testDownload()
        val hostersStarted = CountDownLatch(1)
        val allowSave = CompletableDeferred<Unit>()
        val partialDirectoryDeleted = CountDownLatch(1)
        every { partialEpisodeDir.delete() } answers {
            resumeFileEvents += "delete partial dir"
            partialDirectoryDeleted.countDown()
            true
        }
        mockHosters {
            hostersStarted.countDown()
            try {
                awaitCancellation()
            } finally {
                withContext(NonCancellable) {
                    allowSave.await()
                    stateStore.saveProgress(DownloadProgress(episodeId = download.episode.id, videoUrl = ""))
                }
            }
        }
        try {
            downloader.addToStartOfQueue(listOf(download))
            downloader.start()
            assertTrue(hostersStarted.await(5, TimeUnit.SECONDS))

            downloader.pause()
            downloader.removeFromQueueByEpisodeIds(listOf(1L))
        } finally {
            allowSave.complete(Unit)
        }

        assertTrue(partialDirectoryDeleted.await(5, TimeUnit.SECONDS))
        assertEquals(listOf("save 1", "delete 1", "delete partial dir"), resumeFileEvents.toList())
    }

    @Test
    fun `starting an item retry leaves the other failed episode untouched`() = runTest {
        val selected = testDownload(episodeId = 1L)
        val other = testDownload(episodeId = 2L)
        downloader.addToStartOfQueue(listOf(selected, other))
        selected.status = AnimeDownload.State.ERROR
        other.status = AnimeDownload.State.ERROR
        other.lastErrorReason = "Keep this failure"
        val selectedStarted = CountDownLatch(1)
        mockHosters {
            selectedStarted.countDown()
            awaitCancellation()
        }

        try {
            assertTrue(downloader.retryFailed(selected))
            assertTrue(downloader.start(resetFailed = false))
            assertTrue(selectedStarted.await(5, TimeUnit.SECONDS))
            assertEquals(AnimeDownload.State.ERROR, other.status)
            assertEquals("Keep this failure", other.lastErrorReason)
            assertEquals(listOf(1L, 2L), downloader.queueState.value.map { it.episode.id })
        } finally {
            downloader.pause()
        }
    }

    private fun mockHosters(block: suspend () -> Nothing) {
        mockkObject(EpisodeLoader.Companion)
        coEvery { EpisodeLoader.getHosters(any(), any(), any()) } coAnswers { block() }
    }

    @Test
    fun `wrapped cancellation cause reaches error reporting`() = runTest {
        val download = testDownload()

        mockHosters { throw WrappedCancellationException(RuntimeException("HTTP error 522")) }

        downloader.launchDownloadJobForTest(this, download).join()

        assertEquals(AnimeDownload.State.ERROR, download.status)
        assertEquals("RuntimeException", download.lastErrorCode)
        assertTrue(download.lastErrorReason.orEmpty().contains("HTTP error 522"))
        verify(exactly = 1) {
            anyConstructed<AnimeDownloadNotifier>().onError(
                any(),
                any(),
                any(),
                any(),
            )
        }
    }

    @Test
    fun `genuine scope cancellation skips error reporting`() = runTest {
        val download = testDownload()

        val hostersStarted = CompletableDeferred<Unit>()
        val releaseHosters = CompletableDeferred<Unit>()
        mockHosters {
            hostersStarted.complete(Unit)
            releaseHosters.await()
            throw CancellationException("scope cancelled")
        }

        val downloadJob = downloader.launchDownloadJobForTest(this, download)
        hostersStarted.await()
        downloadJob.cancel()
        releaseHosters.complete(Unit)
        downloadJob.join()

        assertNotEquals(AnimeDownload.State.ERROR, download.status)
        assertNull(download.lastErrorCode)
        assertNull(download.lastErrorReason)
    }

    @Test
    fun `cancellation shaped failure while the scope is active reports an error`() = runTest {
        val download = testDownload()

        mockHosters { throw CancellationException("cancelled inside source") }

        downloader.launchDownloadJobForTest(this, download).join()

        assertEquals(AnimeDownload.State.ERROR, download.status)
        assertEquals("CancellationException", download.lastErrorCode)
        verify(exactly = 1) {
            anyConstructed<AnimeDownloadNotifier>().onError(
                any(),
                any(),
                any(),
                any(),
            )
        }
    }

    @Test
    fun `cancellation wrapped failure with a null message falls back to the class name`() = runTest {
        val download = testDownload()

        mockHosters { throw WrappedCancellationException(RuntimeException()) }

        downloader.launchDownloadJobForTest(this, download).join()

        assertEquals("RuntimeException", download.lastErrorCode)
        assertEquals("RuntimeException", download.lastErrorReason)
    }

    @Test
    fun `retry exhaustion reason reflects the last exception`() = runTest {
        downloader.retryBackoffMillis = 0L
        val video = mockk<Video>(relaxed = true)
        every { video.videoUrl } returns "url"
        every { video.headers } returns null
        val download = testDownload(video)

        var attempts = 0
        coEvery {
            strategySelector.selectStrategy(any(), any(), any(), any())
        } coAnswers {
            attempts++
            throw IOException("HTTP error 504")
        }

        downloader.launchDownloadJobForTest(this, download).join()

        assertTrue((download.lastErrorReason ?: "").startsWith("IOException"))
        assertTrue((download.lastErrorReason ?: "").contains("HTTP error 504"))
        assertNotEquals("Network retries exhausted", download.lastErrorReason)
        assertEquals(4, attempts)
        verify(exactly = 1) {
            anyConstructed<AnimeDownloadNotifier>().onError(
                any(),
                any(),
                any(),
                any(),
            )
        }
    }

    @Test
    fun `permission denied failure fails fast without retries`() = runTest {
        downloader.retryBackoffMillis = 0L
        val video = mockk<Video>(relaxed = true)
        every { video.videoUrl } returns "url"
        every { video.headers } returns null
        val download = testDownload(video)

        var attempts = 0
        coEvery {
            strategySelector.selectStrategy(any(), any(), any(), any())
        } coAnswers {
            attempts++
            throw FileNotFoundException(
                "/data/data/files/downloads/Test/Ch1_tmp/001.tmp: open failed: EPERM (Operation not permitted)",
            )
        }

        downloader.launchDownloadJobForTest(this, download).join()

        assertEquals(1, attempts)
        assertEquals(AnimeDownload.State.ERROR, download.status)
        val reason = download.lastErrorReason.orEmpty()
        assertTrue(reason.contains("EPERM") || reason.contains("Permission denied", ignoreCase = true))
    }

    @Test
    fun `pre-flight low storage warns once and never errors`() = runTest {
        val download = testDownload()

        every { DiskUtil.getAvailableStorageSpace(any<UniFile>()) } returns 1L

        downloader.launchDownloadJobForTest(this, download).join()

        assertEquals(AnimeDownload.State.QUEUE, download.status)
        assertEquals(DownloadDisplayStatus.PAUSED_LOW_STORAGE, download.displayStatus)
        assertEquals(DownloadBlockedReason.STORAGE, download.blockedReason)
        assertEquals("LOW_STORAGE", download.lastErrorCode)
        assertEquals("mocked", download.lastErrorReason)
        verify(exactly = 1) {
            anyConstructed<AnimeDownloadNotifier>().onWarning(any(), any(), any(), any())
        }
        verify(exactly = 0) {
            anyConstructed<AnimeDownloadNotifier>().onError(any(), any(), any(), any())
        }
    }

    @Test
    fun `incomplete output records the incomplete code without a notification`() = runTest {
        every { testAppGraph.downloadPreferences.useExternalDownloader().get() } returns true
        val video = mockk<Video>(relaxed = true)
        val download = testDownload(video)

        val mkvFile = mockk<UniFile>(relaxed = true)
        every { mkvFile.name } returns "Ch1.mkv"
        val tmpDir = mockk<UniFile>()
        var listedFiles = false
        every { tmpDir.findFile(any()) } returns null
        every { tmpDir.listFiles() } answers {
            if (listedFiles) {
                emptyArray()
            } else {
                listedFiles = true
                arrayOf(mkvFile)
            }
        }
        val provider = mockk<AnimeDownloadProvider>(relaxed = true)
        val animeDir = mockk<UniFile>(relaxed = true)
        every { provider.getAnimeDir(any(), any()) } returns animeDir
        every { animeDir.createDirectory(any()) } returns tmpDir
        downloader = AnimeDownloader(
            context = testContext,
            provider = provider,
            cache = mockk(relaxed = true),
            sourceManager = mockk(relaxed = true),
            stateStore = mockk(relaxed = true),
            strategySelector = strategySelector,
            multiThreadDownloader = mockk(relaxed = true),
        )

        downloader.launchDownloadJobForTest(this, download).join()

        assertEquals(AnimeDownload.State.ERROR, download.status)
        assertEquals(DownloadDisplayStatus.FAILED, download.displayStatus)
        assertEquals("INCOMPLETE", download.lastErrorCode)
        assertEquals("Incomplete download output", download.lastErrorReason)
        verify(exactly = 0) {
            anyConstructed<AnimeDownloadNotifier>().onError(any(), any(), any(), any())
        }
    }

    @Test
    fun `pausing from the download manager keeps the active episode paused`() = runTest {
        val download = testDownload()
        downloader.addToStartOfQueue(listOf(download))
        download.status = AnimeDownload.State.DOWNLOADING
        val manager = AnimeDownloadManager(
            usageAnalytics = disabledUsageAnalytics(),
            context = testContext,
            storageManager = mockk(relaxed = true),
            provider = provider,
            cache = mockk(relaxed = true),
            getCategories = mockk(relaxed = true),
            sourceManager = mockk(relaxed = true),
            downloadPreferences = testAppGraph.downloadPreferences,
            downloaderForTesting = downloader,
            scopeForTesting = backgroundScope,
        )

        manager.pauseDownloads()

        assertEquals(DownloadDisplayStatus.PAUSED_BY_USER, download.displayStatus)
        assertEquals(AnimeDownload.State.QUEUE, download.status)

        download.displayStatus = DownloadDisplayStatus.DOWNLOADING

        assertEquals(DownloadDisplayStatus.PAUSED_BY_USER, download.displayStatus)
    }

    @Test
    fun `a staged directory with a video name does not complete the download`() = runTest {
        every { testAppGraph.downloadPreferences.useExternalDownloader().get() } returns true
        val download = testDownload(mockk<Video>(relaxed = true))
        val stagedDirectory = mockk<UniFile> {
            every { name } returns "Ch1.mkv"
            every { isFile } returns false
            every { length() } returns 64L
        }
        val tmpDir = mockk<UniFile>(relaxed = true) {
            every { listFiles() } returns arrayOf(stagedDirectory)
            every { renameTo(any()) } returns true
        }
        val animeDir = mockk<UniFile>(relaxed = true) {
            every { createDirectory(any()) } returns tmpDir
        }
        val provider = mockk<AnimeDownloadProvider>(relaxed = true) {
            every { getAnimeDir(any(), any()) } returns animeDir
        }
        downloader = AnimeDownloader(
            context = testContext,
            provider = provider,
            cache = mockk(relaxed = true),
            sourceManager = mockk(relaxed = true),
            stateStore = mockk(relaxed = true),
            strategySelector = strategySelector,
            multiThreadDownloader = mockk(relaxed = true),
        )

        downloader.launchDownloadJobForTest(this, download).join()

        assertEquals("INCOMPLETE", download.lastErrorCode)
        verify(exactly = 0) { tmpDir.renameTo(any()) }
    }

    @Test
    fun `a completed download deletes its resume progress`() = runTest {
        every { testAppGraph.downloadPreferences.useExternalDownloader().get() } returns true
        val download = testDownload(mockk(relaxed = true))
        val mkvFile = mockk<UniFile>(relaxed = true)
        every { mkvFile.name } returns "Ch1.mkv"
        every { mkvFile.isFile } returns true
        every { mkvFile.length() } returns 64L
        val tmpDir = mockk<UniFile>(relaxed = true)
        every { tmpDir.findFile(any()) } returns null
        every { tmpDir.listFiles() } returns arrayOf(mkvFile)
        every { tmpDir.renameTo(any()) } returns true
        val animeDir = mockk<UniFile>(relaxed = true)
        every { provider.getAnimeDir(any(), any()) } returns animeDir
        every { animeDir.createDirectory(any()) } returns tmpDir

        downloader.launchDownloadJobForTest(this, download).join()

        assertEquals(AnimeDownload.State.DOWNLOADED, download.status)
        verify { stateStore.deleteProgress(1L) }
    }

    @Test
    fun `a failed video fetch pauses for low storage and reports once`() = runTest {
        downloader.retryBackoffMillis = 0L
        val video = mockk<Video>(relaxed = true)
        every { video.videoUrl } returns "url"
        every { video.headers } returns null
        val download = testDownload(video)

        val displayStatusAtWarning = mutableListOf<DownloadDisplayStatus>()
        every {
            anyConstructed<AnimeDownloadNotifier>().onWarning(any(), any(), any(), any())
        } answers {
            displayStatusAtWarning.add(download.displayStatus)
            Unit
        }

        coEvery {
            strategySelector.selectStrategy(any(), any(), any(), any())
        } throws LowStorageException("No space left on device")

        downloader.launchDownloadJobForTest(this, download).join()

        assertEquals(AnimeDownload.State.QUEUE, download.status)
        assertEquals(DownloadDisplayStatus.PAUSED_LOW_STORAGE, download.displayStatus)
        assertEquals("LOW_STORAGE", download.lastErrorCode)
        assertEquals("No space left on device", download.lastErrorReason)
        assertEquals(listOf(DownloadDisplayStatus.PAUSED_LOW_STORAGE), displayStatusAtWarning)
        verify(exactly = 1) {
            anyConstructed<AnimeDownloadNotifier>().onWarning(any(), any(), any(), any())
        }
        verify(exactly = 0) {
            anyConstructed<AnimeDownloadNotifier>().onError(any(), any(), any(), any())
        }
    }

    @Test
    fun `an unwritable episode directory fails one episode without stopping the downloader`() = runTest {
        val download = testDownload(mockk<Video>(relaxed = true))

        val provider = mockk<AnimeDownloadProvider>(relaxed = true)
        val animeDir = mockk<UniFile>(relaxed = true)
        every { provider.getAnimeDir(any(), any()) } returns animeDir
        every { animeDir.createDirectory(any()) } returns null // SAF write failure

        downloader = AnimeDownloader(
            context = testContext,
            provider = provider,
            cache = mockk(relaxed = true),
            sourceManager = mockk(relaxed = true),
            stateStore = mockk(relaxed = true),
            strategySelector = strategySelector,
            multiThreadDownloader = mockk(relaxed = true),
        )

        downloader.launchDownloadJobForTest(this, download).join()

        assertEquals(AnimeDownload.State.ERROR, download.status)
        assertEquals(DownloadDisplayStatus.FAILED, download.displayStatus)
        assertEquals("IOException", download.lastErrorCode)
        assertTrue(download.lastErrorReason!!.startsWith("Could not create the download directory"))
        verify(exactly = 0) { AnimeDownloadJob.stop(any()) }
    }

    @Test
    fun `a storage location without a local path still hands the download to the external downloader`() = runTest {
        Dispatchers.setMain(UnconfinedTestDispatcher())

        val downloadPreferences: DownloadPreferences = testAppGraph.downloadPreferences
        every { downloadPreferences.useExternalDownloader().get() } returns true
        every { downloadPreferences.externalDownloaderSelection().get() } returns ""

        val video = mockk<Video>(relaxed = true)
        every { video.videoUrl } returns "url"
        val download = testDownload(video)

        val mkvFile = mockk<UniFile>(relaxed = true)
        every { mkvFile.name } returns "Series - Ch1_tmp.mkv"
        val tmpDir = mockk<UniFile>(relaxed = true)
        every { tmpDir.filePath } returns null
        every { tmpDir.createFile(any()) } returns mkvFile
        every { tmpDir.renameTo(any()) } returns true
        var listedFiles = false
        every { tmpDir.listFiles() } answers {
            if (listedFiles) {
                arrayOf(mkvFile)
            } else {
                listedFiles = true
                emptyArray()
            }
        }

        val provider = mockk<AnimeDownloadProvider>(relaxed = true)
        val animeDir = mockk<UniFile>(relaxed = true)
        every { provider.getAnimeDir(any(), any()) } returns animeDir
        every { animeDir.createDirectory(any()) } returns tmpDir
        downloader = AnimeDownloader(
            context = testContext,
            provider = provider,
            cache = mockk(relaxed = true),
            sourceManager = mockk(relaxed = true),
            stateStore = mockk(relaxed = true),
            strategySelector = strategySelector,
            multiThreadDownloader = mockk(relaxed = true),
        )

        downloader.launchDownloadJobForTest(this, download).join()

        verify(exactly = 1) { testContext.startActivity(any()) }
        assertEquals(AnimeDownload.State.NOT_DOWNLOADED, download.status)
        verify(exactly = 0) { tmpDir.renameTo(any()) }
    }

    @Test
    fun `ADM hand-off reports a named failure when the storage location has no local path`() = runTest {
        Dispatchers.setMain(UnconfinedTestDispatcher())

        val downloadPreferences: DownloadPreferences = testAppGraph.downloadPreferences
        every { downloadPreferences.useExternalDownloader().get() } returns true
        every { downloadPreferences.externalDownloaderSelection().get() } returns "com.dv.adm"

        val video = mockk<Video>(relaxed = true)
        every { video.videoUrl } returns "url"
        every { video.headers } returns null
        val download = testDownload(video)

        val tmpDir = mockk<UniFile>(relaxed = true)
        every { tmpDir.filePath } returns null
        every { tmpDir.createFile(any()) } returns mockk(relaxed = true)

        val provider = mockk<AnimeDownloadProvider>(relaxed = true)
        val animeDir = mockk<UniFile>(relaxed = true)
        every { provider.getAnimeDir(any(), any()) } returns animeDir
        every { animeDir.createDirectory(any()) } returns tmpDir
        downloader = AnimeDownloader(
            context = testContext,
            provider = provider,
            cache = mockk(relaxed = true),
            sourceManager = mockk(relaxed = true),
            stateStore = mockk(relaxed = true),
            strategySelector = strategySelector,
            multiThreadDownloader = mockk(relaxed = true),
        )

        downloader.launchDownloadJobForTest(this, download).join()

        assertEquals("IOException", download.lastErrorCode)
        assertTrue(download.lastErrorReason!!.startsWith("The download location has no local file path"))
    }
}

/**
 * A cancellation exception that carries a real failure as its cause.
 */
private class WrappedCancellationException(cause: Throwable) : CancellationException("wrapped") {
    init {
        initCause(cause)
    }
}
