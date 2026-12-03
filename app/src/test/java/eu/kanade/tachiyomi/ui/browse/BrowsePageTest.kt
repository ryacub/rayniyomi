package eu.kanade.tachiyomi.ui.browse

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertDoesNotThrow
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Test

class BrowsePageTest {

    @Test
    fun `sources section maps each media to its own page`() {
        assertEquals(BrowsePage.ANIME_SOURCES, browsePageFor(BrowseSection.SOURCES, BrowseMedia.ANIME))
        assertEquals(BrowsePage.MANGA_SOURCES, browsePageFor(BrowseSection.SOURCES, BrowseMedia.MANGA))
        assertEquals(BrowsePage.NOVEL_SOURCES, browsePageFor(BrowseSection.SOURCES, BrowseMedia.NOVELS))
    }

    @Test
    fun `extensions section maps all anime and manga to their pages`() {
        assertEquals(BrowsePage.ALL_EXTENSIONS, browsePageFor(BrowseSection.EXTENSIONS, BrowseMedia.ALL))
        assertEquals(BrowsePage.ANIME_EXTENSIONS, browsePageFor(BrowseSection.EXTENSIONS, BrowseMedia.ANIME))
        assertEquals(BrowsePage.MANGA_EXTENSIONS, browsePageFor(BrowseSection.EXTENSIONS, BrowseMedia.MANGA))
    }

    @Test
    fun `migrate section maps anime and manga to their pages`() {
        assertEquals(BrowsePage.ANIME_MIGRATE, browsePageFor(BrowseSection.MIGRATE, BrowseMedia.ANIME))
        assertEquals(BrowsePage.MANGA_MIGRATE, browsePageFor(BrowseSection.MIGRATE, BrowseMedia.MANGA))
        assertDoesNotThrow { browsePageFor(BrowseSection.MIGRATE, BrowseMedia.ALL) }
    }

    @Test
    fun `extensions and migrate have no novels page`() {
        assertThrows(IllegalArgumentException::class.java) {
            browsePageFor(BrowseSection.EXTENSIONS, BrowseMedia.NOVELS)
        }
        assertThrows(IllegalArgumentException::class.java) {
            browsePageFor(BrowseSection.MIGRATE, BrowseMedia.NOVELS)
        }
    }

    @Test
    fun `state shows all extensions and anime migrate pages while novels is selected`() {
        val state = BrowseScreenModel.State(selectedMedia = BrowseMedia.NOVELS, novelsReady = true)

        assertEquals(BrowsePage.NOVEL_SOURCES, state.pageFor(BrowseSection.SOURCES))
        assertEquals(BrowsePage.ALL_EXTENSIONS, state.pageFor(BrowseSection.EXTENSIONS))
        assertEquals(BrowsePage.ANIME_MIGRATE, state.pageFor(BrowseSection.MIGRATE))
    }

    @Test
    fun `state shows all extensions and anime migrate pages while all is selected`() {
        val state = BrowseScreenModel.State(selectedMedia = BrowseMedia.ALL)

        assertEquals(BrowsePage.ALL_EXTENSIONS, state.pageFor(BrowseSection.EXTENSIONS))
        assertEquals(BrowseMedia.ALL, state.shownMedia(BrowseSection.MIGRATE))
    }

    @Test
    fun `migrate section offers the all chip`() {
        assertEquals(listOf(BrowseMedia.ALL, BrowseMedia.ANIME, BrowseMedia.MANGA), chipsFor(BrowseSection.MIGRATE, false))
    }

    @Test
    fun `state shows anime sources while novels is selected but not ready`() {
        val state = BrowseScreenModel.State(selectedMedia = BrowseMedia.NOVELS, novelsReady = false)

        assertEquals(BrowsePage.ANIME_SOURCES, state.pageFor(BrowseSection.SOURCES))
    }

    @Test
    fun `state shows manga pages while manga is selected`() {
        val state = BrowseScreenModel.State(selectedMedia = BrowseMedia.MANGA)

        assertEquals(BrowsePage.MANGA_SOURCES, state.pageFor(BrowseSection.SOURCES))
        assertEquals(BrowsePage.MANGA_EXTENSIONS, state.pageFor(BrowseSection.EXTENSIONS))
        assertEquals(BrowsePage.MANGA_MIGRATE, state.pageFor(BrowseSection.MIGRATE))
    }

    @Test
    fun `extensions badge reads the update count of the shown media`() {
        assertEquals(3, extensionsBadgeFor(BrowsePage.ANIME_EXTENSIONS, animeUpdates = 3, mangaUpdates = 5))
        assertEquals(5, extensionsBadgeFor(BrowsePage.MANGA_EXTENSIONS, animeUpdates = 3, mangaUpdates = 5))
    }

    @Test
    fun `extensions badge under all adds both update counts`() {
        assertEquals(8, extensionsBadgeFor(BrowsePage.ALL_EXTENSIONS, animeUpdates = 3, mangaUpdates = 5))
        assertEquals(5, extensionsBadgeFor(BrowsePage.ALL_EXTENSIONS, animeUpdates = 0, mangaUpdates = 5))
        assertNull(extensionsBadgeFor(BrowsePage.ALL_EXTENSIONS, animeUpdates = 0, mangaUpdates = 0))
    }

    @Test
    fun `extensions badge is hidden at zero updates`() {
        assertNull(extensionsBadgeFor(BrowsePage.ANIME_EXTENSIONS, animeUpdates = 0, mangaUpdates = 5))
        assertNull(extensionsBadgeFor(BrowsePage.MANGA_EXTENSIONS, animeUpdates = 3, mangaUpdates = 0))
    }
}
