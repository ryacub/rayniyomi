package eu.kanade.presentation.library.all

import android.content.res.Configuration
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SecondaryTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import eu.kanade.domain.ui.UiPreferences
import eu.kanade.presentation.components.TabbedDialogPaddings
import eu.kanade.presentation.components.TabbedSettingsSheet
import eu.kanade.presentation.library.components.LibraryDisplayModeGrid
import eu.kanade.presentation.library.components.LibraryFilterRow
import eu.kanade.presentation.library.components.LibraryRandomSortOption
import eu.kanade.presentation.library.components.LibrarySettingsHint
import eu.kanade.presentation.library.components.LibrarySortOption
import eu.kanade.tachiyomi.ui.library.LibraryMedia
import eu.kanade.tachiyomi.ui.library.all.AllLibrarySettingsScreenModel
import eu.kanade.tachiyomi.ui.library.all.AllLibrarySortType
import eu.kanade.tachiyomi.ui.library.all.AllSettingsPage
import kotlinx.collections.immutable.persistentListOf
import tachiyomi.core.common.preference.TriState
import tachiyomi.core.common.preference.getAndSet
import tachiyomi.domain.library.model.LibraryDisplayMode
import tachiyomi.domain.library.model.newUiDisplayMode
import tachiyomi.i18n.MR
import tachiyomi.i18n.aniyomi.AYMR
import tachiyomi.presentation.core.components.CheckboxItem
import tachiyomi.presentation.core.components.HeadingItem
import tachiyomi.presentation.core.components.SliderItem
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.util.collectAsStateWithLifecycle

@Composable
fun AllLibrarySettingsDialog(
    page: AllSettingsPage,
    onDismissRequest: () -> Unit,
    screenModel: AllLibrarySettingsScreenModel,
) {
    val titles = persistentListOf(
        stringResource(MR.strings.action_filter),
        stringResource(MR.strings.action_sort),
        stringResource(MR.strings.action_display),
    )
    TabbedSettingsSheet(
        onDismissRequest = onDismissRequest,
        tabTitles = titles,
        pagerState = rememberPagerState(initialPage = page.index) { titles.size },
    ) { index ->
        Column(
            modifier = Modifier
                .padding(vertical = TabbedDialogPaddings.Vertical)
                .verticalScroll(rememberScrollState()),
        ) {
            when (index) {
                AllSettingsPage.FILTER.index -> FilterPage(screenModel)
                AllSettingsPage.SORT.index -> SortPage(screenModel)
                AllSettingsPage.DISPLAY.index -> DisplayPage(screenModel)
            }
        }
    }
}

@Composable
private fun ColumnScope.FilterPage(screenModel: AllLibrarySettingsScreenModel) {
    LibrarySettingsHint(
        text = stringResource(AYMR.strings.library_filter_hint),
        onReset = screenModel::resetFilters,
    )
    val ui = screenModel.uiPreferences
    val filterDownloaded by ui.allFilterDownloaded().collectAsStateWithLifecycle()
    val downloadedOnly by screenModel.preferences.downloadedOnly().collectAsStateWithLifecycle()
    LibraryFilterRow(
        newUi = true,
        label = stringResource(MR.strings.label_downloaded),
        state = if (downloadedOnly) TriState.ENABLED_IS else filterDownloaded,
        enabled = !downloadedOnly,
        onClick = { screenModel.toggleFilter(UiPreferences::allFilterDownloaded) },
    )
    val filterUnviewed by ui.allFilterUnviewed().collectAsStateWithLifecycle()
    LibraryFilterRow(
        newUi = true,
        label = stringResource(AYMR.strings.all_filter_unviewed),
        state = filterUnviewed,
        onClick = { screenModel.toggleFilter(UiPreferences::allFilterUnviewed) },
    )
    val filterStarted by ui.allFilterStarted().collectAsStateWithLifecycle()
    LibraryFilterRow(
        newUi = true,
        label = stringResource(MR.strings.label_started),
        state = filterStarted,
        onClick = { screenModel.toggleFilter(UiPreferences::allFilterStarted) },
    )
    val filterBookmarked by ui.allFilterBookmarked().collectAsStateWithLifecycle()
    LibraryFilterRow(
        newUi = true,
        label = stringResource(MR.strings.action_filter_bookmarked),
        state = filterBookmarked,
        onClick = { screenModel.toggleFilter(UiPreferences::allFilterBookmarked) },
    )
    val filterCompleted by ui.allFilterCompleted().collectAsStateWithLifecycle()
    LibraryFilterRow(
        newUi = true,
        label = stringResource(MR.strings.completed),
        state = filterCompleted,
        onClick = { screenModel.toggleFilter(UiPreferences::allFilterCompleted) },
    )
    val filterInterval by ui.allFilterIntervalCustom().collectAsStateWithLifecycle()
    LibraryFilterRow(
        newUi = true,
        label = stringResource(MR.strings.action_filter_interval_custom),
        state = filterInterval,
        onClick = { screenModel.toggleFilter(UiPreferences::allFilterIntervalCustom) },
    )

    val trackers by screenModel.trackersFlow.collectAsStateWithLifecycle()
    if (trackers.isNotEmpty()) {
        var trackerTab by remember { mutableIntStateOf(0) }
        HeadingItem(AYMR.strings.all_trackers)
        SecondaryTabRow(selectedTabIndex = trackerTab) {
            Tab(
                selected = trackerTab == 0,
                onClick = { trackerTab = 0 },
                text = { Text(stringResource(AYMR.strings.label_anime)) },
            )
            Tab(
                selected = trackerTab == 1,
                onClick = { trackerTab = 1 },
                text = { Text(stringResource(AYMR.strings.label_manga)) },
            )
        }
        trackers.forEach { service ->
            val id = service.id.toInt()
            val pref = remember(id, trackerTab) {
                ui.allTrackedFilter(if (trackerTab == 0) LibraryMedia.ANIME else LibraryMedia.MANGA, id)
            }
            val state by pref.collectAsStateWithLifecycle()
            LibraryFilterRow(
                newUi = true,
                label = service.name,
                state = state,
                onClick = { pref.getAndSet { it.next() } },
            )
        }
    }
}

@Composable
private fun ColumnScope.SortPage(screenModel: AllLibrarySettingsScreenModel) {
    val trackers by screenModel.trackersFlow.collectAsStateWithLifecycle()
    val sort by screenModel.uiPreferences.allSorting().collectAsStateWithLifecycle()
    val sortDescending = !sort.isAscending

    LibrarySettingsHint(
        text = stringResource(AYMR.strings.library_sort_hint),
        onReset = { screenModel.setSort(AllLibrarySortType.ALPHABETICAL, true) },
    )

    AllLibrarySortType.entries
        .filter { it != AllLibrarySortType.TRACKER || trackers.isNotEmpty() }
        .forEach { type ->
            if (type == AllLibrarySortType.RANDOM) {
                LibraryRandomSortOption(
                    newUi = true,
                    label = stringResource(type.labelRes),
                    active = sort.type == type,
                    onClick = { screenModel.setSort(type, ascending = true) },
                )
                return@forEach
            }
            LibrarySortOption(
                newUi = true,
                label = stringResource(type.labelRes),
                sortDescending = sortDescending.takeIf { sort.type == type },
                onClick = {
                    val ascending = if (sort.type == type) sortDescending else sort.isAscending
                    screenModel.setSort(type, ascending)
                },
            )
        }
}

private val displayModes = listOf(
    MR.strings.action_display_grid to LibraryDisplayMode.CompactGrid,
    MR.strings.action_display_comfortable_grid to LibraryDisplayMode.ComfortableGrid,
    MR.strings.action_display_cover_only_grid to LibraryDisplayMode.CoverOnlyGrid,
    MR.strings.action_display_list to LibraryDisplayMode.List,
    AYMR.strings.all_display_card_grid to LibraryDisplayMode.CardGrid,
)

@Composable
private fun ColumnScope.DisplayPage(screenModel: AllLibrarySettingsScreenModel) {
    val libraryPreferences = screenModel.libraryPreferences
    val displayModePreference = libraryPreferences.displayMode()
    val stored by displayModePreference.collectAsStateWithLifecycle()
    val displayMode = remember(stored) { newUiDisplayMode(displayModePreference) }
    LibrarySettingsHint(text = null, onReset = screenModel::resetDisplay)
    HeadingItem(MR.strings.action_display_mode)
    LibraryDisplayModeGrid(
        modes = displayModes,
        selected = displayMode,
        onSelect = screenModel::setDisplayMode,
    )

    if (displayMode == LibraryDisplayMode.List) {
        val listSizePreference = remember(libraryPreferences) { libraryPreferences.libraryListSize() }
        val listSize by listSizePreference.collectAsStateWithLifecycle()
        SliderItem(
            value = listSize,
            valueRange = 0..12,
            label = stringResource(AYMR.strings.pref_library_rows),
            valueText = if (listSize > 0) listSize.toString() else stringResource(MR.strings.label_auto),
            onChange = listSizePreference::set,
            pillColor = MaterialTheme.colorScheme.surfaceContainerHighest,
        )
    } else {
        val orientation = LocalConfiguration.current.orientation
        val columnPreference = remember(screenModel, orientation) {
            if (orientation == Configuration.ORIENTATION_LANDSCAPE) {
                screenModel.uiPreferences.allLandscapeColumns()
            } else {
                screenModel.uiPreferences.allPortraitColumns()
            }
        }
        val columns by columnPreference.collectAsStateWithLifecycle()
        SliderItem(
            value = columns,
            valueRange = 0..10,
            label = stringResource(MR.strings.pref_library_columns),
            valueText = if (columns > 0) columns.toString() else stringResource(MR.strings.label_auto),
            onChange = columnPreference::set,
            pillColor = MaterialTheme.colorScheme.surfaceContainerHighest,
        )
    }

    HeadingItem(MR.strings.overlay_header)
    CheckboxItem(
        label = stringResource(AYMR.strings.all_display_download_badge),
        pref = libraryPreferences.downloadBadge(),
    )
    CheckboxItem(
        label = stringResource(AYMR.strings.all_display_unviewed_badge),
        pref = libraryPreferences.unreadBadge(),
    )
    CheckboxItem(
        label = stringResource(MR.strings.action_display_local_badge),
        pref = libraryPreferences.localBadge(),
    )
    CheckboxItem(
        label = stringResource(MR.strings.action_display_language_badge),
        pref = libraryPreferences.languageBadge(),
    )
    CheckboxItem(
        label = stringResource(AYMR.strings.all_display_continue_button),
        pref = libraryPreferences.showContinueViewingButton(),
    )

    HeadingItem(MR.strings.tabs_header)
    CheckboxItem(
        label = stringResource(MR.strings.action_display_show_tabs),
        pref = libraryPreferences.categoryTabs(),
    )
    CheckboxItem(
        label = stringResource(MR.strings.action_display_show_number_of_items),
        pref = libraryPreferences.categoryNumberOfItems(),
    )
}
