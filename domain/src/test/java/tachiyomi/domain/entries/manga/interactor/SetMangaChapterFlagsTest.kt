package tachiyomi.domain.entries.manga.interactor

import io.kotest.matchers.shouldBe
import io.mockk.coEvery
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Test
import tachiyomi.domain.entries.manga.model.Manga
import tachiyomi.domain.entries.manga.model.MangaUpdate
import tachiyomi.domain.entries.manga.repository.MangaRepository

class SetMangaChapterFlagsTest {

    private val sortAndDisplayFlags = Manga.CHAPTER_SORTING_NUMBER or
        Manga.CHAPTER_SORT_ASC or
        Manga.CHAPTER_DISPLAY_NUMBER

    private val manga = Manga.create().copy(
        id = 7L,
        chapterFlags = Manga.CHAPTER_SHOW_READ or
            Manga.CHAPTER_SHOW_NOT_DOWNLOADED or
            Manga.CHAPTER_SHOW_NOT_BOOKMARKED or
            sortAndDisplayFlags,
    )

    @Test
    fun `reset clears every filter in one update and keeps sort and display`() = runTest {
        val updates = mutableListOf<MangaUpdate>()
        val repository = capturingRepository(updates)

        val result = SetMangaChapterFlags(repository).awaitResetFilters(manga, keepDownloaded = false)

        result shouldBe true
        updates.size shouldBe 1
        updates.single().id shouldBe manga.id
        updates.single().chapterFlags shouldBe sortAndDisplayFlags
    }

    @Test
    fun `reset with keepDownloaded leaves the stored downloaded bits`() = runTest {
        val updates = mutableListOf<MangaUpdate>()
        val repository = capturingRepository(updates)

        val result = SetMangaChapterFlags(repository).awaitResetFilters(manga, keepDownloaded = true)

        result shouldBe true
        updates.size shouldBe 1
        updates.single().chapterFlags shouldBe (sortAndDisplayFlags or Manga.CHAPTER_SHOW_NOT_DOWNLOADED)
    }

    private var stored = manga
    private val storedRepository = mockk<MangaRepository>(relaxed = true) {
        coEvery { getMangaById(any()) } answers { stored }
        coEvery { updateManga(any()) } answers {
            stored = stored.copy(chapterFlags = firstArg<MangaUpdate>().chapterFlags!!)
            true
        }
    }

    @Test
    fun `reset keeps a sort that was saved after the title was read`() = runTest {
        val flags = SetMangaChapterFlags(storedRepository)

        flags.awaitSetSortingModeOrFlipOrder(manga, Manga.CHAPTER_SORTING_SOURCE)
        flags.awaitResetFilters(manga, keepDownloaded = false)

        (stored.chapterFlags and Manga.CHAPTER_SORTING_MASK) shouldBe Manga.CHAPTER_SORTING_SOURCE
    }

    @Test
    fun `reset keeps a display mode that was saved after the title was read`() = runTest {
        val flags = SetMangaChapterFlags(storedRepository)

        flags.awaitSetDisplayMode(manga, Manga.CHAPTER_DISPLAY_NAME)
        flags.awaitResetFilters(manga, keepDownloaded = false)

        (stored.chapterFlags and Manga.CHAPTER_DISPLAY_MASK) shouldBe Manga.CHAPTER_DISPLAY_NAME
    }

    @Test
    fun `a filter tap after reset does not bring the old filters back`() = runTest {
        val flags = SetMangaChapterFlags(storedRepository)

        flags.awaitResetFilters(manga, keepDownloaded = false)
        flags.awaitSetBookmarkFilter(manga, Manga.CHAPTER_SHOW_BOOKMARKED)

        stored.chapterFlags shouldBe (sortAndDisplayFlags or Manga.CHAPTER_SHOW_BOOKMARKED)
    }

    @Test
    fun `awaitSetSortingModeAndOrder changes only the sort and direction bits in one update`() = runTest {
        val stored = manga.copy(chapterFlags = -1L)
        val cases = listOf(
            Manga.CHAPTER_SORTING_NUMBER to Manga.CHAPTER_SORT_ASC,
            Manga.CHAPTER_SORTING_SOURCE to Manga.CHAPTER_SORT_DESC,
            Manga.CHAPTER_SORTING_ALPHABET to Manga.CHAPTER_SORT_DESC,
        )

        cases.forEach { (mode, direction) ->
            val updates = mutableListOf<MangaUpdate>()
            val repository = capturingRepository(updates, stored)

            val result = SetMangaChapterFlags(repository).awaitSetSortingModeAndOrder(stored, mode, direction)

            result shouldBe true
            updates.size shouldBe 1
            updates.single().chapterFlags shouldBe
                ((-1L and (Manga.CHAPTER_SORTING_MASK or Manga.CHAPTER_SORT_DIR_MASK).inv()) or mode or direction)
        }
    }

    private fun capturingRepository(updates: MutableList<MangaUpdate>, item: Manga = manga) =
        mockk<MangaRepository>(relaxed = true) {
            coEvery { getMangaById(any()) } returns item
            coEvery { updateManga(capture(updates)) } returns true
        }
}
