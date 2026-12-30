package eu.kanade.tachiyomi.ui.library.manga

import eu.kanade.presentation.entries.components.ShownCount
import eu.kanade.tachiyomi.ui.library.all.AllSettingsPage
import io.mockk.mockk
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test
import tachiyomi.domain.category.model.Category
import tachiyomi.domain.entries.manga.model.Manga
import tachiyomi.domain.library.manga.LibraryManga
import tachiyomi.domain.library.manga.model.MangaLibrarySort
import tachiyomi.domain.source.manga.service.MangaSourceManager

class MangaLibrarySheetInfoTest {

    private val entry = LibraryManga(
        manga = Manga.create().copy(id = 1L, title = "Title 1", lastUpdate = 2L, dateAdded = 5L),
        category = 1L,
        totalChapters = 10L,
        readCount = 3L,
        bookmarkCount = 0L,
        latestUpload = 3L,
        chapterFetchedAt = 4L,
        lastRead = 1L,
    )

    private fun category(type: MangaLibrarySort.Type) = Category(
        id = 1L,
        name = "First",
        order = 0L,
        flags = MangaLibrarySort(type, MangaLibrarySort.Direction.Ascending).flag,
        hidden = false,
    )

    private fun item(id: Long) = MangaLibraryItem(
        entry.copy(manga = entry.manga.copy(id = id, title = "Title $id")),
        sourceManager = mockk<MangaSourceManager>(),
    )

    @Test
    fun `the first title is that of the shown list`() {
        val category = category(MangaLibrarySort.Type.TotalChapters)
        val state = MangaLibraryScreenModel.State(
            library = mapOf(category to (1L..7L).reversed().map(::item)),
            categoryTotals = mapOf(1L to 20),
        )

        val info = state.sheetInfo(category)

        assertEquals(ShownCount(7, 20), info.count)
        assertEquals("Title 7", info.firstTitle)

        val reversed = MangaLibraryScreenModel.State(library = mapOf(category to (1L..7L).map(::item)))
        assertEquals("Title 1", reversed.sheetInfo(category).firstTitle)
    }

    @Test
    fun `an empty category has no first title and zero titles`() {
        val category = category(MangaLibrarySort.Type.Alphabetical)

        val info = MangaLibraryScreenModel.State(library = mapOf(category to emptyList())).sheetInfo(category)

        assertEquals(ShownCount(0, 0), info.count)
        assertNull(info.firstTitle)
    }

    @Test
    fun `an emptied default category keeps its own count and sort`() {
        val opened = category(MangaLibrarySort.Type.Alphabetical)
        val fresh = opened.copy(
            flags = MangaLibrarySort(MangaLibrarySort.Type.TotalChapters, MangaLibrarySort.Direction.Descending).flag,
        )
        val second = opened.copy(id = 2L, name = "Second", order = 1L)
        // A filter emptied Default: it is absent from library, but allCategories still holds it fresh.
        val state = MangaLibraryScreenModel.State(
            library = mapOf(second to listOf(item(2L))),
            categoryTotals = mapOf(1L to 9, 2L to 9),
            allCategories = listOf(fresh, second),
        )

        val found = state.settingsCategory(
            MangaLibraryScreenModel.Dialog.SettingsSheet(AllSettingsPage.FILTER, categoryId = opened.id),
        )
        assertEquals(fresh.flags, found?.flags)
        assertEquals(ShownCount(0, 9), state.sheetInfo(found!!).count)
    }

    @Test
    fun `settings category falls back to the shown categories while allCategories loads`() {
        val opened = category(MangaLibrarySort.Type.Alphabetical)
        // allCategories starts empty and loads from its own flow. The shown category is already there.
        val state = MangaLibraryScreenModel.State(
            library = mapOf(opened to listOf(item(1L))),
        )

        val found = state.settingsCategory(
            MangaLibraryScreenModel.Dialog.SettingsSheet(AllSettingsPage.FILTER, categoryId = opened.id),
        )

        assertEquals(opened, found)
    }

    @Test
    fun `a search is active only with text`() {
        val category = category(MangaLibrarySort.Type.Alphabetical)
        val active = listOf(null, "", "road").map { query ->
            MangaLibraryScreenModel.State(library = mapOf(category to emptyList()), searchQuery = query)
                .sheetInfo(category)
                .searchActive
        }

        assertEquals(listOf(false, false, true), active)
    }
}
