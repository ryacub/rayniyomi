package eu.kanade.tachiyomi.ui.home

import eu.kanade.domain.ui.model.NavStyle
import eu.kanade.domain.ui.model.StartScreen
import eu.kanade.tachiyomi.ui.browse.BrowseTab
import eu.kanade.tachiyomi.ui.history.HistoriesTab
import eu.kanade.tachiyomi.ui.library.LibraryMedia
import eu.kanade.tachiyomi.ui.library.LibraryTab
import eu.kanade.tachiyomi.ui.library.anime.AnimeLibraryTab
import eu.kanade.tachiyomi.ui.library.manga.MangaLibraryTab
import eu.kanade.tachiyomi.ui.more.MoreTab
import eu.kanade.tachiyomi.ui.updates.UpdatesTab
import org.junit.jupiter.api.Assertions.assertEquals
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
        assertEquals(
            LibraryTab to LibraryMedia.ANIME,
            tabForLayout(AnimeLibraryTab, true, NavStyle.MOVE_BROWSE_TO_MORE, StartScreen.ANIME),
        )
        assertEquals(
            LibraryTab to LibraryMedia.MANGA,
            tabForLayout(MangaLibraryTab, true, NavStyle.MOVE_MANGA_TO_MORE, StartScreen.ANIME),
        )
    }

    @Test
    fun `layout flip on keeps the other tabs`() {
        listOf(LibraryTab, UpdatesTab, HistoriesTab, BrowseTab, MoreTab).forEach {
            assertEquals(
                it to null,
                tabForLayout(it, true, NavStyle.MOVE_UPDATES_TO_MORE, StartScreen.ANIME),
            )
        }
    }

    @Test
    fun `layout flip off sends Library to the anime library`() {
        assertEquals(
            AnimeLibraryTab to null,
            tabForLayout(LibraryTab, false, NavStyle.MOVE_BROWSE_TO_MORE, StartScreen.UPDATES),
        )
    }

    @Test
    fun `layout flip off sends the moved tab to the start tab`() {
        assertEquals(
            HistoriesTab to null,
            tabForLayout(UpdatesTab, false, NavStyle.MOVE_UPDATES_TO_MORE, StartScreen.HISTORY),
        )
        assertEquals(
            MangaLibraryTab to null,
            tabForLayout(BrowseTab, false, NavStyle.MOVE_BROWSE_TO_MORE, StartScreen.MANGA),
        )
    }

    @Test
    fun `layout flip off sends the moved tab to the anime library when it is the start tab`() {
        assertEquals(
            AnimeLibraryTab to null,
            tabForLayout(UpdatesTab, false, NavStyle.MOVE_UPDATES_TO_MORE, StartScreen.UPDATES),
        )
    }

    @Test
    fun `layout flip off keeps the tabs that stay in the bar`() {
        assertEquals(
            UpdatesTab to null,
            tabForLayout(UpdatesTab, false, NavStyle.MOVE_BROWSE_TO_MORE, StartScreen.ANIME),
        )
        assertEquals(
            MoreTab to null,
            tabForLayout(MoreTab, false, NavStyle.MOVE_MANGA_TO_MORE, StartScreen.ANIME),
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
}
