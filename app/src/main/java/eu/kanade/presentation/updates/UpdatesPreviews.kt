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
private fun UpdatesEmptyPreview() {
    UpdatesPreviewFrame(media = UpdatesMedia.ANIME, selectedCount = 0) {
        EmptyScreen(stringRes = MR.strings.information_no_recent)
    }
}

@Composable
private fun UpdatesPreviewFrame(
    media: UpdatesMedia,
    selectedCount: Int,
    content: @Composable () -> Unit,
) {
    TachiyomiPreviewTheme {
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
private fun AnimeList(selectedIds: Set<Long>) {
    val items = listOf(
        animeItem(1, "Frieren", "Episode 12", today, selectedIds, seen = false),
        animeItem(2, "Dungeon Meshi", "Episode 4", today, selectedIds, seen = true),
        animeItem(3, "Blue Lock", "Episode 30", earlier, selectedIds, seen = false, bookmark = true),
    )
    val uiModels = listOf(
        AnimeUpdatesUiModel.Header(today),
        AnimeUpdatesUiModel.Item(items[0]),
        AnimeUpdatesUiModel.Item(items[1]),
        AnimeUpdatesUiModel.Header(earlier),
        AnimeUpdatesUiModel.Item(items[2]),
    )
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
) = AnimeUpdatesItem(
    update = AnimeUpdatesWithRelations(
        animeId = id,
        animeTitle = title,
        episodeId = id,
        episodeName = episode,
        scanlator = null,
        seen = seen,
        bookmark = bookmark,
        fillermark = false,
        lastSecondSeen = 0,
        totalSeconds = 0,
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
    downloadStateProvider = { AnimeDownload.State.NOT_DOWNLOADED },
    downloadProgressProvider = { 0 },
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
