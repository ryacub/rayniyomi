package eu.kanade.tachiyomi.ui.library

import eu.kanade.presentation.entries.components.ShownCount
import eu.kanade.tachiyomi.ui.library.all.ALL_DEFAULT_CATEGORY_KEY
import eu.kanade.tachiyomi.ui.library.all.AllCategory
import eu.kanade.tachiyomi.ui.library.all.AllLibrary
import eu.kanade.tachiyomi.ui.library.all.AllLibraryItem
import eu.kanade.tachiyomi.ui.library.all.AllLibraryScreenModel
import eu.kanade.tachiyomi.ui.library.all.animeItem
import eu.kanade.tachiyomi.ui.library.all.mangaItem
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import tachiyomi.domain.category.model.Category

class AllLibrarySheetInfoTest {

    @Test
    fun `default sheet uses unfiltered uncategorized totals and covers`() {
        val covers = persistentListOf<Any>("anime-cover", "manga-cover")
        val state = AllLibraryScreenModel.State(
            library = AllLibrary(
                categories = listOf(
                    AllCategory(
                        key = ALL_DEFAULT_CATEGORY_KEY,
                        name = "Default",
                        animeCategoryId = null,
                        mangaCategoryId = null,
                    ),
                ),
                itemsByCategory = mapOf(ALL_DEFAULT_CATEGORY_KEY to emptyList()),
            ),
            unfilteredAnimeCategoryCounts = mapOf(Category.UNCATEGORIZED_ID to 4),
            unfilteredMangaCategoryCounts = mapOf(Category.UNCATEGORIZED_ID to 3),
            unfilteredCovers = covers,
        )

        val sheetInfo = state.allSheetInfo(0)

        assertEquals(ShownCount(shown = 0, total = 7), sheetInfo.count)
        assertEquals(covers, sheetInfo.covers)
    }

    @Test
    fun `named search result count and first title follow visible item order`() {
        val anime = animeItem(1, title = "Matched anime", categoryId = 11)
        val manga = mangaItem(2, title = "Matched manga", categoryId = 12)
        val covers = persistentListOf<Any>("anime-cover", "manga-cover")
        val state = sheetState(
            items = listOf(anime, manga),
            searchQuery = "matched",
            covers = covers,
        )

        val beforeReverse = state.allSheetInfo(0)
        val afterReverse = state.copy(
            library = state.library.copy(itemsByCategory = mapOf("Books" to listOf(manga, anime))),
        ).allSheetInfo(0)
        val noMatches = state.copy(
            library = state.library.copy(itemsByCategory = mapOf("Books" to emptyList())),
        ).allSheetInfo(0)

        assertEquals(ShownCount(shown = 2, total = 11), beforeReverse.count)
        assertEquals("Matched anime", beforeReverse.firstTitle)
        assertTrue(beforeReverse.searchActive)
        assertEquals(covers, beforeReverse.covers)

        assertEquals(ShownCount(shown = 2, total = 11), afterReverse.count)
        assertEquals("Matched manga", afterReverse.firstTitle)
        assertTrue(afterReverse.searchActive)

        assertEquals(ShownCount(shown = 0, total = 11), noMatches.count)
        assertNull(noMatches.firstTitle)
        assertTrue(noMatches.searchActive)
        assertEquals(covers, noMatches.covers)
    }

    private fun sheetState(
        items: List<AllLibraryItem>,
        searchQuery: String?,
        covers: ImmutableList<Any>,
    ): AllLibraryScreenModel.State = AllLibraryScreenModel.State(
        library = AllLibrary(
            categories = listOf(
                AllCategory(
                    key = "Books",
                    name = "Books",
                    animeCategoryId = 11,
                    mangaCategoryId = 12,
                ),
            ),
            itemsByCategory = mapOf("Books" to items),
        ),
        searchQuery = searchQuery,
        unfilteredAnimeCategoryCounts = mapOf(11L to 5, 13L to 9),
        unfilteredMangaCategoryCounts = mapOf(12L to 6, 14L to 8),
        unfilteredCovers = covers,
    )
}
