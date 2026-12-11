package eu.kanade.tachiyomi.data.backup.restore.restorers

import eu.kanade.tachiyomi.data.backup.models.BackupChapter
import eu.kanade.tachiyomi.data.backup.models.BackupManga
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import tachiyomi.data.entries.manga.MangaRepositoryImpl
import tachiyomi.data.items.chapter.ChapterRepositoryImpl
import tachiyomi.domain.entries.manga.interactor.GetMangaByUrlAndSourceId
import tachiyomi.domain.entries.manga.model.Manga
import tachiyomi.domain.items.chapter.interactor.GetChaptersByMangaId
import tachiyomi.domain.items.chapter.model.Chapter
import tachiyomi.domain.items.chapter.model.ChapterUpdate

class MangaRestorerTotalPagesTest {

    private fun restorer(db: InMemoryMangaDb) = MangaRestorer(
        handler = db.handler,
        getCategories = mockk(relaxed = true),
        getMangaByUrlAndSourceId = GetMangaByUrlAndSourceId(MangaRepositoryImpl(db.handler)),
        getChaptersByMangaId = GetChaptersByMangaId(ChapterRepositoryImpl(db.handler)),
        updateManga = mockk(relaxed = true),
        getTracks = mockk(relaxed = true),
        insertTrack = mockk(relaxed = true),
        fetchInterval = mockk(relaxed = true),
    )

    @Test
    fun `a backup chapter equal to a chapter with a page count is not restored again`() = runTest {
        InMemoryMangaDb().use { db ->
            val mangaId = MangaRepositoryImpl(db.handler).insertManga(
                Manga.create().copy(source = 1, url = "/series/1", title = "Series", favorite = true),
            )!!
            val chapters = ChapterRepositoryImpl(db.handler)
            val chapter = chapters.addAllChapters(
                listOf(Chapter.create().copy(mangaId = mangaId, url = "/ch/1", name = "1")),
            ).single()
            chapters.updateChapter(ChapterUpdate(id = chapter.id, totalPages = 12L))
            val backup = BackupManga(
                source = 1,
                url = "/series/1",
                title = "Series",
                chapters = listOf(BackupChapter(url = "/ch/1", name = "1", chapterNumber = -1F, version = 99L)),
            )

            restorer(db).restore(backup, emptyMap())

            val stored = chapters.getChapterById(chapter.id)!!
            assertEquals(1L, stored.version)
            assertEquals(12L, stored.totalPages)
        }
    }
}
