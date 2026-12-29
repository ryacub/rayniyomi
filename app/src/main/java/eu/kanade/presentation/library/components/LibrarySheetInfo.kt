package eu.kanade.presentation.library.components

import androidx.compose.runtime.Immutable
import dev.icerock.moko.resources.StringResource
import eu.kanade.presentation.components.LayoutPicture
import eu.kanade.presentation.entries.components.ShownCount
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import tachiyomi.domain.library.model.LibraryDisplayMode
import tachiyomi.domain.library.service.LibraryPreferences
import tachiyomi.i18n.MR
import tachiyomi.i18n.aniyomi.AYMR

internal const val STRIP_SIZE = 5
internal const val TILE_COVERS = 3

/** What the library settings sheet shows of the library itself. */
@Immutable
data class LibrarySheetInfo(
    val count: ShownCount = ShownCount(0, 0),
    val strip: ImmutableList<LibraryStripItem> = persistentListOf(),
    val covers: ImmutableList<Any> = persistentListOf(),
    val searchActive: Boolean = false,
)

@Immutable
data class LibraryStripItem(val id: Long, val cover: Any, val title: String, val reason: SortReason)

/** Why a title stands at its place in the sorted library. */
@Immutable
sealed interface SortReason {
    data class Date(val epochMillis: Long) : SortReason
    data class Unread(val count: Long) : SortReason
    data class Unseen(val count: Long) : SortReason
    data class Chapters(val count: Long) : SortReason
    data class Episodes(val count: Long) : SortReason
    data class Score(val value: Double) : SortReason
    data object None : SortReason
}

internal enum class LibrarySortKind { DATE, COUNT, SCORE, AIRING, NAME, SHUFFLE }

internal enum class LibrarySizeForm { AUTOMATIC, PER_ROW, LIST_SIZE }

internal data class LibraryLayout(val mode: LibraryDisplayMode, val name: StringResource, val picture: LayoutPicture)

/** What the Display options sheet shows. The defaults are those of [LibraryPreferences] with the new interface on. */
internal data class LibraryDisplayValues(
    val layout: LibraryDisplayMode = LibraryDisplayMode.CardGrid,
    val listSize: Int = 0,
    val portraitColumns: Int = 0,
    val landscapeColumns: Int = 0,
    val downloaded: Boolean = false,
    val unviewed: Boolean = true,
    val local: Boolean = true,
    val language: Boolean = false,
    val continueButton: Boolean = false,
    val categoryChips: Boolean = true,
    val itemCounts: Boolean = false,
)

internal val libraryLayouts: List<LibraryLayout> = listOf(
    LibraryLayout(LibraryDisplayMode.CompactGrid, AYMR.strings.entry_sheet_layout_compact, LayoutPicture.COMPACT),
    LibraryLayout(
        LibraryDisplayMode.ComfortableGrid,
        AYMR.strings.entry_sheet_layout_comfortable,
        LayoutPicture.COMFORTABLE,
    ),
    LibraryLayout(
        LibraryDisplayMode.CoverOnlyGrid,
        AYMR.strings.entry_sheet_layout_cover_only,
        LayoutPicture.COVER_ONLY,
    ),
    LibraryLayout(LibraryDisplayMode.List, MR.strings.action_display_list, LayoutPicture.LIST),
    LibraryLayout(LibraryDisplayMode.CardGrid, AYMR.strings.library_sheet_layout_card, LayoutPicture.CARD),
)

internal fun librarySortOrderText(kind: LibrarySortKind, descending: Boolean): StringResource = when (kind) {
    LibrarySortKind.DATE -> if (descending) {
        AYMR.strings.entry_sheet_newest_first
    } else {
        AYMR.strings.entry_sheet_oldest_first
    }
    LibrarySortKind.COUNT -> if (descending) {
        AYMR.strings.entry_sheet_most_first
    } else {
        AYMR.strings.entry_sheet_fewest_first
    }
    LibrarySortKind.SCORE -> if (descending) {
        AYMR.strings.library_sheet_highest_first
    } else {
        AYMR.strings.library_sheet_lowest_first
    }
    LibrarySortKind.AIRING -> if (descending) MR.strings.action_desc else MR.strings.action_asc
    LibrarySortKind.NAME -> if (descending) AYMR.strings.entry_sheet_z_to_a else AYMR.strings.entry_sheet_a_to_z
    LibrarySortKind.SHUFFLE -> AYMR.strings.library_sheet_shuffle_again
}

/** The direction that a tap on a sort writes. */
internal fun nextSortDescending(chosen: Boolean, shuffle: Boolean, descending: Boolean): Boolean = when {
    shuffle -> false
    chosen -> !descending
    else -> descending
}

internal fun librarySizeForm(mode: LibraryDisplayMode, size: Int): LibrarySizeForm = when {
    size == 0 -> LibrarySizeForm.AUTOMATIC
    mode == LibraryDisplayMode.List -> LibrarySizeForm.LIST_SIZE
    else -> LibrarySizeForm.PER_ROW
}

/** The scores that a title can show. A mean of 0 means that the title has no score. */
internal fun shownTrackerScores(means: Map<Long, Double?>): Map<Long, Double> = buildMap {
    means.forEach { (id, mean) -> if (mean != null && !mean.isNaN() && mean > 0.0) put(id, mean) }
}

internal fun shownCount(shown: Int, total: Int?): ShownCount = ShownCount(shown, maxOf(shown, total ?: 0))
