package eu.kanade.presentation.entries.anime

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.FileDownload
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.crossfade
import eu.kanade.presentation.components.ConnectedPair
import eu.kanade.presentation.components.FilterRow3
import eu.kanade.presentation.components.MultiChoiceChips
import eu.kanade.presentation.components.SheetChip
import eu.kanade.presentation.components.SingleChoiceChips
import eu.kanade.presentation.entries.components.EntryOrderPair
import eu.kanade.presentation.entries.components.EntrySheetPageColumn
import eu.kanade.presentation.entries.components.EntrySheetPreviewFrame
import eu.kanade.presentation.entries.components.EntryShownHeader
import eu.kanade.presentation.entries.components.SeasonBlock
import eu.kanade.presentation.entries.components.ShownCount
import eu.kanade.presentation.entries.components.activeFilterCount
import eu.kanade.presentation.entries.components.episodeSortKind
import eu.kanade.presentation.util.formatEpisodeNumber
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import tachiyomi.core.common.preference.TriState
import tachiyomi.domain.entries.anime.model.Anime
import tachiyomi.i18n.MR
import tachiyomi.i18n.aniyomi.AYMR
import tachiyomi.presentation.core.components.SettingsItemsPaddings
import tachiyomi.presentation.core.i18n.stringResource

internal data class EpisodeSample(val name: String, val number: Double, val previewUrl: String?)

private const val MAX_NUMBERED_BLOCKS = 30

@Composable
internal fun ColumnScope.EpisodeSheetFilterPage(
    shown: ShownCount,
    blocks: ImmutableList<SeasonBlock>,
    onResetFilters: () -> Unit,
    unseenFilter: TriState,
    onUnseenFilterChanged: (TriState) -> Unit,
    downloadFilter: TriState,
    onDownloadFilterChanged: ((TriState) -> Unit)?,
    bookmarkedFilter: TriState,
    onBookmarkedFilterChanged: (TriState) -> Unit,
    fillermarkedFilter: TriState,
    onFillermarkedFilterChanged: (TriState) -> Unit,
) {
    EntryShownHeader(
        text = stringResource(AYMR.strings.entry_sheet_episodes_shown, shown.shown, shown.total),
        onReset = onResetFilters,
    )
    SeasonBar(blocks)
    FilterRow3(
        label = stringResource(AYMR.strings.action_filter_unseen),
        icon = Icons.Outlined.Visibility,
        state = unseenFilter,
        onSelect = onUnseenFilterChanged,
    )
    FilterRow3(
        label = stringResource(MR.strings.label_downloaded),
        icon = Icons.Outlined.FileDownload,
        state = downloadFilter,
        onSelect = onDownloadFilterChanged,
    )
    FilterRow3(
        label = stringResource(MR.strings.action_filter_bookmarked),
        icon = Icons.Outlined.BookmarkBorder,
        state = bookmarkedFilter,
        onSelect = onBookmarkedFilterChanged,
    )
    FilterRow3(
        label = stringResource(AYMR.strings.action_filter_fillermarked),
        icon = Icons.Outlined.Flag,
        state = fillermarkedFilter,
        onSelect = onFillermarkedFilterChanged,
    )
}

@Composable
private fun SeasonBar(blocks: ImmutableList<SeasonBlock>) {
    if (blocks.isEmpty()) return
    val modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = SettingsItemsPaddings.Horizontal, vertical = 4.dp)
        .clearAndSetSemantics {}
    val lit = MaterialTheme.colorScheme.primary
    val unlit = MaterialTheme.colorScheme.surfaceContainerHighest

    if (blocks.size > MAX_NUMBERED_BLOCKS) {
        Canvas(modifier.height(24.dp)) {
            val pitch = size.width / blocks.size
            val tickWidth = (pitch * 0.6f).coerceAtLeast(1f)
            blocks.forEachIndexed { index, block ->
                val x = index * pitch
                val left = if (layoutDirection == LayoutDirection.Rtl) size.width - x - tickWidth else x
                drawRect(
                    color = if (block.lit) lit else unlit,
                    topLeft = Offset(left, 0f),
                    size = Size(tickWidth, size.height),
                )
            }
        }
        return
    }

    FlowRow(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        blocks.forEach { block ->
            Box(
                modifier = Modifier
                    .sizeIn(minWidth = 28.dp, minHeight = 28.dp)
                    .background(if (block.lit) lit else unlit, RoundedCornerShape(6.dp))
                    .padding(horizontal = 4.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = block.label,
                    color = if (block.lit) {
                        MaterialTheme.colorScheme.onPrimary
                    } else {
                        MaterialTheme.colorScheme.onSurface
                    },
                    style = MaterialTheme.typography.labelSmall,
                )
            }
        }
    }
}

@Composable
internal fun ColumnScope.EpisodeSheetSortPage(
    sortingMode: Long,
    sortDescending: Boolean,
    highestNumber: Double,
    onSortModeChanged: (Long) -> Unit,
) {
    val modes = listOf(
        Anime.EPISODE_SORTING_NUMBER,
        Anime.EPISODE_SORTING_UPLOAD_DATE,
        Anime.EPISODE_SORTING_SOURCE,
        Anime.EPISODE_SORTING_ALPHABET,
    )
    SingleChoiceChips(
        label = stringResource(AYMR.strings.entry_sheet_sort_by),
        options = persistentListOf(
            stringResource(AYMR.strings.show_episode_number),
            stringResource(AYMR.strings.entry_sheet_sort_upload_date),
            stringResource(AYMR.strings.entry_sheet_sort_source),
            stringResource(AYMR.strings.entry_sheet_sort_name),
        ),
        selectedIndex = modes.indexOf(sortingMode).takeIf { it >= 0 }
            ?: modes.indexOf(Anime.EPISODE_SORTING_SOURCE),
        onSelect = { onSortModeChanged(modes[it]) },
    )
    EntryOrderPair(
        kind = episodeSortKind(sortingMode),
        sortDescending = sortDescending,
        highestNumber = formatEpisodeNumber(highestNumber),
        onFlip = { onSortModeChanged(sortingMode) },
    )
}

@Composable
internal fun ColumnScope.EpisodeSheetDisplayPage(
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
    ConnectedPair(
        label = stringResource(AYMR.strings.entry_sheet_name_episodes_by),
        first = stringResource(MR.strings.show_title),
        second = stringResource(AYMR.strings.show_episode_number),
        firstSelected = !byNumber,
        onSelect = { first ->
            onDisplayModeChanged(if (first) Anime.EPISODE_DISPLAY_NAME else Anime.EPISODE_DISPLAY_NUMBER)
        },
    )
    val showPreviewsFlag = if (showPreviews) Anime.EPISODE_SHOW_NOT_PREVIEWS else Anime.EPISODE_SHOW_PREVIEWS
    val showSummariesFlag = if (showSummaries) Anime.EPISODE_SHOW_NOT_SUMMARIES else Anime.EPISODE_SHOW_SUMMARIES
    MultiChoiceChips(
        label = stringResource(AYMR.strings.entry_sheet_show),
        chips = persistentListOf(
            SheetChip(
                label = stringResource(AYMR.strings.entry_sheet_thumbnails),
                selected = showPreviews,
                onClick = { onShowPreviewsEnabled(showPreviewsFlag) },
            ),
            SheetChip(
                label = stringResource(AYMR.strings.entry_sheet_summaries),
                selected = showSummaries,
                onClick = { onShowSummariesEnabled(showSummariesFlag) },
            ),
        ),
    )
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

private fun previewBlocks(count: Int): ImmutableList<SeasonBlock> =
    (1..count).map { SeasonBlock(label = it.toString(), lit = it % 3 != 0) }.toImmutableList()

@Composable
internal fun EpisodeSheetPreview(
    page: Int = 0,
    title: String = PREVIEW_TITLE,
    total: Int = 12,
    unseenFilter: TriState = TriState.DISABLED,
    downloadFilter: TriState = TriState.DISABLED,
    downloadLocked: Boolean = false,
    fontScale: Float = 1f,
    lowContrastCover: Boolean = false,
) {
    val blocks = previewBlocks(total)
    EntrySheetPreviewFrame(
        page = page,
        title = title,
        activeFilters = activeFilterCount(listOf(unseenFilter, downloadFilter)),
        fontScale = fontScale,
        lowContrastCover = lowContrastCover,
    ) { current ->
        EntrySheetPageColumn {
            when (current) {
                0 -> EpisodeSheetFilterPage(
                    shown = ShownCount(shown = blocks.count { it.lit }, total = total),
                    blocks = blocks,
                    onResetFilters = {},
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
                    sortingMode = Anime.EPISODE_SORTING_NUMBER,
                    sortDescending = false,
                    highestNumber = total.toDouble(),
                    onSortModeChanged = {},
                )
                2 -> EpisodeSheetDisplayPage(
                    sample = EpisodeSample(
                        name = if (title == PREVIEW_TITLE) "Romance Dawn" else title,
                        number = 1.0,
                        previewUrl = null,
                    ).takeIf { total > 0 },
                    displayMode = Anime.EPISODE_DISPLAY_NAME,
                    onDisplayModeChanged = {},
                    showPreviews = true,
                    onShowPreviewsEnabled = {},
                    showSummaries = false,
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
private fun EpisodeSheetFortyPreview() {
    EpisodeSheetPreview(total = 40)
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
private fun EpisodeSheetDisplayNoCoverPreview() {
    EpisodeSheetPreview(page = 2)
}

@PreviewLightDark
@Composable
private fun EpisodeSheetLowContrastCoverPreview() {
    EpisodeSheetPreview(unseenFilter = TriState.ENABLED_IS, lowContrastCover = true)
}
