package eu.kanade.tachiyomi.ui.library.all

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import tachiyomi.domain.library.model.LibraryDisplayMode

class AllLibraryScreenRulesTest {

    @Test
    fun `every grid mode toggles to list`() {
        listOf(
            LibraryDisplayMode.CompactGrid,
            LibraryDisplayMode.ComfortableGrid,
            LibraryDisplayMode.CoverOnlyGrid,
            LibraryDisplayMode.CardGrid,
        ).forEach { assertEquals(LibraryDisplayMode.List, layoutToggleTarget(it)) }
    }

    @Test
    fun `list toggles to the card grid`() {
        assertEquals(LibraryDisplayMode.CardGrid, layoutToggleTarget(LibraryDisplayMode.List))
    }

    @Test
    fun `the layout button shows the target view`() {
        assertTrue(layoutButtonShowsList(LibraryDisplayMode.CardGrid))
        assertTrue(layoutButtonShowsList(LibraryDisplayMode.CompactGrid))
        assertFalse(layoutButtonShowsList(LibraryDisplayMode.List))
    }

    @Test
    fun `tabs need the option and more than one category`() {
        assertTrue(categoryTabsVisible(showCategoryTabs = true, categoryCount = 2, searchQuery = null))
        assertFalse(categoryTabsVisible(showCategoryTabs = true, categoryCount = 1, searchQuery = null))
        assertFalse(categoryTabsVisible(showCategoryTabs = false, categoryCount = 3, searchQuery = null))
        assertFalse(categoryTabsVisible(showCategoryTabs = false, categoryCount = 3, searchQuery = ""))
    }

    @Test
    fun `a running search shows the tabs and the counts`() {
        assertTrue(categoryTabsVisible(showCategoryTabs = false, categoryCount = 3, searchQuery = "a"))
        assertFalse(categoryTabsVisible(showCategoryTabs = false, categoryCount = 1, searchQuery = "a"))
        assertTrue(showCountPills(showItemCount = false, searchQuery = "a"))
        assertTrue(showCountPills(showItemCount = true, searchQuery = null))
        assertFalse(showCountPills(showItemCount = false, searchQuery = ""))
    }

    @Test
    fun `continue progress counts seen titles and their share`() {
        val anime = animeItem(1, total = 28, seen = 24, lastSeen = 5).continueProgress()
        assertEquals(ContinueProgress(seen = 24, fraction = 24f / 28f), anime)

        val manga = mangaItem(2, total = 40, read = 18, lastRead = 5).continueProgress()
        assertEquals(ContinueProgress(seen = 18, fraction = 0.45f), manga)
    }

    @Test
    fun `continue progress has no fraction without a total`() {
        val item = mangaItem(3, total = 0, read = 0, lastRead = 5).continueProgress()
        assertEquals(ContinueProgress(seen = 0, fraction = 0f), item)
    }

    @Test
    fun `selection words follow the media of the selection`() {
        assertEquals(SelectionWords.ANIME, selectionWords(SelectionKind.ANIME_ONLY))
        assertEquals(SelectionWords.MANGA, selectionWords(SelectionKind.MANGA_ONLY))
        assertEquals(SelectionWords.MIXED, selectionWords(SelectionKind.MIXED))
    }

    @Test
    fun `set categories hides for a mixed selection`() {
        assertTrue(allBottomBar(SelectionKind.ANIME_ONLY, containsLocal = false).showSetCategories)
        assertTrue(allBottomBar(SelectionKind.MANGA_ONLY, containsLocal = false).showSetCategories)
        assertFalse(allBottomBar(SelectionKind.MIXED, containsLocal = false).showSetCategories)
    }

    @Test
    fun `download hides when the selection has a local title`() {
        assertTrue(allBottomBar(SelectionKind.MIXED, containsLocal = false).showDownload)
        assertFalse(allBottomBar(SelectionKind.MIXED, containsLocal = true).showDownload)
        assertFalse(allBottomBar(SelectionKind.ANIME_ONLY, containsLocal = true).showDownload)
    }

    @Test
    fun `the sort button opens the second sheet page`() {
        assertEquals(0, AllSettingsPage.FILTER.index)
        assertEquals(1, AllSettingsPage.SORT.index)
        assertEquals(2, AllSettingsPage.DISPLAY.index)
    }
}
