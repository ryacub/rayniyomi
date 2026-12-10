package eu.kanade.domain.ui

import eu.kanade.tachiyomi.ui.library.LibraryMedia
import eu.kanade.tachiyomi.ui.updates.InMemoryPreferenceStore
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class AllTrackedFilterPreferenceTest {

    private val preferences = UiPreferences(InMemoryPreferenceStore())

    @Test
    fun `anime picks the anime tracker preference`() {
        assertEquals(
            preferences.allFilterTrackedAnime(7).key(),
            preferences.allTrackedFilter(LibraryMedia.ANIME, 7).key(),
        )
    }

    @Test
    fun `manga picks the manga tracker preference`() {
        assertEquals(
            preferences.allFilterTrackedManga(7).key(),
            preferences.allTrackedFilter(LibraryMedia.MANGA, 7).key(),
        )
    }
}
