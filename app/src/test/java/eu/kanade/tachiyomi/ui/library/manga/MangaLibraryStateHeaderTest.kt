package eu.kanade.tachiyomi.ui.library.manga

import eu.kanade.tachiyomi.ui.library.all.CatalogHeader
import io.mockk.mockk
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import tachiyomi.domain.category.model.Category
import tachiyomi.domain.entries.manga.model.Manga
import tachiyomi.domain.library.manga.LibraryManga
import tachiyomi.domain.source.manga.service.MangaSourceManager

class MangaLibraryStateHeaderTest {

    private val first = Category(id = 1L, name = "First", order = 0L, flags = 0L, hidden = false)
    private val second = Category(id = 2L, name = "Second", order = 1L, flags = 0L, hidden = false)

    private fun item(id: Long, category: Category) = MangaLibraryItem(
        LibraryManga(
            manga = Manga.create().copy(id = id, title = "Title $id"),
            category = category.id,
            totalChapters = 10L,
            readCount = 0L,
            bookmarkCount = 0L,
            latestUpload = 0L,
            chapterFetchedAt = 0L,
            lastRead = 0L,
        ),
        sourceManager = mockk<MangaSourceManager>(),
    )

    private val shared = item(2L, first)

    private val library = mapOf(
        first to listOf(item(1L, first), shared),
        second to listOf(item(2L, second), item(3L, second), item(4L, second)),
    )

    private fun state(
        showCategoryTabs: Boolean,
        showCount: Boolean,
        searchQuery: String? = null,
    ) = MangaLibraryScreenModel.State(
        library = library,
        showCategoryTabs = showCategoryTabs,
        showMangaCount = showCount,
        searchQuery = searchQuery,
    )

    @Test
    fun `a search with the count option off shows no count`() {
        assertEquals(
            CatalogHeader(categoryName = null, count = null),
            state(showCategoryTabs = true, showCount = false, searchQuery = "Title").collectionHeader(0, "First"),
        )
        assertEquals(
            CatalogHeader(categoryName = "First", count = null),
            state(showCategoryTabs = false, showCount = false, searchQuery = "Title").collectionHeader(0, "First"),
        )
        assertEquals(
            CatalogHeader(categoryName = "First", count = null),
            state(showCategoryTabs = false, showCount = false, searchQuery = null).collectionHeader(0, "First"),
        )
    }

    @Test
    fun `with the chips hidden the header names the category and counts its titles`() {
        assertEquals(
            CatalogHeader(categoryName = "Second", count = 3),
            state(showCategoryTabs = false, showCount = true).collectionHeader(1, "Second"),
        )
    }

    @Test
    fun `with the chips visible the header counts each title of the library once`() {
        assertEquals(
            CatalogHeader(categoryName = null, count = 4),
            state(showCategoryTabs = true, showCount = true).collectionHeader(0, "First"),
        )
    }
}
