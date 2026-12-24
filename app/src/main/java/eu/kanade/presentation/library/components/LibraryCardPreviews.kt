package eu.kanade.presentation.library.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import eu.kanade.domain.ui.model.AppTheme
import eu.kanade.presentation.theme.TachiyomiPreviewTheme
import tachiyomi.domain.entries.anime.model.AnimeCover
import tachiyomi.domain.entries.manga.model.MangaCover

private val AnimeUnwatched = LibraryCardModel(
    coverData = AnimeCover(animeId = 1, sourceId = 1, isAnimeFavorite = true, url = null, lastModified = 0),
    title = "Frieren: Beyond Journey's End",
    media = PillMedia.ANIME,
    pill = LibraryPillText(PillMedia.ANIME, PillStatus.Unviewed(4)),
    startedCount = 24,
    author = "Madhouse",
    source = "AnimeKai",
    progress = CardProgress.Episodes(seen = 24, total = 28),
    progressFraction = 24f / 28f,
    isDownloaded = true,
    isLocal = false,
    language = "",
    showContinue = true,
)

private val MangaCompleted = LibraryCardModel(
    coverData = MangaCover(mangaId = 2, sourceId = 2, isMangaFavorite = true, url = null, lastModified = 0),
    title = "Monster",
    media = PillMedia.MANGA,
    pill = LibraryPillText(PillMedia.MANGA, PillStatus.Completed),
    startedCount = null,
    author = "Naoki Urasawa",
    source = "MangaDex",
    progress = CardProgress.Complete,
    progressFraction = 1f,
    isDownloaded = false,
    isLocal = false,
    language = "",
    showContinue = false,
)

@Composable
private fun PreviewCard(
    model: LibraryCardModel,
    isSelected: Boolean = false,
    appTheme: AppTheme = AppTheme.DEFAULT,
) {
    TachiyomiPreviewTheme(appTheme = appTheme) {
        Box(modifier = Modifier.padding(16.dp).width(180.dp)) {
            LibraryCard(
                model = model,
                isSelected = isSelected,
                inSelectionMode = isSelected,
                onClick = {},
                onLongClick = {},
                onClickContinue = if (model.showContinue) ({}) else null,
            )
        }
    }
}

@PreviewLightDark
@Composable
private fun LibraryCardAnimeUnwatchedPreview() = PreviewCard(AnimeUnwatched)

@PreviewLightDark
@Composable
private fun LibraryCardMangaCompletedPreview() = PreviewCard(MangaCompleted)

@PreviewLightDark
@Composable
private fun LibraryCardUnreadOptionOffPreview() = PreviewCard(
    AnimeUnwatched.copy(pill = LibraryPillText(PillMedia.ANIME, null), isDownloaded = false, showContinue = false),
)

@PreviewLightDark
@Composable
private fun LibraryCardSelectedPreview() = PreviewCard(AnimeUnwatched, isSelected = true)

@PreviewLightDark
@Composable
private fun LibraryCardSelectedDoomPreview() =
    PreviewCard(AnimeUnwatched, isSelected = true, appTheme = AppTheme.DOOM)

@PreviewLightDark
@Composable
private fun LibraryCardSelectedMatrixPreview() =
    PreviewCard(AnimeUnwatched, isSelected = true, appTheme = AppTheme.MATRIX)

@PreviewLightDark
@Composable
private fun LibraryCardLocalWithLanguagePreview() = PreviewCard(
    MangaCompleted.copy(
        pill = LibraryPillText(PillMedia.MANGA, PillStatus.Unviewed(12)),
        progress = CardProgress.Chapters(read = 18),
        progressFraction = 0.45f,
        startedCount = 18,
        isLocal = true,
        language = "ja",
    ),
)

@BoardWidthPreview
@Composable
private fun LibraryCardGridPreview() {
    TachiyomiPreviewTheme {
        Column {
            Box(modifier = Modifier.width(390.dp).height(560.dp)) {
                LibraryCardGrid(
                    items = listOf(AnimeUnwatched, MangaCompleted),
                    columnsPref = 2,
                    itemKey = { it.title },
                ) {
                    LibraryCard(
                        model = it,
                        isSelected = false,
                        inSelectionMode = false,
                        onClick = {},
                        onLongClick = {},
                        onClickContinue = null,
                    )
                }
            }
        }
    }
}
