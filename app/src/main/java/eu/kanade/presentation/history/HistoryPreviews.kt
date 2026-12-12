package eu.kanade.presentation.history

import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import eu.kanade.presentation.library.components.TallBoardWidthPreview
import eu.kanade.presentation.theme.TachiyomiPreviewTheme
import eu.kanade.tachiyomi.ui.history.HistoryDateGroup
import eu.kanade.tachiyomi.ui.history.HistoryEntry
import eu.kanade.tachiyomi.ui.history.HistoryMedia
import eu.kanade.tachiyomi.ui.history.groupHistoryByDate
import eu.kanade.tachiyomi.ui.history.historyEntries
import tachiyomi.domain.entries.anime.model.AnimeCover
import tachiyomi.domain.entries.manga.model.MangaCover
import tachiyomi.domain.history.anime.model.AnimeHistoryWithRelations
import tachiyomi.domain.history.manga.model.MangaHistoryWithRelations
import java.time.LocalDateTime
import java.time.ZoneOffset
import java.util.Date

@TallBoardWidthPreview
@Composable
private fun HistoryAllPreview() {
    HistoryPreviewFrame(media = HistoryMedia.ALL, searchQuery = null, groups = groups(HistoryMedia.ALL))
}

@TallBoardWidthPreview
@Composable
private fun HistoryAnimePreview() {
    HistoryPreviewFrame(media = HistoryMedia.ANIME, searchQuery = null, groups = groups(HistoryMedia.ANIME))
}

@TallBoardWidthPreview
@Composable
private fun HistoryMangaPreview() {
    HistoryPreviewFrame(media = HistoryMedia.MANGA, searchQuery = null, groups = groups(HistoryMedia.MANGA))
}

@TallBoardWidthPreview
@Composable
private fun HistorySearchPreview() {
    HistoryPreviewFrame(media = HistoryMedia.ALL, searchQuery = "", groups = groups(HistoryMedia.ALL))
}

@TallBoardWidthPreview
@Composable
private fun HistoryEmptyPreview() {
    HistoryPreviewFrame(media = HistoryMedia.ALL, searchQuery = null, groups = emptyList())
}

@TallBoardWidthPreview
@Composable
private fun HistoryEmptySearchPreview() {
    HistoryPreviewFrame(media = HistoryMedia.ALL, searchQuery = "zzz", groups = emptyList())
}

@Composable
private fun HistoryPreviewFrame(
    media: HistoryMedia,
    searchQuery: String?,
    groups: List<HistoryDateGroup>,
) {
    TachiyomiPreviewTheme {
        Surface {
            HistoryMediaScreen(
                media = media,
                onSelectMedia = {},
                searchQuery = searchQuery,
                onSearchQueryChange = {},
                groups = groups,
                snackbarHostState = SnackbarHostState(),
                onClickCover = {},
                onClickResume = {},
                onClickFavorite = {},
                onClickDelete = {},
                onClickClearHistory = {},
            )
        }
    }
}

private fun groups(media: HistoryMedia): List<HistoryDateGroup> = groupHistoryByDate(
    historyEntries(
        media = media,
        anime = listOf(
            anime(1, "Frieren", 12.0, LocalDateTime.of(2026, 12, 10, 21, 5), inLibrary = true),
            anime(2, "Dungeon Meshi", 4.0, LocalDateTime.of(2026, 12, 9, 22, 40), inLibrary = false),
        ),
        manga = listOf(
            manga(1, "Chainsaw Man", 190.0, LocalDateTime.of(2026, 12, 10, 18, 30), inLibrary = false),
            manga(2, "Dandadan", 140.0, LocalDateTime.of(2026, 12, 9, 8, 15), inLibrary = true),
        ),
    ),
)

private fun anime(id: Long, title: String, episode: Double, at: LocalDateTime, inLibrary: Boolean) =
    AnimeHistoryWithRelations(
        id = id,
        episodeId = id,
        animeId = id,
        title = title,
        episodeNumber = episode,
        seenAt = at.toDate(),
        coverData = AnimeCover(id, 1L, inLibrary, null, 0L),
    )

private fun manga(id: Long, title: String, chapter: Double, at: LocalDateTime, inLibrary: Boolean) =
    MangaHistoryWithRelations(
        id = id,
        chapterId = id,
        mangaId = id,
        title = title,
        chapterNumber = chapter,
        readAt = at.toDate(),
        readDuration = 0L,
        coverData = MangaCover(id, 1L, inLibrary, null, 0L),
    )

private fun LocalDateTime.toDate() = Date.from(toInstant(ZoneOffset.UTC))
