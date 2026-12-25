package eu.kanade.presentation.entries.manga

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.PeopleAlt
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import eu.kanade.domain.entries.manga.model.downloadedFilter
import eu.kanade.presentation.components.RangeDraft
import eu.kanade.presentation.components.RangeDraftSaver
import eu.kanade.presentation.components.TabbedDialog
import eu.kanade.presentation.components.TabbedDialogPaddings
import eu.kanade.presentation.components.isLargeTextSheet
import eu.kanade.presentation.components.toDraft
import eu.kanade.presentation.entries.components.ChapterHalfCounts
import eu.kanade.presentation.entries.components.EntryFilterRow
import eu.kanade.presentation.entries.components.EntryKind
import eu.kanade.presentation.entries.components.EntryOnlyForFooter
import eu.kanade.presentation.entries.components.EntryRangePage
import eu.kanade.presentation.entries.components.EntrySettingsSheet
import eu.kanade.presentation.entries.components.EntrySheetPageColumn
import eu.kanade.presentation.entries.components.RangeRows
import eu.kanade.presentation.entries.components.ShownCount
import eu.kanade.presentation.entries.components.activeFilterCount
import eu.kanade.tachiyomi.di.appGraph
import eu.kanade.tachiyomi.ui.entries.common.EntryNumberRange
import kotlinx.collections.immutable.persistentListOf
import tachiyomi.core.common.preference.TriState
import tachiyomi.domain.entries.manga.model.Manga
import tachiyomi.i18n.MR
import tachiyomi.i18n.aniyomi.AYMR
import tachiyomi.presentation.core.components.LabeledCheckbox
import tachiyomi.presentation.core.components.RadioItem
import tachiyomi.presentation.core.components.SortItem
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.theme.active

@Composable
fun ChapterSettingsDialog(
    onDismissRequest: () -> Unit,
    manga: Manga? = null,
    onDownloadFilterChanged: (TriState) -> Unit,
    onUnreadFilterChanged: (TriState) -> Unit,
    onBookmarkedFilterChanged: (TriState) -> Unit,
    scanlatorFilterActive: Boolean,
    onScanlatorFilterClicked: (() -> Unit),
    onSortModeChanged: (Long) -> Unit,
    onDisplayModeChanged: (Long) -> Unit,
    onSetAsDefault: (applyToExistingManga: Boolean) -> Unit,
    onResetToDefault: () -> Unit,
    shownCount: ShownCount = ShownCount(0, 0),
    highestChapterNumber: Double = 1.0,
    scanlatorValue: String = "",
    onResetFilters: (keepDownloaded: Boolean) -> Unit = {},
    halfCounts: ChapterHalfCounts = ChapterHalfCounts(),
    rangeRows: RangeRows = RangeRows(),
    hiddenScanlators: Int = 0,
    range: EntryNumberRange? = null,
    onRangeChanged: (EntryNumberRange?) -> Unit = {},
    firstChapter: ChapterSample? = null,
    sortIsDefault: Boolean = true,
    onResetSort: () -> Unit = {},
    newUi: Boolean = false,
) {
    var showSetAsDefaultDialog by rememberSaveable { mutableStateOf(false) }
    if (showSetAsDefaultDialog) {
        SetAsDefaultDialog(
            onDismissRequest = { showSetAsDefaultDialog = false },
            onConfirmed = onSetAsDefault,
        )
    }

    val downloadedOnly = remember { appGraph.basePreferences.downloadedOnly().get() }

    val tabTitles = persistentListOf(
        stringResource(MR.strings.action_filter),
        stringResource(MR.strings.action_sort),
        stringResource(MR.strings.action_display),
    )
    val downloadFilter = manga?.downloadedFilter ?: TriState.DISABLED
    val unreadFilter = manga?.unreadFilter ?: TriState.DISABLED
    val bookmarkedFilter = manga?.bookmarkedFilter ?: TriState.DISABLED

    if (newUi) {
        var draft by rememberSaveable(stateSaver = RangeDraftSaver) { mutableStateOf<RangeDraft?>(null) }
        val footer: @Composable () -> Unit = {
            EntryOnlyForFooter(
                title = manga?.title,
                onSetAsDefault = { showSetAsDefaultDialog = true },
                onResetToDefaults = onResetToDefault,
            )
        }
        EntrySettingsSheet(
            onDismissRequest = onDismissRequest,
            title = null,
            appliesTo = manga?.title,
            tabTitles = tabTitles,
            onSetAsDefaultClick = { showSetAsDefaultDialog = true },
            trailing = null,
            footer = footer,
            tabBadgeCounts = persistentListOf(
                activeFilterCount(
                    listOf(downloadFilter, unreadFilter, bookmarkedFilter),
                    scanlatorActive = scanlatorFilterActive,
                    rangeActive = range != null,
                ),
                null,
                null,
            ),
            unselectedTabColor = MaterialTheme.colorScheme.onSurfaceVariant,
            fixedHeight = true,
            coverPage = {
                draft?.let { current ->
                    EntryRangePage(
                        kind = EntryKind.CHAPTER,
                        rows = rangeRows,
                        draft = current,
                        onDraftChange = { draft = it },
                        onClose = { draft = null },
                        onRangeChanged = onRangeChanged,
                    )
                }
            },
            coverPageVisible = draft != null,
            onBack = { (draft != null).also { draft = null } },
            largeTextLayout = true,
        ) { page ->
            EntrySheetPageColumn(footer.takeIf { isLargeTextSheet() }) {
                when (page) {
                    0 -> ChapterSheetFilterPage(
                        summary = chapterFilterSummary(
                            count = shownCount,
                            unreadFilter = unreadFilter,
                            downloadFilter = downloadFilter,
                            bookmarkedFilter = bookmarkedFilter,
                            downloadedOnly = downloadedOnly,
                            range = range,
                            hiddenScanlators = hiddenScanlators,
                        ),
                        counts = halfCounts,
                        onResetFilters = { onResetFilters(downloadedOnly) },
                        onOpenRange = { draft = range.toDraft() },
                        onClearRange = { onRangeChanged(null) },
                        downloadFilter = downloadFilter,
                        onDownloadFilterChanged = onDownloadFilterChanged.takeUnless { downloadedOnly },
                        unreadFilter = unreadFilter,
                        onUnreadFilterChanged = onUnreadFilterChanged,
                        bookmarkedFilter = bookmarkedFilter,
                        onBookmarkedFilterChanged = onBookmarkedFilterChanged,
                        scanlatorValue = scanlatorValue,
                        scanlatorFilterActive = scanlatorFilterActive,
                        onScanlatorFilterClicked = onScanlatorFilterClicked,
                    )
                    1 -> ChapterSheetSortPage(
                        sortingMode = manga?.sorting ?: 0,
                        sortDescending = manga?.sortDescending() ?: false,
                        highestNumber = highestChapterNumber,
                        first = firstChapter,
                        sortIsDefault = sortIsDefault,
                        onResetSort = onResetSort,
                        onSortModeChanged = onSortModeChanged,
                    )
                    2 -> ChapterSheetDisplayPage(
                        sample = firstChapter,
                        displayMode = manga?.displayMode ?: 0,
                        onDisplayModeChanged = onDisplayModeChanged,
                    )
                }
            }
        }
    } else {
        TabbedDialog(
            onDismissRequest = onDismissRequest,
            tabTitles = tabTitles,
            tabOverflowMenuContent = { closeMenu ->
                DropdownMenuItem(
                    text = { Text(stringResource(MR.strings.set_chapter_settings_as_default)) },
                    onClick = {
                        showSetAsDefaultDialog = true
                        closeMenu()
                    },
                )
                DropdownMenuItem(
                    text = { Text(stringResource(MR.strings.action_reset)) },
                    onClick = {
                        onResetToDefault()
                        closeMenu()
                    },
                )
            },
        ) { page ->
            EntrySheetPageColumn {
                when (page) {
                    0 -> FilterPage(
                        downloadFilter = downloadFilter,
                        onDownloadFilterChanged = onDownloadFilterChanged.takeUnless { downloadedOnly },
                        unreadFilter = unreadFilter,
                        onUnreadFilterChanged = onUnreadFilterChanged,
                        bookmarkedFilter = bookmarkedFilter,
                        onBookmarkedFilterChanged = onBookmarkedFilterChanged,
                        scanlatorFilterActive = scanlatorFilterActive,
                        onScanlatorFilterClicked = onScanlatorFilterClicked,
                    )
                    1 -> SortPage(
                        sortingMode = manga?.sorting ?: 0,
                        sortDescending = manga?.sortDescending() ?: false,
                        onItemSelected = onSortModeChanged,
                    )
                    2 -> DisplayPage(
                        displayMode = manga?.displayMode ?: 0,
                        onItemSelected = onDisplayModeChanged,
                    )
                }
            }
        }
    }
}

@Composable
private fun ColumnScope.FilterPage(
    downloadFilter: TriState,
    onDownloadFilterChanged: ((TriState) -> Unit)?,
    unreadFilter: TriState,
    onUnreadFilterChanged: (TriState) -> Unit,
    bookmarkedFilter: TriState,
    onBookmarkedFilterChanged: (TriState) -> Unit,
    scanlatorFilterActive: Boolean,
    onScanlatorFilterClicked: (() -> Unit),
) {
    EntryFilterRow(
        newUi = false,
        label = stringResource(MR.strings.label_downloaded),
        state = downloadFilter,
        onChange = onDownloadFilterChanged,
    )
    EntryFilterRow(
        newUi = false,
        label = stringResource(MR.strings.action_filter_unread),
        state = unreadFilter,
        onChange = onUnreadFilterChanged,
    )
    EntryFilterRow(
        newUi = false,
        label = stringResource(MR.strings.action_filter_bookmarked),
        state = bookmarkedFilter,
        onChange = onBookmarkedFilterChanged,
    )
    ScanlatorFilterItem(
        active = scanlatorFilterActive,
        onClick = onScanlatorFilterClicked,
    )
}

@Composable
fun ScanlatorFilterItem(
    active: Boolean,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .clickable(onClick = onClick)
            .fillMaxWidth()
            .padding(horizontal = TabbedDialogPaddings.Horizontal, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(24.dp),
    ) {
        Icon(
            imageVector = Icons.Outlined.PeopleAlt,
            contentDescription = null,
            tint = if (active) {
                MaterialTheme.colorScheme.active
            } else {
                LocalContentColor.current
            },
        )
        Text(
            text = stringResource(MR.strings.scanlator),
            style = MaterialTheme.typography.bodyMedium,
        )
    }
}

@Composable
private fun ColumnScope.SortPage(
    sortingMode: Long,
    sortDescending: Boolean,
    onItemSelected: (Long) -> Unit,
) {
    listOf(
        MR.strings.sort_by_source to Manga.CHAPTER_SORTING_SOURCE,
        MR.strings.sort_by_number to Manga.CHAPTER_SORTING_NUMBER,
        MR.strings.sort_by_upload_date to Manga.CHAPTER_SORTING_UPLOAD_DATE,
        MR.strings.action_sort_alpha to Manga.CHAPTER_SORTING_ALPHABET,
    ).map { (titleRes, mode) ->
        SortItem(
            label = stringResource(titleRes),
            sortDescending = sortDescending.takeIf { sortingMode == mode },
            onClick = { onItemSelected(mode) },
        )
    }
}

@Composable
private fun ColumnScope.DisplayPage(
    displayMode: Long,
    onItemSelected: (Long) -> Unit,
) {
    listOf(
        MR.strings.show_title to Manga.CHAPTER_DISPLAY_NAME,
        MR.strings.show_chapter_number to Manga.CHAPTER_DISPLAY_NUMBER,
    ).map { (titleRes, mode) ->
        RadioItem(
            label = stringResource(titleRes),
            selected = displayMode == mode,
            onClick = { onItemSelected(mode) },
        )
    }
}

@Composable
private fun SetAsDefaultDialog(
    onDismissRequest: () -> Unit,
    onConfirmed: (optionalChecked: Boolean) -> Unit,
) {
    var optionalChecked by rememberSaveable { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = onDismissRequest,
        title = { Text(text = stringResource(MR.strings.chapter_settings)) },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(text = stringResource(MR.strings.confirm_set_chapter_settings))

                LabeledCheckbox(
                    label = stringResource(AYMR.strings.also_set_chapter_settings_for_library),
                    checked = optionalChecked,
                    onCheckedChange = { optionalChecked = it },
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismissRequest) {
                Text(text = stringResource(MR.strings.action_cancel))
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    onConfirmed(optionalChecked)
                    onDismissRequest()
                },
            ) {
                Text(text = stringResource(MR.strings.action_ok))
            }
        },
    )
}

@PreviewLightDark
@Composable
private fun ChapterSettingsSheetPreview() {
    ChapterSheetPreview(unreadFilter = TriState.ENABLED_IS, downloadFilter = TriState.ENABLED_NOT)
}
