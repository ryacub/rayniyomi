package eu.kanade.tachiyomi.ui.library.all

import eu.kanade.tachiyomi.animesource.model.FetchType
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test

class AllLibraryFirstContinueTest {

    private val next: suspend (AllLibraryItem) -> String? = { "next of ${it.key}" }

    @Test
    fun `the newest last viewed title wins across categories`() = runTest {
        val items = listOf(
            animeItem(1, seen = 1, lastSeen = 10, categoryId = 1),
            animeItem(2, seen = 1, lastSeen = 50, categoryId = 2),
            animeItem(3, seen = 1, lastSeen = 30, categoryId = 3),
        )

        val picked = firstContinueWithNext(items, next)

        assertEquals(animeItem(2).key, picked?.first?.key)
        assertEquals("next of ${animeItem(2).key}", picked?.second)
    }

    @Test
    fun `a title in two categories is asked for its next item once`() = runTest {
        val item = animeItem(1, seen = 1, lastSeen = 10)
        val asked = mutableListOf<String>()

        firstContinueWithNext(listOf(item, item)) {
            asked += it.key
            null
        }

        assertEquals(listOf(item.key), asked)
    }

    @Test
    fun `a never viewed title is skipped`() = runTest {
        val items = listOf(animeItem(1, seen = 3, lastSeen = 0), mangaItem(2, read = 1, lastRead = 4))

        assertEquals(mangaItem(2).key, firstContinueWithNext(items, next)?.first?.key)
    }

    @Test
    fun `a season parent is skipped`() = runTest {
        val items = listOf(
            animeItem(1, seen = 1, lastSeen = 90, fetchType = FetchType.Seasons),
            animeItem(2, seen = 1, lastSeen = 10),
        )

        assertEquals(animeItem(2).key, firstContinueWithNext(items, next)?.first?.key)
    }

    @Test
    fun `a title with no next item gives way to the next title`() = runTest {
        val items = listOf(
            animeItem(1, seen = 1, lastSeen = 90),
            mangaItem(1, read = 1, lastRead = 10),
        )

        val picked = firstContinueWithNext(items) {
            if (it.media ==
                eu.kanade.tachiyomi.ui.library.LibraryMedia.MANGA
            ) {
                "ch"
            } else {
                null
            }
        }

        assertEquals(mangaItem(1).key, picked?.first?.key)
    }

    @Test
    fun `no qualifying title gives null`() = runTest {
        val items = listOf(animeItem(1, seen = 1, lastSeen = 0), animeItem(2, seen = 10, lastSeen = 5))

        assertNull(firstContinueWithNext(items, next))
        assertNull(firstContinueWithNext(emptyList(), next))
    }

    @Test
    fun `the newest title in a later category wins and a title in two categories counts once`() = runTest {
        val items = listOf(
            animeItem(1, seen = 1, lastSeen = 10, categoryId = 1),
            animeItem(2, seen = 1, lastSeen = 50, categoryId = 1),
            animeItem(3, seen = 1, lastSeen = 90, categoryId = 2),
            animeItem(2, seen = 1, lastSeen = 50, categoryId = 2),
        )
        val asked = mutableListOf<String>()

        val picked = firstContinueWithNext(items) {
            asked += it.key
            if (it.key == animeItem(3).key) null else "next"
        }

        assertEquals(animeItem(2).key, picked?.first?.key)
        assertEquals(listOf(animeItem(3).key, animeItem(2).key), asked)
    }
}
