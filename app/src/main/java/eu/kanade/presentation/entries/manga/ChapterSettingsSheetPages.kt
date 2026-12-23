package eu.kanade.presentation.entries.manga

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.FileDownload
import androidx.compose.material.icons.outlined.PeopleAlt
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import eu.kanade.presentation.components.ConnectedPair
import eu.kanade.presentation.components.FilterRow3
import eu.kanade.presentation.components.SingleChoiceChips
import eu.kanade.presentation.components.focusRing
import eu.kanade.presentation.entries.components.EntryOrderPair
import eu.kanade.presentation.entries.components.EntrySheetPageColumn
import eu.kanade.presentation.entries.components.EntrySheetPreviewFrame
import eu.kanade.presentation.entries.components.EntryShownHeader
import eu.kanade.presentation.entries.components.ShownCount
import eu.kanade.presentation.entries.components.activeFilterCount
import eu.kanade.presentation.entries.components.chapterSortKind
import eu.kanade.presentation.entries.components.hiddenScanlatorCount
import eu.kanade.presentation.util.formatChapterNumber
import kotlinx.collections.immutable.persistentListOf
import tachiyomi.core.common.preference.TriState
import tachiyomi.domain.entries.manga.model.Manga
import tachiyomi.i18n.MR
import tachiyomi.i18n.aniyomi.AYMR
import tachiyomi.presentation.core.components.SettingsItemsPaddings
import tachiyomi.presentation.core.i18n.stringResource

@Composable
internal fun ColumnScope.ChapterSheetFilterPage(
    shown: ShownCount,
    onResetFilters: () -> Unit,
    downloadFilter: TriState,
    onDownloadFilterChanged: ((TriState) -> Unit)?,
    unreadFilter: TriState,
    onUnreadFilterChanged: (TriState) -> Unit,
    bookmarkedFilter: TriState,
    onBookmarkedFilterChanged: (TriState) -> Unit,
    scanlatorValue: String,
    scanlatorFilterActive: Boolean,
    onScanlatorFilterClicked: () -> Unit,
) {
    EntryShownHeader(
        text = stringResource(AYMR.strings.entry_sheet_chapters_shown, shown.shown, shown.total),
        onReset = onResetFilters,
    )
    FilterRow3(
        label = stringResource(MR.strings.label_downloaded),
        icon = Icons.Outlined.FileDownload,
        state = downloadFilter,
        onSelect = onDownloadFilterChanged,
    )
    FilterRow3(
        label = stringResource(MR.strings.action_filter_unread),
        icon = Icons.AutoMirrored.Outlined.MenuBook,
        state = unreadFilter,
        onSelect = onUnreadFilterChanged,
    )
    FilterRow3(
        label = stringResource(MR.strings.action_filter_bookmarked),
        icon = Icons.Outlined.BookmarkBorder,
        state = bookmarkedFilter,
        onSelect = onBookmarkedFilterChanged,
    )
    ScanlatorValueRow(
        value = scanlatorValue,
        active = scanlatorFilterActive,
        onClick = onScanlatorFilterClicked,
    )
}

@Composable
private fun ScanlatorValueRow(value: String, active: Boolean, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .focusRing(RectangleShape)
            .clickable(role = Role.Button, onClick = onClick)
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .padding(horizontal = SettingsItemsPaddings.Horizontal, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Icon(
            imageVector = Icons.Outlined.PeopleAlt,
            contentDescription = null,
            tint = if (active) {
                MaterialTheme.colorScheme.primary
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant
            },
        )
        Text(
            text = stringResource(MR.strings.scanlator),
            modifier = Modifier.weight(1f),
            color = MaterialTheme.colorScheme.onSurface,
            style = MaterialTheme.typography.bodyMedium,
        )
        Text(
            text = value,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.bodyMedium,
        )
    }
}

@Composable
internal fun scanlatorFilterValue(available: Set<String>, excluded: Set<String>): String {
    val hidden = hiddenScanlatorCount(available, excluded)
    return if (hidden == 0) {
        stringResource(MR.strings.all)
    } else {
        stringResource(AYMR.strings.entry_sheet_scanlators_hidden, hidden)
    }
}

@Composable
internal fun ColumnScope.ChapterSheetSortPage(
    sortingMode: Long,
    sortDescending: Boolean,
    highestNumber: Double,
    onSortModeChanged: (Long) -> Unit,
) {
    val modes = listOf(
        Manga.CHAPTER_SORTING_NUMBER,
        Manga.CHAPTER_SORTING_UPLOAD_DATE,
        Manga.CHAPTER_SORTING_SOURCE,
        Manga.CHAPTER_SORTING_ALPHABET,
    )
    SingleChoiceChips(
        label = stringResource(AYMR.strings.entry_sheet_sort_by),
        options = persistentListOf(
            stringResource(MR.strings.show_chapter_number),
            stringResource(AYMR.strings.entry_sheet_sort_upload_date),
            stringResource(AYMR.strings.entry_sheet_sort_source),
            stringResource(AYMR.strings.entry_sheet_sort_name),
        ),
        selectedIndex = modes.indexOf(sortingMode).takeIf { it >= 0 }
            ?: modes.indexOf(Manga.CHAPTER_SORTING_SOURCE),
        onSelect = { onSortModeChanged(modes[it]) },
    )
    EntryOrderPair(
        kind = chapterSortKind(sortingMode),
        sortDescending = sortDescending,
        highestNumber = formatChapterNumber(highestNumber),
        onFlip = { onSortModeChanged(sortingMode) },
    )
}

@Composable
internal fun ColumnScope.ChapterSheetDisplayPage(
    displayMode: Long,
    onDisplayModeChanged: (Long) -> Unit,
) {
    ConnectedPair(
        label = stringResource(AYMR.strings.entry_sheet_name_chapters_by),
        first = stringResource(MR.strings.show_title),
        second = stringResource(MR.strings.show_chapter_number),
        firstSelected = displayMode != Manga.CHAPTER_DISPLAY_NUMBER,
        onSelect = { first ->
            onDisplayModeChanged(if (first) Manga.CHAPTER_DISPLAY_NAME else Manga.CHAPTER_DISPLAY_NUMBER)
        },
    )
}

private const val PREVIEW_TITLE = "One Piece"

private val previewLongTitle = "A very long title of an entry that keeps going ".repeat(3).take(120)

@Composable
internal fun ChapterSheetPreview(
    page: Int = 0,
    title: String = PREVIEW_TITLE,
    total: Int = 24,
    unreadFilter: TriState = TriState.DISABLED,
    downloadFilter: TriState = TriState.DISABLED,
    lowContrastCover: Boolean = false,
) {
    EntrySheetPreviewFrame(
        page = page,
        title = title,
        activeFilters = activeFilterCount(listOf(unreadFilter, downloadFilter)),
        onResetToDefaults = {},
        lowContrastCover = lowContrastCover,
    ) { current ->
        EntrySheetPageColumn {
            when (current) {
                0 -> ChapterSheetFilterPage(
                    shown = ShownCount(shown = total / 2, total = total),
                    onResetFilters = {},
                    downloadFilter = downloadFilter,
                    onDownloadFilterChanged = {},
                    unreadFilter = unreadFilter,
                    onUnreadFilterChanged = {},
                    bookmarkedFilter = TriState.DISABLED,
                    onBookmarkedFilterChanged = {},
                    scanlatorValue = scanlatorFilterValue(emptySet(), emptySet()),
                    scanlatorFilterActive = false,
                    onScanlatorFilterClicked = {},
                )
                1 -> ChapterSheetSortPage(
                    sortingMode = Manga.CHAPTER_SORTING_NUMBER,
                    sortDescending = false,
                    highestNumber = total.toDouble(),
                    onSortModeChanged = {},
                )
                2 -> ChapterSheetDisplayPage(
                    displayMode = Manga.CHAPTER_DISPLAY_NAME,
                    onDisplayModeChanged = {},
                )
            }
        }
    }
}

@PreviewLightDark
@Composable
private fun ChapterSheetEmptyPreview() {
    ChapterSheetPreview(total = 0)
}

@PreviewLightDark
@Composable
private fun ChapterSheetLongTitlePreview() {
    ChapterSheetPreview(title = previewLongTitle)
}

@PreviewLightDark
@Composable
private fun ChapterSheetSortPreview() {
    ChapterSheetPreview(page = 1)
}

@PreviewLightDark
@Composable
private fun ChapterSheetDisplayPreview() {
    ChapterSheetPreview(page = 2)
}

@PreviewLightDark
@Composable
private fun ChapterSheetLowContrastCoverPreview() {
    ChapterSheetPreview(unreadFilter = TriState.ENABLED_IS, lowContrastCover = true)
}
