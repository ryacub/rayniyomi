package eu.kanade.presentation.library.manga

import android.content.res.Configuration
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import eu.kanade.presentation.components.TabbedDialog
import eu.kanade.presentation.components.TabbedDialogPaddings
import eu.kanade.presentation.components.TabbedSettingsSheet
import eu.kanade.presentation.library.components.LibraryDisplayModeGrid
import eu.kanade.presentation.library.components.LibraryFilterRow
import eu.kanade.presentation.library.components.LibraryRandomSortOption
import eu.kanade.presentation.library.components.LibrarySettingsHint
import eu.kanade.presentation.library.components.LibrarySortOption
import eu.kanade.tachiyomi.ui.library.manga.MangaLibrarySettingsScreenModel
import kotlinx.collections.immutable.persistentListOf
import tachiyomi.core.common.preference.TriState
import tachiyomi.domain.category.model.Category
import tachiyomi.domain.library.manga.model.MangaLibrarySort
import tachiyomi.domain.library.manga.model.sort
import tachiyomi.domain.library.model.LibraryDisplayMode
import tachiyomi.domain.library.service.LibraryPreferences
import tachiyomi.i18n.MR
import tachiyomi.i18n.aniyomi.AYMR
import tachiyomi.presentation.core.components.CheckboxItem
import tachiyomi.presentation.core.components.HeadingItem
import tachiyomi.presentation.core.components.SettingsChipRow
import tachiyomi.presentation.core.components.SliderItem
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.util.collectAsStateWithLifecycle

@Composable
fun MangaLibrarySettingsDialog(
    onDismissRequest: () -> Unit,
    screenModel: MangaLibrarySettingsScreenModel,
    category: Category?,
    shownDisplayMode: LibraryDisplayMode,
    initialPage: Int = 0,
    newUi: Boolean = false,
) {
    val pagerState = rememberPagerState(initialPage) { 3 }
    val tabTitles = persistentListOf(
        stringResource(MR.strings.action_filter),
        stringResource(MR.strings.action_sort),
        stringResource(MR.strings.action_display),
    )
    val pageContent: @Composable (Int) -> Unit = { page ->
        Column(
            modifier = Modifier
                .padding(vertical = TabbedDialogPaddings.Vertical)
                .verticalScroll(rememberScrollState()),
        ) {
            when (page) {
                0 -> FilterPage(
                    screenModel = screenModel,
                    newUi = newUi,
                )
                1 -> SortPage(
                    category = category,
                    screenModel = screenModel,
                    newUi = newUi,
                )
                2 -> DisplayPage(
                    libraryPreferences = screenModel.libraryPreferences,
                    displayMode = shownDisplayMode,
                    newUi = newUi,
                    onSelectDisplayMode = screenModel::setDisplayMode,
                    onReset = screenModel::resetDisplay.takeIf { newUi },
                )
            }
        }
    }
    if (newUi) {
        TabbedSettingsSheet(
            onDismissRequest = onDismissRequest,
            pagerState = pagerState,
            tabTitles = tabTitles,
            content = pageContent,
        )
    } else {
        TabbedDialog(
            onDismissRequest = onDismissRequest,
            pagerState = pagerState,
            tabTitles = tabTitles,
            content = pageContent,
        )
    }
}

@Composable
private fun ColumnScope.FilterPage(
    screenModel: MangaLibrarySettingsScreenModel,
    newUi: Boolean,
) {
    if (newUi) {
        LibrarySettingsHint(
            text = stringResource(AYMR.strings.library_filter_hint),
            onReset = screenModel::resetFilters,
        )
    }

    val filterDownloaded by screenModel.libraryPreferences.filterDownloadedManga().collectAsStateWithLifecycle()
    val downloadedOnly by screenModel.preferences.downloadedOnly().collectAsStateWithLifecycle()

    LibraryFilterRow(
        newUi = newUi,
        label = stringResource(MR.strings.label_downloaded),
        state = if (downloadedOnly) {
            TriState.ENABLED_IS
        } else {
            filterDownloaded
        },
        enabled = !downloadedOnly,
        onClick = { screenModel.toggleFilter(LibraryPreferences::filterDownloadedManga) },
    )
    val filterUnread by screenModel.libraryPreferences.filterUnread().collectAsStateWithLifecycle()
    LibraryFilterRow(
        newUi = newUi,
        label = stringResource(MR.strings.action_filter_unread),
        state = filterUnread,
        onClick = { screenModel.toggleFilter(LibraryPreferences::filterUnread) },
    )
    val filterStarted by screenModel.libraryPreferences.filterStartedManga().collectAsStateWithLifecycle()
    LibraryFilterRow(
        newUi = newUi,
        label = stringResource(MR.strings.label_started),
        state = filterStarted,
        onClick = { screenModel.toggleFilter(LibraryPreferences::filterStartedManga) },
    )
    val filterBookmarked by screenModel.libraryPreferences.filterBookmarkedManga().collectAsStateWithLifecycle()
    LibraryFilterRow(
        newUi = newUi,
        label = stringResource(MR.strings.action_filter_bookmarked),
        state = filterBookmarked,
        onClick = { screenModel.toggleFilter(LibraryPreferences::filterBookmarkedManga) },
    )
    val filterCompleted by screenModel.libraryPreferences.filterCompletedManga().collectAsStateWithLifecycle()
    LibraryFilterRow(
        newUi = newUi,
        label = stringResource(MR.strings.completed),
        state = filterCompleted,
        onClick = { screenModel.toggleFilter(LibraryPreferences::filterCompletedManga) },
    )

    val filterIntervalCustom by screenModel.libraryPreferences.filterIntervalCustom().collectAsStateWithLifecycle()
    LibraryFilterRow(
        newUi = newUi,
        label = stringResource(MR.strings.action_filter_interval_custom),
        state = filterIntervalCustom,
        onClick = { screenModel.toggleFilter(LibraryPreferences::filterIntervalCustom) },
    )

    val trackers by screenModel.trackersFlow.collectAsStateWithLifecycle()
    when (trackers.size) {
        0 -> {
            // No trackers
        }
        1 -> {
            val service = trackers[0]
            val filterTracker by screenModel.libraryPreferences.filterTrackedManga(
                service.id.toInt(),
            ).collectAsStateWithLifecycle()
            LibraryFilterRow(
                newUi = newUi,
                label = stringResource(MR.strings.action_filter_tracked),
                state = filterTracker,
                onClick = { screenModel.toggleTracker(service.id.toInt()) },
            )
        }
        else -> {
            HeadingItem(MR.strings.action_filter_tracked)
            trackers.map { service ->
                val filterTracker by screenModel.libraryPreferences.filterTrackedManga(
                    service.id.toInt(),
                ).collectAsStateWithLifecycle()
                LibraryFilterRow(
                    newUi = newUi,
                    label = service.name,
                    state = filterTracker,
                    onClick = { screenModel.toggleTracker(service.id.toInt()) },
                )
            }
        }
    }
}

@Composable
private fun ColumnScope.SortPage(
    category: Category?,
    screenModel: MangaLibrarySettingsScreenModel,
    newUi: Boolean,
) {
    if (newUi) {
        LibrarySettingsHint(
            text = stringResource(AYMR.strings.library_sort_hint),
            onReset = {
                screenModel.setSort(category, MangaLibrarySort.Type.Alphabetical, MangaLibrarySort.Direction.Ascending)
            },
        )
    }
    val trackers by screenModel.trackersFlow.collectAsStateWithLifecycle()
    val sortingMode = category.sort.type
    val sortDescending = !category.sort.isAscending

    val options = remember(trackers.isEmpty()) {
        val trackerMeanPair = if (trackers.isNotEmpty()) {
            MR.strings.action_sort_tracker_score to MangaLibrarySort.Type.TrackerMean
        } else {
            null
        }
        listOfNotNull(
            MR.strings.action_sort_alpha to MangaLibrarySort.Type.Alphabetical,
            MR.strings.action_sort_total to MangaLibrarySort.Type.TotalChapters,
            MR.strings.action_sort_last_read to MangaLibrarySort.Type.LastRead,
            AYMR.strings.action_sort_last_manga_update to MangaLibrarySort.Type.LastUpdate,
            MR.strings.action_sort_unread_count to MangaLibrarySort.Type.UnreadCount,
            MR.strings.action_sort_latest_chapter to MangaLibrarySort.Type.LatestChapter,
            MR.strings.action_sort_chapter_fetch_date to MangaLibrarySort.Type.ChapterFetchDate,
            MR.strings.action_sort_date_added to MangaLibrarySort.Type.DateAdded,
            trackerMeanPair,
            MR.strings.action_sort_random to MangaLibrarySort.Type.Random,
        )
    }

    options.map { (titleRes, mode) ->
        if (mode == MangaLibrarySort.Type.Random) {
            LibraryRandomSortOption(
                newUi = newUi,
                label = stringResource(titleRes),
                active = sortingMode == MangaLibrarySort.Type.Random,
                onClick = {
                    screenModel.setSort(category, mode, MangaLibrarySort.Direction.Ascending)
                },
            )
            return@map
        }
        LibrarySortOption(
            newUi = newUi,
            label = stringResource(titleRes),
            sortDescending = sortDescending.takeIf { sortingMode == mode },
            onClick = {
                val isTogglingDirection = sortingMode == mode
                val direction = when {
                    isTogglingDirection -> if (sortDescending) {
                        MangaLibrarySort.Direction.Ascending
                    } else {
                        MangaLibrarySort.Direction.Descending
                    }
                    else -> if (sortDescending) {
                        MangaLibrarySort.Direction.Descending
                    } else {
                        MangaLibrarySort.Direction.Ascending
                    }
                }
                screenModel.setSort(category, mode, direction)
            },
        )
    }
}

private val displayModes = listOf(
    MR.strings.action_display_grid to LibraryDisplayMode.CompactGrid,
    MR.strings.action_display_comfortable_grid to LibraryDisplayMode.ComfortableGrid,
    MR.strings.action_display_cover_only_grid to LibraryDisplayMode.CoverOnlyGrid,
    MR.strings.action_display_list to LibraryDisplayMode.List,
)

private val cardGridMode = AYMR.strings.all_display_card_grid to LibraryDisplayMode.CardGrid

@Composable
internal fun ColumnScope.DisplayPage(
    libraryPreferences: LibraryPreferences,
    displayMode: LibraryDisplayMode,
    newUi: Boolean,
    onSelectDisplayMode: (LibraryDisplayMode) -> Unit,
    onReset: (() -> Unit)? = null,
) {
    if (onReset != null) {
        LibrarySettingsHint(text = null, onReset = onReset)
    }
    if (newUi) {
        HeadingItem(MR.strings.action_display_mode)
        LibraryDisplayModeGrid(
            modes = displayModes + cardGridMode,
            selected = displayMode,
            onSelect = onSelectDisplayMode,
        )
    } else {
        SettingsChipRow(MR.strings.action_display_mode) {
            displayModes.map { (titleRes, mode) ->
                FilterChip(
                    selected = displayMode == mode,
                    onClick = { onSelectDisplayMode(mode) },
                    label = { Text(stringResource(titleRes)) },
                )
            }
        }
    }

    if (displayMode == LibraryDisplayMode.List) {
        val listSizePreference = remember(libraryPreferences) { libraryPreferences.libraryListSize() }
        val listSize by listSizePreference.collectAsStateWithLifecycle()
        SliderItem(
            value = listSize,
            valueRange = 0..12,
            label = stringResource(AYMR.strings.pref_library_rows),
            valueText = if (listSize > 0) {
                listSize.toString()
            } else {
                stringResource(MR.strings.label_auto)
            },
            onChange = listSizePreference::set,
            pillColor = MaterialTheme.colorScheme.surfaceContainerHighest,
        )
    } else {
        val orientation = LocalConfiguration.current.orientation
        val columnPreference = remember(libraryPreferences, orientation) {
            if (orientation == Configuration.ORIENTATION_LANDSCAPE) {
                libraryPreferences.mangaLandscapeColumns()
            } else {
                libraryPreferences.mangaPortraitColumns()
            }
        }
        val columns by columnPreference.collectAsStateWithLifecycle()
        SliderItem(
            value = columns,
            valueRange = 0..10,
            label = stringResource(MR.strings.pref_library_columns),
            valueText = if (columns > 0) {
                columns.toString()
            } else {
                stringResource(MR.strings.label_auto)
            },
            onChange = columnPreference::set,
            pillColor = MaterialTheme.colorScheme.surfaceContainerHighest,
        )
    }

    HeadingItem(MR.strings.overlay_header)
    CheckboxItem(
        label = stringResource(MR.strings.action_display_download_badge),
        pref = libraryPreferences.downloadBadge(),
    )
    CheckboxItem(
        label = stringResource(MR.strings.action_display_unread_badge),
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
        label = stringResource(AYMR.strings.action_display_show_continue_reading_button),
        pref = libraryPreferences.showContinueViewingButton(),
    )

    HeadingItem(MR.strings.tabs_header)
    CheckboxItem(
        label = if (newUi) {
            stringResource(AYMR.strings.library_show_category_chips)
        } else {
            stringResource(MR.strings.action_display_show_tabs)
        },
        pref = libraryPreferences.categoryTabs(),
    )
    CheckboxItem(
        label = stringResource(MR.strings.action_display_show_number_of_items),
        pref = libraryPreferences.categoryNumberOfItems(),
    )
}
