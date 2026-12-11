package tachiyomi.data.items.chapter

import eu.kanade.tachiyomi.data.backup.restore.restorers.InMemoryMangaDb
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test
import tachiyomi.domain.items.chapter.model.Chapter
import tachiyomi.domain.items.chapter.model.ChapterUpdate
import tachiyomi.domain.items.chapter.model.toChapterUpdate

class ChapterTotalPagesPersistenceTest {

    @Test
    fun `a chapter update stores the page count and later updates keep it`() = runTest {
        InMemoryMangaDb().use { db ->
            db.insertManga(id = 1L, url = "/series/1", title = "Series")
            db.insertChapter(id = 1L, mangaId = 1L, url = "/ch/1")
            val repository = ChapterRepositoryImpl(db.handler)

            assertNull(repository.getChapterById(1L)!!.totalPages)

            repository.updateChapter(ChapterUpdate(id = 1L, totalPages = 12L))
            assertEquals(12L, repository.getChapterById(1L)!!.totalPages)

            repository.updateChapter(ChapterUpdate(id = 1L, lastPageRead = 3L))
            assertEquals(12L, repository.getChapterById(1L)!!.totalPages)
        }
    }

    @Test
    fun `a chapter converts to an update that carries its page count`() {
        val chapter = Chapter.create().copy(id = 5L, totalPages = 20L)

        assertEquals(20L, chapter.toChapterUpdate().totalPages)
    }
}
