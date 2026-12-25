package eu.kanade.presentation.library.anime

import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.outlined.DoneAll
import androidx.compose.material.icons.outlined.FileDownload
import androidx.compose.material.icons.outlined.NewReleases
import androidx.compose.material.icons.outlined.OndemandVideo
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Shuffle
import androidx.compose.material.icons.outlined.SortByAlpha
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material.icons.outlined.Update
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import eu.kanade.presentation.components.SortChoice
import eu.kanade.presentation.components.TabbedSettingsSheet
import eu.kanade.presentation.entries.components.EntrySheetPageColumn
import eu.kanade.presentation.entries.components.activeFilterCount
import eu.kanade.presentation.library.components.LibraryFilterItem
import eu.kanade.presentation.library.components.LibraryFilterPage
import eu.kanade.presentation.library.components.LibrarySheetInfo
import eu.kanade.presentation.library.components.LibrarySortKind
import eu.kanade.presentation.library.components.LibrarySortPage
import eu.kanade.presentation.library.components.LibraryStripItem
import eu.kanade.presentation.library.components.librarySortChoice
import eu.kanade.presentation.library.components.nextSortDescending
import eu.kanade.tachiyomi.ui.library.anime.AnimeLibrarySettingsScreenModel
import kotlinx.collections.immutable.persistentListOf
import tachiyomi.core.common.preference.Preference
import tachiyomi.core.common.preference.TriState
import tachiyomi.domain.category.model.Category
import tachiyomi.domain.library.anime.model.AnimeLibrarySort
import tachiyomi.domain.library.anime.model.sort
import tachiyomi.domain.library.model.LibraryDisplayMode
import tachiyomi.domain.library.service.LibraryPreferences
import tachiyomi.i18n.MR
import tachiyomi.i18n.aniyomi.AYMR
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.util.collectAsStateWithLifecycle

@Composable
internal fun AnimeLibrarySettingsSheet(
    onDismissRequest: () -> Unit,
    screenModel: AnimeLibrarySettingsScreenModel,
    category: Category?,
    shownDisplayMode: LibraryDisplayMode,
    sheetInfo: LibrarySheetInfo,
    initialPage: Int,
) {
    val libraryPreferences = screenModel.libraryPreferences
    val downloadedOnly by screenModel.preferences.downloadedOnly().collectAsStateWithLifecycle()
    val trackers by screenModel.trackersFlow.collectAsStateWithLifecycle()
    val downloaded = filterItem(
        name = stringResource(MR.strings.label_downloaded),
        icon = Icons.Outlined.FileDownload,
        preference = libraryPreferences.filterDownloadedAnime(),
        onStateChange = { screenModel.setFilter(LibraryPreferences::filterDownloadedAnime, it) },
    )
    val filters = listOf(
        // "Downloaded only" locks the row. The stored value stays.
        if (downloadedOnly) downloaded.copy(state = TriState.ENABLED_IS, onStateChange = null) else downloaded,
        filterItem(
            name = stringResource(AYMR.strings.action_filter_unseen),
            icon = Icons.Outlined.VisibilityOff,
            preference = libraryPreferences.filterUnseen(),
            onStateChange = { screenModel.setFilter(LibraryPreferences::filterUnseen, it) },
        ),
        filterItem(
            name = stringResource(MR.strings.label_started),
            icon = Icons.Outlined.PlayArrow,
            preference = libraryPreferences.filterStartedAnime(),
            onStateChange = { screenModel.setFilter(LibraryPreferences::filterStartedAnime, it) },
        ),
        filterItem(
            name = stringResource(MR.strings.action_filter_bookmarked),
            icon = Icons.Outlined.BookmarkBorder,
            preference = libraryPreferences.filterBookmarkedAnime(),
            onStateChange = { screenModel.setFilter(LibraryPreferences::filterBookmarkedAnime, it) },
        ),
        filterItem(
            name = stringResource(MR.strings.completed),
            icon = Icons.Outlined.DoneAll,
            preference = libraryPreferences.filterCompletedAnime(),
            onStateChange = { screenModel.setFilter(LibraryPreferences::filterCompletedAnime, it) },
        ),
        filterItem(
            name = stringResource(MR.strings.action_filter_interval_custom),
            icon = Icons.Outlined.Update,
            preference = libraryPreferences.filterIntervalCustom(),
            onStateChange = { screenModel.setFilter(LibraryPreferences::filterIntervalCustom, it) },
        ),
    )
    val trackerFilters = trackers.map { service ->
        key(service.id) {
            val id = service.id.toInt()
            filterItem(
                name = service.name,
                icon = Icons.Outlined.StarOutline,
                preference = libraryPreferences.filterTrackedAnime(id),
                onStateChange = { screenModel.setTracker(id, it) },
            )
        }
    }
    val activeFilters = activeFilterCount((filters + trackerFilters).map { it.state })

    TabbedSettingsSheet(
        onDismissRequest = onDismissRequest,
        tabTitles = persistentListOf(
            stringResource(MR.strings.action_filter),
            stringResource(MR.strings.action_sort),
            stringResource(MR.strings.action_display),
        ),
        pagerState = rememberPagerState(initialPage) { 3 },
        tabBadgeCounts = persistentListOf(activeFilters, null, null),
        unselectedTabColor = MaterialTheme.colorScheme.onSurfaceVariant,
        fixedHeight = true,
        largeTextLayout = true,
    ) { page ->
        EntrySheetPageColumn {
            when (page) {
                0 -> LibraryFilterPage(
                    count = sheetInfo.count,
                    filters = filters,
                    trackers = trackerFilters,
                    onReset = screenModel::resetFilters,
                )
                1 -> AnimeSortPage(
                    category = category,
                    screenModel = screenModel,
                    strip = sheetInfo.strip,
                    hasTracker = trackers.isNotEmpty(),
                )
                2 -> DisplayPage(
                    libraryPreferences = libraryPreferences,
                    displayMode = shownDisplayMode,
                    newUi = true,
                    onSelectDisplayMode = screenModel::setDisplayMode,
                    onReset = screenModel::resetDisplay,
                    covers = sheetInfo.covers,
                )
            }
        }
    }
}

@Composable
private fun filterItem(
    name: String,
    icon: ImageVector,
    preference: Preference<TriState>,
    onStateChange: (TriState) -> Unit,
): LibraryFilterItem {
    val state by preference.collectAsStateWithLifecycle()
    return LibraryFilterItem(name = name, icon = icon, state = state, onStateChange = onStateChange)
}

@Composable
private fun AnimeSortPage(
    category: Category?,
    screenModel: AnimeLibrarySettingsScreenModel,
    strip: List<LibraryStripItem>,
    hasTracker: Boolean,
) {
    val sort = category.sort
    LibrarySortPage(
        strip = strip,
        choices = animeLibrarySortChoices(hasTracker = hasTracker),
        selected = sort.type,
        descending = !sort.isAscending,
        resetEnabled = sort != AnimeLibrarySort.default,
        onReset = {
            screenModel.setSort(category, AnimeLibrarySort.Type.Alphabetical, AnimeLibrarySort.Direction.Ascending)
        },
        onSelect = { type ->
            val descending = nextSortDescending(
                chosen = type == sort.type,
                shuffle = type == AnimeLibrarySort.Type.Random,
                descending = !sort.isAscending,
            )
            screenModel.setSort(
                category,
                type,
                if (descending) AnimeLibrarySort.Direction.Descending else AnimeLibrarySort.Direction.Ascending,
            )
        },
    )
}

/** The sorts of the anime library in the order of the sheet. */
@Composable
internal fun animeLibrarySortChoices(hasTracker: Boolean): List<SortChoice<AnimeLibrarySort.Type>> = listOfNotNull(
    librarySortChoice(
        AnimeLibrarySort.Type.LastSeen,
        LibrarySortKind.DATE,
        stringResource(AYMR.strings.action_sort_last_seen),
        Icons.Outlined.Schedule,
    ),
    librarySortChoice(
        AnimeLibrarySort.Type.UnseenCount,
        LibrarySortKind.COUNT,
        stringResource(AYMR.strings.action_sort_unseen_count),
        Icons.Outlined.Visibility,
    ),
    librarySortChoice(
        AnimeLibrarySort.Type.LatestEpisode,
        LibrarySortKind.DATE,
        stringResource(AYMR.strings.action_sort_latest_episode),
        Icons.Outlined.NewReleases,
    ),
    librarySortChoice(
        AnimeLibrarySort.Type.EpisodeFetchDate,
        LibrarySortKind.DATE,
        stringResource(AYMR.strings.action_sort_episode_fetch_date),
        Icons.Outlined.FileDownload,
    ),
    librarySortChoice(
        AnimeLibrarySort.Type.LastUpdate,
        LibrarySortKind.DATE,
        stringResource(AYMR.strings.action_sort_last_anime_update),
        Icons.Outlined.Update,
    ),
    librarySortChoice(
        AnimeLibrarySort.Type.AiringTime,
        LibrarySortKind.AIRING,
        stringResource(AYMR.strings.action_sort_airing_time),
        Icons.Outlined.OndemandVideo,
    ),
    librarySortChoice(
        AnimeLibrarySort.Type.Alphabetical,
        LibrarySortKind.NAME,
        stringResource(AYMR.strings.entry_sheet_sort_name),
        Icons.Outlined.SortByAlpha,
    ),
    librarySortChoice(
        AnimeLibrarySort.Type.TotalEpisodes,
        LibrarySortKind.COUNT,
        stringResource(AYMR.strings.action_sort_total_episodes),
        Icons.Outlined.BarChart,
    ),
    librarySortChoice(
        AnimeLibrarySort.Type.DateAdded,
        LibrarySortKind.DATE,
        stringResource(MR.strings.action_sort_date_added),
        Icons.Outlined.CalendarToday,
    ),
    if (hasTracker) {
        librarySortChoice(
            AnimeLibrarySort.Type.TrackerMean,
            LibrarySortKind.SCORE,
            stringResource(MR.strings.action_sort_tracker_score),
            Icons.Outlined.StarOutline,
        )
    } else {
        null
    },
    librarySortChoice(
        AnimeLibrarySort.Type.Random,
        LibrarySortKind.SHUFFLE,
        stringResource(MR.strings.action_sort_random),
        Icons.Outlined.Shuffle,
    ),
)
