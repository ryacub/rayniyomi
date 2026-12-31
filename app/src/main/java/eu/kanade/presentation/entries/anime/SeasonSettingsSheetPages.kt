package eu.kanade.presentation.entries.anime

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.FormatListBulleted
import androidx.compose.material.icons.automirrored.outlined.Notes
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.outlined.DoneAll
import androidx.compose.material.icons.outlined.FileDownload
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.SortByAlpha
import androidx.compose.material.icons.outlined.Storage
import androidx.compose.material.icons.outlined.Tag
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import aniyomi.domain.anime.SeasonDisplayMode
import coil3.ColorImage
import coil3.compose.AsyncImagePreviewHandler
import coil3.compose.LocalAsyncImagePreviewHandler
import eu.kanade.presentation.components.CoverBadge
import eu.kanade.presentation.components.CoverBadgeStrip
import eu.kanade.presentation.components.LayoutPicture
import eu.kanade.presentation.components.LayoutTile
import eu.kanade.presentation.components.LayoutTiles
import eu.kanade.presentation.components.SheetChoiceRow
import eu.kanade.presentation.components.SheetRowGap
import eu.kanade.presentation.components.SheetRowIcon
import eu.kanade.presentation.components.SheetRowText
import eu.kanade.presentation.components.SheetSlider
import eu.kanade.presentation.components.SheetToggleRow
import eu.kanade.presentation.components.SortChoice
import eu.kanade.presentation.components.SortChoiceList
import eu.kanade.presentation.entries.components.EntryFilterHeader
import eu.kanade.presentation.entries.components.EntryFilterSummary
import eu.kanade.presentation.entries.components.EntrySheetPageColumn
import eu.kanade.presentation.entries.components.EntrySheetPreviewFrame
import eu.kanade.presentation.entries.components.EntrySortHeader
import eu.kanade.presentation.entries.components.EntryStateRow
import eu.kanade.presentation.entries.components.SeasonSortKind
import eu.kanade.presentation.entries.components.ShownCount
import eu.kanade.presentation.entries.components.activeFilterCount
import eu.kanade.presentation.entries.components.chosenWord
import eu.kanade.presentation.entries.components.entryFilterSummary
import eu.kanade.presentation.entries.components.rememberCountFormat
import eu.kanade.presentation.entries.components.rememberItemNumberFormat
import eu.kanade.presentation.entries.components.seasonSortKind
import eu.kanade.presentation.entries.components.seasonSortOrderText
import eu.kanade.presentation.entries.components.sortHeaderTitle
import eu.kanade.presentation.library.components.LibrarySheetSection
import eu.kanade.presentation.util.formatEpisodeNumber
import tachiyomi.core.common.preference.TriState
import tachiyomi.domain.entries.anime.model.Anime
import tachiyomi.i18n.MR
import tachiyomi.i18n.aniyomi.AYMR
import tachiyomi.presentation.core.i18n.stringResource

/** The first season that the list shows. It is the example of the Sort and Display pages. */
internal data class SeasonSample(val title: String, val number: Double)

/** The chosen words follow the order of the pairs on the screen. */
internal fun seasonFilterSummary(
    count: ShownCount,
    unseenFilter: TriState,
    downloadFilter: TriState,
    startedFilter: TriState,
    completedFilter: TriState,
    bookmarkedFilter: TriState,
    fillermarkedFilter: TriState,
    downloadedOnly: Boolean,
): EntryFilterSummary = entryFilterSummary(
    count = count,
    chosenWords = listOfNotNull(
        chosenWord(unseenFilter, AYMR.strings.entry_sheet_word_unseen, AYMR.strings.entry_sheet_word_seen),
        chosenWord(
            downloadFilter,
            AYMR.strings.entry_sheet_word_downloaded,
            AYMR.strings.entry_sheet_word_not_downloaded,
        ),
        chosenWord(startedFilter, AYMR.strings.entry_sheet_word_started, AYMR.strings.entry_sheet_word_not_started),
        chosenWord(
            completedFilter,
            AYMR.strings.entry_sheet_word_completed,
            AYMR.strings.entry_sheet_word_not_completed,
        ),
        chosenWord(
            bookmarkedFilter,
            AYMR.strings.entry_sheet_word_bookmarked,
            AYMR.strings.entry_sheet_word_not_bookmarked,
        ),
        chosenWord(fillermarkedFilter, AYMR.strings.entry_sheet_word_filler, AYMR.strings.entry_sheet_word_no_filler),
    ),
    downloadedOnly = downloadedOnly,
    range = null,
)

@Composable
internal fun SeasonSheetFilterPage(
    summary: EntryFilterSummary,
    onResetFilters: () -> Unit,
    unseenFilter: TriState,
    onUnseenFilterChanged: (TriState) -> Unit,
    downloadFilter: TriState,
    onDownloadFilterChanged: ((TriState) -> Unit)?,
    startedFilter: TriState,
    onStartedFilterChanged: (TriState) -> Unit,
    completedFilter: TriState,
    onCompletedFilterChanged: (TriState) -> Unit,
    bookmarkedFilter: TriState,
    onBookmarkedFilterChanged: (TriState) -> Unit,
    fillermarkedFilter: TriState,
    onFillermarkedFilterChanged: (TriState) -> Unit,
    downloadedName: String = stringResource(MR.strings.label_downloaded),
    notDownloadedName: String = stringResource(AYMR.strings.entry_sheet_not_downloaded),
) {
    Column(verticalArrangement = Arrangement.spacedBy(SheetRowGap)) {
        EntryFilterHeader(
            summary = summary,
            allShown = AYMR.plurals.entry_sheet_seasons_all_shown,
            ofTotal = AYMR.plurals.entry_sheet_of_seasons,
            onReset = onResetFilters,
        )
        EntryStateRow(
            name = stringResource(AYMR.strings.action_filter_unseen),
            oppositeName = stringResource(AYMR.strings.entry_sheet_seen),
            icon = SheetRowIcon(Icons.Outlined.VisibilityOff),
            oppositeIcon = SheetRowIcon(Icons.Outlined.Visibility),
            state = unseenFilter,
            onChange = onUnseenFilterChanged,
        )
        EntryStateRow(
            name = downloadedName,
            oppositeName = notDownloadedName,
            icon = SheetRowIcon(Icons.Outlined.FileDownload),
            oppositeIcon = SheetRowIcon(Icons.Outlined.FileDownload, crossedOut = true),
            state = downloadFilter,
            onChange = onDownloadFilterChanged,
        )
        EntryStateRow(
            name = stringResource(MR.strings.label_started),
            oppositeName = stringResource(AYMR.strings.entry_sheet_not_started),
            icon = SheetRowIcon(Icons.Outlined.PlayArrow),
            oppositeIcon = SheetRowIcon(Icons.Outlined.PlayArrow, crossedOut = true),
            state = startedFilter,
            onChange = onStartedFilterChanged,
        )
        EntryStateRow(
            name = stringResource(MR.strings.completed),
            oppositeName = stringResource(AYMR.strings.entry_sheet_not_completed),
            icon = SheetRowIcon(Icons.Outlined.DoneAll),
            oppositeIcon = SheetRowIcon(Icons.Outlined.DoneAll, crossedOut = true),
            state = completedFilter,
            onChange = onCompletedFilterChanged,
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

@Composable
internal fun SeasonSheetSortPage(
    sortingMode: Long,
    sortDescending: Boolean,
    highestNumber: Double,
    sample: SeasonSample?,
    isDefault: Boolean,
    onReset: () -> Unit,
    onSortModeChanged: (Long) -> Unit,
) {
    val itemFormat = rememberItemNumberFormat()
    EntrySortHeader(
        title = sample?.let {
            sortHeaderTitle(
                name = it.title,
                number = it.number,
                numberName = AYMR.strings.display_mode_season,
                plainNumber = formatEpisodeNumber(it.number),
            )
        },
        emptyLine = AYMR.strings.entry_sheet_no_seasons_to_show,
        isDefault = isDefault,
        onReset = onReset,
    )
    val chosenKind = seasonSortKind(sortingMode)
    val reverseLabel = stringResource(AYMR.strings.entry_sheet_reverse_order)
    val choices = SeasonSortKind.entries.map { kind ->
        val rowName = when (kind) {
            SeasonSortKind.NUMBER -> stringResource(AYMR.strings.show_season_number)
            SeasonSortKind.UPLOAD -> stringResource(AYMR.strings.entry_sheet_sort_upload_date)
            SeasonSortKind.SOURCE -> stringResource(AYMR.strings.entry_sheet_sort_source)
            SeasonSortKind.NAME -> stringResource(AYMR.strings.entry_sheet_sort_name)
            SeasonSortKind.UNSEEN -> stringResource(AYMR.strings.action_display_unseen_badge)
            SeasonSortKind.LAST_SEEN -> stringResource(AYMR.strings.action_sort_last_seen)
            SeasonSortKind.FETCHED -> stringResource(AYMR.strings.action_sort_episode_fetch_date)
        }
        val icon = when (kind) {
            SeasonSortKind.NUMBER -> Icons.Outlined.Tag
            SeasonSortKind.UPLOAD -> Icons.Outlined.CalendarToday
            SeasonSortKind.SOURCE -> Icons.AutoMirrored.Outlined.FormatListBulleted
            SeasonSortKind.NAME -> Icons.Outlined.SortByAlpha
            SeasonSortKind.UNSEEN -> Icons.Outlined.BarChart
            SeasonSortKind.LAST_SEEN -> Icons.Outlined.Visibility
            SeasonSortKind.FETCHED -> Icons.Outlined.FileDownload
        }
        val ascending = if (kind == SeasonSortKind.NUMBER) {
            stringResource(seasonSortOrderText(kind, sortDescending = false), itemFormat.format(highestNumber))
        } else {
            stringResource(seasonSortOrderText(kind, sortDescending = false))
        }
        val descending = if (kind == SeasonSortKind.NUMBER) {
            stringResource(seasonSortOrderText(kind, sortDescending = true), itemFormat.format(highestNumber))
        } else {
            stringResource(seasonSortOrderText(kind, sortDescending = true))
        }
        SortChoice(
            value = kind,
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
        selected = chosenKind,
        descending = sortDescending,
        onSelect = { onSortModeChanged(it.mode) },
    )
}

@Composable
internal fun SeasonSheetDisplayPage(
    covers: List<Any?>,
    gridMode: SeasonDisplayMode,
    onGridModeChanged: (SeasonDisplayMode) -> Unit,
    gridSize: Int,
    onGridSizeChanged: (Int) -> Unit,
    overlayDownloaded: Boolean,
    onOverlayDownloadedChanged: (Boolean) -> Unit,
    overlayUnseen: Boolean,
    onOverlayUnseenChanged: (Boolean) -> Unit,
    overlayLocal: Boolean,
    onOverlayLocalChanged: (Boolean) -> Unit,
    overlayLang: Boolean,
    onOverlayLangChanged: (Boolean) -> Unit,
    overlayContinue: Boolean,
    onOverlayContinueChanged: (Boolean) -> Unit,
    displayMode: Long,
    onDisplayModeChanged: (Long) -> Unit,
    sample: SeasonSample?,
) {
    LayoutTiles(
        label = stringResource(MR.strings.action_display_mode),
        tiles = listOf(
            LayoutTile(
                SeasonDisplayMode.CompactGrid,
                stringResource(AYMR.strings.entry_sheet_layout_compact),
                LayoutPicture.COMPACT,
            ),
            LayoutTile(
                SeasonDisplayMode.ComfortableGrid,
                stringResource(AYMR.strings.entry_sheet_layout_comfortable),
                LayoutPicture.COMFORTABLE,
            ),
            LayoutTile(
                SeasonDisplayMode.CoverOnlyGrid,
                stringResource(AYMR.strings.entry_sheet_layout_cover_only),
                LayoutPicture.COVER_ONLY,
            ),
            LayoutTile(SeasonDisplayMode.List, stringResource(MR.strings.action_display_list), LayoutPicture.LIST),
        ),
        selected = gridMode,
        covers = covers,
        onSelect = onGridModeChanged,
        modifier = Modifier.padding(horizontal = 12.dp),
    )
    val format = rememberCountFormat()
    SheetSlider(
        label = stringResource(
            if (gridMode == SeasonDisplayMode.List) {
                AYMR.strings.pref_library_rows
            } else {
                MR.strings.pref_library_columns
            },
        ),
        valueText = if (gridSize > 0) format.format(gridSize) else stringResource(MR.strings.label_auto),
        value = gridSize,
        valueRange = 0..10,
        onValueChange = onGridSizeChanged,
    )
    val downloadedName = stringResource(MR.strings.label_downloaded)
    val unseenName = stringResource(AYMR.strings.action_filter_unseen)
    val localName = stringResource(MR.strings.action_display_local_badge)
    val langName = stringResource(MR.strings.action_display_language_badge)
    val continueName = stringResource(AYMR.strings.entry_sheet_continue_button)
    LibrarySheetSection(stringResource(AYMR.strings.library_sheet_on_covers))
    CoverBadgeStrip(
        covers = covers,
        downloaded = CoverBadge(downloadedName, overlayDownloaded, onOverlayDownloadedChanged),
        unviewed = CoverBadge(unseenName, overlayUnseen, onOverlayUnseenChanged),
        local = CoverBadge(localName, overlayLocal, onOverlayLocalChanged),
        language = CoverBadge(langName, overlayLang, onOverlayLangChanged),
        continueButton = CoverBadge(continueName, overlayContinue, onOverlayContinueChanged),
    )
    Column(verticalArrangement = Arrangement.spacedBy(SheetRowGap)) {
        SheetToggleRow(
            icon = SheetRowIcon(Icons.Outlined.FileDownload),
            name = downloadedName,
            checked = overlayDownloaded,
            onToggle = { onOverlayDownloadedChanged(!overlayDownloaded) },
        )
        SheetToggleRow(
            icon = SheetRowIcon(Icons.Outlined.Visibility),
            name = unseenName,
            checked = overlayUnseen,
            onToggle = { onOverlayUnseenChanged(!overlayUnseen) },
        )
        SheetToggleRow(
            icon = SheetRowIcon(Icons.Outlined.Storage),
            name = localName,
            checked = overlayLocal,
            onToggle = { onOverlayLocalChanged(!overlayLocal) },
        )
        SheetToggleRow(
            icon = SheetRowIcon(Icons.Outlined.Language),
            name = langName,
            checked = overlayLang,
            onToggle = { onOverlayLangChanged(!overlayLang) },
        )
        SheetToggleRow(
            icon = SheetRowIcon(Icons.Outlined.PlayArrow),
            name = continueName,
            checked = overlayContinue,
            onToggle = { onOverlayContinueChanged(!overlayContinue) },
        )
    }
    val label = stringResource(AYMR.strings.entry_sheet_name_seasons_by)
    LibrarySheetSection(label)
    val byNumber = displayMode == Anime.SEASON_DISPLAY_MODE_NUMBER
    Column(
        modifier = Modifier
            .selectableGroup()
            .semantics { contentDescription = label },
        verticalArrangement = Arrangement.spacedBy(SheetRowGap),
    ) {
        SheetChoiceRow(
            icon = SheetRowIcon(Icons.AutoMirrored.Outlined.Notes),
            text = SheetRowText(
                stringResource(MR.strings.show_title),
                detail = sample?.title?.takeIf { it.isNotBlank() },
            ),
            chosen = !byNumber,
            otherTexts = emptyList(),
            actionLabel = null,
            onClick = {
                if (byNumber) onDisplayModeChanged(Anime.SEASON_DISPLAY_MODE_SOURCE)
            },
        )
        val numberExample = sample?.takeIf { it.number >= 0.0 }?.let {
            stringResource(AYMR.strings.display_mode_season, formatEpisodeNumber(it.number))
        }
        SheetChoiceRow(
            icon = SheetRowIcon(Icons.Outlined.Tag),
            text = SheetRowText(stringResource(AYMR.strings.show_season_number), detail = numberExample),
            chosen = byNumber,
            otherTexts = emptyList(),
            actionLabel = null,
            onClick = {
                if (!byNumber) onDisplayModeChanged(Anime.SEASON_DISPLAY_MODE_NUMBER)
            },
        )
    }
}

private const val PREVIEW_TITLE = "Last Train"
private const val PREVIEW_COVER = "preview-cover"

private val previewLongTitle = "A very long title of an entry that keeps going ".repeat(3).take(120)

@Composable
internal fun SeasonSheetPreview(
    page: Int = 0,
    title: String = PREVIEW_TITLE,
    total: Int = 8,
    unseenFilter: TriState = TriState.DISABLED,
    downloadFilter: TriState = TriState.DISABLED,
    startedFilter: TriState = TriState.DISABLED,
    completedFilter: TriState = TriState.DISABLED,
    bookmarkedFilter: TriState = TriState.DISABLED,
    fillermarkedFilter: TriState = TriState.DISABLED,
    downloadLocked: Boolean = false,
    noneShown: Boolean = false,
    germanDownloadedPair: Boolean = false,
    fontScale: Float = 1f,
    lowContrastCover: Boolean = false,
    sheetWidthDp: Int = 411,
    missingCover: Boolean = false,
    sortingMode: Long = Anime.SEASON_SORT_SEASON,
    sortDescending: Boolean = false,
    gridMode: SeasonDisplayMode = SeasonDisplayMode.CompactGrid,
    sample: SeasonSample? = SeasonSample("Last Train II", 2.0).takeIf { total > 0 && !noneShown },
) {
    val filters = listOf(
        unseenFilter,
        downloadFilter,
        startedFilter,
        completedFilter,
        bookmarkedFilter,
        fillermarkedFilter,
    )
    EntrySheetPreviewFrame(
        page = page,
        title = title,
        fontScale = fontScale,
        lowContrastCover = lowContrastCover,
        sheetWidthDp = sheetWidthDp,
    ) { current, footer ->
        // A flat color stands for the cover, so a preview makes no network call.
        val coverColor = if (missingCover) {
            Color.Transparent.toArgb()
        } else {
            MaterialTheme.colorScheme.primaryContainer.toArgb()
        }
        CompositionLocalProvider(
            LocalInspectionMode provides true,
            LocalAsyncImagePreviewHandler provides AsyncImagePreviewHandler { ColorImage(coverColor) },
        ) {
            EntrySheetPageColumn(footer) {
                when (current) {
                    0 -> SeasonSheetFilterPage(
                        summary = seasonFilterSummary(
                            count = ShownCount(shown = if (noneShown) 0 else total, total = total),
                            unseenFilter = unseenFilter,
                            downloadFilter = downloadFilter,
                            startedFilter = startedFilter,
                            completedFilter = completedFilter,
                            bookmarkedFilter = bookmarkedFilter,
                            fillermarkedFilter = fillermarkedFilter,
                            downloadedOnly = downloadLocked,
                        ),
                        onResetFilters = {},
                        unseenFilter = unseenFilter,
                        onUnseenFilterChanged = {},
                        downloadFilter = downloadFilter,
                        onDownloadFilterChanged = if (downloadLocked) null else ({}),
                        startedFilter = startedFilter,
                        onStartedFilterChanged = {},
                        completedFilter = completedFilter,
                        onCompletedFilterChanged = {},
                        bookmarkedFilter = bookmarkedFilter,
                        onBookmarkedFilterChanged = {},
                        fillermarkedFilter = fillermarkedFilter,
                        onFillermarkedFilterChanged = {},
                        downloadedName = if (germanDownloadedPair) {
                            "Heruntergeladen"
                        } else {
                            stringResource(MR.strings.label_downloaded)
                        },
                        notDownloadedName = if (germanDownloadedPair) {
                            "Nicht heruntergeladen"
                        } else {
                            stringResource(AYMR.strings.entry_sheet_not_downloaded)
                        },
                    )
                    1 -> SeasonSheetSortPage(
                        sortingMode = sortingMode,
                        sortDescending = sortDescending,
                        highestNumber = total.coerceAtLeast(1).toDouble(),
                        sample = sample,
                        isDefault = false,
                        onReset = {},
                        onSortModeChanged = {},
                    )
                    2 -> SeasonSheetDisplayPage(
                        covers = listOfNotNull(PREVIEW_COVER.takeUnless { missingCover }),
                        gridMode = gridMode,
                        onGridModeChanged = {},
                        gridSize = 0,
                        onGridSizeChanged = {},
                        overlayDownloaded = true,
                        onOverlayDownloadedChanged = {},
                        overlayUnseen = true,
                        onOverlayUnseenChanged = {},
                        overlayLocal = true,
                        onOverlayLocalChanged = {},
                        overlayLang = false,
                        onOverlayLangChanged = {},
                        overlayContinue = true,
                        onOverlayContinueChanged = {},
                        displayMode = Anime.SEASON_DISPLAY_MODE_SOURCE,
                        onDisplayModeChanged = {},
                        sample = sample,
                    )
                }
            }
        }
    }
}

@PreviewLightDark
@Composable
private fun SeasonSheetEmptyPreview() {
    SeasonSheetPreview(total = 0)
}

@PreviewLightDark
@Composable
private fun SeasonSheetLongTitlePreview() {
    SeasonSheetPreview(title = previewLongTitle)
}

@PreviewLightDark
@Composable
private fun SeasonSheetMissingCoverPreview() {
    SeasonSheetPreview(page = 2, missingCover = true)
}

@PreviewLightDark
@Composable
private fun SeasonSheetFilterNonePreview() {
    SeasonSheetPreview()
}

@PreviewLightDark
@Composable
private fun SeasonSheetFilterLeftPreview() {
    SeasonSheetPreview(unseenFilter = TriState.ENABLED_IS)
}

@PreviewLightDark
@Composable
private fun SeasonSheetFilterRightPreview() {
    SeasonSheetPreview(completedFilter = TriState.ENABLED_NOT)
}

@PreviewLightDark
@Composable
private fun SeasonSheetLockedPreview() {
    SeasonSheetPreview(downloadFilter = TriState.ENABLED_IS, downloadLocked = true)
}

@PreviewLightDark
@Composable
private fun SeasonSheetNoneMatchPreview() {
    SeasonSheetPreview(
        unseenFilter = TriState.ENABLED_IS,
        completedFilter = TriState.ENABLED_IS,
        noneShown = true,
    )
}

@PreviewLightDark
@Composable
private fun SeasonSheetGerman320Preview() {
    SeasonSheetPreview(germanDownloadedPair = true, sheetWidthDp = 320)
}

@PreviewLightDark
@Composable
private fun SeasonSheetGerman360Preview() {
    SeasonSheetPreview(germanDownloadedPair = true, sheetWidthDp = 360)
}

@PreviewLightDark
@Composable
private fun SeasonSheetLargeText13Preview() {
    SeasonSheetPreview(unseenFilter = TriState.ENABLED_IS, fontScale = 1.3f)
}

@PreviewLightDark
@Composable
private fun SeasonSheetLargeText15Preview() {
    SeasonSheetPreview(unseenFilter = TriState.ENABLED_IS, fontScale = 1.5f)
}

@PreviewLightDark
@Composable
private fun SeasonSheetLargeText20Preview() {
    SeasonSheetPreview(unseenFilter = TriState.ENABLED_IS, fontScale = 2f)
}

@PreviewLightDark
@Composable
private fun SeasonSheetSortDescendingPreview() {
    SeasonSheetPreview(page = 1, sortDescending = true, sample = SeasonSample("Last Train VIII", 8.0))
}

@PreviewLightDark
@Composable
private fun SeasonSheetSortUnseenPreview() {
    SeasonSheetPreview(page = 1, sortingMode = Anime.SEASON_SORT_COUNT)
}

@PreviewLightDark
@Composable
private fun SeasonSheetSortEmptyPreview() {
    SeasonSheetPreview(page = 1, total = 0)
}

@PreviewLightDark
@Composable
private fun SeasonSheetSortLargeText13Preview() {
    SeasonSheetPreview(page = 1, fontScale = 1.3f, sample = SeasonSample("Last Train", 1.0))
}

@PreviewLightDark
@Composable
private fun SeasonSheetSortLargeText20Preview() {
    SeasonSheetPreview(
        page = 1,
        fontScale = 2f,
        sheetWidthDp = 320,
        sample = SeasonSample("Last Train", 1.0),
    )
}

@PreviewLightDark
@Composable
private fun SeasonSheetDisplayGridPreview() {
    SeasonSheetPreview(page = 2)
}

@PreviewLightDark
@Composable
private fun SeasonSheetDisplayListPreview() {
    SeasonSheetPreview(page = 2, gridMode = SeasonDisplayMode.List)
}

@PreviewLightDark
@Composable
private fun SeasonSheetDisplayLargeText13Preview() {
    SeasonSheetPreview(page = 2, fontScale = 1.3f)
}

@PreviewLightDark
@Composable
private fun SeasonSheetDisplayLargeText20Preview() {
    SeasonSheetPreview(page = 2, fontScale = 2f, sheetWidthDp = 320)
}

@PreviewLightDark
@Composable
private fun SeasonSheetLowContrastCoverPreview() {
    SeasonSheetPreview(page = 2, lowContrastCover = true)
}
