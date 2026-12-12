package eu.kanade.presentation.library.manga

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
import tachiyomi.domain.entries.manga.model.MangaCover
import tachiyomi.domain.library.model.LibraryDisplayMode
import tachiyomi.domain.library.service.LibraryPreferences

private fun previewManga(
    id: Long,
    title: String,
    total: Long,
    read: Long,
    isCompleted: Boolean = false,
    isDownloaded: Boolean = false,
): LibraryCardModel = LibraryCardModel(
    coverData = MangaCover(mangaId = id, sourceId = 1, isMangaFavorite = true, url = null, lastModified = 0),
    title = title,
    media = PillMedia.MANGA,
    pill = libraryPillText(
        media = null,
        unseenCount = total - read,
        isCompleted = isCompleted,
        showUnread = true,
    ),
    startedCount = read.takeIf { it > 0 },
    author = null,
    source = "MangaDex",
    progress = if (isCompleted) CardProgress.Complete else CardProgress.Chapters(read),
    progressFraction = if (isCompleted) 1f else read.toFloat() / total,
    isDownloaded = isDownloaded,
    isLocal = false,
    language = "",
    showContinue = false,
)

private val ChipGridItems = listOf(
    previewManga(1, "Berserk", total = 40, read = 28),
    previewManga(2, "Monster", total = 162, read = 162, isCompleted = true),
    previewManga(3, "Vagabond", total = 37, read = 37),
    previewManga(4, "Planetes", total = 33, read = 30, isDownloaded = true),
)

@TallBoardWidthPreview
@Composable
private fun MangaChipCardGridPreview() {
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
private fun MangaDisplayPageNewInterfacePreview() = DisplayPagePreview(true, LibraryDisplayMode.CardGrid)

@TallBoardWidthPreview
@Composable
private fun MangaDisplayPageOldInterfacePreview() = DisplayPagePreview(false, LibraryDisplayMode.ComfortableGrid)
