package eu.kanade.tachiyomi.ui.entries.manga

import io.kotest.matchers.collections.shouldContainExactlyInAnyOrder
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test
import tachiyomi.domain.entries.manga.model.Manga
import tachiyomi.domain.entries.manga.model.MangaSourceLink
import tachiyomi.domain.items.chapter.model.Chapter

class MangaChapterSequenceRowNumbersTest {

    private val first = Manga.create().copy(id = 1L)
    private val second = Manga.create().copy(id = 2L)

    @Test
    fun `rowNumbers has one entry per projected row`() {
        val cases = listOf(
            emptyList<Double>() to emptyList(),
            listOf(1.0, 2.0) to emptyList(),
            emptyList<Double>() to listOf(1.0, 1.0),
            listOf(1.0, 2.0, 3.0) to listOf(2.0, 3.0, 4.0),
            listOf(1.0, 1.0, 2.0, 2.0) to listOf(1.0, 3.0, 3.0),
            listOf(-1.0, -1.0, 1.0, 10.5) to listOf(-1.0, 1.0, 10.5, 10.5),
        )

        for ((firstNumbers, secondNumbers) in cases) {
            val firstChapters = firstNumbers.map { chapter(first.id, it) }
            val secondChapters = secondNumbers.map { chapter(second.id, it) }
            val rows = MangaChapterSequence.project(
                firstManga = first,
                firstChapters = firstChapters,
                firstSourceName = "First",
                secondManga = second,
                secondChapters = secondChapters,
                secondSourceName = "Second",
                link = MangaSourceLink(first.id, second.id),
                descending = false,
            )

            val numbers = MangaChapterSequence.rowNumbers(firstChapters, secondChapters)

            numbers.size shouldBe rows.size
            numbers shouldContainExactlyInAnyOrder rows.map { it.representative.chapter.chapterNumber }
        }
    }

    private var nextId = 1L

    private fun chapter(mangaId: Long, number: Double) =
        Chapter.create().copy(id = nextId++, mangaId = mangaId, chapterNumber = number)
}
