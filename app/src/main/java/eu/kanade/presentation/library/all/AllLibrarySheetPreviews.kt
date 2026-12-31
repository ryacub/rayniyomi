package eu.kanade.presentation.library.all

import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.PreviewLightDark
import eu.kanade.domain.ui.UiPreferences
import eu.kanade.presentation.entries.components.ShownCount
import eu.kanade.presentation.library.components.LibraryDisplayPage
import eu.kanade.presentation.library.components.LibraryFilterKind
import eu.kanade.presentation.library.components.LibraryFilterPage
import eu.kanade.presentation.library.components.LibrarySheetPreviewFrame
import eu.kanade.presentation.library.components.LibrarySortPage
import eu.kanade.presentation.library.components.libraryFilterItem
import eu.kanade.presentation.library.components.libraryTrackerItem
import eu.kanade.tachiyomi.ui.library.all.AllLibrarySortType
import eu.kanade.tachiyomi.ui.library.all.AllSettingsPage
import kotlinx.collections.immutable.persistentListOf
import tachiyomi.core.common.preference.InMemoryPreferenceStore
import tachiyomi.core.common.preference.TriState
import tachiyomi.domain.library.model.LibraryDisplayMode
import tachiyomi.domain.library.service.LibraryPreferences
import tachiyomi.i18n.aniyomi.AYMR
import tachiyomi.presentation.core.i18n.stringResource

@PreviewLightDark
@Composable
private fun AllLibraryFilterSheetPreview() {
    val mixed = libraryTrackerItem("AniList", TriState.DISABLED) {}
        .copy(
            mixedLine = stringResource(AYMR.strings.library_sheet_tracker_mismatch, "AniList"),
            reservedMixedLine = stringResource(AYMR.strings.library_sheet_tracker_mismatch, "AniList"),
        )
    LibrarySheetPreviewFrame(page = AllSettingsPage.FILTER.index, fontScale = 1f) {
        LibraryFilterPage(
            count = ShownCount(shown = 12, total = 48),
            searchActive = false,
            filters = listOf(
                libraryFilterItem(LibraryFilterKind.UNVIEWED, TriState.ENABLED_IS) {},
                libraryFilterItem(LibraryFilterKind.DOWNLOADED, TriState.DISABLED) {},
                libraryFilterItem(LibraryFilterKind.STARTED, TriState.DISABLED) {},
                libraryFilterItem(LibraryFilterKind.COMPLETED, TriState.DISABLED) {},
                libraryFilterItem(LibraryFilterKind.BOOKMARKED, TriState.DISABLED) {},
                libraryFilterItem(LibraryFilterKind.SCHEDULE, TriState.DISABLED) {},
            ),
            trackers = listOf(mixed, libraryTrackerItem("MyAnimeList", TriState.ENABLED_IS) {}),
            onReset = {},
        )
    }
}

@PreviewLightDark
@Composable
private fun AllLibrarySortSheetPreview() {
    LibrarySheetPreviewFrame(page = AllSettingsPage.SORT.index, fontScale = 1f) {
        LibrarySortPage(
            firstTitle = "Frieren: Beyond Journey's End",
            choices = allLibrarySortChoices(hasTracker = true),
            selected = AllLibrarySortType.ALPHABETICAL,
            descending = false,
            resetEnabled = false,
            onReset = {},
            onSelect = {},
        )
    }
}

@PreviewLightDark
@Composable
private fun AllLibraryDisplaySheetPreview() {
    val store = InMemoryPreferenceStore()
    val libraryPreferences = LibraryPreferences(store)
    val uiPreferences = UiPreferences(store)
    LibrarySheetPreviewFrame(page = AllSettingsPage.DISPLAY.index, fontScale = 1f) {
        LibraryDisplayPage(
            libraryPreferences = libraryPreferences,
            displayMode = LibraryDisplayMode.CardGrid,
            portraitColumns = uiPreferences.allPortraitColumns(),
            landscapeColumns = uiPreferences.allLandscapeColumns(),
            unviewedName = stringResource(AYMR.strings.all_filter_unviewed),
            covers = persistentListOf("all-preview-cover", "all-preview-cover", "all-preview-cover"),
            onSelectDisplayMode = {},
            onReset = {},
        )
    }
}
