package eu.kanade.domain.ui

import eu.kanade.tachiyomi.ui.library.all.AllLibrarySort
import eu.kanade.tachiyomi.ui.library.all.AllLibrarySortType
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import tachiyomi.core.common.preference.InMemoryPreferenceStore
import tachiyomi.core.common.preference.Preference
import tachiyomi.core.common.preference.TriState
import tachiyomi.domain.library.service.LibraryPreferences

class AllLibraryPreferencesTest {

    private val ui = UiPreferences(InMemoryPreferenceStore())
    private val library = LibraryPreferences(InMemoryPreferenceStore())

    @Test
    fun `All filters default to disabled`() {
        listOf(
            ui.allFilterDownloaded(),
            ui.allFilterUnviewed(),
            ui.allFilterStarted(),
            ui.allFilterBookmarked(),
            ui.allFilterCompleted(),
            ui.allFilterIntervalCustom(),
            ui.allFilterTrackedAnime(3),
            ui.allFilterTrackedManga(3),
        ).forEach { assertEquals(TriState.DISABLED, it.defaultValue()) }
    }

    @Test
    fun `All preferences use keys that no anime or manga preference uses`() {
        val allKeys = listOf(
            ui.allFilterDownloaded().key(),
            ui.allFilterUnviewed().key(),
            ui.allFilterStarted().key(),
            ui.allFilterBookmarked().key(),
            ui.allFilterCompleted().key(),
            ui.allFilterIntervalCustom().key(),
            ui.allFilterTrackedAnime(3).key(),
            ui.allFilterTrackedManga(3).key(),
            ui.allSorting().key(),
            ui.allPortraitColumns().key(),
            ui.allLandscapeColumns().key(),
            ui.lastUsedAllCategory().key(),
        )
        val legacyKeys = listOf(
            library.filterDownloadedAnime().key(),
            library.filterDownloadedManga().key(),
            library.filterUnseen().key(),
            library.filterUnread().key(),
            library.filterStartedAnime().key(),
            library.filterStartedManga().key(),
            library.filterBookmarkedAnime().key(),
            library.filterBookmarkedManga().key(),
            library.filterCompletedAnime().key(),
            library.filterCompletedManga().key(),
            library.filterIntervalCustom().key(),
            library.filterTrackedAnime(3).key(),
            library.filterTrackedManga(3).key(),
            library.animeSortingMode().key(),
            library.mangaSortingMode().key(),
            library.animePortraitColumns().key(),
            library.mangaPortraitColumns().key(),
            library.animeLandscapeColumns().key(),
            library.mangaLandscapeColumns().key(),
            library.lastUsedAnimeCategory().key(),
            library.lastUsedMangaCategory().key(),
        )

        assertEquals(allKeys.size, allKeys.toSet().size)
        assertTrue(allKeys.none { it in legacyKeys })
    }

    @Test
    fun `All tracker filters keep anime and manga apart`() {
        assertFalse(ui.allFilterTrackedAnime(3).key() == ui.allFilterTrackedManga(3).key())
        assertFalse(ui.allFilterTrackedAnime(3).key() == ui.allFilterTrackedAnime(4).key())
    }

    @Test
    fun `All columns default to auto and sort defaults to alphabetical`() {
        assertEquals(0, ui.allPortraitColumns().defaultValue())
        assertEquals(0, ui.allLandscapeColumns().defaultValue())
        assertEquals(AllLibrarySort(AllLibrarySortType.ALPHABETICAL, true), ui.allSorting().defaultValue())
    }

    @Test
    fun `the last used All category is an app state string`() {
        val preference = ui.lastUsedAllCategory()

        assertEquals(Preference.appStateKey("last_used_all_category"), preference.key())
        assertEquals("", preference.defaultValue())
    }
}
