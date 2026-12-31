package eu.kanade.presentation.entries.manga

import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Notes
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.FileDownload
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.PeopleAlt
import androidx.compose.material.icons.outlined.Tag
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import eu.kanade.presentation.components.SettingsSectionLabel
import eu.kanade.presentation.components.SheetChoiceRow
import eu.kanade.presentation.components.SheetMarkRow
import eu.kanade.presentation.components.SheetRowGap
import eu.kanade.presentation.components.SheetRowIcon
import eu.kanade.presentation.components.SheetRowMark
import eu.kanade.presentation.components.SheetRowText
import eu.kanade.presentation.components.focusRing
import eu.kanade.presentation.components.relativeDateTimeText
import eu.kanade.presentation.entries.components.EntryFilterHeader
import eu.kanade.presentation.entries.components.EntryFilterSummary
import eu.kanade.presentation.entries.components.EntryKind
import eu.kanade.presentation.entries.components.EntryRangeRow
import eu.kanade.presentation.entries.components.EntrySheetPageColumn
import eu.kanade.presentation.entries.components.EntrySheetPreviewFrame
import eu.kanade.presentation.entries.components.EntrySortKind
import eu.kanade.presentation.entries.components.EntrySortPage
import eu.kanade.presentation.entries.components.EntryStateRow
import eu.kanade.presentation.entries.components.ShownCount
import eu.kanade.presentation.entries.components.activeFilterCount
import eu.kanade.presentation.entries.components.chapterSortKind
import eu.kanade.presentation.entries.components.chosenWord
import eu.kanade.presentation.entries.components.entryFilterSummary
import eu.kanade.presentation.entries.components.hiddenScanlatorCount
import eu.kanade.presentation.entries.components.rememberCountFormat
import eu.kanade.presentation.util.formatChapterNumber
import eu.kanade.tachiyomi.ui.entries.common.EntryNumberRange
import kotlinx.collections.immutable.persistentListOf
import tachiyomi.core.common.preference.TriState
import tachiyomi.domain.entries.manga.model.Manga
import tachiyomi.i18n.MR
import tachiyomi.i18n.aniyomi.AYMR
import tachiyomi.presentation.core.components.SettingsItemsPaddings
import tachiyomi.presentation.core.i18n.pluralStringResource
import tachiyomi.presentation.core.i18n.stringResource

@Composable
internal fun ChapterSheetFilterPage(
    summary: EntryFilterSummary,
    onResetFilters: () -> Unit,
    onOpenRange: () -> Unit,
    onClearRange: () -> Unit,
    unreadFilter: TriState,
    onUnreadFilterChanged: (TriState) -> Unit,
    downloadFilter: TriState,
    onDownloadFilterChanged: ((TriState) -> Unit)?,
    bookmarkedFilter: TriState,
    onBookmarkedFilterChanged: (TriState) -> Unit,
    scanlatorValue: String,
    scanlatorFilterActive: Boolean,
    onScanlatorFilterClicked: () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(SheetRowGap)) {
        EntryFilterHeader(kind = EntryKind.CHAPTER, summary = summary, onReset = onResetFilters)
        EntryRangeRow(kind = EntryKind.CHAPTER, summary = summary, onOpen = onOpenRange, onClear = onClearRange)
        EntryStateRow(
            name = stringResource(MR.strings.action_filter_unread),
            oppositeName = stringResource(MR.strings.label_read_chapters),
            icon = SheetRowIcon(Icons.Outlined.VisibilityOff),
            oppositeIcon = SheetRowIcon(Icons.Outlined.Visibility),
            state = unreadFilter,
            onChange = onUnreadFilterChanged,
        )
        EntryStateRow(
            name = stringResource(MR.strings.label_downloaded),
            oppositeName = stringResource(AYMR.strings.entry_sheet_not_downloaded),
            icon = SheetRowIcon(Icons.Outlined.FileDownload),
            oppositeIcon = SheetRowIcon(Icons.Outlined.FileDownload, crossedOut = true),
            state = downloadFilter,
            onChange = onDownloadFilterChanged,
        )
        EntryStateRow(
            name = stringResource(MR.strings.action_filter_bookmarked),
            oppositeName = stringResource(AYMR.strings.entry_sheet_not_bookmarked),
            icon = SheetRowIcon(Icons.Outlined.BookmarkBorder),
            oppositeIcon = SheetRowIcon(Icons.Outlined.BookmarkBorder, crossedOut = true),
            state = bookmarkedFilter,
            onChange = onBookmarkedFilterChanged,
        )
        ScanlatorValueRow(
            value = scanlatorValue,
            active = scanlatorFilterActive,
            onClick = onScanlatorFilterClicked,
        )
    }
}

/** The chosen words follow the order of the pairs on the screen. */
internal fun chapterFilterSummary(
    count: ShownCount,
    unreadFilter: TriState,
    downloadFilter: TriState,
    bookmarkedFilter: TriState,
    downloadedOnly: Boolean,
    range: EntryNumberRange?,
    hiddenScanlators: Int,
): EntryFilterSummary = entryFilterSummary(
    count = count,
    chosenWords = listOfNotNull(
        chosenWord(unreadFilter, AYMR.strings.entry_sheet_word_unread, AYMR.strings.entry_sheet_word_read),
        chosenWord(
            downloadFilter,
            AYMR.strings.entry_sheet_word_downloaded,
            AYMR.strings.entry_sheet_word_not_downloaded,
        ),
        chosenWord(
            bookmarkedFilter,
            AYMR.strings.entry_sheet_word_bookmarked,
            AYMR.strings.entry_sheet_word_not_bookmarked,
        ),
    ),
    downloadedOnly = downloadedOnly,
    range = range,
    hiddenScanlators = hiddenScanlators,
)

@Composable
private fun ScanlatorValueRow(value: String, active: Boolean, onClick: () -> Unit) {
    val interactionSource = remember { MutableInteractionSource() }
    val action = Modifier.clickable(
        interactionSource = interactionSource,
        indication = null,
        role = Role.Button,
        onClick = onClick,
    )
    SheetMarkRow(
        text = SheetRowText(stringResource(MR.strings.scanlator)),
        mark = SheetRowMark.Arrow(value),
        chosen = active,
        interactionSource = interactionSource,
        action = action,
        icon = SheetRowIcon(Icons.Outlined.PeopleAlt),
    )
}

@Composable
internal fun scanlatorFilterValue(available: Set<String>, excluded: Set<String>): String {
    val hidden = hiddenScanlatorCount(available, excluded)
    return if (hidden == 0) {
        stringResource(MR.strings.all)
    } else {
        pluralStringResource(AYMR.plurals.entry_sheet_scanlators_hidden, hidden, hidden)
    }
}

data class ChapterSample(val name: String, val number: Double, val dateUpload: Long)

@Composable
internal fun ColumnScope.ChapterSheetSortPage(
    sortingMode: Long,
    sortDescending: Boolean,
    highestNumber: Double,
    first: ChapterSample?,
    sortIsDefault: Boolean,
    onResetSort: () -> Unit,
    onSortModeChanged: (Long) -> Unit,
) {
    EntrySortPage(
        kind = EntryKind.CHAPTER,
        sortKind = chapterSortKind(sortingMode),
        sortDescending = sortDescending,
        highestNumber = highestNumber,
        firstName = first?.name,
        firstNumber = first?.number,
        isDefault = sortIsDefault,
        onReset = onResetSort,
        onSelect = { kind ->
            onSortModeChanged(
                when (kind) {
                    EntrySortKind.NUMBER -> Manga.CHAPTER_SORTING_NUMBER
                    EntrySortKind.DATE -> Manga.CHAPTER_SORTING_UPLOAD_DATE
                    EntrySortKind.SOURCE -> Manga.CHAPTER_SORTING_SOURCE
                    EntrySortKind.NAME -> Manga.CHAPTER_SORTING_ALPHABET
                },
            )
        },
    )
}

@Composable
internal fun ChapterSheetDisplayPage(
    sample: ChapterSample?,
    displayMode: Long,
    onDisplayModeChanged: (Long) -> Unit,
) {
    if (sample != null) {
        ChapterSampleRow(sample = sample, displayMode = displayMode)
    }
    val byNumber = displayMode == Manga.CHAPTER_DISPLAY_NUMBER
    val label = stringResource(AYMR.strings.entry_sheet_name_chapters_by)
    SettingsSectionLabel(label, spoken = true)
    Column(
        modifier = Modifier
            .selectableGroup()
            .semantics { contentDescription = label },
        verticalArrangement = Arrangement.spacedBy(SheetRowGap),
    ) {
        val titleExample = sample?.name?.takeIf { it.isNotBlank() }
        val numberExample = sample?.takeIf { it.number >= 0.0 }?.let {
            stringResource(MR.strings.display_mode_chapter, formatChapterNumber(it.number))
        }
        SheetChoiceRow(
            icon = SheetRowIcon(Icons.AutoMirrored.Outlined.Notes),
            text = SheetRowText(stringResource(MR.strings.show_title), detail = titleExample),
            chosen = !byNumber,
            otherTexts = emptyList(),
            actionLabel = null,
            onClick = {
                if (byNumber) onDisplayModeChanged(Manga.CHAPTER_DISPLAY_NAME)
            },
        )
        SheetChoiceRow(
            icon = SheetRowIcon(Icons.Outlined.Tag),
            text = SheetRowText(stringResource(MR.strings.show_chapter_number), detail = numberExample),
            chosen = byNumber,
            otherTexts = emptyList(),
            actionLabel = null,
            onClick = {
                if (!byNumber) onDisplayModeChanged(Manga.CHAPTER_DISPLAY_NUMBER)
            },
        )
    }
}

@Composable
private fun ChapterSampleRow(sample: ChapterSample, displayMode: Long) {
    val numberText = stringResource(MR.strings.display_mode_chapter, formatChapterNumber(sample.number))
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = SettingsItemsPaddings.Horizontal, vertical = 8.dp),
    ) {
        Text(
            text = if (displayMode == Manga.CHAPTER_DISPLAY_NUMBER || sample.name.isBlank()) {
                numberText
            } else {
                sample.name
            },
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            style = MaterialTheme.typography.bodyMedium,
        )
        if (sample.dateUpload > 0L) {
            Text(
                text = relativeDateTimeText(sample.dateUpload),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodySmall,
            )
        }
    }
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
    hiddenScanlators: Int = 0,
    fontScale: Float = 1f,
    lowContrastCover: Boolean = false,
    sheetWidthDp: Int = 411,
    sample: ChapterSample? = if (total > 0) ChapterSample("Romance Dawn", 1.0, 1_704_542_400_000L) else null,
) {
    val scanlators = (1..hiddenScanlators).map { "Scanlator $it" }.toSet()
    val filters = listOf(unreadFilter, downloadFilter)
    EntrySheetPreviewFrame(
        page = page,
        title = title,
        onResetToDefaults = {},
        fontScale = fontScale,
        lowContrastCover = lowContrastCover,
        sheetWidthDp = sheetWidthDp,
    ) { current, footer ->
        EntrySheetPageColumn(footer) {
            when (current) {
                0 -> ChapterSheetFilterPage(
                    summary = chapterFilterSummary(
                        count = ShownCount(
                            shown = if (filters.all { it == TriState.DISABLED }) total else total / 2,
                            total = total,
                        ),
                        unreadFilter = unreadFilter,
                        downloadFilter = downloadFilter,
                        bookmarkedFilter = TriState.DISABLED,
                        downloadedOnly = false,
                        range = null,
                        hiddenScanlators = hiddenScanlators,
                    ),
                    onResetFilters = {},
                    onOpenRange = {},
                    onClearRange = {},
                    unreadFilter = unreadFilter,
                    onUnreadFilterChanged = {},
                    downloadFilter = downloadFilter,
                    onDownloadFilterChanged = {},
                    bookmarkedFilter = TriState.DISABLED,
                    onBookmarkedFilterChanged = {},
                    scanlatorValue = scanlatorFilterValue(scanlators, scanlators),
                    scanlatorFilterActive = hiddenScanlators > 0,
                    onScanlatorFilterClicked = {},
                )
                1 -> ChapterSheetSortPage(
                    sortingMode = Manga.CHAPTER_SORTING_NUMBER,
                    sortDescending = false,
                    highestNumber = total.coerceAtLeast(1).toDouble(),
                    first = sample,
                    sortIsDefault = false,
                    onResetSort = {},
                    onSortModeChanged = {},
                )
                2 -> ChapterSheetDisplayPage(
                    sample = sample,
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
private fun ChapterSheetDisplayLargeText13Preview() {
    ChapterSheetPreview(page = 2, fontScale = 1.3f)
}

@PreviewLightDark
@Composable
private fun ChapterSheetDisplayLargeText20Preview() {
    ChapterSheetPreview(page = 2, fontScale = 2.0f, sheetWidthDp = 320)
}

@PreviewLightDark
@Composable
private fun ChapterSheetLowContrastCoverPreview() {
    ChapterSheetPreview(unreadFilter = TriState.ENABLED_IS, lowContrastCover = true)
}

@PreviewLightDark
@Composable
private fun ChapterSheetHiddenScanlatorPreview() {
    ChapterSheetPreview(hiddenScanlators = 1)
}

@PreviewLightDark
@Composable
private fun ChapterSheetLongTitleLargeTextPreview() {
    ChapterSheetPreview(title = previewLongTitle, fontScale = 2f, sheetWidthDp = 320)
}
