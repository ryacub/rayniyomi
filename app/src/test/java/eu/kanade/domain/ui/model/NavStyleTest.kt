package eu.kanade.domain.ui.model

import eu.kanade.tachiyomi.ui.browse.BrowseTab
import eu.kanade.tachiyomi.ui.history.HistoriesTab
import eu.kanade.tachiyomi.ui.library.LibraryTab
import eu.kanade.tachiyomi.ui.library.anime.AnimeLibraryTab
import eu.kanade.tachiyomi.ui.library.manga.MangaLibraryTab
import eu.kanade.tachiyomi.ui.more.MoreTab
import eu.kanade.tachiyomi.ui.updates.UpdatesTab
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test

class NavStyleTest {

    @Test
    fun `new interface off keeps the tab list without the moved tab`() {
        NavStyle.entries.forEach { style ->
            val navigation = homeNavigation(style, newUi = false)

            assertEquals(style.tabs, navigation.tabs)
            assertEquals(style, navigation.movedStyle)
        }
    }

    @Test
    fun `new interface off moves exactly one tab to More`() {
        assertEquals(
            listOf(AnimeLibraryTab, UpdatesTab, HistoriesTab, BrowseTab, MoreTab),
            homeNavigation(NavStyle.MOVE_MANGA_TO_MORE, newUi = false).tabs,
        )
        assertEquals(
            listOf(AnimeLibraryTab, MangaLibraryTab, HistoriesTab, BrowseTab, MoreTab),
            homeNavigation(NavStyle.MOVE_UPDATES_TO_MORE, newUi = false).tabs,
        )
    }

    @Test
    fun `new interface on ignores the nav style`() {
        NavStyle.entries.forEach { style ->
            val navigation = homeNavigation(style, newUi = true)

            assertEquals(listOf(LibraryTab, UpdatesTab, HistoriesTab, BrowseTab, MoreTab), navigation.tabs)
            assertNull(navigation.movedStyle)
        }
    }
}
