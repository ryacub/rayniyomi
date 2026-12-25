package eu.kanade.presentation.library.anime

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.outlined.FileDownload
import androidx.compose.material.icons.outlined.NewReleases
import androidx.compose.material.icons.outlined.OndemandVideo
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Shuffle
import androidx.compose.material.icons.outlined.SortByAlpha
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material.icons.outlined.Update
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.runtime.Composable
import eu.kanade.presentation.components.SortChoice
import eu.kanade.presentation.library.components.LibrarySortKind
import eu.kanade.presentation.library.components.librarySortChoice
import tachiyomi.domain.library.anime.model.AnimeLibrarySort
import tachiyomi.i18n.MR
import tachiyomi.i18n.aniyomi.AYMR
import tachiyomi.presentation.core.i18n.stringResource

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
