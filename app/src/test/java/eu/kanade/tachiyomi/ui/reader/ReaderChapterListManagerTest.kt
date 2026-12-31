package eu.kanade.tachiyomi.ui.reader

import eu.kanade.domain.base.BasePreferences
import eu.kanade.tachiyomi.data.download.manga.MangaDownloadCache
import eu.kanade.tachiyomi.data.download.manga.MangaDownloadManager
import eu.kanade.tachiyomi.di.AppGraphHolder
import eu.kanade.tachiyomi.di.testAppGraph
import eu.kanade.tachiyomi.ui.reader.setting.ReaderPreferences
import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertSame
import org.junit.jupiter.api.Assertions.fail
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import tachiyomi.core.common.preference.Preference
import tachiyomi.domain.entries.manga.interactor.GetManga
import tachiyomi.domain.entries.manga.model.Manga
import tachiyomi.domain.entries.manga.model.MangaSourceLink
import tachiyomi.domain.entries.manga.repository.MangaSourceLinkRepository
import tachiyomi.domain.items.chapter.interactor.GetChaptersByMangaId
import tachiyomi.domain.items.chapter.model.Chapter
import tachiyomi.source.local.entries.manga.LocalMangaSource

class ReaderChapterListManagerTest {

    private lateinit var getChaptersByMangaId: GetChaptersByMangaId
    private lateinit var getManga: GetManga
    private lateinit var mangaSourceLinkRepository: MangaSourceLinkRepository
    private lateinit var downloadManager: MangaDownloadManager
    private lateinit var readerPreferences: ReaderPreferences
    private lateinit var basePreferences: BasePreferences
    private lateinit var manager: ReaderChapterListManager

    private val baseManga = Manga.create().copy(
        id = 1L,
        title = "Test Manga",
        source = 123L,
    )

    private val testChapters =
        listOf(chapter(id = 1L, number = 1.0), chapter(id = 2L, number = 2.0), chapter(id = 3L, number = 3.0))

    @AfterEach
    fun tearDown() {
        AppGraphHolder.graphOrNull = null
    }

    @BeforeEach
    fun setup() {
        getChaptersByMangaId = mockk()
        getManga = mockk(relaxed = true)
        mangaSourceLinkRepository = mockk(relaxed = true) {
            coEvery { getForManga(any()) } returns null
        }
        downloadManager = mockk(relaxed = true)
        readerPreferences = mockk(relaxed = true)
        basePreferences = mockk(relaxed = true)

        setSkipRead(false)
        setSkipFiltered(false)
        setSkipDupe(false)
        setDownloadedOnly(false)

        manager = ReaderChapterListManager(
            getChaptersByMangaId = getChaptersByMangaId,
            getManga = getManga,
            mangaSourceLinkRepository = mangaSourceLinkRepository,
            downloadManager = downloadManager,
            readerPreferences = readerPreferences,
            basePreferences = basePreferences,
        )
    }

    @Test
    fun `initChapterList should fetch chapters and initialize chapter list`() = runTest {
        // Given
        coEvery { getChaptersByMangaId.await(1L, applyScanlatorFilter = true) } returns testChapters
        manager.chapterId = 2L

        // When
        val result = manager.initChapterList(baseManga)

        // Then
        assertEquals(3, result.size)
        assertEquals(3, manager.chapterList.size)
        assertEquals("Chapter 1", manager.chapterList[0].chapter.name)
        assertEquals("Chapter 2", manager.chapterList[1].chapter.name)
        assertEquals("Chapter 3", manager.chapterList[2].chapter.name)
    }

    @Test
    fun `initChapterList should throw error when selected chapter not found`() = runTest {
        // Given
        coEvery { getChaptersByMangaId.await(1L, applyScanlatorFilter = true) } returns testChapters
        manager.chapterId = 999L // Non-existent chapter ID

        // When/Then
        try {
            manager.initChapterList(baseManga)
            fail("Expected IllegalStateException to be thrown")
        } catch (error: IllegalStateException) {
            assertEquals("Requested chapter of id 999 not found in chapter list", error.message)
        }
    }

    @Test
    fun `getChapterById should return chapter when present`() = runTest {
        initializeDefaultChapterList()

        val chapter = manager.getChapterById(2L)

        assertEquals(2L, chapter.chapter.id)
        assertEquals("Chapter 2", chapter.chapter.name)
    }

    @Test
    fun `getChapterById should throw when chapter is missing`() = runTest {
        initializeDefaultChapterList()

        assertThrows<NoSuchElementException> {
            manager.getChapterById(999L)
        }
    }

    @Test
    fun `getAdjacentChapters should return previous and next for middle chapter`() = runTest {
        initializeDefaultChapterList()
        val middle = manager.getChapterById(2L)

        val adjacent = manager.getAdjacentChapters(middle)

        assertEquals(1L, adjacent.previous?.chapter?.id)
        assertEquals(2L, adjacent.current.chapter.id)
        assertEquals(3L, adjacent.next?.chapter?.id)
    }

    @Test
    fun `getAdjacentChapters should return null previous at list start`() = runTest {
        initializeDefaultChapterList()
        val first = manager.getChapterById(1L)

        val adjacent = manager.getAdjacentChapters(first)

        assertNull(adjacent.previous)
        assertEquals(2L, adjacent.next?.chapter?.id)
    }

    @Test
    fun `getAdjacentChapters should return null next at list end`() = runTest {
        initializeDefaultChapterList()
        val last = manager.getChapterById(3L)

        val adjacent = manager.getAdjacentChapters(last)

        assertEquals(2L, adjacent.previous?.chapter?.id)
        assertNull(adjacent.next)
    }

    @Test
    fun `getChapterForDeletion should return chapter based on configured slots`() = runTest {
        initializeDefaultChapterList()
        val current = manager.getChapterById(3L)

        val chapterForDeletion = manager.getChapterForDeletion(current, removeAfterReadSlots = 1)

        assertEquals(2L, chapterForDeletion?.chapter?.id)
    }

    @Test
    fun `getChapterForDeletion should return null when target is out of bounds`() = runTest {
        initializeDefaultChapterList()
        val current = manager.getChapterById(2L)

        val chapterForDeletion = manager.getChapterForDeletion(current, removeAfterReadSlots = 3)

        assertNull(chapterForDeletion)
    }

    @Test
    fun `remove after read zero returns the exact linked chapter instance`() = runTest {
        val partner = Manga.create().copy(id = 2L, title = "Partner", source = 456L)
        val first = chapter(id = 11L, number = 31.0).copy(mangaId = baseManga.id)
        val currentChapter = chapter(id = 13L, number = 31.0).copy(mangaId = partner.id)
        coEvery { mangaSourceLinkRepository.getForManga(baseManga.id) } returns
            MangaSourceLink(baseManga.id, partner.id)
        coEvery { getManga.await(partner.id) } returns partner
        coEvery { getChaptersByMangaId.await(baseManga.id, applyScanlatorFilter = true) } returns listOf(first)
        coEvery { getChaptersByMangaId.await(partner.id, applyScanlatorFilter = true) } returns listOf(
            chapter(id = 12L, number = 31.0).copy(mangaId = partner.id),
            currentChapter,
        )
        manager.chapterId = currentChapter.id
        manager.initChapterList(baseManga)

        val current = manager.getChapterById(currentChapter.id)
        val chapterForDeletion = manager.getChapterForDeletion(current, removeAfterReadSlots = 0)

        assertSame(current, chapterForDeletion)
    }

    @Test
    fun `getDuplicateUnreadChapterUpdates should include only unread recognized matching chapter numbers`() = runTest {
        val chapters = listOf(
            chapter(id = 1L, number = 1.0),
            chapter(id = 2L, number = 2.0, read = false),
            chapter(id = 3L, number = 2.0, read = true),
            chapter(id = 4L, number = 2.0, read = false),
            chapter(id = 5L, number = -1.0, read = false),
        )

        initializeChapterList(chapters, selectedChapterId = 2L)
        val selected = manager.getChapterById(2L)

        val updates = manager.getDuplicateUnreadChapterUpdates(selected)

        assertEquals(listOf(2L, 4L), updates.map { it.id })
        assertEquals(listOf(true, true), updates.map { it.read })
    }

    @Test
    fun `initChapterList should apply read and manga filters and still keep selected chapter`() = runTest {
        setSkipRead(true)
        setSkipFiltered(true)

        every {
            downloadManager.isChapterDownloaded(any(), any(), any(), any())
        } answers {
            firstArg<String>() in setOf("Chapter 2", "Chapter 3")
        }

        val mangaWithFilters = baseManga.copy(
            chapterFlags = Manga.CHAPTER_SHOW_UNREAD or
                Manga.CHAPTER_SHOW_DOWNLOADED or
                Manga.CHAPTER_SHOW_BOOKMARKED,
        )

        val chapters = listOf(
            chapter(id = 1L, number = 1.0, read = true, bookmark = false), // selected; filtered but kept
            chapter(id = 2L, number = 2.0, read = false, bookmark = true), // passes all filters
            chapter(id = 3L, number = 3.0, read = false, bookmark = false), // filtered by bookmark
            chapter(id = 4L, number = 4.0, read = false, bookmark = true), // filtered by downloaded
        )

        initializeChapterList(chapters, selectedChapterId = 1L, manga = mangaWithFilters)

        assertEquals(setOf(1L, 2L), manager.chapterList.mapNotNull { it.chapter.id }.toSet())
    }

    @Test
    fun `linked reader without filter entry id uses opened manga filters for both sources`() = runTest {
        setSkipFiltered(true)
        val partner = Manga.create().copy(id = 2L, title = "Partner", source = 456L)
        val opened = baseManga.copy(chapterFlags = Manga.CHAPTER_SHOW_UNREAD)
        val openedChapter = chapter(id = 11L, number = 1.0).copy(mangaId = opened.id)
        val partnerChapter = chapter(id = 12L, number = 2.0, read = true).copy(mangaId = partner.id)
        coEvery { mangaSourceLinkRepository.getForManga(opened.id) } returns
            MangaSourceLink(opened.id, partner.id)
        coEvery { getManga.await(partner.id) } returns partner
        coEvery { getChaptersByMangaId.await(opened.id, applyScanlatorFilter = true) } returns listOf(openedChapter)
        coEvery { getChaptersByMangaId.await(partner.id, applyScanlatorFilter = true) } returns listOf(partnerChapter)
        manager.chapterId = openedChapter.id

        manager.initChapterList(opened)

        assertEquals(listOf(openedChapter.id), manager.chapterList.map { it.chapter.id })
        assertEquals(openedChapter.id, manager.getChapterById(openedChapter.id).chapter.id)
    }

    @Test
    fun `linked reader explicit filter entry applies its flags to both sources`() = runTest {
        setSkipFiltered(true)
        val partner = Manga.create().copy(id = 2L, title = "Partner", source = 456L)
        val openedChapter = chapter(id = 31L, number = 1.0, read = true)
        val openedReadChapter = chapter(id = 33L, number = 1.5, read = true)
        val partnerChapter = chapter(id = 32L, number = 2.0, read = true).copy(mangaId = partner.id)
        val filterPartner = partner.copy(chapterFlags = Manga.CHAPTER_SHOW_UNREAD)
        coEvery { mangaSourceLinkRepository.getForManga(baseManga.id) } returns
            MangaSourceLink(baseManga.id, partner.id)
        coEvery { getManga.await(partner.id) } returns filterPartner
        coEvery { getChaptersByMangaId.await(baseManga.id, applyScanlatorFilter = true) } returns
            listOf(openedChapter, openedReadChapter)
        coEvery { getChaptersByMangaId.await(partner.id, applyScanlatorFilter = true) } returns listOf(partnerChapter)
        manager.chapterId = openedChapter.id

        manager.initChapterList(baseManga, filterMangaId = partner.id)

        assertEquals(listOf(openedChapter.id), manager.chapterList.map { it.chapter.id })
    }

    @Test
    fun `invalid linked reader filter entry id falls back to opened manga`() = runTest {
        setSkipFiltered(true)
        val partner = Manga.create().copy(id = 2L, title = "Partner", source = 456L)
        val opened = baseManga.copy(chapterFlags = Manga.CHAPTER_SHOW_UNREAD)
        val openedChapter = chapter(id = 41L, number = 1.0).copy(mangaId = opened.id)
        val partnerChapter = chapter(id = 42L, number = 2.0, read = true).copy(mangaId = partner.id)
        coEvery { mangaSourceLinkRepository.getForManga(opened.id) } returns
            MangaSourceLink(opened.id, partner.id)
        coEvery { getManga.await(partner.id) } returns partner
        coEvery { getChaptersByMangaId.await(opened.id, applyScanlatorFilter = true) } returns listOf(openedChapter)
        coEvery { getChaptersByMangaId.await(partner.id, applyScanlatorFilter = true) } returns listOf(partnerChapter)
        manager.chapterId = openedChapter.id

        manager.initChapterList(opened, filterMangaId = 999L)

        assertEquals(listOf(openedChapter.id), manager.chapterList.map { it.chapter.id })
    }

    @Test
    fun `downloaded filter keeps chapters of a linked local partner`() = runTest {
        setSkipFiltered(true)
        val opened = baseManga.copy(chapterFlags = Manga.CHAPTER_SHOW_DOWNLOADED)
        val partner = Manga.create().copy(id = 2L, title = "Local", source = LocalMangaSource.ID)
        val openedChapter = chapter(id = 51L, number = 1.0).copy(mangaId = opened.id)
        val firstLocalChapter = chapter(id = 52L, number = 2.0).copy(mangaId = partner.id)
        val secondLocalChapter = chapter(id = 53L, number = 3.0).copy(mangaId = partner.id)
        val otherRemoteChapter = chapter(id = 54L, number = 4.0).copy(mangaId = opened.id)
        coEvery { mangaSourceLinkRepository.getForManga(opened.id) } returns
            MangaSourceLink(opened.id, partner.id)
        coEvery { getManga.await(partner.id) } returns partner
        coEvery { getChaptersByMangaId.await(opened.id, applyScanlatorFilter = true) } returns
            listOf(openedChapter, otherRemoteChapter)
        coEvery { getChaptersByMangaId.await(partner.id, applyScanlatorFilter = true) } returns
            listOf(firstLocalChapter, secondLocalChapter)
        manager.chapterId = openedChapter.id

        manager.initChapterList(opened)

        assertEquals(listOf(51L, 52L, 53L), manager.chapterList.map { it.chapter.id })
    }

    @Test
    fun `global downloaded only keeps downloaded partner chapters despite opened saved filter`() = runTest {
        setSkipFiltered(true)
        setDownloadedOnly(true)
        val opened = baseManga.copy(chapterFlags = Manga.CHAPTER_SHOW_NOT_DOWNLOADED)
        val partner = Manga.create().copy(id = 2L, title = "Partner", source = 456L)
        val selectedChapter = chapter(id = 81L, number = 1.0).copy(mangaId = partner.id)
        val nextChapter = chapter(id = 82L, number = 2.0).copy(mangaId = partner.id)
        coEvery { mangaSourceLinkRepository.getForManga(partner.id) } returns
            MangaSourceLink(opened.id, partner.id)
        coEvery { getManga.await(opened.id) } returns opened
        coEvery { getChaptersByMangaId.await(opened.id, applyScanlatorFilter = true) } returns emptyList()
        coEvery { getChaptersByMangaId.await(partner.id, applyScanlatorFilter = true) } returns
            listOf(selectedChapter, nextChapter)
        every { downloadManager.isChapterDownloaded(any(), any(), any(), any()) } returns true
        every { testAppGraph.mangaDownloadCache } returns mockk<MangaDownloadCache> {
            every { isChapterDownloaded(any(), any(), any(), any(), any()) } returns true
        }
        manager.chapterId = selectedChapter.id

        manager.initChapterList(partner, filterMangaId = opened.id)

        assertEquals(listOf(selectedChapter.id, nextChapter.id), manager.chapterList.map { it.chapter.id })
    }

    @Test
    fun `reader filter id uses opening manga for adjacency from a partner chapter`() = runTest {
        setSkipFiltered(true)
        val opened = baseManga
        val partner = Manga.create().copy(
            id = 2L,
            title = "Partner",
            source = 456L,
            chapterFlags = Manga.CHAPTER_SHOW_UNREAD,
        )
        val firstPartnerChapter = chapter(id = 61L, number = 1.0, read = true).copy(mangaId = partner.id)
        val selectedPartnerChapter = chapter(id = 62L, number = 2.0, read = false).copy(mangaId = partner.id)
        val nextPartnerChapter = chapter(id = 63L, number = 3.0, read = true).copy(mangaId = partner.id)
        coEvery { mangaSourceLinkRepository.getForManga(partner.id) } returns
            MangaSourceLink(opened.id, partner.id)
        coEvery { getManga.await(opened.id) } returns opened
        coEvery { getChaptersByMangaId.await(opened.id, applyScanlatorFilter = true) } returns emptyList()
        coEvery { getChaptersByMangaId.await(partner.id, applyScanlatorFilter = true) } returns
            listOf(firstPartnerChapter, selectedPartnerChapter, nextPartnerChapter)
        manager.chapterId = selectedPartnerChapter.id

        manager.initChapterList(partner, filterMangaId = opened.id)

        val adjacent = manager.getAdjacentChapters(manager.getChapterById(selectedPartnerChapter.id))
        assertEquals(firstPartnerChapter.id, adjacent.previous?.chapter?.id)
        assertEquals(nextPartnerChapter.id, adjacent.next?.chapter?.id)
    }

    @Test
    fun `downloaded filter keeps chapters of an unlinked local manga`() = runTest {
        setSkipFiltered(true)
        val local = baseManga.copy(
            source = LocalMangaSource.ID,
            chapterFlags = Manga.CHAPTER_SHOW_DOWNLOADED,
        )
        val localChapter = chapter(id = 21L, number = 1.0).copy(mangaId = local.id)
        val otherLocalChapter = chapter(id = 22L, number = 2.0).copy(mangaId = local.id)
        coEvery { getChaptersByMangaId.await(local.id, applyScanlatorFilter = true) } returns
            listOf(localChapter, otherLocalChapter)
        manager.chapterId = localChapter.id

        manager.initChapterList(local)

        assertEquals(listOf(localChapter.id, otherLocalChapter.id), manager.chapterList.map { it.chapter.id })
    }

    @Test
    fun `not downloaded filter hides unselected chapters of an unlinked local manga`() = runTest {
        setSkipFiltered(true)
        val local = baseManga.copy(
            source = LocalMangaSource.ID,
            chapterFlags = Manga.CHAPTER_SHOW_NOT_DOWNLOADED,
        )
        val selected = chapter(id = 23L, number = 1.0).copy(mangaId = local.id)
        val hidden = chapter(id = 24L, number = 2.0).copy(mangaId = local.id)
        coEvery { getChaptersByMangaId.await(local.id, applyScanlatorFilter = true) } returns listOf(selected, hidden)
        manager.chapterId = selected.id

        manager.initChapterList(local)

        assertEquals(listOf(selected.id), manager.chapterList.map { it.chapter.id })
    }

    @Test
    fun `downloaded filter keeps local opened chapter and hides remote partner chapters`() = runTest {
        setSkipFiltered(true)
        val opened = baseManga.copy(source = LocalMangaSource.ID, chapterFlags = Manga.CHAPTER_SHOW_DOWNLOADED)
        val partner = Manga.create().copy(id = 2L, title = "Partner", source = 456L)
        val openedChapter = chapter(id = 71L, number = 1.0).copy(mangaId = opened.id)
        val selectedPartnerChapter = chapter(id = 72L, number = 2.0).copy(mangaId = partner.id)
        val hiddenPartnerChapter = chapter(id = 73L, number = 3.0).copy(mangaId = partner.id)
        coEvery { mangaSourceLinkRepository.getForManga(opened.id) } returns
            MangaSourceLink(opened.id, partner.id)
        coEvery { getManga.await(partner.id) } returns partner
        coEvery { getChaptersByMangaId.await(opened.id, applyScanlatorFilter = true) } returns listOf(openedChapter)
        coEvery { getChaptersByMangaId.await(partner.id, applyScanlatorFilter = true) } returns
            listOf(selectedPartnerChapter, hiddenPartnerChapter)
        manager.chapterId = openedChapter.id

        manager.initChapterList(opened)

        assertEquals(listOf(openedChapter.id), manager.chapterList.map { it.chapter.id })
    }

    @Test
    fun `initChapterList does not check downloads when the downloaded filter is off`() = runTest {
        setSkipFiltered(true)

        initializeDefaultChapterList()

        verify(exactly = 0) {
            downloadManager.isChapterDownloaded(any(), any(), any(), any())
        }
    }

    private suspend fun initializeDefaultChapterList() {
        initializeChapterList(testChapters, selectedChapterId = 2L)
    }

    private suspend fun initializeChapterList(
        chapters: List<Chapter>,
        selectedChapterId: Long,
        manga: Manga = baseManga,
    ) {
        coEvery { getChaptersByMangaId.await(manga.id, applyScanlatorFilter = true) } returns chapters
        manager.chapterId = selectedChapterId
        manager.initChapterList(manga)
    }

    private fun setSkipRead(enabled: Boolean) {
        every { readerPreferences.skipRead() } returns booleanPreference(enabled)
    }

    private fun setSkipFiltered(enabled: Boolean) {
        every { readerPreferences.skipFiltered() } returns booleanPreference(enabled)
    }

    private fun setSkipDupe(enabled: Boolean) {
        every { readerPreferences.skipDupe() } returns booleanPreference(enabled)
    }

    private fun setDownloadedOnly(enabled: Boolean) {
        every { basePreferences.downloadedOnly() } returns booleanPreference(enabled)
    }

    private fun booleanPreference(value: Boolean): Preference<Boolean> {
        return mockk {
            every { get() } returns value
        }
    }

    private fun chapter(
        id: Long,
        number: Double,
        read: Boolean = false,
        bookmark: Boolean = false,
    ): Chapter {
        return Chapter.create().copy(
            id = id,
            mangaId = baseManga.id,
            name = "Chapter $id",
            chapterNumber = number,
            read = read,
            bookmark = bookmark,
        )
    }
}
