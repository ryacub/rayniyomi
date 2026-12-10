package eu.kanade.tachiyomi.ui.library.all

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class AllLibraryCategoriesTest {

    private val defaultCategory = category(0, "Default", order = 0)

    @Test
    fun `an anime and a manga with the same id have different keys`() {
        assertNotEquals(animeItem(1).key, mangaItem(1).key)
    }

    @Test
    fun `the same title has the same key in every category`() {
        assertEquals(animeItem(3).key, animeItem(3).key)
    }

    @Test
    fun `Default from both media merges into one tab with the sentinel key`() {
        val result = mergeAllCategories(
            animeCategories = listOf(defaultCategory, category(1, "Action")),
            mangaCategories = listOf(defaultCategory, category(5, "Action")),
            animeItemsByCategoryId = mapOf(0L to listOf(animeItem(1))),
            mangaItemsByCategoryId = mapOf(0L to listOf(mangaItem(1))),
        )

        assertEquals(
            listOf(
                AllCategory(ALL_DEFAULT_CATEGORY_KEY, "Default", animeCategoryId = 0, mangaCategoryId = 0),
                AllCategory("Action", "Action", animeCategoryId = 1, mangaCategoryId = 5),
            ),
            result,
        )
    }

    @Test
    fun `every category key is safe to store in a preferences file`() {
        val result = mergeAllCategories(
            animeCategories = listOf(defaultCategory, category(1, "Action")),
            mangaCategories = listOf(defaultCategory, category(5, "Action")),
            animeItemsByCategoryId = mapOf(0L to listOf(animeItem(1))),
            mangaItemsByCategoryId = mapOf(0L to listOf(mangaItem(1))),
        )

        assertEquals(listOf(ALL_DEFAULT_CATEGORY_KEY, "Action"), result.map { it.key })
        result.forEach { category ->
            assertTrue(category.key.none { it < ' ' }, "key has a control character")
        }
    }

    @Test
    fun `Default is hidden when neither media has uncategorized titles`() {
        val result = mergeAllCategories(
            animeCategories = listOf(defaultCategory, category(1, "Action")),
            mangaCategories = listOf(defaultCategory, category(2, "Drama")),
            animeItemsByCategoryId = mapOf(1L to listOf(animeItem(1))),
            mangaItemsByCategoryId = mapOf(2L to listOf(mangaItem(1))),
        )

        assertEquals(listOf("Action", "Drama"), result.map { it.key })
    }

    @Test
    fun `Default stays when only manga has uncategorized titles`() {
        val result = mergeAllCategories(
            animeCategories = listOf(defaultCategory, category(1, "Action")),
            mangaCategories = listOf(defaultCategory),
            animeItemsByCategoryId = mapOf(1L to listOf(animeItem(1))),
            mangaItemsByCategoryId = mapOf(0L to listOf(mangaItem(1))),
        )

        assertEquals(listOf(ALL_DEFAULT_CATEGORY_KEY, "Action"), result.map { it.key })
    }

    @Test
    fun `Default holds only the id of the media that has uncategorized titles`() {
        val mangaOnly = mergeAllCategories(
            animeCategories = listOf(defaultCategory),
            mangaCategories = listOf(defaultCategory),
            animeItemsByCategoryId = mapOf(1L to listOf(animeItem(1))),
            mangaItemsByCategoryId = mapOf(0L to listOf(mangaItem(1))),
        ).single()
        val animeOnly = mergeAllCategories(
            animeCategories = listOf(defaultCategory),
            mangaCategories = listOf(defaultCategory),
            animeItemsByCategoryId = mapOf(0L to listOf(animeItem(1))),
            mangaItemsByCategoryId = mapOf(1L to listOf(mangaItem(1))),
        ).single()

        assertEquals(null, mangaOnly.animeCategoryId)
        assertEquals(0L, mangaOnly.mangaCategoryId)
        assertEquals(0L, animeOnly.animeCategoryId)
        assertEquals(null, animeOnly.mangaCategoryId)
    }

    @Test
    fun `Default stays when the whole library is empty`() {
        val result = mergeAllCategories(
            animeCategories = listOf(defaultCategory),
            mangaCategories = listOf(defaultCategory),
            animeItemsByCategoryId = emptyMap(),
            mangaItemsByCategoryId = emptyMap(),
        )

        assertEquals(listOf(ALL_DEFAULT_CATEGORY_KEY), result.map { it.key })
    }

    @Test
    fun `order is Default then anime order then manga only categories in manga order`() {
        val result = mergeAllCategories(
            animeCategories = listOf(defaultCategory, category(1, "B", order = 1), category(2, "A", order = 2)),
            mangaCategories = listOf(
                defaultCategory,
                category(7, "D", order = 1),
                category(8, "A", order = 2),
                category(9, "C", order = 3),
            ),
            animeItemsByCategoryId = mapOf(0L to listOf(animeItem(1))),
            mangaItemsByCategoryId = emptyMap(),
        )

        assertEquals(listOf(ALL_DEFAULT_CATEGORY_KEY, "B", "A", "D", "C"), result.map { it.key })
    }

    @Test
    fun `a name used by both media is one tab at its anime position`() {
        val result = mergeAllCategories(
            animeCategories = listOf(category(1, "Shared", order = 2), category(2, "Solo", order = 1)),
            mangaCategories = listOf(category(5, "Shared", order = 1)),
            animeItemsByCategoryId = mapOf(1L to listOf(animeItem(1))),
            mangaItemsByCategoryId = mapOf(5L to listOf(mangaItem(1))),
        )

        assertEquals(
            listOf(
                AllCategory("Solo", "Solo", animeCategoryId = 2, mangaCategoryId = null),
                AllCategory("Shared", "Shared", animeCategoryId = 1, mangaCategoryId = 5),
            ),
            result,
        )
    }

    @Test
    fun `child categories match on the full Parent slash Child name`() {
        val result = mergeAllCategories(
            animeCategories = listOf(category(1, "Parent"), category(2, "Child", parentId = 1)),
            mangaCategories = listOf(category(5, "Other"), category(6, "Child", parentId = 5)),
            animeItemsByCategoryId = mapOf(2L to listOf(animeItem(1))),
            mangaItemsByCategoryId = mapOf(6L to listOf(mangaItem(1))),
        )

        assertEquals(
            listOf("Parent", "Parent / Child", "Other", "Other / Child"),
            result.map { it.name },
        )
        assertEquals(listOf(null, null, 5L, 6L), result.map { it.mangaCategoryId })
    }

    @Test
    fun `two categories with one name in a media give one tab`() {
        val result = mergeAllCategories(
            animeCategories = listOf(category(1, "Dup"), category(2, "Dup")),
            mangaCategories = emptyList(),
            animeItemsByCategoryId = mapOf(1L to listOf(animeItem(1))),
            mangaItemsByCategoryId = emptyMap(),
        )

        assertEquals(listOf("Dup"), result.map { it.key })
    }

    @Test
    fun `a category visible in one media only has no id for the other`() {
        val result = mergeAllCategories(
            animeCategories = listOf(defaultCategory),
            mangaCategories = listOf(defaultCategory, category(5, "Manga only")),
            animeItemsByCategoryId = mapOf(0L to listOf(animeItem(1))),
            mangaItemsByCategoryId = mapOf(5L to listOf(mangaItem(1))),
        )

        val mangaOnly = result.last()
        assertEquals(null, mangaOnly.animeCategoryId)
        assertEquals(5L, mangaOnly.mangaCategoryId)
    }

    @Test
    fun `saved key finds its index and falls back to the first tab`() {
        val categories = listOf(
            AllCategory(ALL_DEFAULT_CATEGORY_KEY, "Default", 0, 0),
            AllCategory("A", "A", 1, null),
            AllCategory("B", "B", null, 2),
        )

        assertEquals(2, allCategoryIndexFor("B", categories))
        assertEquals(0, allCategoryIndexFor("missing", categories))
        assertEquals(0, allCategoryIndexFor(null, categories))
    }
}
