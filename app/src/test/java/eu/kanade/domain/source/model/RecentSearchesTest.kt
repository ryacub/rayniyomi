package eu.kanade.domain.source.model

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class RecentSearchesTest {

    private fun record(
        list: List<RecentSearch>,
        term: String,
        addCount: Boolean = true,
        now: Long = 1_000L,
    ) = RecentSearches.record(list, term, addCount, now)

    @Test
    fun `record trims the term`() {
        val result = record(emptyList(), "  one piece  ")

        assertEquals(listOf(RecentSearch("one piece", 1, 1_000L)), result)
    }

    @Test
    fun `record ignores a blank term`() {
        val list = listOf(RecentSearch("a", 1, 1L))

        assertEquals(list, record(list, "   "))
        assertEquals(list, record(list, ""))
    }

    @Test
    fun `a match in other case keeps one entry with the new spelling`() {
        val list = listOf(RecentSearch("one piece", 1, 1L))

        val result = record(list, "One Piece", now = 5L)

        assertEquals(listOf(RecentSearch("One Piece", 2, 5L)), result)
    }

    @Test
    fun `addCount false only updates the last used time`() {
        val list = listOf(RecentSearch("naruto", 3, 1L))

        val result = record(list, "naruto", addCount = false, now = 9L)

        assertEquals(listOf(RecentSearch("naruto", 3, 9L)), result)
    }

    @Test
    fun `shown orders by count then by last used and returns at most 5`() {
        val list = listOf(
            RecentSearch("a", 1, 10L),
            RecentSearch("b", 3, 1L),
            RecentSearch("c", 3, 2L),
            RecentSearch("d", 2, 5L),
            RecentSearch("e", 2, 6L),
            RecentSearch("f", 1, 11L),
        )

        assertEquals(listOf("c", "b", "e", "d", "f"), RecentSearches.shown(list).map { it.term })
    }

    @Test
    fun `past 20 terms the least used older term goes and the new term stays`() {
        val full = List(20) { RecentSearch("t$it", 2, 100L + it) }
        val withLowest = full.map { if (it.term == "t7") it.copy(count = 1) else it }

        val result = record(withLowest, "new", now = 500L)

        assertEquals(20, result.size)
        assertEquals(RecentSearch("new", 1, 500L), result.single { it.term == "new" })
        assertEquals(false, result.any { it.term == "t7" })
    }

    @Test
    fun `among equal counts the oldest term goes first`() {
        val full = List(20) { RecentSearch("t$it", 2, 100L - it) }

        val result = record(full, "new", now = 500L)

        assertEquals(false, result.any { it.term == "t19" })
        assertEquals(20, result.size)
    }

    @Test
    fun `remove deletes a term in any case`() {
        val list = listOf(RecentSearch("Naruto", 1, 1L), RecentSearch("bleach", 1, 2L))

        assertEquals(listOf(RecentSearch("bleach", 1, 2L)), RecentSearches.remove(list, "naruto"))
    }

    @Test
    fun `serialize and deserialize keep spelling count and last used time`() {
        val list = listOf(RecentSearch("One Piece", 4, 1_700_000_000_000L), RecentSearch("bleach", 1, 2L))

        val restored = RecentSearches.deserialize(RecentSearches.serialize(list))

        assertEquals(list, restored)
    }
}
