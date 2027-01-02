package eu.kanade.presentation.entries.components

import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.FormatListBulleted
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.outlined.SortByAlpha
import androidx.compose.material.icons.outlined.Tag
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.vector.ImageVector
import dev.icerock.moko.resources.StringResource
import eu.kanade.presentation.components.FilterHeader
import eu.kanade.presentation.components.SortChoice
import eu.kanade.presentation.components.SortChoiceList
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
    val title = if (firstName == null || firstNumber == null) {
        null
    } else {
        sortHeaderTitle(
            name = firstName,
            number = firstNumber,
            numberName = if (isEpisode) AYMR.strings.display_mode_episode else MR.strings.display_mode_chapter,
            plainNumber = if (isEpisode) formatEpisodeNumber(firstNumber) else formatChapterNumber(firstNumber),
        )
    }
    EntrySortHeader(
        title = title,
        emptyLine = if (isEpisode) {
            AYMR.strings.entry_sheet_no_episodes_to_show
        } else {
            AYMR.strings.entry_sheet_no_chapters_to_show
        },
        isDefault = isDefault,
        onReset = onReset,
    )
    val reverseLabel = stringResource(AYMR.strings.entry_sheet_reverse_order)
    val choices = listOf(
        EntrySortKind.NUMBER,
        EntrySortKind.DATE,
        EntrySortKind.SOURCE,
        EntrySortKind.NAME,
    ).map { rowKind ->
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
        val ascending = if (rowKind == EntrySortKind.NUMBER) {
            stringResource(sortOrderText(rowKind, sortDescending = false), itemFormat.format(highestNumber))
        } else {
            stringResource(sortOrderText(rowKind, sortDescending = false))
        }
        val descending = if (rowKind == EntrySortKind.NUMBER) {
            stringResource(sortOrderText(rowKind, sortDescending = true), itemFormat.format(highestNumber))
        } else {
            stringResource(sortOrderText(rowKind, sortDescending = true))
        }
        SortChoice(
            value = rowKind,
            name = rowName,
            icon = icon,
            ascendingText = ascending,
            descendingText = descending,
            actionLabel = reverseLabel,
        )
    }
    SortChoiceList(
        label = stringResource(AYMR.strings.entry_sheet_sort_by),
        choices = choices,
        selected = sortKind,
        descending = sortDescending,
        onSelect = onSelect,
    )
}

/** A null [title] means that the list is empty. */
@Composable
internal fun EntrySortHeader(title: String?, emptyLine: StringResource, isDefault: Boolean, onReset: () -> Unit) {
    FilterHeader(
        count = title ?: rememberCountFormat().format(0),
        line = stringResource(if (title == null) emptyLine else AYMR.strings.entry_sheet_first_in_list),
        onReset = onReset,
        resetEnabled = !isDefault,
    )
}

@Composable
internal fun sortHeaderTitle(name: String, number: Double, numberName: StringResource, plainNumber: String): String =
    when {
        number >= 0 -> stringResource(numberName, rememberItemNumberFormat().format(number))
        name.isNotBlank() -> name
        else -> stringResource(numberName, plainNumber)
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

@Composable
internal fun seasonSortIsDefault(anime: Anime, preferences: LibraryPreferences): Boolean {
    val mode by remember(preferences) { preferences.sortSeasonBySourceOrNumber() }.collectAsStateWithLifecycle()
    val direction by remember(preferences) {
        preferences.sortSeasonByAscendingOrDescending()
    }.collectAsStateWithLifecycle()
    return anime.seasonSorting == mode && anime.seasonSortDescending() == (direction == Anime.SEASON_SORT_DESC)
}
