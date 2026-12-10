package eu.kanade.tachiyomi.ui.library.all

import eu.kanade.tachiyomi.ui.library.LibraryMedia
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import tachiyomi.core.common.preference.TriState
import tachiyomi.domain.category.model.CategoryFlags

class AllLibraryPipelineTest {

    private val defaultCategory = category(0, "Default", order = 0)
    private val alphabetical = AllLibrarySort(AllLibrarySortType.ALPHABETICAL, isAscending = true)

    private fun keys(items: List<AllLibraryItem>) = items.map { it.key }

    @Test
    fun `downloaded only forces the downloaded filter`() {
        assertEquals(TriState.ENABLED_IS, effectiveDownloadFilter(TriState.DISABLED, downloadedOnly = true))
        assertEquals(TriState.ENABLED_IS, effectiveDownloadFilter(TriState.ENABLED_NOT, downloadedOnly = true))
        assertEquals(TriState.ENABLED_NOT, effectiveDownloadFilter(TriState.ENABLED_NOT, downloadedOnly = false))
    }

    @Test
    fun `tracker filter includes, excludes and ignores`() {
        assertTrue(matchesTrackerFilter(emptyList(), emptyMap()))
        assertTrue(matchesTrackerFilter(listOf(1), mapOf(1L to TriState.DISABLED)))
        assertTrue(matchesTrackerFilter(listOf(1), mapOf(1L to TriState.ENABLED_IS)))
        assertFalse(matchesTrackerFilter(emptyList(), mapOf(1L to TriState.ENABLED_IS)))
        assertFalse(matchesTrackerFilter(listOf(1), mapOf(1L to TriState.ENABLED_NOT)))
        assertTrue(matchesTrackerFilter(listOf(2), mapOf(1L to TriState.ENABLED_NOT)))
        assertFalse(matchesTrackerFilter(listOf(2), mapOf(1L to TriState.ENABLED_IS, 2L to TriState.ENABLED_NOT)))
    }

    @Test
    fun `the download filter reduces both media`() {
        val downloadedAnime = animeItem(1)
        val plainAnime = animeItem(2)
        val downloadedManga = mangaItem(1)
        val plainManga = mangaItem(2)
        val downloaded = setOf(downloadedAnime.key, downloadedManga.key)

        val result = filterAllItems(
            items = listOf(downloadedAnime, plainAnime, downloadedManga, plainManga),
            downloadFilter = TriState.ENABLED_IS,
            animeTrackerFilter = emptyMap(),
            mangaTrackerFilter = emptyMap(),
            trackerIdsByKey = emptyMap(),
            isDownloaded = { it.key in downloaded },
        )

        assertEquals(keys(listOf(downloadedAnime, downloadedManga)), keys(result))
    }

    @Test
    fun `a tracker filter for anime removes no manga title`() {
        val anime = animeItem(1)
        val manga = mangaItem(1)

        val result = filterAllItems(
            items = listOf(anime, manga),
            downloadFilter = TriState.DISABLED,
            animeTrackerFilter = mapOf(7L to TriState.ENABLED_IS),
            mangaTrackerFilter = emptyMap(),
            trackerIdsByKey = emptyMap(),
            isDownloaded = { true },
        )

        assertEquals(keys(listOf(manga)), keys(result))
    }

    @Test
    fun `a tracker filter for manga removes no anime title`() {
        val anime = animeItem(1)
        val manga = mangaItem(1)
        val tracked = mangaItem(2)

        val result = filterAllItems(
            items = listOf(anime, manga, tracked),
            downloadFilter = TriState.DISABLED,
            animeTrackerFilter = emptyMap(),
            mangaTrackerFilter = mapOf(7L to TriState.ENABLED_IS),
            trackerIdsByKey = mapOf(tracked.key to listOf(7L)),
            isDownloaded = { true },
        )

        assertEquals(keys(listOf(anime, tracked)), keys(result))
    }

    @Test
    fun `a tracker filter uses the tracks of its own title`() {
        val anime = animeItem(1)
        val manga = mangaItem(1)

        val result = filterAllItems(
            items = listOf(anime, manga),
            downloadFilter = TriState.DISABLED,
            animeTrackerFilter = mapOf(7L to TriState.ENABLED_IS),
            mangaTrackerFilter = mapOf(7L to TriState.ENABLED_IS),
            trackerIdsByKey = mapOf(anime.key to listOf(7L)),
            isDownloaded = { true },
        )

        assertEquals(keys(listOf(anime)), keys(result))
    }

    @Test
    fun `one sort orders anime and manga together in each category`() {
        val items = listOf(
            animeItem(1, "b", categoryId = 1),
            mangaItem(1, "a", categoryId = 5),
            animeItem(2, "d", categoryId = 1),
            mangaItem(2, "c", categoryId = 5),
        )

        val library = buildAllLibrary(
            items = items,
            animeCategories = listOf(category(1, "Shelf")),
            mangaCategories = listOf(category(5, "Shelf")),
            filter = { true },
            sort = alphabetical,
            trackerScores = emptyMap(),
            randomSeed = 0,
            matches = null,
        )

        assertEquals(listOf("Shelf"), library.categories.map { it.key })
        assertEquals(listOf("a", "b", "c", "d"), library.itemsByCategory.getValue("Shelf").map { it.sortTitle })
    }

    @Test
    fun `a category with its own sort flag still uses the All sort`() {
        val descendingFlag = CategoryFlags.CATEGORY_FLAG_SORT_ALPHABETICAL
        val items = listOf(animeItem(1, "a", categoryId = 1), animeItem(2, "b", categoryId = 1))

        val library = buildAllLibrary(
            items = items,
            animeCategories = listOf(category(1, "Shelf", flags = descendingFlag)),
            mangaCategories = emptyList(),
            filter = { true },
            sort = AllLibrarySort(AllLibrarySortType.ALPHABETICAL, isAscending = false),
            trackerScores = emptyMap(),
            randomSeed = 0,
            matches = null,
        )

        assertEquals(listOf("b", "a"), library.itemsByCategory.getValue("Shelf").map { it.sortTitle })
    }

    @Test
    fun `uncategorized titles of both media land in the merged Default tab`() {
        val anime = animeItem(1, categoryId = 0)
        val manga = mangaItem(1, categoryId = 0)

        val library = buildAllLibrary(
            items = listOf(anime, manga),
            animeCategories = listOf(defaultCategory),
            mangaCategories = listOf(defaultCategory),
            filter = { true },
            sort = alphabetical,
            trackerScores = emptyMap(),
            randomSeed = 0,
            matches = null,
        )

        assertEquals(listOf(ALL_DEFAULT_CATEGORY_KEY), library.categories.map { it.key })
        assertEquals(
            setOf(anime.key, manga.key),
            keys(library.itemsByCategory.getValue(ALL_DEFAULT_CATEGORY_KEY)).toSet(),
        )
    }

    @Test
    fun `the filter removes items but keeps the category tabs`() {
        val items = listOf(animeItem(1, categoryId = 1), mangaItem(1, categoryId = 5))

        val library = buildAllLibrary(
            items = items,
            animeCategories = listOf(category(1, "A")),
            mangaCategories = listOf(category(5, "B")),
            filter = { it.media == LibraryMedia.ANIME },
            sort = alphabetical,
            trackerScores = emptyMap(),
            randomSeed = 0,
            matches = null,
        )

        assertEquals(listOf("A", "B"), library.categories.map { it.key })
        assertEquals(emptyList<AllLibraryItem>(), library.itemsByCategory.getValue("B"))
    }

    @Test
    fun `search keeps only matching titles of both media`() {
        val anime = animeItem(1, categoryId = 1)
        val manga = mangaItem(1, categoryId = 1)

        val library = buildAllLibrary(
            items = listOf(anime, manga),
            animeCategories = listOf(category(1, "A")),
            mangaCategories = listOf(category(1, "A")),
            filter = { true },
            sort = alphabetical,
            trackerScores = emptyMap(),
            randomSeed = 0,
            matches = allSearchMatcher("id:1"),
        )

        assertEquals(setOf(anime.key, manga.key), keys(library.itemsByCategory.getValue("A")).toSet())
        assertEquals(
            emptyList<AllLibraryItem>(),
            buildAllLibrary(
                items = listOf(anime, manga),
                animeCategories = listOf(category(1, "A")),
                mangaCategories = listOf(category(1, "A")),
                filter = { true },
                sort = alphabetical,
                trackerScores = emptyMap(),
                randomSeed = 0,
                matches = allSearchMatcher("id:99"),
            ).itemsByCategory.getValue("A"),
        )
    }

    @Test
    fun `the continue row keeps titles when the unread badge is off`() {
        val item = animeItem(1, total = 10, seen = 2, lastSeen = 10, badgeUnseen = 0)

        assertEquals(listOf(item.key), continueCandidates(listOf(item)).map { it.key })
    }

    @Test
    fun `chip counts are distinct by id inside each media`() {
        val counts = chipCounts(animeIds = listOf(1, 1, 2), mangaIds = listOf(1, 1))

        assertEquals(3, counts[LibraryMedia.ALL])
        assertEquals(2, counts[LibraryMedia.ANIME])
        assertEquals(1, counts[LibraryMedia.MANGA])
    }

    @Test
    fun `toggle adds and removes by media and id`() {
        val anime = animeItem(1)
        val manga = mangaItem(1)

        val added = toggleSelection(toggleSelection(emptyList(), anime), manga)
        val removed = toggleSelection(added, anime)

        assertEquals(keys(listOf(anime, manga)), keys(added))
        assertEquals(keys(listOf(manga)), keys(removed))
    }

    @Test
    fun `range selection spans both media inside the tab`() {
        val tab = listOf(animeItem(1), mangaItem(1), animeItem(2), mangaItem(2), animeItem(3))

        val result = rangeSelection(selection = listOf(tab[1]), item = tab[3], tabItems = tab)

        assertEquals(keys(listOf(tab[1], tab[2], tab[3])), keys(result))
    }

    @Test
    fun `range selection from nothing selects the item`() {
        val tab = listOf(animeItem(1), mangaItem(1))

        assertEquals(keys(listOf(tab[1])), keys(rangeSelection(emptyList(), tab[1], tab)))
    }

    @Test
    fun `range selection on the last selected title changes nothing`() {
        val tab = listOf(animeItem(1), mangaItem(1))

        val result = rangeSelection(selection = listOf(tab[1]), item = tab[1], tabItems = tab)

        assertEquals(keys(listOf(tab[1])), keys(result))
    }

    @Test
    fun `range selection from a title outside the tab adds only the item`() {
        val tab = listOf(animeItem(1), mangaItem(1), animeItem(2))
        val outside = mangaItem(9)

        val result = rangeSelection(selection = listOf(outside), item = tab[2], tabItems = tab)

        assertEquals(keys(listOf(outside, tab[2])), keys(result))
    }

    @Test
    fun `select all adds the missing titles of the tab`() {
        val tab = listOf(animeItem(1), mangaItem(1), animeItem(2))

        assertEquals(keys(listOf(tab[1], tab[0], tab[2])), keys(selectAllItems(listOf(tab[1]), tab)))
    }

    @Test
    fun `invert swaps the tab selection and keeps titles from other tabs`() {
        val tab = listOf(animeItem(1), mangaItem(1), animeItem(2))
        val other = mangaItem(9)

        val result = invertSelection(listOf(other, tab[0]), tab)

        assertEquals(keys(listOf(other, tab[1], tab[2])), keys(result))
    }

    @Test
    fun `the sort serializes and restores`() {
        AllLibrarySortType.entries.forEach { type ->
            listOf(true, false).forEach { ascending ->
                val sort = AllLibrarySort(type, ascending)
                assertEquals(sort, AllLibrarySort.deserialize(AllLibrarySort.serialize(sort)))
            }
        }
    }

    @Test
    fun `a bad sort value falls back to the default`() {
        assertEquals(AllLibrarySort.default, AllLibrarySort.deserialize("nonsense"))
        assertEquals(AllLibrarySort.default, AllLibrarySort.deserialize("RANDOM,maybe"))
    }
}
