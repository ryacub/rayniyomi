package eu.kanade.tachiyomi.ui.library.all

import eu.kanade.tachiyomi.animesource.model.FetchType
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class AllLibraryContinueRowTest {

    private val always: suspend (AllLibraryItem) -> Boolean = { true }

    @Test
    fun `holds at most five titles newest first across both media`() = runTest {
        val items = listOf(
            animeItem(1, seen = 1, lastSeen = 10),
            mangaItem(1, read = 1, lastRead = 70),
            animeItem(2, seen = 1, lastSeen = 50),
            mangaItem(2, read = 1, lastRead = 20),
            animeItem(3, seen = 1, lastSeen = 60),
            mangaItem(3, read = 1, lastRead = 30),
            animeItem(4, seen = 1, lastSeen = 40),
        )

        val result = continueItemsWithNext(items, always)

        assertEquals(
            listOf(mangaItem(1).key, animeItem(3).key, animeItem(2).key, animeItem(4).key, mangaItem(3).key),
            result.map { it.key },
        )
    }

    @Test
    fun `a title in several categories appears once`() = runTest {
        val item = animeItem(1, seen = 1, lastSeen = 10)

        val result = continueItemsWithNext(listOf(item, item, mangaItem(1, read = 1, lastRead = 5)), always)

        assertEquals(listOf(item.key, mangaItem(1).key), result.map { it.key })
    }

    @Test
    fun `a title needs a last viewed time, not only progress`() = runTest {
        val started = animeItem(1, seen = 3, lastSeen = 0)

        assertTrue(continueItemsWithNext(listOf(started), always).isEmpty())
    }

    @Test
    fun `a manga with progress but no last read time is left out`() = runTest {
        val started = mangaItem(1, total = 10, read = 3, lastRead = 0)

        assertTrue(continueItemsWithNext(listOf(started), always).isEmpty())
    }

    @Test
    fun `the row follows the filters of the All view`() {
        val kept = animeItem(1, seen = 1, lastSeen = 10)
        val dropped = mangaItem(1, read = 1, lastRead = 20)
        val library = buildAllLibrary(
            items = listOf(kept, dropped),
            animeCategories = listOf(category(0, "Default")),
            mangaCategories = listOf(category(0, "Default")),
            filter = { it.key != dropped.key },
            sort = AllLibrarySort.default,
            trackerScores = emptyMap(),
            randomSeed = 0,
            matches = null,
        )

        val candidates = continueCandidates(library.itemsByCategory.values.flatten())

        assertEquals(listOf(kept.key), candidates.map { it.key })
    }

    @Test
    fun `a finished title is left out`() = runTest {
        val finished = mangaItem(1, total = 4, read = 4, lastRead = 10)

        assertTrue(continueItemsWithNext(listOf(finished), always).isEmpty())
    }

    @Test
    fun `uses the raw count when the unread badge is off`() = runTest {
        val item = animeItem(1, total = 10, seen = 2, lastSeen = 10, badgeUnseen = 0)

        assertEquals(1, continueItemsWithNext(listOf(item), always).size)
    }

    @Test
    fun `a season parent is left out`() = runTest {
        val parent = animeItem(1, seen = 1, lastSeen = 10, fetchType = FetchType.Seasons)

        assertTrue(continueItemsWithNext(listOf(parent), always).isEmpty())
    }

    @Test
    fun `a title with no next item is left out`() = runTest {
        val withNext = animeItem(1, seen = 1, lastSeen = 10)
        val withoutNext = mangaItem(1, read = 1, lastRead = 20)

        val result = continueItemsWithNext(listOf(withNext, withoutNext)) { it.media == withNext.media }

        assertEquals(listOf(withNext.key), result.map { it.key })
    }

    @Test
    fun `a title past the fifth newest fills the row when newer ones have no next item`() = runTest {
        val items = (1L..6L).map { mangaItem(it, read = 1, lastRead = it * 10) }
        val sixthNewest = items.first()

        val result = continueItemsWithNext(items) { it.key == sixthNewest.key }

        assertEquals(listOf(sixthNewest.key), result.map { it.key })
    }

    @Test
    fun `is empty while a search runs`() {
        val items = listOf(animeItem(1, seen = 1, lastSeen = 10))

        assertTrue(continueRow(items, query = "one", selectionMode = false).isEmpty())
    }

    @Test
    fun `an empty query does not hide the row`() {
        val items = listOf(animeItem(1, seen = 1, lastSeen = 10))

        assertEquals(1, continueRow(items, query = "", selectionMode = false).size)
    }

    @Test
    fun `is empty in selection mode`() {
        val items = listOf(animeItem(1, seen = 1, lastSeen = 10))

        assertTrue(continueRow(items, query = null, selectionMode = true).isEmpty())
    }
}
