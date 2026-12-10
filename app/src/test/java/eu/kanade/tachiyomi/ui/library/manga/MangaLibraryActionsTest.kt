package eu.kanade.tachiyomi.ui.library.manga

import eu.kanade.domain.entries.manga.interactor.UpdateManga
import eu.kanade.domain.items.chapter.interactor.SetReadStatus
import eu.kanade.tachiyomi.data.cache.MangaCoverCache
import eu.kanade.tachiyomi.data.download.manga.MangaDownloadManager
import eu.kanade.tachiyomi.source.online.HttpSource
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import tachiyomi.domain.category.manga.interactor.GetVisibleMangaCategories
import tachiyomi.domain.category.manga.interactor.SetMangaCategories
import tachiyomi.domain.category.model.Category
import tachiyomi.domain.entries.manga.model.Manga
import tachiyomi.domain.entries.manga.model.MangaUpdate
import tachiyomi.domain.history.manga.interactor.GetNextChapters
import tachiyomi.domain.items.chapter.interactor.GetChaptersByMangaId
import tachiyomi.domain.items.chapter.model.Chapter
import tachiyomi.domain.source.manga.service.MangaSourceManager

class MangaLibraryActionsTest {

    private val getCategories = mockk<GetVisibleMangaCategories>()
    private val getNextChapters = mockk<GetNextChapters>()
    private val setReadStatus = mockk<SetReadStatus>(relaxed = true)
    private val updateManga = mockk<UpdateManga>(relaxed = true)
    private val setMangaCategories = mockk<SetMangaCategories>(relaxed = true)
    private val sourceManager = mockk<MangaSourceManager>()
    private val downloadManager = mockk<MangaDownloadManager>(relaxed = true)

    private val actions = MangaLibraryActions(
        getCategories = getCategories,
        getNextChapters = getNextChapters,
        getChaptersByMangaId = mockk<GetChaptersByMangaId>(),
        setReadStatus = setReadStatus,
        updateManga = updateManga,
        setMangaCategories = setMangaCategories,
        coverCache = mockk<MangaCoverCache>(relaxed = true),
        sourceManager = sourceManager,
        downloadManager = downloadManager,
    )

    private fun manga(id: Long) = Manga.create().copy(id = id, title = "manga $id", source = 100L + id)

    private fun category(id: Long) = Category(id = id, name = "c$id", order = id, flags = 0, hidden = false)

    @Test
    fun `mark read sets the status of every title`() = runTest {
        actions.markRead(listOf(manga(1), manga(2)), read = true)

        coVerify(exactly = 1) { setReadStatus.await(manga(1), true) }
        coVerify(exactly = 1) { setReadStatus.await(manga(2), true) }
    }

    @Test
    fun `remove from library unfavorites each title once and keeps the files`() = runTest {
        actions.removeMangas(listOf(manga(1), manga(1), manga(2)), deleteFromLibrary = true, deleteChapters = false)

        coVerify {
            updateManga.awaitAll(listOf(MangaUpdate(id = 1, favorite = false), MangaUpdate(id = 2, favorite = false)))
        }
        verify(exactly = 0) { downloadManager.deleteManga(any(), any(), any()) }
    }

    @Test
    fun `delete chapters removes the files of titles with an http source`() = runTest {
        val http = mockk<HttpSource>()
        every { sourceManager.get(101L) } returns http
        every { sourceManager.get(102L) } returns null

        actions.removeMangas(listOf(manga(1), manga(2)), deleteFromLibrary = false, deleteChapters = true)

        verify(exactly = 1) { downloadManager.deleteManga(manga(1), http, any()) }
        verify(exactly = 0) { downloadManager.deleteManga(manga(2), any(), any()) }
        coVerify(exactly = 0) { updateManga.awaitAll(any()) }
    }

    @Test
    fun `download queues the next chapters that are not queued or downloaded`() = runTest {
        val chapters = (1L..4L).map { Chapter.create().copy(id = it, name = "ch $it") }
        coEvery { getNextChapters.await(1L, true) } returns chapters
        every { downloadManager.getQueuedDownloadOrNull(any()) } returns null
        every { downloadManager.isChapterDownloaded("ch 1", any(), any(), any(), any()) } returns true
        every { downloadManager.isChapterDownloaded("ch 2", any(), any(), any(), any()) } returns false
        every { downloadManager.isChapterDownloaded("ch 3", any(), any(), any(), any()) } returns false
        every { downloadManager.isChapterDownloaded("ch 4", any(), any(), any(), any()) } returns false

        actions.downloadUnreadChapters(listOf(manga(1)), amount = 2)

        verify(exactly = 1) { downloadManager.downloadChapters(manga(1), chapters.subList(1, 3), any()) }
    }

    @Test
    fun `download with no amount queues every unread chapter`() = runTest {
        val chapters = (1L..3L).map { Chapter.create().copy(id = it, name = "ch $it") }
        coEvery { getNextChapters.await(1L, true) } returns chapters
        every { downloadManager.getQueuedDownloadOrNull(any()) } returns null
        every { downloadManager.isChapterDownloaded(any(), any(), any(), any(), any()) } returns false

        actions.downloadUnreadChapters(listOf(manga(1)), amount = null)

        verify(exactly = 1) { downloadManager.downloadChapters(manga(1), chapters, any()) }
    }

    @Test
    fun `set categories removes then adds ids for each title`() = runTest {
        coEvery { getCategories.await(1L) } returns listOf(category(1), category(2))
        coEvery { getCategories.await(2L) } returns listOf(category(2))

        actions.setCategories(listOf(manga(1), manga(2)), addCategories = listOf(3), removeCategories = listOf(1))

        coVerify { setMangaCategories.await(1L, listOf(2L, 3L)) }
        coVerify { setMangaCategories.await(2L, listOf(2L, 3L)) }
    }

    @Test
    fun `common categories are shared by every title and mix categories are the rest`() = runTest {
        coEvery { getCategories.await(1L) } returns listOf(category(1), category(2))
        coEvery { getCategories.await(2L) } returns listOf(category(2), category(3))

        val titles = listOf(manga(1), manga(2))

        assertEquals(setOf(category(2)), actions.getCommonCategories(titles).toSet())
        assertEquals(setOf(category(1), category(3)), actions.getMixCategories(titles).toSet())
        assertEquals(emptyList<Category>(), actions.getCommonCategories(emptyList()).toList())
    }
}
