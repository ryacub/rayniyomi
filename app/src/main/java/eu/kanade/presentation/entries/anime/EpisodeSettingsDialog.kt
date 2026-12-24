package eu.kanade.presentation.entries.anime

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import eu.kanade.domain.entries.anime.model.downloadedFilter
import eu.kanade.presentation.components.RangeDraft
import eu.kanade.presentation.components.RangeDraftSaver
import eu.kanade.presentation.components.TabbedDialog
import eu.kanade.presentation.components.isLargeTextSheet
import eu.kanade.presentation.components.toDraft
import eu.kanade.presentation.entries.components.EntryFilterRow
import eu.kanade.presentation.entries.components.EntryKind
import eu.kanade.presentation.entries.components.EntryOnlyForFooter
import eu.kanade.presentation.entries.components.EntryRangePage
import eu.kanade.presentation.entries.components.EntrySettingsSheet
import eu.kanade.presentation.entries.components.EntrySheetPageColumn
import eu.kanade.presentation.entries.components.RangeRows
import eu.kanade.presentation.entries.components.activeFilterCount
import eu.kanade.presentation.entries.components.episodeHalfCounts
import eu.kanade.presentation.entries.components.episodeShownCount
import eu.kanade.presentation.entries.components.highestNumber
import eu.kanade.tachiyomi.di.appGraph
import eu.kanade.tachiyomi.ui.entries.anime.EpisodeList
import eu.kanade.tachiyomi.ui.entries.common.EntryNumberRange
import kotlinx.collections.immutable.persistentListOf
import tachiyomi.core.common.preference.TriState
import tachiyomi.domain.entries.anime.model.Anime
import tachiyomi.i18n.MR
import tachiyomi.i18n.aniyomi.AYMR
import tachiyomi.presentation.core.components.CheckboxItem
import tachiyomi.presentation.core.components.LabeledCheckbox
import tachiyomi.presentation.core.components.RadioItem
import tachiyomi.presentation.core.components.SortItem
import tachiyomi.presentation.core.i18n.stringResource

@Composable
fun EpisodeSettingsDialog(
    onDismissRequest: () -> Unit,
    anime: Anime? = null,
    onDownloadFilterChanged: (TriState) -> Unit,
    onUnseenFilterChanged: (TriState) -> Unit,
    onBookmarkedFilterChanged: (TriState) -> Unit,
    onFillermarkedFilterChanged: (TriState) -> Unit,
    onSortModeChanged: (Long) -> Unit,
    onDisplayModeChanged: (Long) -> Unit,
    onShowPreviewsEnabled: (Long) -> Unit,
    onShowSummariesEnabled: (Long) -> Unit,
    onSetAsDefault: (applyToExistingAnime: Boolean) -> Unit,
    episodes: List<EpisodeList.Item> = emptyList(),
    visibleEpisodes: List<EpisodeList.Item> = emptyList(),
    onResetFilters: (keepDownloaded: Boolean) -> Unit = {},
    episodesBeforeRange: List<EpisodeList.Item> = visibleEpisodes,
    range: EntryNumberRange? = null,
    onRangeChanged: (EntryNumberRange?) -> Unit = {},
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
    val downloadFilter = anime?.downloadedFilter ?: TriState.DISABLED
    val unseenFilter = anime?.unseenFilter ?: TriState.DISABLED
    val bookmarkedFilter = anime?.bookmarkedFilter ?: TriState.DISABLED
    val fillermarkedFilter = anime?.fillermarkedFilter ?: TriState.DISABLED

    if (newUi) {
        var draft by rememberSaveable(stateSaver = RangeDraftSaver) { mutableStateOf<RangeDraft?>(null) }
        val shown = remember(episodes, visibleEpisodes) { episodeShownCount(visibleEpisodes, episodes) }
        val halfCounts = remember(episodes, anime?.source) { episodeHalfCounts(anime, episodes) }
        val allNumbers = remember(episodes) { episodes.map { it.episode.episodeNumber } }
        val numbersBeforeRange = remember(episodesBeforeRange) {
            episodesBeforeRange.map { it.episode.episodeNumber }
        }
        val rangeRows = remember(allNumbers, numbersBeforeRange) { RangeRows(allNumbers, numbersBeforeRange) }
        val sample = visibleEpisodes.firstOrNull()?.episode?.let {
            EpisodeSample(name = it.name, number = it.episodeNumber, previewUrl = it.previewUrl)
        }
        val footer: @Composable () -> Unit = {
            EntryOnlyForFooter(title = anime?.title, onSetAsDefault = { showSetAsDefaultDialog = true })
        }
        EntrySettingsSheet(
            onDismissRequest = onDismissRequest,
            title = null,
            appliesTo = anime?.title,
            tabTitles = tabTitles,
            onSetAsDefaultClick = { showSetAsDefaultDialog = true },
            trailing = null,
            footer = footer,
            tabBadgeCounts = persistentListOf(
                activeFilterCount(
                    listOf(downloadFilter, unseenFilter, bookmarkedFilter, fillermarkedFilter),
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
                        kind = EntryKind.EPISODE,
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
                    0 -> EpisodeSheetFilterPage(
                        summary = episodeFilterSummary(
                            count = shown,
                            unseenFilter = unseenFilter,
                            downloadFilter = downloadFilter,
                            bookmarkedFilter = bookmarkedFilter,
                            fillermarkedFilter = fillermarkedFilter,
                            downloadedOnly = downloadedOnly,
                            range = range,
                        ),
                        counts = halfCounts,
                        onResetFilters = { onResetFilters(downloadedOnly) },
                        onOpenRange = { draft = range.toDraft() },
                        onClearRange = { onRangeChanged(null) },
                        unseenFilter = unseenFilter,
                        onUnseenFilterChanged = onUnseenFilterChanged,
                        downloadFilter = downloadFilter,
                        onDownloadFilterChanged = onDownloadFilterChanged.takeUnless { downloadedOnly },
                        bookmarkedFilter = bookmarkedFilter,
                        onBookmarkedFilterChanged = onBookmarkedFilterChanged,
                        fillermarkedFilter = fillermarkedFilter,
                        onFillermarkedFilterChanged = onFillermarkedFilterChanged,
                    )
                    1 -> EpisodeSheetSortPage(
                        sortingMode = anime?.sorting ?: 0,
                        sortDescending = anime?.sortDescending() ?: false,
                        highestNumber = remember(episodes) {
                            highestNumber(episodes.map { it.episode.episodeNumber })
                        },
                        first = sample,
                        sortIsDefault = sortIsDefault,
                        onResetSort = onResetSort,
                        onSortModeChanged = onSortModeChanged,
                    )
                    2 -> EpisodeSheetDisplayPage(
                        sample = sample,
                        displayMode = anime?.displayMode ?: 0,
                        onDisplayModeChanged = onDisplayModeChanged,
                        showPreviews = anime?.showPreviews() ?: true,
                        onShowPreviewsEnabled = onShowPreviewsEnabled,
                        showSummaries = anime?.showSummaries() ?: true,
                        onShowSummariesEnabled = onShowSummariesEnabled,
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
            },
        ) { page ->
            EntrySheetPageColumn {
                when (page) {
                    0 -> FilterPage(
                        downloadFilter = downloadFilter,
                        onDownloadFilterChanged = onDownloadFilterChanged.takeUnless { downloadedOnly },
                        unseenFilter = unseenFilter,
                        onUnseenFilterChanged = onUnseenFilterChanged,
                        bookmarkedFilter = bookmarkedFilter,
                        onBookmarkedFilterChanged = onBookmarkedFilterChanged,
                        fillermarkedFilter = fillermarkedFilter,
                        onFillermarkedFilterChanged = onFillermarkedFilterChanged,
                    )
                    1 -> SortPage(
                        sortingMode = anime?.sorting ?: 0,
                        sortDescending = anime?.sortDescending() ?: false,
                        onItemSelected = onSortModeChanged,
                    )
                    2 -> DisplayPage(
                        displayMode = anime?.displayMode ?: 0,
                        onDisplayModeChanged = onDisplayModeChanged,
                        showPreviews = anime?.showPreviews() ?: true,
                        onShowPreviewsEnabled = onShowPreviewsEnabled,
                        showSummaries = anime?.showSummaries() ?: true,
                        onShowSummariesEnabled = onShowSummariesEnabled,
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
    unseenFilter: TriState,
    onUnseenFilterChanged: (TriState) -> Unit,
    bookmarkedFilter: TriState,
    onBookmarkedFilterChanged: (TriState) -> Unit,
    fillermarkedFilter: TriState,
    onFillermarkedFilterChanged: (TriState) -> Unit,
) {
    EntryFilterRow(
        newUi = false,
        label = stringResource(MR.strings.label_downloaded),
        state = downloadFilter,
        onChange = onDownloadFilterChanged,
    )
    EntryFilterRow(
        newUi = false,
        label = stringResource(AYMR.strings.action_filter_unseen),
        state = unseenFilter,
        onChange = onUnseenFilterChanged,
    )
    EntryFilterRow(
        newUi = false,
        label = stringResource(MR.strings.action_filter_bookmarked),
        state = bookmarkedFilter,
        onChange = onBookmarkedFilterChanged,
    )
    EntryFilterRow(
        newUi = false,
        label = stringResource(AYMR.strings.action_filter_fillermarked),
        state = fillermarkedFilter,
        onChange = onFillermarkedFilterChanged,
    )
}

@Composable
private fun ColumnScope.SortPage(
    sortingMode: Long,
    sortDescending: Boolean,
    onItemSelected: (Long) -> Unit,
) {
    listOf(
        MR.strings.sort_by_source to Anime.EPISODE_SORTING_SOURCE,
        AYMR.strings.sort_by_episode_number to Anime.EPISODE_SORTING_NUMBER,
        MR.strings.sort_by_upload_date to Anime.EPISODE_SORTING_UPLOAD_DATE,
        MR.strings.action_sort_alpha to Anime.EPISODE_SORTING_ALPHABET,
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
    onDisplayModeChanged: (Long) -> Unit,
    showPreviews: Boolean,
    onShowPreviewsEnabled: (Long) -> Unit,
    showSummaries: Boolean,
    onShowSummariesEnabled: (Long) -> Unit,
) {
    listOf(
        MR.strings.show_title to Anime.EPISODE_DISPLAY_NAME,
        AYMR.strings.show_episode_number to Anime.EPISODE_DISPLAY_NUMBER,
    ).map { (titleRes, mode) ->
        RadioItem(
            label = stringResource(titleRes),
            selected = displayMode == mode,
            onClick = { onDisplayModeChanged(mode) },
        )
    }
    val showPreviewsFlag = if (showPreviews) Anime.EPISODE_SHOW_NOT_PREVIEWS else Anime.EPISODE_SHOW_PREVIEWS
    CheckboxItem(
        label = stringResource(AYMR.strings.show_episode_previews),
        checked = showPreviews,
        onClick = { onShowPreviewsEnabled(showPreviewsFlag) },
    )
    val showSummariesFlag = if (showSummaries) Anime.EPISODE_SHOW_NOT_SUMMARIES else Anime.EPISODE_SHOW_SUMMARIES
    CheckboxItem(
        label = stringResource(AYMR.strings.show_episode_summaries),
        checked = showSummaries,
        onClick = { onShowSummariesEnabled(showSummariesFlag) },
    )
}

@Composable
internal fun SetAsDefaultDialog(
    onDismissRequest: () -> Unit,
    isEpisode: Boolean = true,
    onConfirmed: (optionalChecked: Boolean) -> Unit,
) {
    var optionalChecked by rememberSaveable { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = onDismissRequest,
        title = {
            Text(
                text = if (isEpisode) {
                    stringResource(
                        AYMR.strings.episode_settings,
                    )
                } else {
                    stringResource(AYMR.strings.season_settings)
                },
            )
        },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(text = stringResource(MR.strings.confirm_set_chapter_settings))

                LabeledCheckbox(
                    label = stringResource(AYMR.strings.also_set_episode_settings_for_library),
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
private fun EpisodeSettingsSheetPreview() {
    EpisodeSheetPreview(unseenFilter = TriState.ENABLED_IS, downloadFilter = TriState.ENABLED_NOT)
}
