package eu.kanade.tachiyomi.ui.library.all

import eu.kanade.tachiyomi.data.library.LibraryUpdateProgress
import eu.kanade.tachiyomi.ui.library.LibraryMedia
import eu.kanade.tachiyomi.ui.library.libraryFilterCount
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import tachiyomi.core.common.preference.TriState
import kotlin.random.Random

class AllLibraryRulesTest {

    @Test
    fun categoryLineFollowsTheVisibleSelectorAndCategoryCount() {
        assertNull(categoryNameLine(true, 2, "Action", 7, true))
        assertEquals("Action · 7", categoryNameLine(false, 2, "Action", 7, true))
        assertEquals("Action", categoryNameLine(false, 2, "Action", 7, false))
        assertNull(categoryNameLine(false, 1, "Action", 7, true))
    }

    @Test
    fun filterCountCombinesEffectiveDownloadOtherAndTrackerFilters() {
        assertEquals(0, libraryFilterCount(false, TriState.DISABLED, emptyList(), emptyList()))
        assertEquals(1, libraryFilterCount(false, TriState.DISABLED, listOf(TriState.ENABLED_IS), emptyList()))
        assertEquals(
            2,
            libraryFilterCount(false, TriState.DISABLED, listOf(TriState.ENABLED_IS), listOf(TriState.ENABLED_NOT)),
        )
        assertEquals(1, libraryFilterCount(true, TriState.DISABLED, emptyList(), emptyList()))
        assertEquals(1, libraryFilterCount(true, TriState.ENABLED_IS, emptyList(), emptyList()))
    }

    @Test
    fun combinedTrackerFilterValuesCountEachTrackerOnce() {
        assertEquals(
            listOf(TriState.ENABLED_IS),
            combinedTrackerFilterValues(
                anime = mapOf(1L to TriState.ENABLED_IS),
                manga = mapOf(1L to TriState.ENABLED_NOT),
            ),
        )
        assertEquals(
            listOf(TriState.ENABLED_IS, TriState.ENABLED_IS),
            combinedTrackerFilterValues(
                anime = mapOf(1L to TriState.ENABLED_IS),
                manga = mapOf(2L to TriState.ENABLED_NOT),
            ),
        )
        assertEquals(
            listOf(TriState.DISABLED),
            combinedTrackerFilterValues(
                anime = mapOf(1L to TriState.DISABLED),
                manga = emptyMap(),
            ),
        )
    }

    @Test
    fun `progress sums both jobs`() {
        val anime = LibraryUpdateProgress(listOf("a1"), completed = 2, total = 5)
        val manga = LibraryUpdateProgress(listOf("m1", "m2"), completed = 3, total = 7)

        assertEquals(
            LibraryUpdateProgress(listOf("a1", "m1", "m2"), completed = 5, total = 12),
            sumProgress(anime, manga),
        )
    }

    @Test
    fun `progress is the running job when only one runs`() {
        val anime = LibraryUpdateProgress(listOf("a1"), completed = 2, total = 5)

        assertEquals(anime, sumProgress(anime, null))
        assertEquals(anime, sumProgress(null, anime))
        assertNull(sumProgress(null, null))
    }

    @Test
    fun `library snackbar says updating when one job starts`() {
        assertEquals(UpdateSnackbar.UPDATING_LIBRARY, updateSnackbar(true, false, isCategory = false))
        assertEquals(UpdateSnackbar.UPDATING_LIBRARY, updateSnackbar(false, true, isCategory = false))
        assertEquals(UpdateSnackbar.UPDATING_LIBRARY, updateSnackbar(true, true, isCategory = false))
    }

    @Test
    fun `library snackbar says already running only when both were asked and none started`() {
        assertEquals(UpdateSnackbar.ALREADY_RUNNING, updateSnackbar(false, false, isCategory = false))
    }

    @Test
    fun `category snackbar follows the jobs that were asked`() {
        assertEquals(UpdateSnackbar.UPDATING_CATEGORY, updateSnackbar(true, null, isCategory = true))
        assertEquals(UpdateSnackbar.UPDATING_CATEGORY, updateSnackbar(null, true, isCategory = true))
        assertEquals(UpdateSnackbar.UPDATING_CATEGORY, updateSnackbar(false, true, isCategory = true))
        assertEquals(UpdateSnackbar.ALREADY_RUNNING, updateSnackbar(false, null, isCategory = true))
        assertEquals(UpdateSnackbar.ALREADY_RUNNING, updateSnackbar(false, false, isCategory = true))
    }

    @Test
    fun `no category starts both jobs on the whole library`() {
        assertEquals(UpdateTargets(UpdateTarget(null), UpdateTarget(null)), updateTargets(null))
    }

    @Test
    fun `a shared category starts both jobs with their own ids`() {
        val category = AllCategory("Action", "Action", animeCategoryId = 1, mangaCategoryId = 5)

        assertEquals(UpdateTargets(UpdateTarget(1), UpdateTarget(5)), updateTargets(category))
    }

    @Test
    fun `a one media category starts one job`() {
        val animeOnly = AllCategory("A", "A", animeCategoryId = 2, mangaCategoryId = null)
        val mangaOnly = AllCategory("M", "M", animeCategoryId = null, mangaCategoryId = 6)

        assertEquals(UpdateTargets(UpdateTarget(2), null), updateTargets(animeOnly))
        assertEquals(UpdateTargets(null, UpdateTarget(6)), updateTargets(mangaOnly))
    }

    @Test
    fun `selection kind names the media in the selection`() {
        assertEquals(SelectionKind.ANIME_ONLY, selectionKind(listOf(animeItem(1), animeItem(2))))
        assertEquals(SelectionKind.MANGA_ONLY, selectionKind(listOf(mangaItem(1))))
        assertEquals(SelectionKind.MIXED, selectionKind(listOf(animeItem(1), mangaItem(1))))
        assertEquals(SelectionKind.MIXED, selectionKind(emptyList()))
    }

    @Test
    fun `set categories shows only for a one media selection`() {
        assertTrue(SelectionKind.ANIME_ONLY.canSetCategories)
        assertTrue(SelectionKind.MANGA_ONLY.canSetCategories)
        assertFalse(SelectionKind.MIXED.canSetCategories)
    }

    @Test
    fun `random entry picks from both media`() {
        val items = listOf(animeItem(1), mangaItem(1))

        val picked = (0..50).mapNotNull { randomEntry(items, Random(it)) }

        assertTrue(picked.all { it in items })
        assertEquals(setOf(LibraryMedia.ANIME, LibraryMedia.MANGA), picked.map { it.media }.toSet())
    }

    @Test
    fun `random entry of nothing is null`() {
        assertNull(randomEntry(emptyList(), Random(1)))
    }
}
