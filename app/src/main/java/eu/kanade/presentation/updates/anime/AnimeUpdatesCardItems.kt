package eu.kanade.presentation.updates.anime

import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import eu.kanade.presentation.browse.browseGroupedSection
import eu.kanade.presentation.components.relativeDateText
import eu.kanade.presentation.entries.anime.components.EpisodeDownloadAction
import eu.kanade.presentation.entries.anime.components.EpisodeDownloadIndicator
import eu.kanade.presentation.updates.UpdatesCardRow
import eu.kanade.presentation.updates.updatesLastUpdatedLine
import eu.kanade.presentation.util.animateItemFastScroll
import eu.kanade.tachiyomi.ui.updates.anime.AnimeUpdatesItem
import tachiyomi.i18n.aniyomi.AYMR
import tachiyomi.presentation.core.i18n.stringResource
import java.time.LocalDate

internal fun LazyListScope.animeUpdatesCardItems(
    lastUpdated: Long,
    uiModels: List<AnimeUpdatesUiModel>,
    selectionMode: Boolean,
    onUpdateSelected: (AnimeUpdatesItem, Boolean, Boolean, Boolean) -> Unit,
    onClickCover: (AnimeUpdatesItem) -> Unit,
    onClickUpdate: (AnimeUpdatesItem, altPlayer: Boolean) -> Unit,
    onDownloadEpisode: (List<AnimeUpdatesItem>, EpisodeDownloadAction) -> Unit,
) {
    updatesLastUpdatedLine(key = "animeUpdates-lastUpdated", lastUpdated = lastUpdated)

    uiModels.groupedByDate().forEach { (date, items) ->
        browseGroupedSection(
            groupKey = "anime-$date",
            header = { relativeDateText(date) },
            rows = items,
            rowKey = { "animeUpdates-${it.update.animeId}-${it.update.episodeId}" },
            itemModifier = { Modifier.animateItemFastScroll() },
        ) { updatesItem ->
            AnimeUpdatesCardRow(
                updatesItem = updatesItem,
                selectionMode = selectionMode,
                onUpdateSelected = onUpdateSelected,
                onClickCover = onClickCover,
                onClickUpdate = onClickUpdate,
                onDownloadEpisode = onDownloadEpisode,
            )
        }
    }
}

@Composable
private fun AnimeUpdatesCardRow(
    updatesItem: AnimeUpdatesItem,
    selectionMode: Boolean,
    onUpdateSelected: (AnimeUpdatesItem, Boolean, Boolean, Boolean) -> Unit,
    onClickCover: (AnimeUpdatesItem) -> Unit,
    onClickUpdate: (AnimeUpdatesItem, altPlayer: Boolean) -> Unit,
    onDownloadEpisode: (List<AnimeUpdatesItem>, EpisodeDownloadAction) -> Unit,
) {
    val update = updatesItem.update
    UpdatesCardRow(
        title = update.animeTitle,
        itemName = update.episodeName,
        coverData = update.coverData,
        selected = updatesItem.selected,
        read = update.seen,
        bookmark = update.bookmark,
        fillermark = update.fillermark,
        progress = update.lastSecondSeen
            .takeIf { !update.seen && it > 0L }
            ?.let {
                stringResource(
                    AYMR.strings.episode_progress,
                    formatProgress(it),
                    formatProgress(update.totalSeconds),
                )
            },
        onLongClick = { onUpdateSelected(updatesItem, !updatesItem.selected, true, true) },
        onClick = {
            if (selectionMode) {
                onUpdateSelected(updatesItem, !updatesItem.selected, true, false)
            } else {
                onClickUpdate(updatesItem, false)
            }
        },
        onClickCover = { onClickCover(updatesItem) }.takeIf { !selectionMode },
        downloadIndicator = { selectedColors ->
            EpisodeDownloadIndicator(
                enabled = !selectionMode,
                modifier = Modifier.padding(start = 4.dp),
                downloadStateProvider = updatesItem.downloadStateProvider,
                downloadProgressProvider = updatesItem.downloadProgressProvider,
                onClick = { onDownloadEpisode(listOf(updatesItem), it) },
                selectedColors = selectedColors,
            )
        },
    )
}

private fun List<AnimeUpdatesUiModel>.groupedByDate(): List<Pair<LocalDate, List<AnimeUpdatesItem>>> {
    val groups = mutableListOf<Pair<LocalDate, MutableList<AnimeUpdatesItem>>>()
    forEach { model ->
        when (model) {
            is AnimeUpdatesUiModel.Header -> groups += model.date to mutableListOf()
            is AnimeUpdatesUiModel.Item -> groups.lastOrNull()?.second?.add(model.item)
        }
    }
    return groups
}
