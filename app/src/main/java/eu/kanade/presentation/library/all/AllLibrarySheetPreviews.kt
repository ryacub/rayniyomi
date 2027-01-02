package eu.kanade.presentation.library.all

import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.PreviewLightDark
import eu.kanade.domain.ui.UiPreferences
import eu.kanade.presentation.entries.components.ShownCount
import eu.kanade.presentation.library.components.LibraryDisplayPage
import eu.kanade.presentation.library.components.LibraryFilterItem
import eu.kanade.presentation.library.components.LibraryFilterKind
import eu.kanade.presentation.library.components.LibraryFilterPage
import eu.kanade.presentation.library.components.LibrarySheetPreviewFrame
import eu.kanade.presentation.library.components.LibrarySortPage
import eu.kanade.presentation.library.components.libraryFilterItem
import eu.kanade.presentation.library.components.libraryTrackerItem
import eu.kanade.presentation.library.components.lockedByDownloadedOnly
import eu.kanade.tachiyomi.ui.library.all.AllLibrarySortType
import eu.kanade.tachiyomi.ui.library.all.AllSettingsPage
import kotlinx.collections.immutable.persistentListOf
import tachiyomi.core.common.preference.InMemoryPreferenceStore
import tachiyomi.core.common.preference.TriState
import tachiyomi.domain.library.model.LibraryDisplayMode
import tachiyomi.domain.library.service.LibraryPreferences
import tachiyomi.i18n.aniyomi.AYMR
import tachiyomi.presentation.core.i18n.stringResource

@Composable
private fun allFilterItems(
    unviewed: TriState = TriState.DISABLED,
    downloaded: TriState = TriState.DISABLED,
    downloadedOnly: Boolean = false,
): List<LibraryFilterItem> {
    val downloadedItem = libraryFilterItem(LibraryFilterKind.DOWNLOADED, downloaded) {}
    return listOf(
        libraryFilterItem(LibraryFilterKind.UNVIEWED, unviewed) {},
        if (downloadedOnly) downloadedItem.lockedByDownloadedOnly() else downloadedItem,
        libraryFilterItem(LibraryFilterKind.STARTED, TriState.DISABLED) {},
        libraryFilterItem(LibraryFilterKind.COMPLETED, TriState.DISABLED) {},
        libraryFilterItem(LibraryFilterKind.BOOKMARKED, TriState.DISABLED) {},
        libraryFilterItem(LibraryFilterKind.SCHEDULE, TriState.DISABLED) {},
    )
}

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
            filters = allFilterItems(unviewed = TriState.ENABLED_IS),
            trackers = listOf(mixed),
            onReset = {},
        )
    }
}

@PreviewLightDark
@Composable
private fun AllLibraryFilterLockedAndOppositeAt130Preview() {
    LibrarySheetPreviewFrame(page = AllSettingsPage.FILTER.index, fontScale = 1.3f) {
        LibraryFilterPage(
            count = ShownCount(shown = 3, total = 40),
            searchActive = false,
            filters = allFilterItems(
                unviewed = TriState.ENABLED_NOT,
                downloaded = TriState.ENABLED_IS,
                downloadedOnly = true,
            ),
            trackers = emptyList(),
            onReset = {},
        )
    }
}

@PreviewLightDark
@Composable
private fun AllLibraryFilterNoResultsWithTwoTrackersAt200Preview() {
    val first = libraryTrackerItem("A very long tracker name for a small screen", TriState.DISABLED) {}
        .copy(
            mixedLine = stringResource(
                AYMR.strings.library_sheet_tracker_mismatch,
                "A very long tracker name for a small screen",
            ),
            reservedMixedLine = stringResource(
                AYMR.strings.library_sheet_tracker_mismatch,
                "A very long tracker name for a small screen",
            ),
        )
    LibrarySheetPreviewFrame(page = AllSettingsPage.FILTER.index, fontScale = 2f) {
        LibraryFilterPage(
            count = ShownCount(shown = 0, total = 48),
            searchActive = true,
            filters = allFilterItems(unviewed = TriState.ENABLED_IS),
            trackers = listOf(first, libraryTrackerItem("AniList", TriState.ENABLED_NOT) {}),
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
private fun AllLibraryEmptySortAt200Preview() {
    LibrarySheetPreviewFrame(page = AllSettingsPage.SORT.index, fontScale = 2f) {
        LibrarySortPage(
            firstTitle = null,
            choices = allLibrarySortChoices(hasTracker = false),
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
private fun AllLibraryLongTitleSortAt130Preview() {
    LibrarySheetPreviewFrame(page = AllSettingsPage.SORT.index, fontScale = 1.3f) {
        LibrarySortPage(
            firstTitle = "A very long anime and manga title that should stay on one line ".repeat(3).take(120),
            choices = allLibrarySortChoices(hasTracker = true),
            selected = AllLibrarySortType.RANDOM,
            descending = false,
            resetEnabled = true,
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

@PreviewLightDark
@Composable
private fun AllLibraryEmptyDisplayAt200Preview() {
    val store = InMemoryPreferenceStore()
    val libraryPreferences = LibraryPreferences(store)
    val uiPreferences = UiPreferences(store)
    LibrarySheetPreviewFrame(page = AllSettingsPage.DISPLAY.index, fontScale = 2f) {
        LibraryDisplayPage(
            libraryPreferences = libraryPreferences,
            displayMode = LibraryDisplayMode.CardGrid,
            portraitColumns = uiPreferences.allPortraitColumns(),
            landscapeColumns = uiPreferences.allLandscapeColumns(),
            unviewedName = stringResource(AYMR.strings.all_filter_unviewed),
            covers = emptyList(),
            onSelectDisplayMode = {},
            onReset = {},
        )
    }
}
