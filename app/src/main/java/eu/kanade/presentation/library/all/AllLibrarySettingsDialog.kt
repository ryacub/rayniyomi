package eu.kanade.presentation.library.all

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.outlined.FileDownload
import androidx.compose.material.icons.outlined.NewReleases
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Shuffle
import androidx.compose.material.icons.outlined.SortByAlpha
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material.icons.outlined.Update
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import eu.kanade.domain.ui.UiPreferences
import eu.kanade.presentation.components.SettingsSheet
import eu.kanade.presentation.components.SortChoice
import eu.kanade.presentation.entries.components.EntrySheetPageColumn
import eu.kanade.presentation.library.components.LibraryDisplayPage
import eu.kanade.presentation.library.components.LibraryFilterItem
import eu.kanade.presentation.library.components.LibraryFilterKind
import eu.kanade.presentation.library.components.LibraryFilterPage
import eu.kanade.presentation.library.components.LibrarySheetInfo
import eu.kanade.presentation.library.components.LibrarySortKind
import eu.kanade.presentation.library.components.LibrarySortPage
import eu.kanade.presentation.library.components.libraryFilterItem
import eu.kanade.presentation.library.components.librarySheetTitle
import eu.kanade.presentation.library.components.librarySortChoice
import eu.kanade.presentation.library.components.libraryTrackerItem
import eu.kanade.presentation.library.components.lockedByDownloadedOnly
import eu.kanade.presentation.library.components.nextSortDescending
import eu.kanade.tachiyomi.data.track.AnimeTracker
import eu.kanade.tachiyomi.data.track.MangaTracker
import eu.kanade.tachiyomi.ui.library.all.AllLibrarySettingsScreenModel
import eu.kanade.tachiyomi.ui.library.all.AllLibrarySort
import eu.kanade.tachiyomi.ui.library.all.AllLibrarySortType
import eu.kanade.tachiyomi.ui.library.all.AllSettingsPage
import tachiyomi.core.common.preference.Preference
import tachiyomi.core.common.preference.TriState
import tachiyomi.domain.library.model.LibraryDisplayMode
import tachiyomi.domain.library.service.LibraryPreferences
import tachiyomi.i18n.MR
import tachiyomi.i18n.aniyomi.AYMR
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.util.collectAsStateWithLifecycle

@Composable
fun AllLibrarySettingsDialog(
    page: AllSettingsPage,
    onDismissRequest: () -> Unit,
    screenModel: AllLibrarySettingsScreenModel,
    sheetInfo: LibrarySheetInfo = LibrarySheetInfo(),
) {
    val title = stringResource(librarySheetTitle(page.index))
    SettingsSheet(onDismissRequest = onDismissRequest, title = title) {
        EntrySheetPageColumn {
            when (page) {
                AllSettingsPage.FILTER -> FilterPage(screenModel, sheetInfo)
                AllSettingsPage.SORT -> SortPage(screenModel, sheetInfo.firstTitle)
                AllSettingsPage.DISPLAY -> DisplayPage(screenModel, sheetInfo.covers)
            }
        }
    }
}

@Composable
private fun FilterPage(screenModel: AllLibrarySettingsScreenModel, sheetInfo: LibrarySheetInfo) {
    val ui = screenModel.uiPreferences
    val downloadedOnly by screenModel.preferences.downloadedOnly().collectAsStateWithLifecycle()
    val downloaded = filterItem(LibraryFilterKind.DOWNLOADED, screenModel, UiPreferences::allFilterDownloaded)
    val filters = listOf(
        filterItem(LibraryFilterKind.UNVIEWED, screenModel, UiPreferences::allFilterUnviewed),
        if (downloadedOnly) downloaded.lockedByDownloadedOnly() else downloaded,
        filterItem(LibraryFilterKind.STARTED, screenModel, UiPreferences::allFilterStarted),
        filterItem(LibraryFilterKind.COMPLETED, screenModel, UiPreferences::allFilterCompleted),
        filterItem(LibraryFilterKind.BOOKMARKED, screenModel, UiPreferences::allFilterBookmarked),
        filterItem(LibraryFilterKind.SCHEDULE, screenModel, UiPreferences::allFilterIntervalCustom),
    )
    val trackers by screenModel.trackersFlow.collectAsStateWithLifecycle()
    val trackerItems = trackers.map { tracker ->
        key(tracker.id) {
            val id = tracker.id.toInt()
            val changes = remember(ui, id) { ui.allTrackedFilterPairChanges(id) }
            val pair by changes.collectAsStateWithLifecycle(
                initialValue = ui.allTrackedFilterPair(id),
            )
            val mixed = screenModel.isTrackerFilterMixed(pair.anime, pair.manga, tracker)
            val mixedLine = stringResource(AYMR.strings.library_sheet_tracker_mismatch, tracker.name)
            val reservedMixedLine = remember(tracker.id) { mixedLine.takeIf { mixed } }
            val state = if (tracker is AnimeTracker) pair.anime else pair.manga
            libraryTrackerItem(tracker.name, state) {
                screenModel.toggleTrackerFilter(tracker)
            }.copy(
                state = if (mixed) TriState.DISABLED else state,
                mixedLine = mixedLine.takeIf { mixed },
                reservedMixedLine = reservedMixedLine,
            )
        }
    }
    LibraryFilterPage(
        count = sheetInfo.count,
        searchActive = sheetInfo.searchActive,
        filters = filters,
        trackers = trackerItems,
        onReset = screenModel::resetFilters,
    )
}

@Composable
private fun filterItem(
    kind: LibraryFilterKind,
    screenModel: AllLibrarySettingsScreenModel,
    preferenceFor: (UiPreferences) -> Preference<TriState>,
): LibraryFilterItem {
    val preference = preferenceFor(screenModel.uiPreferences)
    val state by preference.collectAsStateWithLifecycle()
    return libraryFilterItem(kind, state) { screenModel.toggleFilter(preferenceFor) }
}

@Composable
private fun SortPage(screenModel: AllLibrarySettingsScreenModel, firstTitle: String?) {
    val sort by screenModel.uiPreferences.allSorting().collectAsStateWithLifecycle()
    val trackers by screenModel.trackersFlow.collectAsStateWithLifecycle()
    val choices = allLibrarySortChoices(trackers.isNotEmpty())
    LibrarySortPage(
        firstTitle = firstTitle,
        choices = choices,
        selected = sort.type,
        descending = !sort.isAscending,
        resetEnabled = sort != AllLibrarySort.default,
        onReset = { screenModel.setSort(AllLibrarySortType.ALPHABETICAL, true) },
        onSelect = { type ->
            val descending = nextSortDescending(
                chosen = type == sort.type,
                shuffle = type == AllLibrarySortType.RANDOM,
                descending = !sort.isAscending,
            )
            screenModel.setSort(type, ascending = !descending)
        },
    )
}

@Composable
internal fun allLibrarySortChoices(hasTracker: Boolean): List<SortChoice<AllLibrarySortType>> = listOfNotNull(
    librarySortChoice(
        AllLibrarySortType.LAST_VIEWED,
        LibrarySortKind.DATE,
        stringResource(AllLibrarySortType.LAST_VIEWED.shortLabelRes),
        Icons.Outlined.Schedule,
    ),
    librarySortChoice(
        AllLibrarySortType.UNVIEWED,
        LibrarySortKind.COUNT,
        stringResource(AllLibrarySortType.UNVIEWED.shortLabelRes),
        Icons.Outlined.Visibility,
    ),
    librarySortChoice(
        AllLibrarySortType.LATEST,
        LibrarySortKind.DATE,
        stringResource(AllLibrarySortType.LATEST.shortLabelRes),
        Icons.Outlined.NewReleases,
    ),
    librarySortChoice(
        AllLibrarySortType.FETCH_DATE,
        LibrarySortKind.DATE,
        stringResource(AllLibrarySortType.FETCH_DATE.shortLabelRes),
        Icons.Outlined.FileDownload,
    ),
    librarySortChoice(
        AllLibrarySortType.LAST_UPDATE,
        LibrarySortKind.DATE,
        stringResource(AllLibrarySortType.LAST_UPDATE.shortLabelRes),
        Icons.Outlined.Update,
    ),
    librarySortChoice(
        AllLibrarySortType.ALPHABETICAL,
        LibrarySortKind.NAME,
        stringResource(AYMR.strings.all_sort_sheet_alphabetical),
        Icons.Outlined.SortByAlpha,
    ),
    librarySortChoice(
        AllLibrarySortType.TOTAL,
        LibrarySortKind.COUNT,
        stringResource(AllLibrarySortType.TOTAL.shortLabelRes),
        Icons.Outlined.BarChart,
    ),
    librarySortChoice(
        AllLibrarySortType.DATE_ADDED,
        LibrarySortKind.DATE,
        stringResource(AllLibrarySortType.DATE_ADDED.shortLabelRes),
        Icons.Outlined.CalendarToday,
    ),
    if (hasTracker) {
        librarySortChoice(
            AllLibrarySortType.TRACKER,
            LibrarySortKind.SCORE,
            stringResource(AllLibrarySortType.TRACKER.shortLabelRes),
            Icons.Outlined.StarOutline,
        )
    } else {
        null
    },
    librarySortChoice(
        AllLibrarySortType.RANDOM,
        LibrarySortKind.SHUFFLE,
        stringResource(AllLibrarySortType.RANDOM.shortLabelRes),
        Icons.Outlined.Shuffle,
    ),
)

@Composable
private fun DisplayPage(screenModel: AllLibrarySettingsScreenModel, covers: List<Any>) {
    val displayMode by screenModel.displayMode.collectAsStateWithLifecycle()
    LibraryDisplayPage(
        libraryPreferences = screenModel.libraryPreferences,
        displayMode = displayMode,
        portraitColumns = screenModel.uiPreferences.allPortraitColumns(),
        landscapeColumns = screenModel.uiPreferences.allLandscapeColumns(),
        unviewedName = stringResource(AYMR.strings.all_filter_unviewed),
        covers = covers,
        onSelectDisplayMode = screenModel::setDisplayMode,
        onReset = screenModel::resetDisplay,
    )
}
