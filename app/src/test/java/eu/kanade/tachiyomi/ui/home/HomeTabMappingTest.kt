package eu.kanade.tachiyomi.ui.home

import eu.kanade.domain.ui.model.NavStyle
import eu.kanade.domain.ui.model.StartScreen
import eu.kanade.tachiyomi.ui.browse.BrowseTab
import eu.kanade.tachiyomi.ui.download.DownloadsTab
import eu.kanade.tachiyomi.ui.history.HistoriesTab
import eu.kanade.tachiyomi.ui.library.LibraryMedia
import eu.kanade.tachiyomi.ui.library.LibraryTab
import eu.kanade.tachiyomi.ui.library.anime.AnimeLibraryTab
import eu.kanade.tachiyomi.ui.library.manga.MangaLibraryTab
import eu.kanade.tachiyomi.ui.more.MoreTab
import eu.kanade.tachiyomi.ui.updates.UpdatesTab
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.ObjectInputStream
import java.io.ObjectOutputStream

class HomeTabMappingTest {

    @Test
    fun `open tab maps both libraries to the Library tab with the new interface on`() {
        assertEquals(
            LibraryTab to LibraryMedia.ANIME,
            openTabTarget(HomeScreen.Tab.AnimeLib(), newUi = true),
        )
        assertEquals(
            LibraryTab to LibraryMedia.MANGA,
            openTabTarget(HomeScreen.Tab.Library(), newUi = true),
        )
    }

    @Test
    fun `open tab keeps the old tabs with the new interface off`() {
        assertEquals(AnimeLibraryTab to null, openTabTarget(HomeScreen.Tab.AnimeLib(), newUi = false))
        assertEquals(MangaLibraryTab to null, openTabTarget(HomeScreen.Tab.Library(), newUi = false))
    }

    @Test
    fun `open tab maps the other tabs the same way for both layouts`() {
        listOf(true, false).forEach { newUi ->
            assertEquals(UpdatesTab to null, openTabTarget(HomeScreen.Tab.Updates, newUi))
            assertEquals(HistoriesTab to null, openTabTarget(HomeScreen.Tab.History, newUi))
            assertEquals(BrowseTab to null, openTabTarget(HomeScreen.Tab.Browse(), newUi))
            assertEquals(MoreTab to null, openTabTarget(HomeScreen.Tab.More(toDownloads = false), newUi))
        }
    }

    @Test
    fun `layout flip on sends each library tab to Library with its chip`() {
        assertEquals(LibraryTab to LibraryMedia.ANIME, tabForLayout(AnimeLibraryTab, newUi = true))
        assertEquals(LibraryTab to LibraryMedia.MANGA, tabForLayout(MangaLibraryTab, newUi = true))
    }

    @Test
    fun `layout flip on keeps the other tabs`() {
        listOf(LibraryTab, UpdatesTab, HistoriesTab, BrowseTab, MoreTab).forEach {
            assertEquals(it to null, tabForLayout(it, newUi = true))
        }
    }

    @Test
    fun `layout flip off sends Library to the anime library`() {
        assertEquals(AnimeLibraryTab to null, tabForLayout(LibraryTab, newUi = false))
    }

    @Test
    fun `layout flip off keeps every other tab, including the moved one`() {
        listOf(AnimeLibraryTab, MangaLibraryTab, UpdatesTab, HistoriesTab, BrowseTab, MoreTab).forEach {
            assertEquals(it to null, tabForLayout(it, newUi = false))
        }
    }

    @Test
    fun `switch off sends the moved tab to the start tab`() {
        assertEquals(
            HistoriesTab,
            tabAfterSwitchOff(UpdatesTab, NavStyle.MOVE_UPDATES_TO_MORE, StartScreen.HISTORY),
        )
        assertEquals(
            MangaLibraryTab,
            tabAfterSwitchOff(BrowseTab, NavStyle.MOVE_BROWSE_TO_MORE, StartScreen.MANGA),
        )
    }

    @Test
    fun `switch off sends the moved tab to the anime library when it is the start tab`() {
        assertEquals(
            AnimeLibraryTab,
            tabAfterSwitchOff(UpdatesTab, NavStyle.MOVE_UPDATES_TO_MORE, StartScreen.UPDATES),
        )
    }

    @Test
    fun `switch off keeps the tabs that stay in the bar`() {
        assertEquals(
            UpdatesTab,
            tabAfterSwitchOff(UpdatesTab, NavStyle.MOVE_BROWSE_TO_MORE, StartScreen.ANIME),
        )
        assertEquals(
            MoreTab,
            tabAfterSwitchOff(MoreTab, NavStyle.MOVE_MANGA_TO_MORE, StartScreen.ANIME),
        )
    }

    @Test
    fun `switch off keeps the anime library when it is not the moved tab`() {
        assertEquals(
            AnimeLibraryTab,
            tabAfterSwitchOff(AnimeLibraryTab, NavStyle.MOVE_MANGA_TO_MORE, StartScreen.UPDATES),
        )
    }

    @Test
    fun `LibraryTab equals itself after Java serialization`() {
        val bytes = ByteArrayOutputStream().also { out ->
            ObjectOutputStream(out).use { it.writeObject(LibraryTab) }
        }.toByteArray()

        val restored = ObjectInputStream(ByteArrayInputStream(bytes)).use { it.readObject() }

        assertEquals(LibraryTab, restored)
    }

    @Test
    fun `analytics name covers the seven home tabs`() {
        assertEquals("anime_library", homeTabAnalyticsName(AnimeLibraryTab))
        assertEquals("manga_library", homeTabAnalyticsName(MangaLibraryTab))
        assertEquals("library", homeTabAnalyticsName(LibraryTab))
        assertEquals("updates", homeTabAnalyticsName(UpdatesTab))
        assertEquals("history", homeTabAnalyticsName(HistoriesTab))
        assertEquals("browse", homeTabAnalyticsName(BrowseTab))
        assertEquals("more", homeTabAnalyticsName(MoreTab))
    }

    @Test
    fun `analytics name is null for a tab outside the home bar`() {
        assertNull(homeTabAnalyticsName(DownloadsTab))
    }

    @Test
    fun `tab to log is the name when nothing was logged yet`() {
        assertEquals("updates", homeTabToLog(UpdatesTab, lastLogged = null))
    }

    @Test
    fun `tab to log is the name when the tab changed`() {
        assertEquals("updates", homeTabToLog(UpdatesTab, lastLogged = "browse"))
    }

    @Test
    fun `tab to log is null when the tab is the one already logged`() {
        assertNull(homeTabToLog(UpdatesTab, lastLogged = "updates"))
    }

    @Test
    fun `tab to log is null for a tab outside the home bar`() {
        assertNull(homeTabToLog(DownloadsTab, lastLogged = null))
    }
}
