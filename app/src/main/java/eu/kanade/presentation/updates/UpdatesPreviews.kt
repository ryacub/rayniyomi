package eu.kanade.presentation.updates

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Book
import androidx.compose.material.icons.outlined.PlayCircle
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import eu.kanade.domain.ui.model.AppTheme
import eu.kanade.presentation.browse.browseCardGap
import eu.kanade.presentation.components.AppBar
import eu.kanade.presentation.components.MediaChip
import eu.kanade.presentation.components.MediaChipRow
import eu.kanade.presentation.library.components.TallBoardWidthPreview
import eu.kanade.presentation.theme.TachiyomiPreviewTheme
import eu.kanade.presentation.updates.anime.AnimeUpdatesUiModel
import eu.kanade.presentation.updates.anime.animeUpdatesCardItems
import eu.kanade.presentation.updates.manga.MangaUpdatesUiModel
import eu.kanade.presentation.updates.manga.mangaUpdatesCardItems
import eu.kanade.tachiyomi.data.download.anime.model.AnimeDownload
import eu.kanade.tachiyomi.data.download.manga.model.MangaDownload
import eu.kanade.tachiyomi.ui.updates.UpdatesMedia
import eu.kanade.tachiyomi.ui.updates.anime.AnimeUpdatesItem
import eu.kanade.tachiyomi.ui.updates.manga.MangaUpdatesItem
import tachiyomi.domain.entries.anime.model.AnimeCover
import tachiyomi.domain.entries.manga.model.MangaCover
import tachiyomi.domain.updates.anime.model.AnimeUpdatesWithRelations
import tachiyomi.domain.updates.manga.model.MangaUpdatesWithRelations
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.screens.EmptyScreen
import java.time.LocalDate

private val today = LocalDate.of(2026, 12, 10)
private val earlier = LocalDate.of(2026, 12, 9)

@TallBoardWidthPreview
@Composable
private fun UpdatesAnimeListPreview() {
    UpdatesPreviewFrame(media = UpdatesMedia.ANIME, selectedCount = 0) {
        AnimeList(selectedIds = emptySet())
    }
}

@TallBoardWidthPreview
@Composable
private fun UpdatesMangaListPreview() {
    UpdatesPreviewFrame(media = UpdatesMedia.MANGA, selectedCount = 0) {
        MangaList(selectedIds = emptySet())
    }
}

@TallBoardWidthPreview
@Composable
private fun UpdatesAnimeSelectionPreview() {
    UpdatesPreviewFrame(media = UpdatesMedia.ANIME, selectedCount = 2) {
        AnimeList(selectedIds = setOf(1L, 3L))
    }
}

@TallBoardWidthPreview
@Composable
private fun UpdatesSelectionDoomPreview() = SelectionPreview(AppTheme.DOOM)

@TallBoardWidthPreview
@Composable
private fun UpdatesSelectionMatrixPreview() = SelectionPreview(AppTheme.MATRIX)

@Preview(name = "Light", widthDp = 390, heightDp = 800)
@Composable
private fun UpdatesDownloadStatesMatrixPreview() {
    val selectedIds = (1L..6L).toSet()
    val states = listOf(
        Triple("Not downloaded", AnimeDownload.State.NOT_DOWNLOADED, 0),
        Triple("Queued", AnimeDownload.State.QUEUE, 0),
        Triple("Downloading 25", AnimeDownload.State.DOWNLOADING, 25),
        Triple("Downloading 75", AnimeDownload.State.DOWNLOADING, 75),
        Triple("Downloaded", AnimeDownload.State.DOWNLOADED, 0),
        Triple("Download error", AnimeDownload.State.ERROR, 0),
    )
    val items = states.mapIndexed { index, (title, state, progress) ->
        animeItem(
            index + 1L,
            title,
            "Episode ${index + 1}",
            today,
            selectedIds,
            seen = false,
            downloadState = state,
            downloadProgress = progress,
        )
    }
    UpdatesPreviewFrame(media = UpdatesMedia.ANIME, selectedCount = items.size, appTheme = AppTheme.MATRIX) {
        AnimeList(selectedIds = selectedIds, items = items)
    }
}

@Composable
private fun SelectionPreview(appTheme: AppTheme) {
    val selectedIds = setOf(1L, 2L)
    val items = listOf(
        animeItem(
            1,
            "Frieren",
            "Episode 12",
            today,
            selectedIds,
            seen = false,
            bookmark = true,
            fillermark = true,
            lastSecondSeen = 600_000,
            totalSeconds = 1_440_000,
        ),
        animeItem(2, "Dungeon Meshi", "Episode 4", today, selectedIds, seen = true),
        animeItem(3, "Blue Lock", "Episode 30", earlier, selectedIds, seen = false),
    )
    UpdatesPreviewFrame(media = UpdatesMedia.ANIME, selectedCount = selectedIds.size, appTheme = appTheme) {
        AnimeList(selectedIds = selectedIds, items = items)
    }
}

@TallBoardWidthPreview
@Composable
private fun UpdatesEmptyPreview() {
    UpdatesPreviewFrame(media = UpdatesMedia.ANIME, selectedCount = 0) {
        EmptyScreen(stringRes = MR.strings.information_no_recent)
    }
}

@Composable
private fun UpdatesPreviewFrame(
    media: UpdatesMedia,
    selectedCount: Int,
    appTheme: AppTheme = AppTheme.DEFAULT,
    content: @Composable () -> Unit,
) {
    TachiyomiPreviewTheme(appTheme = appTheme) {
        Surface {
            Column {
                AppBar(
                    title = stringResource(MR.strings.label_recent_updates),
                    actionModeCounter = selectedCount,
                )
                if (selectedCount == 0) {
                    MediaChipRow(
                        chips = listOf(
                            MediaChip(UpdatesMedia.ANIME, "Anime", Icons.Outlined.PlayCircle),
                            MediaChip(UpdatesMedia.MANGA, "Manga", Icons.Outlined.Book),
                        ),
                        selected = media,
                        onSelect = {},
                    )
                }
                content()
            }
        }
    }
}

@Composable
private fun AnimeList(
    selectedIds: Set<Long>,
    items: List<AnimeUpdatesItem> = listOf(
        animeItem(1, "Frieren", "Episode 12", today, selectedIds, seen = false),
        animeItem(2, "Dungeon Meshi", "Episode 4", today, selectedIds, seen = true),
        animeItem(3, "Blue Lock", "Episode 30", earlier, selectedIds, seen = false, bookmark = true),
    ),
) {
    val uiModels = items.groupBy { it.fetchDate }.flatMap { (date, dayItems) ->
        listOf(AnimeUpdatesUiModel.Header(date)) + dayItems.map { AnimeUpdatesUiModel.Item(it) }
    }
    LazyColumn(
        contentPadding = updatesCardListPadding(PaddingValues()),
        verticalArrangement = Arrangement.spacedBy(browseCardGap),
    ) {
        animeUpdatesCardItems(
            lastUpdated = 0L,
            uiModels = uiModels,
            selectionMode = selectedIds.isNotEmpty(),
            onUpdateSelected = { _, _, _, _ -> },
            onClickCover = {},
            onClickUpdate = { _, _ -> },
            onDownloadEpisode = { _, _ -> },
        )
    }
}

@Composable
private fun MangaList(selectedIds: Set<Long>) {
    val items = listOf(
        mangaItem(1, "Chainsaw Man", "Chapter 190", today, selectedIds, read = false),
        mangaItem(2, "Dandadan", "Chapter 140", earlier, selectedIds, read = true),
    )
    val uiModels = listOf(
        MangaUpdatesUiModel.Header(today),
        MangaUpdatesUiModel.Item(items[0]),
        MangaUpdatesUiModel.Header(earlier),
        MangaUpdatesUiModel.Item(items[1]),
    )
    LazyColumn(
        contentPadding = updatesCardListPadding(PaddingValues()),
        verticalArrangement = Arrangement.spacedBy(browseCardGap),
    ) {
        mangaUpdatesCardItems(
            lastUpdated = 0L,
            uiModels = uiModels,
            selectionMode = selectedIds.isNotEmpty(),
            onUpdateSelected = { _, _, _, _ -> },
            onClickCover = {},
            onClickUpdate = {},
            onDownloadChapter = { _, _ -> },
        )
    }
}

private fun animeItem(
    id: Long,
    title: String,
    episode: String,
    date: LocalDate,
    selectedIds: Set<Long>,
    seen: Boolean,
    bookmark: Boolean = false,
    fillermark: Boolean = false,
    lastSecondSeen: Long = 0,
    totalSeconds: Long = 0,
    downloadState: AnimeDownload.State = AnimeDownload.State.NOT_DOWNLOADED,
    downloadProgress: Int = 0,
) = AnimeUpdatesItem(
    update = AnimeUpdatesWithRelations(
        animeId = id,
        animeTitle = title,
        episodeId = id,
        episodeName = episode,
        scanlator = null,
        seen = seen,
        bookmark = bookmark,
        fillermark = fillermark,
        lastSecondSeen = lastSecondSeen,
        totalSeconds = totalSeconds,
        sourceId = 1,
        dateFetch = 0,
        coverData = AnimeCover(
            animeId = id,
            sourceId = 1,
            isAnimeFavorite = true,
            url = null,
            lastModified = 0,
        ),
    ),
    downloadStateProvider = { downloadState },
    downloadProgressProvider = { downloadProgress },
    selected = id in selectedIds,
    fetchDate = date,
)

private fun mangaItem(
    id: Long,
    title: String,
    chapter: String,
    date: LocalDate,
    selectedIds: Set<Long>,
    read: Boolean,
) = MangaUpdatesItem(
    update = MangaUpdatesWithRelations(
        mangaId = id,
        mangaTitle = title,
        chapterId = id,
        chapterName = chapter,
        scanlator = null,
        read = read,
        bookmark = false,
        lastPageRead = 0,
        sourceId = 1,
        dateFetch = 0,
        coverData = MangaCover(
            mangaId = id,
            sourceId = 1,
            isMangaFavorite = true,
            url = null,
            lastModified = 0,
        ),
    ),
    downloadStateProvider = { MangaDownload.State.NOT_DOWNLOADED },
    downloadProgressProvider = { 0 },
    selected = id in selectedIds,
    fetchDate = date,
)
