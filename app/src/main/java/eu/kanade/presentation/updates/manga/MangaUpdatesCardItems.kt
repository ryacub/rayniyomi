package eu.kanade.presentation.updates.manga

import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import eu.kanade.presentation.browse.browseGroupedSection
import eu.kanade.presentation.components.relativeDateText
import eu.kanade.presentation.entries.manga.components.ChapterDownloadAction
import eu.kanade.presentation.entries.manga.components.ChapterDownloadIndicator
import eu.kanade.presentation.updates.UpdatesCardRow
import eu.kanade.presentation.updates.updatesLastUpdatedLine
import eu.kanade.presentation.util.animateItemFastScroll
import eu.kanade.tachiyomi.ui.updates.manga.MangaUpdatesItem
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.i18n.stringResource
import java.time.LocalDate

internal fun LazyListScope.mangaUpdatesCardItems(
    lastUpdated: Long,
    uiModels: List<MangaUpdatesUiModel>,
    selectionMode: Boolean,
    onUpdateSelected: (MangaUpdatesItem, Boolean, Boolean, Boolean) -> Unit,
    onClickCover: (MangaUpdatesItem) -> Unit,
    onClickUpdate: (MangaUpdatesItem) -> Unit,
    onDownloadChapter: (List<MangaUpdatesItem>, ChapterDownloadAction) -> Unit,
) {
    updatesLastUpdatedLine(key = "mangaUpdates-lastUpdated", lastUpdated = lastUpdated)

    uiModels.groupedByDate().forEach { (date, items) ->
        browseGroupedSection(
            groupKey = "manga-$date",
            header = { relativeDateText(date) },
            rows = items,
            rowKey = { "mangaUpdates-${it.update.mangaId}-${it.update.chapterId}" },
            itemModifier = { Modifier.animateItemFastScroll() },
        ) { updatesItem ->
            MangaUpdatesCardRow(
                updatesItem = updatesItem,
                selectionMode = selectionMode,
                onUpdateSelected = onUpdateSelected,
                onClickCover = onClickCover,
                onClickUpdate = onClickUpdate,
                onDownloadChapter = onDownloadChapter,
            )
        }
    }
}

@Composable
private fun MangaUpdatesCardRow(
    updatesItem: MangaUpdatesItem,
    selectionMode: Boolean,
    onUpdateSelected: (MangaUpdatesItem, Boolean, Boolean, Boolean) -> Unit,
    onClickCover: (MangaUpdatesItem) -> Unit,
    onClickUpdate: (MangaUpdatesItem) -> Unit,
    onDownloadChapter: (List<MangaUpdatesItem>, ChapterDownloadAction) -> Unit,
) {
    val update = updatesItem.update
    UpdatesCardRow(
        title = update.mangaTitle,
        itemName = update.chapterName,
        coverData = update.coverData,
        selected = updatesItem.selected,
        read = update.read,
        bookmark = update.bookmark,
        fillermark = false,
        progress = update.lastPageRead
            .takeIf { !update.read && it > 0L }
            ?.let { stringResource(MR.strings.chapter_progress, it + 1) },
        onLongClick = { onUpdateSelected(updatesItem, !updatesItem.selected, true, true) },
        onClick = {
            if (selectionMode) {
                onUpdateSelected(updatesItem, !updatesItem.selected, true, false)
            } else {
                onClickUpdate(updatesItem)
            }
        },
        onClickCover = { onClickCover(updatesItem) }.takeIf { !selectionMode },
        downloadIndicator = { selectedColors ->
            ChapterDownloadIndicator(
                enabled = !selectionMode,
                modifier = Modifier.padding(start = 4.dp),
                downloadStateProvider = updatesItem.downloadStateProvider,
                downloadProgressProvider = updatesItem.downloadProgressProvider,
                onClick = { onDownloadChapter(listOf(updatesItem), it) },
                selectedColors = selectedColors,
            )
        },
    )
}

private fun List<MangaUpdatesUiModel>.groupedByDate(): List<Pair<LocalDate, List<MangaUpdatesItem>>> {
    val groups = mutableListOf<Pair<LocalDate, MutableList<MangaUpdatesItem>>>()
    forEach { model ->
        when (model) {
            is MangaUpdatesUiModel.Header -> groups += model.date to mutableListOf()
            is MangaUpdatesUiModel.Item -> groups.lastOrNull()?.second?.add(model.item)
        }
    }
    return groups
}
