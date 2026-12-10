package eu.kanade.domain.ui.model

import eu.kanade.tachiyomi.ui.browse.BrowseTab
import eu.kanade.tachiyomi.ui.history.HistoriesTab
import eu.kanade.tachiyomi.ui.library.LibraryTab
import eu.kanade.tachiyomi.ui.library.anime.AnimeLibraryTab
import eu.kanade.tachiyomi.ui.library.manga.MangaLibraryTab
import eu.kanade.tachiyomi.ui.updates.UpdatesTab
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class StartScreenTest {

    @Test
    fun `start tab with the new interface on`() {
        assertEquals(LibraryTab, startTab(StartScreen.ANIME, newUi = true))
        assertEquals(LibraryTab, startTab(StartScreen.MANGA, newUi = true))
        assertEquals(LibraryTab, startTab(StartScreen.LIBRARY, newUi = true))
        assertEquals(UpdatesTab, startTab(StartScreen.UPDATES, newUi = true))
        assertEquals(HistoriesTab, startTab(StartScreen.HISTORY, newUi = true))
        assertEquals(BrowseTab, startTab(StartScreen.BROWSE, newUi = true))
    }

    @Test
    fun `start tab with the new interface off`() {
        assertEquals(AnimeLibraryTab, startTab(StartScreen.ANIME, newUi = false))
        assertEquals(MangaLibraryTab, startTab(StartScreen.MANGA, newUi = false))
        assertEquals(AnimeLibraryTab, startTab(StartScreen.LIBRARY, newUi = false))
        assertEquals(UpdatesTab, startTab(StartScreen.UPDATES, newUi = false))
        assertEquals(HistoriesTab, startTab(StartScreen.HISTORY, newUi = false))
        assertEquals(BrowseTab, startTab(StartScreen.BROWSE, newUi = false))
    }

    @Test
    fun `start screen entries depend on the new interface`() {
        assertEquals(
            listOf(StartScreen.LIBRARY, StartScreen.UPDATES, StartScreen.HISTORY, StartScreen.BROWSE),
            startScreenEntries(newUi = true),
        )
        assertEquals(
            listOf(
                StartScreen.ANIME,
                StartScreen.MANGA,
                StartScreen.UPDATES,
                StartScreen.HISTORY,
                StartScreen.BROWSE,
            ),
            startScreenEntries(newUi = false),
        )
    }

    @Test
    fun `shown start screen folds the library entries with the new interface on`() {
        assertEquals(StartScreen.LIBRARY, shownStartScreen(StartScreen.ANIME, newUi = true))
        assertEquals(StartScreen.LIBRARY, shownStartScreen(StartScreen.MANGA, newUi = true))
        assertEquals(StartScreen.LIBRARY, shownStartScreen(StartScreen.LIBRARY, newUi = true))
        assertEquals(StartScreen.UPDATES, shownStartScreen(StartScreen.UPDATES, newUi = true))
    }

    @Test
    fun `shown start screen maps LIBRARY to ANIME with the new interface off`() {
        assertEquals(StartScreen.ANIME, shownStartScreen(StartScreen.LIBRARY, newUi = false))
        assertEquals(StartScreen.ANIME, shownStartScreen(StartScreen.ANIME, newUi = false))
        assertEquals(StartScreen.MANGA, shownStartScreen(StartScreen.MANGA, newUi = false))
        assertEquals(StartScreen.BROWSE, shownStartScreen(StartScreen.BROWSE, newUi = false))
    }
}
