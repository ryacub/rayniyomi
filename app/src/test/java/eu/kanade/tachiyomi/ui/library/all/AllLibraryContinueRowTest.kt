package eu.kanade.tachiyomi.ui.library.all

import eu.kanade.tachiyomi.animesource.model.FetchType
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class AllLibraryContinueRowTest {

    private val always: (AllLibraryItem) -> Boolean = { true }

    @Test
    fun `holds at most five titles newest first across both media`() {
        val items = listOf(
            animeItem(1, seen = 1, lastSeen = 10),
            mangaItem(1, read = 1, lastRead = 70),
            animeItem(2, seen = 1, lastSeen = 50),
            mangaItem(2, read = 1, lastRead = 20),
            animeItem(3, seen = 1, lastSeen = 60),
            mangaItem(3, read = 1, lastRead = 30),
            animeItem(4, seen = 1, lastSeen = 40),
        )

        val result = continueRow(items, query = null, selectionMode = false, nextItemAvailable = always)

        assertEquals(
            listOf(mangaItem(1).key, animeItem(3).key, animeItem(2).key, animeItem(4).key, mangaItem(3).key),
            result.map { it.key },
        )
    }

    @Test
    fun `a title in several categories appears once`() {
        val item = animeItem(1, seen = 1, lastSeen = 10)

        val result = continueRow(listOf(item, item, mangaItem(1, read = 1, lastRead = 5)), null, false, always)

        assertEquals(listOf(item.key, mangaItem(1).key), result.map { it.key })
    }

    @Test
    fun `a title needs a last viewed time, not only progress`() {
        val started = animeItem(1, seen = 3, lastSeen = 0)

        assertTrue(continueRow(listOf(started), null, false, always).isEmpty())
    }

    @Test
    fun `a finished title is left out`() {
        val finished = mangaItem(1, total = 4, read = 4, lastRead = 10)

        assertTrue(continueRow(listOf(finished), null, false, always).isEmpty())
    }

    @Test
    fun `uses the raw count when the unread badge is off`() {
        val item = animeItem(1, total = 10, seen = 2, lastSeen = 10, badgeUnseen = 0)

        assertEquals(1, continueRow(listOf(item), null, false, always).size)
    }

    @Test
    fun `a season parent is left out`() {
        val parent = animeItem(1, seen = 1, lastSeen = 10, fetchType = FetchType.Seasons)

        assertTrue(continueRow(listOf(parent), null, false, always).isEmpty())
    }

    @Test
    fun `a title with no next item is left out`() {
        val withNext = animeItem(1, seen = 1, lastSeen = 10)
        val withoutNext = mangaItem(1, read = 1, lastRead = 20)

        val result = continueRow(listOf(withNext, withoutNext), null, false) { it.media == withNext.media }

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

        assertTrue(continueRow(items, query = "one", selectionMode = false, nextItemAvailable = always).isEmpty())
    }

    @Test
    fun `an empty query does not hide the row`() {
        val items = listOf(animeItem(1, seen = 1, lastSeen = 10))

        assertEquals(1, continueRow(items, query = "", selectionMode = false, nextItemAvailable = always).size)
    }

    @Test
    fun `is empty in selection mode`() {
        val items = listOf(animeItem(1, seen = 1, lastSeen = 10))

        assertTrue(continueRow(items, query = null, selectionMode = true, nextItemAvailable = always).isEmpty())
    }
}
