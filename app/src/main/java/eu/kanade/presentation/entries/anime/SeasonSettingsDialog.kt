package eu.kanade.presentation.entries.anime

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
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
import aniyomi.domain.anime.SeasonDisplayMode
import eu.kanade.domain.entries.anime.model.seasonDownloadedFilter
import eu.kanade.presentation.components.TabbedDialog
import eu.kanade.presentation.components.TabbedDialogPaddings
import eu.kanade.presentation.components.isLargeTextSheet
import eu.kanade.presentation.entries.components.EntryFilterRow
import eu.kanade.presentation.entries.components.EntryOnlyForFooter
import eu.kanade.presentation.entries.components.EntrySettingsSheet
import eu.kanade.presentation.entries.components.EntrySheetPageColumn
import eu.kanade.presentation.entries.components.ShownCount
import eu.kanade.presentation.entries.components.activeFilterCount
import eu.kanade.presentation.entries.components.highestNumber
import eu.kanade.presentation.entries.components.seasonHalfCounts
import eu.kanade.tachiyomi.di.appGraph
import eu.kanade.tachiyomi.ui.entries.anime.AnimeSeasonItem
import kotlinx.collections.immutable.persistentListOf
import tachiyomi.core.common.preference.TriState
import tachiyomi.domain.entries.anime.model.Anime
import tachiyomi.domain.entries.anime.model.asAnimeCover
import tachiyomi.i18n.MR
import tachiyomi.i18n.aniyomi.AYMR
import tachiyomi.presentation.core.components.HeadingItem
import tachiyomi.presentation.core.components.LabeledCheckbox
import tachiyomi.presentation.core.components.RadioItem
import tachiyomi.presentation.core.components.SettingsChipRow
import tachiyomi.presentation.core.components.SettingsItemsPaddings
import tachiyomi.presentation.core.components.SliderItem
import tachiyomi.presentation.core.components.SortItem
import tachiyomi.presentation.core.i18n.stringResource

@Composable
fun SeasonSettingsDialog(
    onDismissRequest: () -> Unit,
    anime: Anime? = null,

    // Filter page
    onDownloadFilterChanged: (TriState) -> Unit,
    onUnseenFilterChanged: (TriState) -> Unit,
    onStartedFilterChanged: (TriState) -> Unit,
    onCompletedFilterChanged: (TriState) -> Unit,
    onBookmarkedFilterChanged: (TriState) -> Unit,
    onFillermarkedFilterChanged: (TriState) -> Unit,

    // Sort page
    onSortModeChanged: (Long) -> Unit,

    // Display page
    onDisplayGridModeChanged: (SeasonDisplayMode) -> Unit,
    onDisplayGridSizeChanged: (Int) -> Unit,
    onOverlayDownloadedChanged: (Boolean) -> Unit,
    onOverlayUnseenChanged: (Boolean) -> Unit,
    onOverlayLocalChanged: (Boolean) -> Unit,
    onOverlayLangChanged: (Boolean) -> Unit,
    onOverlayContinueChanged: (Boolean) -> Unit,
    onDisplayModeChanged: (Long) -> Unit,

    // Overflow action
    onSetAsDefault: (applyToExistingAnime: Boolean) -> Unit,
    seasons: List<AnimeSeasonItem> = emptyList(),
    visibleSeasons: List<AnimeSeasonItem> = emptyList(),
    onResetFilters: (keepDownloaded: Boolean) -> Unit = {},
    sortIsDefault: Boolean = true,
    onResetSort: () -> Unit = {},
    newUi: Boolean = false,
) {
    var showSetAsDefaultDialog by rememberSaveable { mutableStateOf(false) }
    if (showSetAsDefaultDialog) {
        SetAsDefaultDialog(
            onDismissRequest = { showSetAsDefaultDialog = false },
            isEpisode = false,
            onConfirmed = onSetAsDefault,
        )
    }

    val downloadedOnly = remember { appGraph.basePreferences.downloadedOnly().get() }

    val tabTitles = persistentListOf(
        stringResource(MR.strings.action_filter),
        stringResource(MR.strings.action_sort),
        stringResource(MR.strings.action_display),
    )
    val pageContent: @Composable (Int) -> Unit = { page ->
        Column(
            modifier = Modifier
                .padding(vertical = TabbedDialogPaddings.Vertical)
                .verticalScroll(rememberScrollState()),
        ) {
            when (page) {
                0 -> {
                    SeasonFilterPage(
                        downloadFilter = anime?.seasonDownloadedFilter ?: TriState.DISABLED,
                        onDownloadFilterChanged = onDownloadFilterChanged
                            .takeUnless { downloadedOnly },
                        unseenFilter = anime?.seasonUnseenFilter ?: TriState.DISABLED,
                        onUnseenFilterChanged = onUnseenFilterChanged,
                        startedFilter = anime?.seasonStartedFilter ?: TriState.DISABLED,
                        onStartedFilterChanged = onStartedFilterChanged,
                        completedFilter = anime?.seasonCompletedFilter ?: TriState.DISABLED,
                        onCompletedFilterChanged = onCompletedFilterChanged,
                        bookmarkedFilter = anime?.seasonBookmarkedFilter ?: TriState.DISABLED,
                        onBookmarkedFilterChanged = onBookmarkedFilterChanged,
                        fillermarkedFilter = anime?.seasonFillermarkedFilter ?: TriState.DISABLED,
                        onFillermarkedFilterChanged = onFillermarkedFilterChanged,
                    )
                }
                1 -> {
                    SeasonSortPage(
                        sortingMode = anime?.seasonSorting ?: 0,
                        sortDescending = anime?.seasonSortDescending() ?: false,
                        onItemSelected = onSortModeChanged,
                    )
                }
                2 -> {
                    SeasonDisplayPage(
                        displayGridMode = anime?.seasonDisplayGridMode ?: SeasonDisplayMode.CompactGrid,
                        displayGridModeChange = onDisplayGridModeChanged,
                        displayGridModeSize = anime?.seasonDisplayGridSize ?: 0,
                        displayGridModeSizeChange = onDisplayGridSizeChanged,
                        overlayDownloaded = anime?.seasonDownloadedOverlay ?: false,
                        overlayDownloadedChange = onOverlayDownloadedChanged,
                        overlayUnseen = anime?.seasonUnseenOverlay ?: true,
                        overlayUnseenChange = onOverlayUnseenChanged,
                        overlayLocal = anime?.seasonLocalOverlay ?: true,
                        overlayLocalChange = onOverlayLocalChanged,
                        overlayLang = anime?.seasonLangOverlay ?: false,
                        overlayLangChange = onOverlayLangChanged,
                        overlayContinue = anime?.seasonContinueOverlay ?: true,
                        overlayContinueChange = onOverlayContinueChanged,
                        displayMode = anime?.seasonDisplayMode ?: 0L,
                        displayModeChange = onDisplayModeChanged,
                    )
                }
            }
        }
    }
    if (newUi) {
        val downloadFilter = anime?.seasonDownloadedFilter ?: TriState.DISABLED
        val unseenFilter = anime?.seasonUnseenFilter ?: TriState.DISABLED
        val startedFilter = anime?.seasonStartedFilter ?: TriState.DISABLED
        val completedFilter = anime?.seasonCompletedFilter ?: TriState.DISABLED
        val bookmarkedFilter = anime?.seasonBookmarkedFilter ?: TriState.DISABLED
        val fillermarkedFilter = anime?.seasonFillermarkedFilter ?: TriState.DISABLED
        // The counts come from every season, so a filter does not change them.
        val halfCounts = remember(seasons) { seasonHalfCounts(seasons) }
        val sample = visibleSeasons.firstOrNull()?.seasonAnime?.anime?.let {
            SeasonSample(title = it.title, number = it.seasonNumber)
        }
        val cover = anime?.takeIf { it.thumbnailUrl != null }?.asAnimeCover()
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
                    listOf(
                        downloadFilter,
                        unseenFilter,
                        startedFilter,
                        completedFilter,
                        bookmarkedFilter,
                        fillermarkedFilter,
                    ),
                ),
                null,
                null,
            ),
            unselectedTabColor = MaterialTheme.colorScheme.onSurfaceVariant,
            fixedHeight = true,
            largeTextLayout = true,
        ) { page ->
            EntrySheetPageColumn(footer.takeIf { isLargeTextSheet() }) {
                when (page) {
                    0 -> SeasonSheetFilterPage(
                        summary = seasonFilterSummary(
                            count = ShownCount(shown = visibleSeasons.size, total = seasons.size),
                            unseenFilter = unseenFilter,
                            downloadFilter = downloadFilter,
                            startedFilter = startedFilter,
                            completedFilter = completedFilter,
                            bookmarkedFilter = bookmarkedFilter,
                            fillermarkedFilter = fillermarkedFilter,
                            downloadedOnly = downloadedOnly,
                        ),
                        counts = halfCounts,
                        onResetFilters = { onResetFilters(downloadedOnly) },
                        unseenFilter = unseenFilter,
                        onUnseenFilterChanged = onUnseenFilterChanged,
                        downloadFilter = downloadFilter,
                        onDownloadFilterChanged = onDownloadFilterChanged.takeUnless { downloadedOnly },
                        startedFilter = startedFilter,
                        onStartedFilterChanged = onStartedFilterChanged,
                        completedFilter = completedFilter,
                        onCompletedFilterChanged = onCompletedFilterChanged,
                        bookmarkedFilter = bookmarkedFilter,
                        onBookmarkedFilterChanged = onBookmarkedFilterChanged,
                        fillermarkedFilter = fillermarkedFilter,
                        onFillermarkedFilterChanged = onFillermarkedFilterChanged,
                    )
                    1 -> SeasonSheetSortPage(
                        sortingMode = anime?.seasonSorting ?: 0,
                        sortDescending = anime?.seasonSortDescending() ?: false,
                        highestNumber = remember(seasons) {
                            highestNumber(seasons.map { it.seasonAnime.anime.seasonNumber })
                        },
                        sample = sample,
                        isDefault = sortIsDefault,
                        onReset = onResetSort,
                        onSortModeChanged = onSortModeChanged,
                    )
                    2 -> SeasonSheetDisplayPage(
                        cover = cover,
                        gridMode = anime?.seasonDisplayGridMode ?: SeasonDisplayMode.CompactGrid,
                        onGridModeChanged = onDisplayGridModeChanged,
                        gridSize = anime?.seasonDisplayGridSize ?: 0,
                        onGridSizeChanged = onDisplayGridSizeChanged,
                        overlayDownloaded = anime?.seasonDownloadedOverlay ?: false,
                        onOverlayDownloadedChanged = onOverlayDownloadedChanged,
                        overlayUnseen = anime?.seasonUnseenOverlay ?: true,
                        onOverlayUnseenChanged = onOverlayUnseenChanged,
                        overlayLocal = anime?.seasonLocalOverlay ?: true,
                        onOverlayLocalChanged = onOverlayLocalChanged,
                        overlayLang = anime?.seasonLangOverlay ?: false,
                        onOverlayLangChanged = onOverlayLangChanged,
                        overlayContinue = anime?.seasonContinueOverlay ?: true,
                        onOverlayContinueChanged = onOverlayContinueChanged,
                        displayMode = anime?.seasonDisplayMode ?: 0L,
                        onDisplayModeChanged = onDisplayModeChanged,
                        sample = sample,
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
            content = pageContent,
        )
    }
}

@Composable
private fun ColumnScope.SeasonFilterPage(
    downloadFilter: TriState,
    onDownloadFilterChanged: ((TriState) -> Unit)?,
    unseenFilter: TriState,
    onUnseenFilterChanged: (TriState) -> Unit,
    startedFilter: TriState,
    onStartedFilterChanged: (TriState) -> Unit,
    completedFilter: TriState,
    onCompletedFilterChanged: (TriState) -> Unit,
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
        label = stringResource(MR.strings.label_started),
        state = startedFilter,
        onChange = onStartedFilterChanged,
    )
    EntryFilterRow(
        newUi = false,
        label = stringResource(MR.strings.completed),
        state = completedFilter,
        onChange = onCompletedFilterChanged,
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
private fun ColumnScope.SeasonSortPage(
    sortingMode: Long,
    sortDescending: Boolean,
    onItemSelected: (Long) -> Unit,
) {
    listOf(
        MR.strings.sort_by_source to Anime.SEASON_SORT_SOURCE,
        AYMR.strings.sort_by_season_number to Anime.SEASON_SORT_SEASON,
        MR.strings.sort_by_upload_date to Anime.SEASON_SORT_UPLOAD,
        MR.strings.action_sort_alpha to Anime.SEASON_SORT_ALPHABET,
        AYMR.strings.action_sort_unseen_count to Anime.SEASON_SORT_COUNT,
        AYMR.strings.action_sort_last_seen to Anime.SEASON_SORT_LAST_SEEN,
        AYMR.strings.action_sort_episode_fetch_date to Anime.SEASON_SORT_FETCHED,
    ).map { (titleRes, mode) ->
        SortItem(
            label = stringResource(titleRes),
            sortDescending = sortDescending.takeIf { sortingMode == mode },
            onClick = { onItemSelected(mode) },
        )
    }
}

private val displayModes = listOf(
    MR.strings.action_display_grid to SeasonDisplayMode.CompactGrid,
    MR.strings.action_display_comfortable_grid to SeasonDisplayMode.ComfortableGrid,
    MR.strings.action_display_cover_only_grid to SeasonDisplayMode.CoverOnlyGrid,
    MR.strings.action_display_list to SeasonDisplayMode.List,
)

@Composable
private fun ColumnScope.SeasonDisplayPage(
    displayGridMode: SeasonDisplayMode,
    displayGridModeChange: (SeasonDisplayMode) -> Unit,
    displayGridModeSize: Int,
    displayGridModeSizeChange: (Int) -> Unit,
    overlayDownloaded: Boolean,
    overlayDownloadedChange: (Boolean) -> Unit,
    overlayUnseen: Boolean,
    overlayUnseenChange: (Boolean) -> Unit,
    overlayLocal: Boolean,
    overlayLocalChange: (Boolean) -> Unit,
    overlayLang: Boolean,
    overlayLangChange: (Boolean) -> Unit,
    overlayContinue: Boolean,
    overlayContinueChange: (Boolean) -> Unit,
    displayMode: Long,
    displayModeChange: (Long) -> Unit,
) {
    SettingsChipRow(MR.strings.action_display_mode) {
        displayModes.map { (titleRes, mode) ->
            FilterChip(
                selected = displayGridMode == mode,
                onClick = { displayGridModeChange(mode) },
                label = { Text(stringResource(titleRes)) },
            )
        }
    }

    if (displayGridMode == SeasonDisplayMode.List) {
        SliderItem(
            value = displayGridModeSize,
            valueRange = 0..10,
            label = stringResource(AYMR.strings.pref_library_rows),
            valueText = if (displayGridModeSize > 0) {
                displayGridModeSize.toString()
            } else {
                stringResource(MR.strings.label_auto)
            },
            onChange = { displayGridModeSizeChange(it) },
            pillColor = MaterialTheme.colorScheme.surfaceContainerHighest,
        )
    } else {
        SliderItem(
            value = displayGridModeSize,
            valueRange = 0..10,
            label = stringResource(MR.strings.pref_library_columns),
            valueText = if (displayGridModeSize > 0) {
                displayGridModeSize.toString()
            } else {
                stringResource(MR.strings.label_auto)
            },
            onChange = { displayGridModeSizeChange(it) },
            pillColor = MaterialTheme.colorScheme.surfaceContainerHighest,
        )
    }

    HeadingItem(MR.strings.overlay_header)
    LabeledCheckbox(
        label = stringResource(AYMR.strings.action_display_download_badge_anime),
        checked = overlayDownloaded,
        onCheckedChange = overlayDownloadedChange,
        modifier = Modifier.padding(
            horizontal = SettingsItemsPaddings.Horizontal,
        ),
    )
    LabeledCheckbox(
        label = stringResource(AYMR.strings.action_display_unseen_badge),
        checked = overlayUnseen,
        onCheckedChange = overlayUnseenChange,
        modifier = Modifier.padding(
            horizontal = SettingsItemsPaddings.Horizontal,
        ),
    )
    LabeledCheckbox(
        label = stringResource(MR.strings.action_display_local_badge),
        checked = overlayLocal,
        onCheckedChange = overlayLocalChange,
        modifier = Modifier.padding(
            horizontal = SettingsItemsPaddings.Horizontal,
        ),
    )
    LabeledCheckbox(
        label = stringResource(MR.strings.action_display_language_badge),
        checked = overlayLang,
        onCheckedChange = overlayLangChange,
        modifier = Modifier.padding(
            horizontal = SettingsItemsPaddings.Horizontal,
        ),
    )
    LabeledCheckbox(
        label = stringResource(AYMR.strings.action_display_show_continue_watching_button),
        checked = overlayContinue,
        onCheckedChange = overlayContinueChange,
        modifier = Modifier.padding(
            horizontal = SettingsItemsPaddings.Horizontal,
        ),
    )

    HeadingItem(AYMR.strings.action_display_grid_mode)
    listOf(
        MR.strings.show_title to Anime.SEASON_DISPLAY_MODE_SOURCE,
        AYMR.strings.show_season_number to Anime.SEASON_DISPLAY_MODE_NUMBER,
    ).map { (titleRes, mode) ->
        RadioItem(
            label = stringResource(titleRes),
            selected = displayMode == mode,
            onClick = { displayModeChange(mode) },
        )
    }
}

@PreviewLightDark
@Composable
private fun SeasonSettingsSheetPreview() {
    SeasonSheetPreview(unseenFilter = TriState.ENABLED_IS, downloadFilter = TriState.ENABLED_NOT)
}
