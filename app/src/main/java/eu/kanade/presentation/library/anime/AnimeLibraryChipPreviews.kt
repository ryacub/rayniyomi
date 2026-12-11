package eu.kanade.presentation.library.anime

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import eu.kanade.presentation.library.components.CardProgress
import eu.kanade.presentation.library.components.LibraryCard
import eu.kanade.presentation.library.components.LibraryCardGrid
import eu.kanade.presentation.library.components.LibraryCardModel
import eu.kanade.presentation.library.components.PillMedia
import eu.kanade.presentation.library.components.TallBoardWidthPreview
import eu.kanade.presentation.library.components.libraryPillText
import eu.kanade.presentation.theme.TachiyomiPreviewTheme
import tachiyomi.core.common.preference.InMemoryPreferenceStore
import tachiyomi.domain.entries.anime.model.AnimeCover
import tachiyomi.domain.library.model.LibraryDisplayMode
import tachiyomi.domain.library.service.LibraryPreferences

private fun previewAnime(
    id: Long,
    title: String,
    total: Long,
    seen: Long,
    isSeasonParent: Boolean = false,
    isDownloaded: Boolean = false,
): LibraryCardModel = LibraryCardModel(
    coverData = AnimeCover(animeId = id, sourceId = 1, isAnimeFavorite = true, url = null, lastModified = 0),
    title = title,
    media = PillMedia.ANIME,
    pill = libraryPillText(
        media = null,
        unseenCount = total - seen,
        isCompleted = false,
        showUnread = true,
        isSeasonParent = isSeasonParent,
    ),
    startedCount = seen.takeIf { it > 0 },
    author = null,
    source = "AnimeKai",
    progress = CardProgress.Episodes(seen, total),
    progressFraction = seen.toFloat() / total,
    isDownloaded = isDownloaded,
    isLocal = false,
    language = "",
    showContinue = false,
)

private val ChipGridItems = listOf(
    previewAnime(1, "Frieren: Beyond Journey's End", total = 28, seen = 24),
    previewAnime(2, "Attack on Titan", total = 4, seen = 1, isSeasonParent = true),
    previewAnime(3, "Cowboy Bebop", total = 26, seen = 26),
    previewAnime(4, "Mushishi", total = 26, seen = 20, isDownloaded = true),
)

@TallBoardWidthPreview
@Composable
private fun AnimeChipCardGridPreview() {
    TachiyomiPreviewTheme {
        Surface {
            Box(modifier = Modifier.width(390.dp).height(800.dp)) {
                LibraryCardGrid(
                    items = ChipGridItems,
                    columnsPref = 2,
                    itemKey = { it.title },
                ) { model ->
                    LibraryCard(
                        model = model,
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

@Composable
private fun DisplayPagePreview(newUi: Boolean, mode: LibraryDisplayMode) {
    val preferences = LibraryPreferences(InMemoryPreferenceStore(emptySequence()))
    TachiyomiPreviewTheme {
        Surface {
            Column {
                DisplayPage(
                    libraryPreferences = preferences,
                    displayMode = mode,
                    newUi = newUi,
                    onSelectDisplayMode = {},
                )
            }
        }
    }
}

@TallBoardWidthPreview
@Composable
private fun AnimeDisplayPageNewInterfacePreview() = DisplayPagePreview(true, LibraryDisplayMode.CardGrid)

@TallBoardWidthPreview
@Composable
private fun AnimeDisplayPageOldInterfacePreview() = DisplayPagePreview(false, LibraryDisplayMode.ComfortableGrid)
