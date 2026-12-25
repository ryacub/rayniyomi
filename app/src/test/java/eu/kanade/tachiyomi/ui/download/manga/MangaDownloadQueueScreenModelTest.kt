package eu.kanade.tachiyomi.ui.download.manga

import androidx.lifecycle.ViewModelStore
import eu.kanade.tachiyomi.data.download.manga.MangaDownloadManager
import eu.kanade.tachiyomi.data.download.manga.model.MangaDownload
import eu.kanade.tachiyomi.source.model.Page
import eu.kanade.tachiyomi.source.online.HttpSource
import eu.kanade.tachiyomi.test.create
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.shouldBe
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import io.mockk.slot
import io.mockk.verify
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import tachiyomi.domain.entries.manga.model.Manga
import tachiyomi.domain.items.chapter.model.Chapter

@OptIn(ExperimentalCoroutinesApi::class)
class MangaDownloadQueueScreenModelTest {

    private val testDispatcher = UnconfinedTestDispatcher()

    @BeforeEach
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
    }

    @AfterEach
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun createSource(id: Long): HttpSource = mockk<HttpSource>(relaxed = true).also {
        every { it.id } returns id
    }

    private fun createDownload(
        source: HttpSource,
        mangaId: Long,
        chapterId: Long,
    ): MangaDownload = MangaDownload(
        source = source,
        manga = Manga.create().copy(id = mangaId, title = "Manga $mangaId"),
        chapter = Chapter.create().copy(id = chapterId, name = "Chapter $chapterId"),
    )

    private fun createManager(downloads: List<MangaDownload> = emptyList()): MangaDownloadManager =
        mockk<MangaDownloadManager>(relaxed = true).also {
            every { it.queueState } returns MutableStateFlow(downloads)
            every { it.isDownloaderRunning } returns flowOf(false)
            every { it.progressFlow() } returns emptyFlow()
        }

    @Test
    fun `initial state is empty when queue is empty`() = runTest {
        val model = MangaDownloadQueueScreenModel(createManager())
        model.state.value shouldBe emptyList()
    }

    @Test
    fun `state groups downloads by source into headers`() = runTest {
        val source1 = createSource(1L)
        val source2 = createSource(2L)
        val downloads = listOf(
            createDownload(source1, 1L, 1L),
            createDownload(source1, 1L, 2L),
            createDownload(source2, 2L, 3L),
        )
        val model = MangaDownloadQueueScreenModel(createManager(downloads))

        model.state.value.size shouldBe 2
        model.state.value[0].downloads.size shouldBe 2
        model.state.value[1].downloads.size shouldBe 1
    }

    @Test
    fun `row progress follows the download`() = runTest(testDispatcher.scheduler) {
        val download = createDownload(createSource(1L), 1L, 1L)
        val progressUpdates = MutableSharedFlow<MangaDownload>()
        val manager = createManager(listOf(download))
        every { manager.progressFlow() } returns progressUpdates
        val model = MangaDownloadQueueScreenModel(manager)
        advanceUntilIdle()
        model.state.value.single().downloads.single().progress shouldBe 0f

        download.pages = listOf(Page(index = 0).apply { progress = 68 })
        progressUpdates.emit(download)
        advanceUntilIdle()

        model.state.value.single().downloads.single().progress shouldBe 0.68f
    }

    @Test
    fun `row progress never goes below zero`() = runTest(testDispatcher.scheduler) {
        val download = createDownload(createSource(1L), 1L, 1L).apply {
            pages = listOf(Page(index = 0).apply { progress = -1 })
        }
        val model = MangaDownloadQueueScreenModel(createManager(listOf(download)))
        advanceUntilIdle()

        model.state.value.single().downloads.single().progress shouldBe 0f
    }

    @Test
    fun `moveToTop moves download to first position within its source group`() = runTest {
        val source = createSource(1L)
        val d1 = createDownload(source, 1L, 1L)
        val d2 = createDownload(source, 1L, 2L)
        val d3 = createDownload(source, 1L, 3L)
        val manager = createManager(listOf(d1, d2, d3))
        val model = MangaDownloadQueueScreenModel(manager)

        model.moveToTop(model.state.value[0].downloads[1]) // d2 at index 1
        advanceUntilIdle()

        val slot = slot<List<Long>>()
        coVerify { manager.reorderQueueByChapterIds(capture(slot)) }
        slot.captured shouldContainExactly listOf(2L, 1L, 3L)
    }

    @Test
    fun `moveToTop does not reorder when download is already first`() = runTest {
        val source = createSource(1L)
        val d1 = createDownload(source, 1L, 1L)
        val d2 = createDownload(source, 1L, 2L)
        val manager = createManager(listOf(d1, d2))
        val model = MangaDownloadQueueScreenModel(manager)

        model.moveToTop(model.state.value[0].downloads[0]) // d1 already first
        advanceUntilIdle()

        val slot = slot<List<Long>>()
        coVerify { manager.reorderQueueByChapterIds(capture(slot)) }
        slot.captured shouldContainExactly listOf(1L, 2L)
    }

    @Test
    fun `moveToBottom moves download to last position within its source group`() = runTest {
        val source = createSource(1L)
        val d1 = createDownload(source, 1L, 1L)
        val d2 = createDownload(source, 1L, 2L)
        val d3 = createDownload(source, 1L, 3L)
        val manager = createManager(listOf(d1, d2, d3))
        val model = MangaDownloadQueueScreenModel(manager)

        model.moveToBottom(model.state.value[0].downloads[0]) // d1 at index 0
        advanceUntilIdle()

        val slot = slot<List<Long>>()
        coVerify { manager.reorderQueueByChapterIds(capture(slot)) }
        slot.captured shouldContainExactly listOf(2L, 3L, 1L)
    }

    @Test
    fun `moveToTopSeries puts all manga downloads at front of flat queue`() = runTest {
        val source1 = createSource(1L)
        val source2 = createSource(2L)
        val d1 = createDownload(source1, 1L, 1L)
        val d2 = createDownload(source1, 1L, 2L)
        val d3 = createDownload(source2, 2L, 3L)
        val d4 = createDownload(source2, 2L, 4L)
        val manager = createManager(listOf(d1, d2, d3, d4))
        val model = MangaDownloadQueueScreenModel(manager)

        model.moveToTopSeries(2L) // manga2 downloads (d3, d4) to front
        advanceUntilIdle()

        val slot = slot<List<Long>>()
        coVerify { manager.reorderQueueByChapterIds(capture(slot)) }
        slot.captured shouldContainExactly listOf(3L, 4L, 1L, 2L)
    }

    @Test
    fun `moveToBottomSeries puts all manga downloads at end of flat queue`() = runTest {
        val source1 = createSource(1L)
        val source2 = createSource(2L)
        val d1 = createDownload(source1, 1L, 1L)
        val d2 = createDownload(source1, 1L, 2L)
        val d3 = createDownload(source2, 2L, 3L)
        val d4 = createDownload(source2, 2L, 4L)
        val manager = createManager(listOf(d1, d2, d3, d4))
        val model = MangaDownloadQueueScreenModel(manager)

        model.moveToBottomSeries(1L) // manga1 downloads (d1, d2) to back
        advanceUntilIdle()

        val slot = slot<List<Long>>()
        coVerify { manager.reorderQueueByChapterIds(capture(slot)) }
        slot.captured shouldContainExactly listOf(3L, 4L, 1L, 2L)
    }

    @Test
    fun `cancelDownload cancels single download`() = runTest {
        val source = createSource(1L)
        val d1 = createDownload(source, 1L, 1L)
        val d2 = createDownload(source, 1L, 2L)
        val manager = createManager(listOf(d1, d2))
        val model = MangaDownloadQueueScreenModel(manager)

        model.cancelDownload(model.state.value[0].downloads[0])

        verify { manager.cancelQueuedDownloads(listOf(d1)) }
    }

    @Test
    fun `cancelSeries cancels all downloads for the given manga`() = runTest {
        val source = createSource(1L)
        val d1 = createDownload(source, 1L, 1L)
        val d2 = createDownload(source, 1L, 2L)
        val d3 = createDownload(source, 2L, 3L) // different manga
        val manager = createManager(listOf(d1, d2, d3))
        val model = MangaDownloadQueueScreenModel(manager)

        model.cancelSeries(1L)

        val slot = slot<List<MangaDownload>>()
        verify { manager.cancelQueuedDownloads(capture(slot)) }
        slot.captured.map { it.chapter.id } shouldContainExactly listOf(1L, 2L)
    }

    @Test
    fun `cancelSeries does nothing when no downloads match the manga`() = runTest {
        val source = createSource(1L)
        val manager = createManager(listOf(createDownload(source, 1L, 1L)))
        val model = MangaDownloadQueueScreenModel(manager)

        model.cancelSeries(999L)

        verify(exactly = 0) { manager.cancelQueuedDownloads(any()) }
    }

    @Test
    fun `reorderQueue sorts downloads by selector within each source group`() = runTest {
        val source = createSource(1L)
        val d1 = createDownload(source, 1L, 3L)
        val d2 = createDownload(source, 1L, 1L)
        val d3 = createDownload(source, 1L, 2L)
        val manager = createManager(listOf(d1, d2, d3))
        val model = MangaDownloadQueueScreenModel(manager)

        model.reorderQueue(selector = { it.download.chapter.id })
        advanceUntilIdle()

        val slot = slot<List<Long>>()
        coVerify { manager.reorderQueueByChapterIds(capture(slot)) }
        slot.captured shouldContainExactly listOf(1L, 2L, 3L)
    }

    @Test
    fun `reorderQueue with reverse=true sorts in descending order`() = runTest {
        val source = createSource(1L)
        val d1 = createDownload(source, 1L, 1L)
        val d2 = createDownload(source, 1L, 2L)
        val d3 = createDownload(source, 1L, 3L)
        val manager = createManager(listOf(d1, d2, d3))
        val model = MangaDownloadQueueScreenModel(manager)

        model.reorderQueue(selector = { it.download.chapter.id }, reverse = true)
        advanceUntilIdle()

        val slot = slot<List<Long>>()
        coVerify { manager.reorderQueueByChapterIds(capture(slot)) }
        slot.captured shouldContainExactly listOf(3L, 2L, 1L)
    }

    @Test
    fun `headers respond to collapse actions while the queue is idle`() = runTest(testDispatcher.scheduler) {
        val source1 = createSource(1L)
        val source2 = createSource(2L)
        val manager = createManager(
            listOf(createDownload(source1, 1L, 1L), createDownload(source2, 2L, 2L)),
        )
        val store = ViewModelStore()
        val model = store.create { MangaDownloadQueueScreenModel(manager) }
        try {
            model.toggleExpanded(source1.id)
            advanceUntilIdle()
            model.state.value.map { it.isExpanded } shouldContainExactly listOf(false, true)

            model.toggleExpanded(source1.id)
            advanceUntilIdle()
            model.state.value.map { it.isExpanded } shouldContainExactly listOf(true, true)

            model.collapseAll()
            advanceUntilIdle()
            model.state.value.map { it.isExpanded } shouldContainExactly listOf(false, false)

            model.expandHeader(source2.id)
            advanceUntilIdle()
            model.state.value.map { it.isExpanded } shouldContainExactly listOf(false, true)
        } finally {
            store.clear()
        }
    }

    @Test
    fun `drag restores every source expansion state`() = runTest(testDispatcher.scheduler) {
        val sources = (1L..3L).map(::createSource)
        val model = MangaDownloadQueueScreenModel(
            createManager(
                sources.mapIndexed { index, source ->
                    createDownload(source, index.toLong(), index.toLong())
                },
            ),
        )
        model.toggleExpanded(sources[1].id)
        advanceUntilIdle()
        val collapsedBeforeDrag = model.snapshotCollapsedSources()

        model.collapseAll()
        model.restoreCollapsedSources(collapsedBeforeDrag)
        advanceUntilIdle()

        model.state.value.map { it.isExpanded } shouldContainExactly listOf(true, false, true)
    }

    @Test
    fun `expansion snapshot reads a collapse before state projection`() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        val source = createSource(1L)
        val store = ViewModelStore()
        try {
            val model = store.create {
                MangaDownloadQueueScreenModel(createManager(listOf(createDownload(source, 1L, 1L))))
            }
            runCurrent()

            model.toggleExpanded(source.id)

            model.snapshotCollapsedSources() shouldContainExactly setOf(source.id)
        } finally {
            store.clear()
        }
    }

    @Test
    fun `clearing the store cancels the queue collection`() = runTest {
        val queue = MutableStateFlow(emptyList<MangaDownload>())
        val manager = createManager().also { every { it.queueState } returns queue }
        val store = ViewModelStore()
        store.create { MangaDownloadQueueScreenModel(manager) }

        queue.subscriptionCount.value shouldBe 1
        store.clear()
        queue.subscriptionCount.value shouldBe 0
    }

    @Test
    fun `queue item exposes the chapter id, the manga id, and the chapter url`() {
        val download = createDownload(createSource(1L), mangaId = 7L, chapterId = 9L)
        val item = MangaDownloadUiItem(download, progress = 0f)

        item.downloadId shouldBe 9L
        item.entryId shouldBe 7L
        item.key shouldBe download.chapter.url
        item.name shouldBe "Chapter 9"
    }
}
