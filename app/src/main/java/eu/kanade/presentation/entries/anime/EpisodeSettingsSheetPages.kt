package eu.kanade.presentation.entries.anime

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Notes
import androidx.compose.material.icons.automirrored.outlined.Subject
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.FileDownload
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.Tag
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.crossfade
import eu.kanade.presentation.components.RangeDraft
import eu.kanade.presentation.components.SettingsSectionLabel
import eu.kanade.presentation.components.SheetChoiceRow
import eu.kanade.presentation.components.SheetRowGap
import eu.kanade.presentation.components.SheetRowIcon
import eu.kanade.presentation.components.SheetRowText
import eu.kanade.presentation.components.SheetToggleRow
import eu.kanade.presentation.entries.components.EntryFilterHeader
import eu.kanade.presentation.entries.components.EntryFilterSummary
import eu.kanade.presentation.entries.components.EntryKind
import eu.kanade.presentation.entries.components.EntryRangePage
import eu.kanade.presentation.entries.components.EntryRangeRow
import eu.kanade.presentation.entries.components.EntrySheetPageColumn
import eu.kanade.presentation.entries.components.EntrySheetPreviewFrame
import eu.kanade.presentation.entries.components.EntrySortKind
import eu.kanade.presentation.entries.components.EntrySortPage
import eu.kanade.presentation.entries.components.EntryStateRow
import eu.kanade.presentation.entries.components.RangeRows
import eu.kanade.presentation.entries.components.ShownCount
import eu.kanade.presentation.entries.components.activeFilterCount
import eu.kanade.presentation.entries.components.chosenWord
import eu.kanade.presentation.entries.components.entryFilterSummary
import eu.kanade.presentation.entries.components.episodeSortKind
import eu.kanade.presentation.entries.components.rememberCountFormat
import eu.kanade.presentation.library.components.LibrarySheetSection
import eu.kanade.presentation.util.formatEpisodeNumber
import eu.kanade.tachiyomi.ui.entries.common.EntryNumberRange
import tachiyomi.core.common.preference.TriState
import tachiyomi.domain.entries.anime.model.Anime
import tachiyomi.i18n.MR
import tachiyomi.i18n.aniyomi.AYMR
import tachiyomi.presentation.core.components.SettingsItemsPaddings
import tachiyomi.presentation.core.i18n.stringResource

internal data class EpisodeSample(val name: String, val number: Double, val previewUrl: String?)

@Composable
internal fun EpisodeSheetFilterPage(
    summary: EntryFilterSummary,
    onResetFilters: () -> Unit,
    onOpenRange: () -> Unit,
    onClearRange: () -> Unit,
    unseenFilter: TriState,
    onUnseenFilterChanged: (TriState) -> Unit,
    downloadFilter: TriState,
    onDownloadFilterChanged: ((TriState) -> Unit)?,
    bookmarkedFilter: TriState,
    onBookmarkedFilterChanged: (TriState) -> Unit,
    fillermarkedFilter: TriState,
    onFillermarkedFilterChanged: (TriState) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(SheetRowGap)) {
        EntryFilterHeader(kind = EntryKind.EPISODE, summary = summary, onReset = onResetFilters)
        EntryRangeRow(kind = EntryKind.EPISODE, summary = summary, onOpen = onOpenRange, onClear = onClearRange)
        EntryStateRow(
            name = stringResource(AYMR.strings.action_filter_unseen),
            oppositeName = stringResource(AYMR.strings.entry_sheet_seen),
            icon = SheetRowIcon(Icons.Outlined.VisibilityOff),
            oppositeIcon = SheetRowIcon(Icons.Outlined.Visibility),
            state = unseenFilter,
            onChange = onUnseenFilterChanged,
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
        EntryStateRow(
            name = stringResource(AYMR.strings.filler),
            oppositeName = stringResource(AYMR.strings.entry_sheet_no_filler),
            icon = SheetRowIcon(Icons.Outlined.Flag),
            oppositeIcon = SheetRowIcon(Icons.Outlined.Flag, crossedOut = true),
            state = fillermarkedFilter,
            onChange = onFillermarkedFilterChanged,
        )
    }
}

/** The chosen words follow the order of the pairs on the screen. */
internal fun episodeFilterSummary(
    count: ShownCount,
    unseenFilter: TriState,
    downloadFilter: TriState,
    bookmarkedFilter: TriState,
    fillermarkedFilter: TriState,
    downloadedOnly: Boolean,
    range: EntryNumberRange?,
): EntryFilterSummary = entryFilterSummary(
    count = count,
    chosenWords = listOfNotNull(
        chosenWord(unseenFilter, AYMR.strings.entry_sheet_word_unseen, AYMR.strings.entry_sheet_word_seen),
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
        chosenWord(fillermarkedFilter, AYMR.strings.entry_sheet_word_filler, AYMR.strings.entry_sheet_word_no_filler),
    ),
    downloadedOnly = downloadedOnly,
    range = range,
)

@Composable
internal fun ColumnScope.EpisodeSheetSortPage(
    sortingMode: Long,
    sortDescending: Boolean,
    highestNumber: Double,
    first: EpisodeSample?,
    sortIsDefault: Boolean,
    onResetSort: () -> Unit,
    onSortModeChanged: (Long) -> Unit,
) {
    EntrySortPage(
        kind = EntryKind.EPISODE,
        sortKind = episodeSortKind(sortingMode),
        sortDescending = sortDescending,
        highestNumber = highestNumber,
        firstName = first?.name,
        firstNumber = first?.number,
        isDefault = sortIsDefault,
        onReset = onResetSort,
        onSelect = { kind ->
            onSortModeChanged(
                when (kind) {
                    EntrySortKind.NUMBER -> Anime.EPISODE_SORTING_NUMBER
                    EntrySortKind.DATE -> Anime.EPISODE_SORTING_UPLOAD_DATE
                    EntrySortKind.SOURCE -> Anime.EPISODE_SORTING_SOURCE
                    EntrySortKind.NAME -> Anime.EPISODE_SORTING_ALPHABET
                },
            )
        },
    )
}

@Composable
internal fun EpisodeSheetDisplayPage(
    sample: EpisodeSample?,
    displayMode: Long,
    onDisplayModeChanged: (Long) -> Unit,
    showPreviews: Boolean,
    onShowPreviewsEnabled: (Long) -> Unit,
    showSummaries: Boolean,
    onShowSummariesEnabled: (Long) -> Unit,
) {
    val byNumber = displayMode == Anime.EPISODE_DISPLAY_NUMBER
    if (sample != null) {
        SampleRow(sample = sample, byNumber = byNumber, showThumbnail = showPreviews)
    }
    val label = stringResource(AYMR.strings.entry_sheet_name_episodes_by)
    SettingsSectionLabel(label, spoken = true)
    Column(
        modifier = Modifier
            .selectableGroup()
            .semantics { contentDescription = label },
        verticalArrangement = Arrangement.spacedBy(SheetRowGap),
    ) {
        val titleExample = sample?.name?.takeIf { it.isNotBlank() }
        val numberExample = sample?.takeIf { it.number >= 0.0 }?.let {
            stringResource(AYMR.strings.display_mode_episode, formatEpisodeNumber(it.number))
        }
        SheetChoiceRow(
            icon = SheetRowIcon(Icons.AutoMirrored.Outlined.Notes),
            text = SheetRowText(stringResource(MR.strings.show_title), detail = titleExample),
            chosen = !byNumber,
            otherTexts = emptyList(),
            actionLabel = null,
            onClick = {
                if (byNumber) onDisplayModeChanged(Anime.EPISODE_DISPLAY_NAME)
            },
        )
        SheetChoiceRow(
            icon = SheetRowIcon(Icons.Outlined.Tag),
            text = SheetRowText(stringResource(AYMR.strings.show_episode_number), detail = numberExample),
            chosen = byNumber,
            otherTexts = emptyList(),
            actionLabel = null,
            onClick = {
                if (!byNumber) onDisplayModeChanged(Anime.EPISODE_DISPLAY_NUMBER)
            },
        )
    }
    LibrarySheetSection(stringResource(AYMR.strings.entry_sheet_show))
    val showPreviewsFlag = if (showPreviews) Anime.EPISODE_SHOW_NOT_PREVIEWS else Anime.EPISODE_SHOW_PREVIEWS
    val showSummariesFlag = if (showSummaries) Anime.EPISODE_SHOW_NOT_SUMMARIES else Anime.EPISODE_SHOW_SUMMARIES
    Column(verticalArrangement = Arrangement.spacedBy(SheetRowGap)) {
        SheetToggleRow(
            icon = SheetRowIcon(Icons.Outlined.Image),
            name = stringResource(AYMR.strings.entry_sheet_thumbnails),
            checked = showPreviews,
            onToggle = { onShowPreviewsEnabled(showPreviewsFlag) },
        )
        SheetToggleRow(
            icon = SheetRowIcon(Icons.AutoMirrored.Outlined.Subject),
            name = stringResource(AYMR.strings.entry_sheet_summaries),
            checked = showSummaries,
            onToggle = { onShowSummariesEnabled(showSummariesFlag) },
        )
    }
}

@Composable
private fun SampleRow(
    sample: EpisodeSample,
    byNumber: Boolean,
    showThumbnail: Boolean,
) {
    val numberName = stringResource(AYMR.strings.display_mode_episode, formatEpisodeNumber(sample.number))
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = SettingsItemsPaddings.Horizontal, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (showThumbnail) {
            Box(
                modifier = Modifier
                    .size(width = 96.dp, height = 54.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainerHighest),
            ) {
                if (!sample.previewUrl.isNullOrBlank()) {
                    AsyncImage(
                        model = ImageRequest.Builder(LocalContext.current)
                            .data(sample.previewUrl)
                            .crossfade(true)
                            .build(),
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            }
        }
        Column(Modifier.weight(1f)) {
            Text(
                text = if (byNumber) numberName else sample.name,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.bodyMedium,
            )
            // An entry with no number has -1. Only number mode shows it, as the episode list does.
            if (byNumber || sample.number >= 0.0) {
                Text(
                    text = if (byNumber) sample.name else numberName,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        }
    }
}

private const val PREVIEW_TITLE = "One Piece"

private val previewLongTitle = "A very long title of an entry that keeps going ".repeat(3).take(120)

private class PreviewEpisode(number: Int) {
    val seen = number % 3 == 0
    val downloaded = number % 4 == 0
    val bookmarked = number % 5 == 0
    val filler = number % 12 == 0
}

private fun TriState.allows(isFirst: Boolean) = this == TriState.DISABLED || (this == TriState.ENABLED_IS) == isFirst

@Composable
internal fun EpisodeSheetPreview(
    page: Int = 0,
    title: String = PREVIEW_TITLE,
    total: Int = 12,
    unseenFilter: TriState = TriState.DISABLED,
    downloadFilter: TriState = TriState.DISABLED,
    downloadLocked: Boolean = false,
    range: EntryNumberRange? = null,
    rangeDraft: RangeDraft? = null,
    fontScale: Float = 1f,
    coverHue: Float? = null,
    sheetWidthDp: Int = 411,
    sortingMode: Long = Anime.EPISODE_SORTING_NUMBER,
    sortDescending: Boolean = false,
    sample: EpisodeSample? = EpisodeSample(
        name = if (title == PREVIEW_TITLE) "Romance Dawn" else title,
        number = 1.0,
        previewUrl = null,
    ).takeIf { total > 0 },
    displayMode: Long = Anime.EPISODE_DISPLAY_NAME,
    showSummaries: Boolean = false,
) {
    val episodes = (1..total).associateWith { PreviewEpisode(it) }
    val rows = RangeRows(
        all = episodes.keys.map { it.toDouble() },
        beforeRange = episodes
            .filterValues { unseenFilter.allows(!it.seen) && downloadFilter.allows(it.downloaded) }
            .keys
            .map { it.toDouble() },
    )
    EntrySheetPreviewFrame(
        page = page,
        title = title,
        fontScale = fontScale,
        coverHue = coverHue,
        sheetWidthDp = sheetWidthDp,
        coverPage = rangeDraft?.let { draft ->
            {
                EntryRangePage(
                    kind = EntryKind.EPISODE,
                    rows = rows,
                    draft = draft,
                    onDraftChange = {},
                    onClose = {},
                    onRangeChanged = {},
                )
            }
        },
    ) { current, footer ->
        EntrySheetPageColumn(footer) {
            when (current) {
                0 -> EpisodeSheetFilterPage(
                    summary = episodeFilterSummary(
                        count = ShownCount(
                            shown = rows.beforeRange.count { range == null || it in range },
                            total = total,
                        ),
                        unseenFilter = unseenFilter,
                        downloadFilter = downloadFilter,
                        bookmarkedFilter = TriState.DISABLED,
                        fillermarkedFilter = TriState.DISABLED,
                        downloadedOnly = downloadLocked,
                        range = range,
                    ),
                    onResetFilters = {},
                    onOpenRange = {},
                    onClearRange = {},
                    unseenFilter = unseenFilter,
                    onUnseenFilterChanged = {},
                    downloadFilter = downloadFilter,
                    onDownloadFilterChanged = if (downloadLocked) null else ({}),
                    bookmarkedFilter = TriState.DISABLED,
                    onBookmarkedFilterChanged = {},
                    fillermarkedFilter = TriState.DISABLED,
                    onFillermarkedFilterChanged = {},
                )
                1 -> EpisodeSheetSortPage(
                    sortingMode = sortingMode,
                    sortDescending = sortDescending,
                    highestNumber = total.coerceAtLeast(1).toDouble(),
                    first = sample,
                    sortIsDefault = false,
                    onResetSort = {},
                    onSortModeChanged = {},
                )
                2 -> EpisodeSheetDisplayPage(
                    sample = sample,
                    displayMode = displayMode,
                    onDisplayModeChanged = {},
                    showPreviews = true,
                    onShowPreviewsEnabled = {},
                    showSummaries = showSummaries,
                    onShowSummariesEnabled = {},
                )
            }
        }
    }
}

@PreviewLightDark
@Composable
private fun EpisodeSheetEmptyPreview() {
    EpisodeSheetPreview(total = 0)
}

@PreviewLightDark
@Composable
private fun EpisodeSheetTwelvePreview() {
    EpisodeSheetPreview()
}

@PreviewLightDark
@Composable
private fun EpisodeSheetLongTitlePreview() {
    EpisodeSheetPreview(page = 2, title = previewLongTitle)
}

@PreviewLightDark
@Composable
private fun EpisodeSheetFilterStatesPreview() {
    EpisodeSheetPreview(unseenFilter = TriState.ENABLED_IS, downloadFilter = TriState.ENABLED_NOT)
}

@PreviewLightDark
@Composable
private fun EpisodeSheetFilterStatesLargeTextPreview() {
    EpisodeSheetPreview(
        unseenFilter = TriState.ENABLED_IS,
        downloadFilter = TriState.ENABLED_NOT,
        fontScale = 1.3f,
    )
}

@PreviewLightDark
@Composable
private fun EpisodeSheetLockedPreview() {
    EpisodeSheetPreview(downloadFilter = TriState.ENABLED_IS, downloadLocked = true)
}

@PreviewLightDark
@Composable
private fun EpisodeSheetSortPreview() {
    EpisodeSheetPreview(page = 1)
}

@PreviewLightDark
@Composable
private fun EpisodeSheetSortDescendingPreview() {
    EpisodeSheetPreview(
        page = 1,
        total = 1_100,
        sortingMode = Anime.EPISODE_SORTING_NUMBER,
        sortDescending = true,
        sample = EpisodeSample("Romance Dawn", 1100.0, null),
    )
}

@PreviewLightDark
@Composable
private fun EpisodeSheetSortEmptyPreview() {
    EpisodeSheetPreview(page = 1, total = 0)
}

@PreviewLightDark
@Composable
private fun EpisodeSheetSortLongNamePreview() {
    EpisodeSheetPreview(page = 1, sample = EpisodeSample(previewLongTitle, -1.0, null))
}

@PreviewLightDark
@Composable
private fun EpisodeSheetSortLargeText13Preview() {
    EpisodeSheetPreview(page = 1, fontScale = 1.3f)
}

@PreviewLightDark
@Composable
private fun EpisodeSheetSortLargeText20Preview() {
    EpisodeSheetPreview(page = 1, fontScale = 2.0f, sheetWidthDp = 320)
}

@PreviewLightDark
@Composable
private fun EpisodeSheetDisplayNumberPreview() {
    EpisodeSheetPreview(
        page = 2,
        displayMode = Anime.EPISODE_DISPLAY_NUMBER,
        showSummaries = true,
    )
}

@PreviewLightDark
@Composable
private fun EpisodeSheetDisplayEmptyPreview() {
    EpisodeSheetPreview(page = 2, total = 0)
}

@PreviewLightDark
@Composable
private fun EpisodeSheetDisplayLargeText13Preview() {
    EpisodeSheetPreview(page = 2, fontScale = 1.3f)
}

@PreviewLightDark
@Composable
private fun EpisodeSheetDisplayLargeText20Preview() {
    EpisodeSheetPreview(page = 2, fontScale = 2.0f, sheetWidthDp = 320)
}

@PreviewLightDark
@Composable
private fun EpisodeSheetDisplayNoCoverPreview() {
    EpisodeSheetPreview(page = 2)
}

@PreviewLightDark
@Composable
private fun EpisodeSheetCoverColorsPreview() {
    EpisodeSheetPreview(
        unseenFilter = TriState.ENABLED_IS,
        downloadFilter = TriState.ENABLED_IS,
        downloadLocked = true,
        coverHue = 220f,
    )
}

@PreviewLightDark
@Composable
private fun EpisodeSheetRangeOffPreview() {
    EpisodeSheetPreview(total = 1_100)
}

@PreviewLightDark
@Composable
private fun EpisodeSheetRangeOnPreview() {
    EpisodeSheetPreview(total = 1_100, range = EntryNumberRange(801, 900))
}

@PreviewLightDark
@Composable
private fun EpisodeSheetNoneMatchPreview() {
    EpisodeSheetPreview(total = 2, unseenFilter = TriState.ENABLED_NOT, downloadFilter = TriState.ENABLED_IS)
}

@PreviewLightDark
@Composable
private fun EpisodeSheetLargeText15Preview() {
    EpisodeSheetPreview(
        unseenFilter = TriState.ENABLED_IS,
        downloadFilter = TriState.ENABLED_NOT,
        fontScale = 1.5f,
    )
}

@PreviewLightDark
@Composable
private fun EpisodeSheetLargeText20Preview() {
    EpisodeSheetPreview(
        unseenFilter = TriState.ENABLED_IS,
        downloadFilter = TriState.ENABLED_NOT,
        fontScale = 2f,
        sheetWidthDp = 320,
    )
}

@PreviewLightDark
@Composable
private fun EpisodeSheetRangePageChosenBlockPreview() {
    EpisodeSheetPreview(total = 1_100, rangeDraft = RangeDraft("801", "900"))
}

@PreviewLightDark
@Composable
private fun EpisodeSheetRangePageEmptyRangePreview() {
    EpisodeSheetPreview(total = 1_100, rangeDraft = RangeDraft(from = "2000"))
}

@PreviewLightDark
@Composable
private fun EpisodeSheetRangePageHiddenByFiltersPreview() {
    EpisodeSheetPreview(total = 1_100, unseenFilter = TriState.ENABLED_IS, rangeDraft = RangeDraft("3", "3"))
}

@PreviewLightDark
@Composable
private fun EpisodeSheetRangePageLargeTextPreview() {
    EpisodeSheetPreview(total = 1_100, rangeDraft = RangeDraft("801", "900"), fontScale = 2f, sheetWidthDp = 320)
}
