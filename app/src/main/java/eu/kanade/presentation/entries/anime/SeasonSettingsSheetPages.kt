package eu.kanade.presentation.entries.anime

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.FormatListBulleted
import androidx.compose.material.icons.automirrored.outlined.Notes
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.outlined.DoneAll
import androidx.compose.material.icons.outlined.FileDownload
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.SortByAlpha
import androidx.compose.material.icons.outlined.Tag
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import aniyomi.domain.anime.SeasonDisplayMode
import coil3.ColorImage
import coil3.compose.AsyncImagePreviewHandler
import coil3.compose.LocalAsyncImagePreviewHandler
import eu.kanade.presentation.components.CoverCard
import eu.kanade.presentation.components.CoverCardMark
import eu.kanade.presentation.components.CoverCardRow
import eu.kanade.presentation.components.FilterHalf
import eu.kanade.presentation.components.FilterPair
import eu.kanade.presentation.components.LayoutPicture
import eu.kanade.presentation.components.LayoutTile
import eu.kanade.presentation.components.LayoutTiles
import eu.kanade.presentation.components.SheetNameChoice
import eu.kanade.presentation.components.SheetNamePair
import eu.kanade.presentation.components.SheetSlider
import eu.kanade.presentation.components.SheetSwitchRow
import eu.kanade.presentation.entries.components.EntryFilterHeader
import eu.kanade.presentation.entries.components.EntryFilterSummary
import eu.kanade.presentation.entries.components.EntrySheetPageColumn
import eu.kanade.presentation.entries.components.EntrySheetPreviewFrame
import eu.kanade.presentation.entries.components.EntrySortHeader
import eu.kanade.presentation.entries.components.EntrySortRow
import eu.kanade.presentation.entries.components.EntrySortRows
import eu.kanade.presentation.entries.components.HalfCounts
import eu.kanade.presentation.entries.components.SeasonHalfCounts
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
import eu.kanade.presentation.library.components.DownloadsBadge
import eu.kanade.presentation.library.components.LanguageBadge
import eu.kanade.presentation.library.components.UnviewedBadge
import eu.kanade.presentation.util.formatEpisodeNumber
import tachiyomi.core.common.preference.TriState
import tachiyomi.domain.entries.anime.model.Anime
import tachiyomi.i18n.MR
import tachiyomi.i18n.aniyomi.AYMR
import tachiyomi.presentation.core.i18n.stringResource

/** The first season that the list shows. It is the example of the Sort and Display pages. */
internal data class SeasonSample(val title: String, val number: Double)

// The card shows these numbers because a real count can be 0, and a badge at 0 draws nothing.
private const val SAMPLE_DOWNLOADS = 3L
private const val SAMPLE_UNSEEN = 12L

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
internal fun ColumnScope.SeasonSheetFilterPage(
    summary: EntryFilterSummary,
    counts: SeasonHalfCounts,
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
    EntryFilterHeader(
        summary = summary,
        allShown = AYMR.plurals.entry_sheet_seasons_all_shown,
        ofTotal = AYMR.plurals.entry_sheet_of_seasons,
        onReset = onResetFilters,
    )
    SeasonPair(
        firstName = stringResource(AYMR.strings.action_filter_unseen),
        secondName = stringResource(AYMR.strings.entry_sheet_seen),
        icon = Icons.Outlined.VisibilityOff,
        secondIcon = Icons.Outlined.Visibility,
        crossSecond = false,
        counts = counts.unseen,
        state = unseenFilter,
        onChange = onUnseenFilterChanged,
    )
    SeasonPair(
        firstName = downloadedName,
        secondName = notDownloadedName,
        icon = Icons.Outlined.FileDownload,
        counts = counts.downloaded,
        state = downloadFilter,
        onChange = onDownloadFilterChanged,
    )
    SeasonPair(
        firstName = stringResource(MR.strings.label_started),
        secondName = stringResource(AYMR.strings.entry_sheet_not_started),
        icon = Icons.Outlined.PlayArrow,
        counts = counts.started,
        state = startedFilter,
        onChange = onStartedFilterChanged,
    )
    SeasonPair(
        firstName = stringResource(MR.strings.completed),
        secondName = stringResource(AYMR.strings.entry_sheet_not_completed),
        icon = Icons.Outlined.DoneAll,
        counts = counts.completed,
        state = completedFilter,
        onChange = onCompletedFilterChanged,
    )
    SeasonPair(
        firstName = stringResource(MR.strings.action_filter_bookmarked),
        secondName = stringResource(AYMR.strings.entry_sheet_not_bookmarked),
        icon = Icons.Outlined.BookmarkBorder,
        counts = counts.bookmarked,
        state = bookmarkedFilter,
        onChange = onBookmarkedFilterChanged,
    )
    SeasonPair(
        firstName = stringResource(AYMR.strings.filler),
        secondName = stringResource(AYMR.strings.entry_sheet_no_filler),
        icon = Icons.Outlined.Flag,
        counts = counts.filler,
        state = fillermarkedFilter,
        onChange = onFillermarkedFilterChanged,
    )
}

@Composable
private fun SeasonPair(
    firstName: String,
    secondName: String,
    icon: ImageVector,
    counts: HalfCounts,
    state: TriState,
    onChange: ((TriState) -> Unit)?,
    secondIcon: ImageVector = icon,
    crossSecond: Boolean = true,
) {
    val format = rememberCountFormat()
    FilterPair(
        first = FilterHalf(name = firstName, icon = icon, crossedOut = false, count = format.format(counts.first)),
        second = FilterHalf(
            name = secondName,
            icon = secondIcon,
            crossedOut = crossSecond,
            count = format.format(counts.second),
        ),
        state = state,
        onChange = onChange,
    )
}

@Composable
internal fun ColumnScope.SeasonSheetSortPage(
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
    val rows = SeasonSortKind.entries.map { kind ->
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
        val order = seasonSortOrderText(kind, sortDescending)
        EntrySortRow(
            name = rowName,
            icon = icon,
            orderText = if (kind == SeasonSortKind.NUMBER) {
                stringResource(order, itemFormat.format(highestNumber))
            } else {
                stringResource(order)
            },
            chosen = kind == chosenKind,
            onSelect = { onSortModeChanged(kind.mode) },
        )
    }
    EntrySortRows(rows)
}

@Composable
internal fun ColumnScope.SeasonSheetDisplayPage(
    cover: Any?,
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
        covers = listOf(cover),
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
    val languageName = stringResource(MR.strings.action_display_language_badge)
    val continueName = stringResource(AYMR.strings.entry_sheet_continue_button)
    val language = LocalConfiguration.current.locales[0].language
    CoverCardRow(
        modifier = Modifier.padding(horizontal = 12.dp),
        card = {
            CoverCard(
                cover = cover,
                startBadges = if (overlayDownloaded || overlayUnseen) {
                    {
                        if (overlayDownloaded) {
                            CoverCardMark(downloadedName) { DownloadsBadge(SAMPLE_DOWNLOADS) }
                        }
                        if (overlayUnseen) {
                            CoverCardMark(unseenName) { UnviewedBadge(SAMPLE_UNSEEN) }
                        }
                    }
                } else {
                    null
                },
                endBadges = if (overlayLocal || overlayLang) {
                    {
                        if (overlayLocal) {
                            CoverCardMark(localName) { LanguageBadge(isLocal = true, sourceLanguage = "") }
                        }
                        if (overlayLang) {
                            CoverCardMark(languageName) {
                                LanguageBadge(isLocal = false, sourceLanguage = language)
                            }
                        }
                    }
                } else {
                    null
                },
                action = if (overlayContinue) {
                    { CoverCardMark(continueName) { ContinueMark() } }
                } else {
                    null
                },
            )
        },
    ) {
        BadgeRow(downloadedName, overlayDownloaded, onOverlayDownloadedChanged)
        BadgeRow(unseenName, overlayUnseen, onOverlayUnseenChanged)
        BadgeRow(localName, overlayLocal, onOverlayLocalChanged)
        BadgeRow(languageName, overlayLang, onOverlayLangChanged)
        BadgeRow(continueName, overlayContinue, onOverlayContinueChanged)
    }

    SheetNamePair(
        label = stringResource(AYMR.strings.entry_sheet_name_seasons_by),
        first = SheetNameChoice(
            name = stringResource(MR.strings.show_title),
            icon = Icons.AutoMirrored.Outlined.Notes,
            example = sample?.title,
        ),
        second = SheetNameChoice(
            name = stringResource(AYMR.strings.show_season_number),
            icon = Icons.Outlined.Tag,
            example = if (sample != null && sample.number >= 0.0) {
                stringResource(AYMR.strings.display_mode_season, formatEpisodeNumber(sample.number))
            } else {
                null
            },
        ),
        firstSelected = displayMode != Anime.SEASON_DISPLAY_MODE_NUMBER,
        onSelect = { first ->
            onDisplayModeChanged(
                if (first) Anime.SEASON_DISPLAY_MODE_SOURCE else Anime.SEASON_DISPLAY_MODE_NUMBER,
            )
        },
    )
}

@Composable
private fun BadgeRow(name: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    SheetSwitchRow(
        name = name,
        icon = null,
        checked = checked,
        onToggle = { onCheckedChange(!checked) },
        modifier = Modifier.fillMaxWidth(),
        minHeight = 48.dp,
    )
}

/** The continue button of a library cover, drawn without a tap action. */
@Composable
private fun ContinueMark() {
    Box(
        modifier = Modifier
            .size(32.dp)
            .background(MaterialTheme.colorScheme.primaryContainer, MaterialTheme.shapes.small),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = Icons.Filled.PlayArrow,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onPrimaryContainer,
            modifier = Modifier.size(20.dp),
        )
    }
}

private const val PREVIEW_TITLE = "Last Train"
private const val PREVIEW_COVER = "preview-cover"

private val previewLongTitle = "A very long title of an entry that keeps going ".repeat(3).take(120)

private fun previewHalves(total: Int, divisor: Int) =
    HalfCounts(first = total / divisor, second = total - total / divisor)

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
        activeFilters = activeFilterCount(filters),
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
                        counts = SeasonHalfCounts(
                            unseen = previewHalves(total, divisor = 2),
                            downloaded = previewHalves(total, divisor = 3),
                            started = previewHalves(total, divisor = 2),
                            completed = previewHalves(total, divisor = 1),
                            bookmarked = previewHalves(total, divisor = 4),
                            filler = previewHalves(total, divisor = 8),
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
                        cover = PREVIEW_COVER.takeUnless { missingCover },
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
