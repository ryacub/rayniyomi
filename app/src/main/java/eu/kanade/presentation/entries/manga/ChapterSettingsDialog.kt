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
import dev.icerock.moko.resources.StringResource
import eu.kanade.domain.entries.manga.model.downloadedFilter
import eu.kanade.presentation.components.RangeDraft
import eu.kanade.presentation.components.RangeDraftSaver
import eu.kanade.presentation.components.TabbedDialog
import eu.kanade.presentation.components.TabbedDialogPaddings
import eu.kanade.presentation.components.isLargeTextSheet
import eu.kanade.presentation.components.toDraft
import eu.kanade.presentation.entries.components.EntryFilterRow
import eu.kanade.presentation.entries.components.EntryKind
import eu.kanade.presentation.entries.components.EntryOnlyForFooter
import eu.kanade.presentation.entries.components.EntryRangePage
import eu.kanade.presentation.entries.components.EntrySettingsSheet
import eu.kanade.presentation.entries.components.EntrySheetPageColumn
import eu.kanade.presentation.entries.components.RangeRows
import eu.kanade.presentation.entries.components.ShownCount
import eu.kanade.presentation.entries.components.activeFilterCount
import eu.kanade.presentation.entries.manga.components.ScanlatorPage
import eu.kanade.presentation.library.components.librarySheetTitle
import eu.kanade.tachiyomi.di.appGraph
import eu.kanade.tachiyomi.ui.entries.common.EntryNumberRange
import eu.kanade.tachiyomi.ui.library.all.AllSettingsPage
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
    rangeRows: RangeRows = RangeRows(),
    hiddenScanlators: Int = 0,
    range: EntryNumberRange? = null,
    onRangeChanged: (EntryNumberRange?) -> Unit = {},
    firstChapter: ChapterSample? = null,
    sortIsDefault: Boolean = true,
    onResetSort: () -> Unit = {},
    availableScanlators: Set<String> = emptySet(),
    excludedScanlators: Set<String> = emptySet(),
    onScanlatorHidden: (String, Boolean) -> Unit = { _, _ -> },
    onShowAllScanlators: () -> Unit = {},
    newUi: Boolean = false,
    page: AllSettingsPage = AllSettingsPage.FILTER,
) {
    var showSetAsDefaultDialog by rememberSaveable { mutableStateOf(false) }
    if (showSetAsDefaultDialog) {
        SetAsDefaultDialog(
            onDismissRequest = { showSetAsDefaultDialog = false },
            question = if (newUi) {
                AYMR.strings.entry_sheet_set_default_question
            } else {
                MR.strings.confirm_set_chapter_settings
            },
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
        var scanlatorPageOpen by rememberSaveable { mutableStateOf(false) }
        EntrySettingsSheet(
            onDismissRequest = onDismissRequest,
            title = stringResource(librarySheetTitle(page.index)),
            footer = footer,
            coverPage = if (page == AllSettingsPage.FILTER) {
                {
                    if (draft != null) {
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
                    } else if (scanlatorPageOpen) {
                        ScanlatorPage(
                            availableScanlators = availableScanlators,
                            excludedScanlators = excludedScanlators,
                            onBack = { scanlatorPageOpen = false },
                            onHiddenChanged = onScanlatorHidden,
                            onShowAll = onShowAllScanlators,
                        )
                    }
                }
            } else {
                null
            },
            coverPageVisible = page == AllSettingsPage.FILTER && (draft != null || scanlatorPageOpen),
            onBack = if (page == AllSettingsPage.FILTER) {
                {
                    when {
                        draft != null -> {
                            draft = null
                            true
                        }
                        scanlatorPageOpen -> {
                            scanlatorPageOpen = false
                            true
                        }
                        else -> false
                    }
                }
            } else {
                null
            },
        ) {
            when (page) {
                AllSettingsPage.FILTER -> ChapterSheetFilterPage(
                    summary = chapterFilterSummary(
                        count = shownCount,
                        unreadFilter = unreadFilter,
                        downloadFilter = downloadFilter,
                        bookmarkedFilter = bookmarkedFilter,
                        downloadedOnly = downloadedOnly,
                        range = range,
                        hiddenScanlators = hiddenScanlators,
                    ),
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
                    onScanlatorFilterClicked = { scanlatorPageOpen = true },
                )
                AllSettingsPage.SORT -> ChapterSheetSortPage(
                    sortingMode = manga?.sorting ?: 0,
                    sortDescending = manga?.sortDescending() ?: false,
                    highestNumber = highestChapterNumber,
                    first = firstChapter,
                    sortIsDefault = sortIsDefault,
                    onResetSort = onResetSort,
                    onSortModeChanged = onSortModeChanged,
                )
                AllSettingsPage.DISPLAY -> ChapterSheetDisplayPage(
                    sample = firstChapter,
                    displayMode = manga?.displayMode ?: 0,
                    onDisplayModeChanged = onDisplayModeChanged,
                )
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
        label = stringResource(MR.strings.label_downloaded),
        state = downloadFilter,
        onChange = onDownloadFilterChanged,
    )
    EntryFilterRow(
        label = stringResource(MR.strings.action_filter_unread),
        state = unreadFilter,
        onChange = onUnreadFilterChanged,
    )
    EntryFilterRow(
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
    question: StringResource = MR.strings.confirm_set_chapter_settings,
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
                Text(text = stringResource(question))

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
