package eu.kanade.tachiyomi.ui.library

import eu.kanade.presentation.entries.components.ShownCount
import eu.kanade.tachiyomi.ui.library.all.ALL_DEFAULT_CATEGORY_KEY
import eu.kanade.tachiyomi.ui.library.all.AllCategory
import eu.kanade.tachiyomi.ui.library.all.AllLibrary
import eu.kanade.tachiyomi.ui.library.all.AllLibraryScreenModel
import kotlinx.collections.immutable.persistentListOf
import org.junit.Assert.assertEquals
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
    fun `named sheet totals only its unfiltered media categories`() {
        val state = AllLibraryScreenModel.State(
            library = AllLibrary(
                categories = listOf(
                    AllCategory(
                        key = "Books",
                        name = "Books",
                        animeCategoryId = 11,
                        mangaCategoryId = 12,
                    ),
                ),
                itemsByCategory = mapOf("Books" to emptyList()),
            ),
            unfilteredAnimeCategoryCounts = mapOf(11L to 5, 13L to 9),
            unfilteredMangaCategoryCounts = mapOf(12L to 6, 14L to 8),
        )

        assertEquals(ShownCount(shown = 0, total = 11), state.allSheetInfo(0).count)
    }
}
