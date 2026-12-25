package eu.kanade.presentation.library.manga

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
import eu.kanade.presentation.components.SortChoice
import eu.kanade.presentation.library.components.LibrarySortKind
import eu.kanade.presentation.library.components.librarySortChoice
import tachiyomi.domain.library.manga.model.MangaLibrarySort
import tachiyomi.i18n.MR
import tachiyomi.i18n.aniyomi.AYMR
import tachiyomi.presentation.core.i18n.stringResource

/** The sorts of the manga library in the order of the sheet. */
@Composable
internal fun mangaLibrarySortChoices(hasTracker: Boolean): List<SortChoice<MangaLibrarySort.Type>> = listOfNotNull(
    librarySortChoice(
        MangaLibrarySort.Type.LastRead,
        LibrarySortKind.DATE,
        stringResource(MR.strings.action_sort_last_read),
        Icons.Outlined.Schedule,
    ),
    librarySortChoice(
        MangaLibrarySort.Type.UnreadCount,
        LibrarySortKind.COUNT,
        stringResource(MR.strings.action_sort_unread_count),
        Icons.Outlined.Visibility,
    ),
    librarySortChoice(
        MangaLibrarySort.Type.LatestChapter,
        LibrarySortKind.DATE,
        stringResource(MR.strings.action_sort_latest_chapter),
        Icons.Outlined.NewReleases,
    ),
    librarySortChoice(
        MangaLibrarySort.Type.ChapterFetchDate,
        LibrarySortKind.DATE,
        stringResource(MR.strings.action_sort_chapter_fetch_date),
        Icons.Outlined.FileDownload,
    ),
    librarySortChoice(
        MangaLibrarySort.Type.LastUpdate,
        LibrarySortKind.DATE,
        stringResource(AYMR.strings.action_sort_last_manga_update),
        Icons.Outlined.Update,
    ),
    librarySortChoice(
        MangaLibrarySort.Type.Alphabetical,
        LibrarySortKind.NAME,
        stringResource(AYMR.strings.entry_sheet_sort_name),
        Icons.Outlined.SortByAlpha,
    ),
    librarySortChoice(
        MangaLibrarySort.Type.TotalChapters,
        LibrarySortKind.COUNT,
        stringResource(MR.strings.action_sort_total),
        Icons.Outlined.BarChart,
    ),
    librarySortChoice(
        MangaLibrarySort.Type.DateAdded,
        LibrarySortKind.DATE,
        stringResource(MR.strings.action_sort_date_added),
        Icons.Outlined.CalendarToday,
    ),
    if (hasTracker) {
        librarySortChoice(
            MangaLibrarySort.Type.TrackerMean,
            LibrarySortKind.SCORE,
            stringResource(MR.strings.action_sort_tracker_score),
            Icons.Outlined.StarOutline,
        )
    } else {
        null
    },
    librarySortChoice(
        MangaLibrarySort.Type.Random,
        LibrarySortKind.SHUFFLE,
        stringResource(MR.strings.action_sort_random),
        Icons.Outlined.Shuffle,
    ),
)
