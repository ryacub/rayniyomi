package eu.kanade.presentation.entries.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.FormatListBulleted
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.outlined.SortByAlpha
import androidx.compose.material.icons.outlined.Tag
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import eu.kanade.presentation.components.FilterHeader
import eu.kanade.presentation.components.SheetSortRow
import eu.kanade.presentation.util.formatChapterNumber
import eu.kanade.presentation.util.formatEpisodeNumber
import tachiyomi.domain.entries.anime.model.Anime
import tachiyomi.domain.entries.manga.model.Manga
import tachiyomi.domain.library.service.LibraryPreferences
import tachiyomi.i18n.MR
import tachiyomi.i18n.aniyomi.AYMR
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.util.collectAsStateWithLifecycle

@Composable
internal fun ColumnScope.EntrySortPage(
    kind: EntryKind,
    sortKind: EntrySortKind,
    sortDescending: Boolean,
    highestNumber: Double,
    firstName: String?,
    firstNumber: Double?,
    isDefault: Boolean,
    onReset: () -> Unit,
    onSelect: (EntrySortKind) -> Unit,
) {
    val itemFormat = rememberItemNumberFormat()
    val isEpisode = kind == EntryKind.EPISODE
    val count: String
    val line: String
    if (firstName == null || firstNumber == null) {
        count = rememberCountFormat().format(0)
        val emptyLine = if (isEpisode) {
            AYMR.strings.entry_sheet_no_episodes_to_show
        } else {
            AYMR.strings.entry_sheet_no_chapters_to_show
        }
        line = stringResource(emptyLine)
    } else if (firstNumber >= 0) {
        count = stringResource(
            if (isEpisode) AYMR.strings.display_mode_episode else MR.strings.display_mode_chapter,
            itemFormat.format(firstNumber),
        )
        line = stringResource(AYMR.strings.entry_sheet_first_in_list)
    } else if (firstName.isNotBlank()) {
        count = firstName
        line = stringResource(AYMR.strings.entry_sheet_first_in_list)
    } else {
        count = stringResource(
            if (isEpisode) AYMR.strings.display_mode_episode else MR.strings.display_mode_chapter,
            if (isEpisode) formatEpisodeNumber(firstNumber) else formatChapterNumber(firstNumber),
        )
        line = stringResource(AYMR.strings.entry_sheet_first_in_list)
    }
    FilterHeader(count = count, line = line, onReset = onReset, resetEnabled = !isDefault)
    val reverseLabel = stringResource(AYMR.strings.entry_sheet_reverse_order)
    val sortBy = stringResource(AYMR.strings.entry_sheet_sort_by)
    Column(
        Modifier
            .selectableGroup()
            .semantics { contentDescription = sortBy },
    ) {
        val kinds = listOf(
            EntrySortKind.NUMBER,
            EntrySortKind.DATE,
            EntrySortKind.SOURCE,
            EntrySortKind.NAME,
        )
        kinds.forEach { rowKind ->
            val rowName = when (rowKind) {
                EntrySortKind.NUMBER -> stringResource(
                    if (isEpisode) AYMR.strings.show_episode_number else MR.strings.show_chapter_number,
                )
                EntrySortKind.DATE -> stringResource(AYMR.strings.entry_sheet_sort_upload_date)
                EntrySortKind.SOURCE -> stringResource(AYMR.strings.entry_sheet_sort_source)
                EntrySortKind.NAME -> stringResource(AYMR.strings.entry_sheet_sort_name)
            }
            val icon: ImageVector = when (rowKind) {
                EntrySortKind.NUMBER -> Icons.Outlined.Tag
                EntrySortKind.DATE -> Icons.Outlined.CalendarToday
                EntrySortKind.SOURCE -> Icons.AutoMirrored.Outlined.FormatListBulleted
                EntrySortKind.NAME -> Icons.Outlined.SortByAlpha
            }
            val orderText = when (rowKind) {
                EntrySortKind.NUMBER -> stringResource(
                    sortOrderText(rowKind, sortDescending),
                    itemFormat.format(highestNumber),
                )
                EntrySortKind.DATE, EntrySortKind.SOURCE, EntrySortKind.NAME ->
                    stringResource(sortOrderText(rowKind, sortDescending))
            }
            SheetSortRow(
                name = rowName,
                icon = icon,
                chosen = rowKind == sortKind,
                orderText = orderText,
                reverseLabel = reverseLabel,
                onClick = { onSelect(rowKind) },
            )
        }
    }
}

@Composable
internal fun episodeSortIsDefault(anime: Anime, preferences: LibraryPreferences): Boolean {
    val mode by remember(preferences) { preferences.sortEpisodeBySourceOrNumber() }.collectAsStateWithLifecycle()
    val direction by remember(preferences) {
        preferences.sortEpisodeByAscendingOrDescending()
    }.collectAsStateWithLifecycle()
    return anime.sorting == mode && anime.sortDescending() == (direction == Anime.EPISODE_SORT_DESC)
}

@Composable
internal fun chapterSortIsDefault(manga: Manga, preferences: LibraryPreferences): Boolean {
    val mode by remember(preferences) { preferences.sortChapterBySourceOrNumber() }.collectAsStateWithLifecycle()
    val direction by remember(preferences) {
        preferences.sortChapterByAscendingOrDescending()
    }.collectAsStateWithLifecycle()
    return manga.sorting == mode && manga.sortDescending() == (direction == Manga.CHAPTER_SORT_DESC)
}
