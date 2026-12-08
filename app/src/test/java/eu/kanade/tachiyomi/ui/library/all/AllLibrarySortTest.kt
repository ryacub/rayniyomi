package eu.kanade.tachiyomi.ui.library.all

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import tachiyomi.domain.library.anime.model.AnimeLibrarySort
import tachiyomi.domain.library.manga.model.MangaLibrarySort
import tachiyomi.i18n.aniyomi.AYMR

class AllLibrarySortTest {

    private fun keys(items: List<AllLibraryItem>) = items.map { it.key }

    @Test
    fun `sort types carry the board labels in order`() {
        assertEquals(
            listOf(
                AYMR.strings.all_sort_alphabetically,
                AYMR.strings.all_sort_total,
                AYMR.strings.all_sort_last_viewed,
                AYMR.strings.all_sort_last_update,
                AYMR.strings.all_sort_unviewed,
                AYMR.strings.all_sort_latest,
                AYMR.strings.all_sort_fetch_date,
                AYMR.strings.all_sort_date_added,
                AYMR.strings.all_sort_tracker,
                AYMR.strings.all_sort_random,
            ),
            AllLibrarySortType.entries.map { it.labelRes },
        )
    }

    @Test
    fun `sort types carry the short board labels for the catalog header`() {
        assertEquals(
            listOf(
                AYMR.strings.all_sort_short_alphabetical,
                AYMR.strings.all_sort_short_total,
                AYMR.strings.all_sort_last_viewed,
                AYMR.strings.all_sort_short_last_update,
                AYMR.strings.all_filter_unviewed,
                AYMR.strings.all_sort_short_latest,
                AYMR.strings.all_sort_fetch_date,
                AYMR.strings.all_sort_date_added,
                AYMR.strings.all_sort_short_tracker,
                AYMR.strings.all_sort_random,
            ),
            AllLibrarySortType.entries.map { it.shortLabelRes },
        )
    }

    @Test
    fun `every shared type maps to both media and back`() {
        AllLibrarySortType.entries.forEach {
            assertEquals(it, AllLibrarySortType.fromAnimeType(it.toAnimeType()))
            assertEquals(it, AllLibrarySortType.fromMangaType(it.toMangaType()))
        }
        assertEquals(AllLibrarySortType.entries.size, AllLibrarySortType.entries.map { it.toAnimeType() }.toSet().size)
        assertEquals(AllLibrarySortType.entries.size, AllLibrarySortType.entries.map { it.toMangaType() }.toSet().size)
    }

    @Test
    fun `airing time has no shared type`() {
        assertNull(AllLibrarySortType.fromAnimeType(AnimeLibrarySort.Type.AiringTime))
    }

    @Test
    fun `the media specific names map to the matching shared type`() {
        assertEquals(AllLibrarySortType.LAST_VIEWED, AllLibrarySortType.fromAnimeType(AnimeLibrarySort.Type.LastSeen))
        assertEquals(AllLibrarySortType.LAST_VIEWED, AllLibrarySortType.fromMangaType(MangaLibrarySort.Type.LastRead))
        assertEquals(AllLibrarySortType.UNVIEWED, AllLibrarySortType.fromMangaType(MangaLibrarySort.Type.UnreadCount))
    }

    @Test
    fun `alphabetical sorts both media together`() {
        val items = listOf(animeItem(1, "b"), mangaItem(1, "a"), animeItem(2, "c"))

        val asc = sortAllItems(items, AllLibrarySort(AllLibrarySortType.ALPHABETICAL, true), emptyMap(), 0)
        val desc = sortAllItems(items, AllLibrarySort(AllLibrarySortType.ALPHABETICAL, false), emptyMap(), 0)

        assertEquals(listOf("a", "b", "c"), asc.map { it.sortTitle })
        assertEquals(listOf("c", "b", "a"), desc.map { it.sortTitle })
    }

    @Test
    fun `last viewed uses the anime and manga times`() {
        val items = listOf(animeItem(1, lastSeen = 5), mangaItem(1, lastRead = 9), animeItem(2, lastSeen = 7))

        val result = sortAllItems(items, AllLibrarySort(AllLibrarySortType.LAST_VIEWED, false), emptyMap(), 0)

        assertEquals(keys(listOf(items[1], items[2], items[0])), keys(result))
    }

    @Test
    fun `unviewed count puts finished titles last in both directions`() {
        val items = listOf(
            animeItem(1, "a", total = 3, seen = 3),
            mangaItem(1, "b", total = 8, read = 5),
            animeItem(2, "c", total = 1, seen = 0),
        )

        val asc = sortAllItems(items, AllLibrarySort(AllLibrarySortType.UNVIEWED, true), emptyMap(), 0)
        val desc = sortAllItems(items, AllLibrarySort(AllLibrarySortType.UNVIEWED, false), emptyMap(), 0)

        assertEquals(keys(listOf(items[2], items[1], items[0])), keys(asc))
        assertEquals(keys(listOf(items[1], items[2], items[0])), keys(desc))
    }

    @Test
    fun `total, date added, fetch date, latest and last update use the shared fields`() {
        val low = animeItem(1, "x", total = 1, dateAdded = 1, fetchedAt = 1, latestUpload = 1, lastUpdate = 1)
        val high = mangaItem(1, "y", total = 9, dateAdded = 9, fetchedAt = 9, latestUpload = 9, lastUpdate = 9)

        listOf(
            AllLibrarySortType.TOTAL,
            AllLibrarySortType.DATE_ADDED,
            AllLibrarySortType.FETCH_DATE,
            AllLibrarySortType.LATEST,
            AllLibrarySortType.LAST_UPDATE,
        ).forEach { type ->
            val result = sortAllItems(listOf(high, low), AllLibrarySort(type, true), emptyMap(), 0)
            assertEquals(keys(listOf(low, high)), keys(result), type.name)
        }
    }

    @Test
    fun `tracker score reads the score by item key and defaults when missing`() {
        val scored = mangaItem(1, "a")
        val other = animeItem(1, "b")
        val none = animeItem(2, "c")
        val scores = mapOf(scored.key to 9.0, other.key to 3.0)

        val result = sortAllItems(
            listOf(scored, other, none),
            AllLibrarySort(AllLibrarySortType.TRACKER, false),
            scores,
            0,
        )

        assertEquals(keys(listOf(scored, other, none)), keys(result))
    }

    @Test
    fun `random is stable for a seed and keeps every item`() {
        val items = (1L..20L).map { animeItem(it) } + (1L..20L).map { mangaItem(it) }
        val sort = AllLibrarySort(AllLibrarySortType.RANDOM, true)

        val first = sortAllItems(items, sort, emptyMap(), 7)
        val second = sortAllItems(items, sort, emptyMap(), 7)
        val other = sortAllItems(items, sort, emptyMap(), 8)

        assertEquals(keys(first), keys(second))
        assertNotEquals(keys(first), keys(other))
        assertEquals(keys(items).toSet(), keys(first).toSet())
    }

    @Test
    fun `the same sort orders every category the same way`() {
        val sort = AllLibrarySort(AllLibrarySortType.ALPHABETICAL, true)
        val categoryA = listOf(animeItem(1, "z"), mangaItem(1, "m"))
        val categoryB = listOf(mangaItem(2, "k"), animeItem(2, "b"))

        assertEquals(listOf("m", "z"), sortAllItems(categoryA, sort, emptyMap(), 0).map { it.sortTitle })
        assertEquals(listOf("b", "k"), sortAllItems(categoryB, sort, emptyMap(), 0).map { it.sortTitle })
        assertTrue(sortAllItems(emptyList(), sort, emptyMap(), 0).isEmpty())
    }
}
