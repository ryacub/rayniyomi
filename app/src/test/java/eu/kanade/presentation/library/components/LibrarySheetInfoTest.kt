package eu.kanade.presentation.library.components

import eu.kanade.presentation.components.LayoutPicture
import eu.kanade.presentation.entries.components.ShownCount
import eu.kanade.presentation.library.components.LibrarySortKind.AIRING
import eu.kanade.presentation.library.components.LibrarySortKind.COUNT
import eu.kanade.presentation.library.components.LibrarySortKind.DATE
import eu.kanade.presentation.library.components.LibrarySortKind.NAME
import eu.kanade.presentation.library.components.LibrarySortKind.SCORE
import eu.kanade.presentation.library.components.LibrarySortKind.SHUFFLE
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotEquals
import org.junit.jupiter.api.Test
import tachiyomi.core.common.preference.InMemoryPreferenceStore
import tachiyomi.domain.library.model.LibraryDisplayMode
import tachiyomi.domain.library.model.shownDisplayMode
import tachiyomi.domain.library.service.LibraryPreferences
import tachiyomi.i18n.MR
import tachiyomi.i18n.aniyomi.AYMR

class LibrarySheetInfoTest {

    @Test
    fun `order words match each kind in both directions`() {
        val expected = mapOf(
            DATE to (AYMR.strings.entry_sheet_oldest_first to AYMR.strings.entry_sheet_newest_first),
            COUNT to (AYMR.strings.entry_sheet_fewest_first to AYMR.strings.entry_sheet_most_first),
            SCORE to (AYMR.strings.library_sheet_lowest_first to AYMR.strings.library_sheet_highest_first),
            AIRING to (MR.strings.action_asc to MR.strings.action_desc),
            NAME to (AYMR.strings.entry_sheet_a_to_z to AYMR.strings.entry_sheet_z_to_a),
            SHUFFLE to (AYMR.strings.library_sheet_shuffle_again to AYMR.strings.library_sheet_shuffle_again),
        )

        assertEquals(LibrarySortKind.entries.toSet(), expected.keys)
        expected.forEach { (kind, texts) ->
            assertEquals(texts.first, librarySortOrderText(kind, descending = false), "$kind ascending")
            assertEquals(texts.second, librarySortOrderText(kind, descending = true), "$kind descending")
        }
    }

    @Test
    fun `a tap on the chosen sort reverses and another keeps the direction`() {
        assertEquals(true, nextSortDescending(chosen = true, shuffle = false, descending = false))
        assertEquals(false, nextSortDescending(chosen = true, shuffle = false, descending = true))
        assertEquals(false, nextSortDescending(chosen = false, shuffle = false, descending = false))
        assertEquals(true, nextSortDescending(chosen = false, shuffle = false, descending = true))
        listOf(false, true).forEach { chosen ->
            listOf(false, true).forEach { descending ->
                assertEquals(false, nextSortDescending(chosen, shuffle = true, descending = descending))
            }
        }
    }

    @Test
    fun `the total is never below the shown count`() {
        assertEquals(ShownCount(9, 9), shownCount(9, null))
        assertEquals(ShownCount(9, 48), shownCount(9, 48))
        assertEquals(ShownCount(0, 48), shownCount(0, 48))
        assertEquals(ShownCount(9, 9), shownCount(9, 0))
    }

    @Test
    fun `scores without a value are left out`() {
        val means = mapOf(1L to null, 2L to Double.NaN, 3L to 0.0, 4L to 7.5)

        assertEquals(mapOf(4L to 7.5), shownTrackerScores(means))
    }

    @Test
    fun `the size form follows the layout and the size`() {
        assertEquals(LibrarySizeForm.AUTOMATIC, librarySizeForm(LibraryDisplayMode.CardGrid, 0))
        assertEquals(LibrarySizeForm.AUTOMATIC, librarySizeForm(LibraryDisplayMode.List, 0))
        assertEquals(LibrarySizeForm.PER_ROW, librarySizeForm(LibraryDisplayMode.CardGrid, 4))
        assertEquals(LibrarySizeForm.LIST_SIZE, librarySizeForm(LibraryDisplayMode.List, 4))
    }

    @Test
    fun `the tiles map to the five layouts in order`() {
        assertEquals(
            listOf(
                LibraryDisplayMode.CompactGrid to LayoutPicture.COMPACT,
                LibraryDisplayMode.ComfortableGrid to LayoutPicture.COMFORTABLE,
                LibraryDisplayMode.CoverOnlyGrid to LayoutPicture.COVER_ONLY,
                LibraryDisplayMode.List to LayoutPicture.LIST,
                LibraryDisplayMode.CardGrid to LayoutPicture.CARD,
            ),
            libraryLayouts.map { it.mode to it.picture },
        )
    }

    @Test
    fun `the display defaults equal the preference defaults`() {
        val preferences = LibraryPreferences(InMemoryPreferenceStore(emptySequence()))
        val values = LibraryDisplayValues(
            layout = shownDisplayMode(preferences.displayMode(), newUi = true),
            listSize = preferences.libraryListSize().get(),
            portraitColumns = preferences.mangaPortraitColumns().get(),
            landscapeColumns = preferences.mangaLandscapeColumns().get(),
            downloaded = preferences.downloadBadge().get(),
            unviewed = preferences.unreadBadge().get(),
            local = preferences.localBadge().get(),
            language = preferences.languageBadge().get(),
            continueButton = preferences.showContinueViewingButton().get(),
            categoryChips = preferences.categoryTabs().get(),
            itemCounts = preferences.categoryNumberOfItems().get(),
        )

        assertEquals(LibraryDisplayValues(), values)
        assertEquals(preferences.animePortraitColumns().get(), values.portraitColumns)
        assertEquals(preferences.animeLandscapeColumns().get(), values.landscapeColumns)
        assertNotEquals(LibraryDisplayValues(), values.copy(layout = LibraryDisplayMode.CompactGrid))
    }
}
