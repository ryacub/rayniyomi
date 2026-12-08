package eu.kanade.tachiyomi.ui.library

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class LibraryMediaTest {

    @Test
    fun `Novels falls back to All when the plugin is not ready`() {
        assertEquals(LibraryMedia.ALL, shownLibraryMedia(LibraryMedia.NOVELS, novelsReady = false))
    }

    @Test
    fun `Novels stays when the plugin is ready`() {
        assertEquals(LibraryMedia.NOVELS, shownLibraryMedia(LibraryMedia.NOVELS, novelsReady = true))
    }

    @Test
    fun `other chips ignore the plugin state`() {
        listOf(LibraryMedia.ALL, LibraryMedia.ANIME, LibraryMedia.MANGA).forEach {
            assertEquals(it, shownLibraryMedia(it, novelsReady = false))
            assertEquals(it, shownLibraryMedia(it, novelsReady = true))
        }
    }
}
