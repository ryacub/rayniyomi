package eu.kanade.presentation.library.manga

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import eu.kanade.presentation.library.components.LibraryCard
import eu.kanade.presentation.library.components.LibraryCardGrid
import eu.kanade.presentation.library.components.TallBoardWidthPreview
import eu.kanade.presentation.theme.TachiyomiPreviewTheme
import eu.kanade.tachiyomi.source.MangaSource
import eu.kanade.tachiyomi.source.online.HttpSource
import eu.kanade.tachiyomi.ui.library.all.AllLibraryItem
import eu.kanade.tachiyomi.ui.library.all.CardOptions
import eu.kanade.tachiyomi.ui.library.all.toCardModel
import eu.kanade.tachiyomi.ui.library.manga.MangaLibraryItem
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import tachiyomi.core.common.preference.InMemoryPreferenceStore
import tachiyomi.domain.entries.manga.model.Manga
import tachiyomi.domain.library.manga.LibraryManga
import tachiyomi.domain.library.model.LibraryDisplayMode
import tachiyomi.domain.library.service.LibraryPreferences
import tachiyomi.domain.source.manga.model.StubMangaSource
import tachiyomi.domain.source.manga.service.MangaSourceManager

private object PreviewMangaSourceManager : MangaSourceManager {
    override val isInitialized: StateFlow<Boolean> get() = error(NOT_USED)
    override val sources: Flow<List<MangaSource>> get() = error(NOT_USED)
    override fun get(sourceKey: Long): MangaSource? = error(NOT_USED)
    override fun getOrStub(sourceKey: Long): MangaSource = error(NOT_USED)
    override fun getAll(): List<MangaSource> = error(NOT_USED)
    override fun getOnlineSources(): List<HttpSource> = error(NOT_USED)
    override fun getStubSources(): List<StubMangaSource> = error(NOT_USED)
}

private const val NOT_USED = "Not used by previews"

private fun previewManga(
    id: Long,
    title: String,
    total: Long,
    read: Long,
    status: Long = 0,
    downloadCount: Long = -1,
): AllLibraryItem.Manga {
    val library = LibraryManga(
        manga = Manga.create().copy(id = id, title = title, status = status),
        category = 0,
        totalChapters = total,
        readCount = read,
        bookmarkCount = 0,
        latestUpload = 0,
        chapterFetchedAt = 0,
        lastRead = 0,
    )
    return AllLibraryItem.Manga(
        MangaLibraryItem(library, downloadCount = downloadCount, sourceManager = PreviewMangaSourceManager),
    )
}

private val PreviewCardOptions = CardOptions(
    showUnread = true,
    showDownloads = true,
    showLocal = false,
    showLanguage = false,
    showContinue = false,
)

private val ChipGridItems = listOf(
    previewManga(1, "Berserk", total = 40, read = 28),
    previewManga(2, "Monster", total = 162, read = 162, status = 2),
    previewManga(3, "Vagabond", total = 37, read = 37),
    previewManga(4, "Planetes", total = 33, read = 30, downloadCount = 3),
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
                    itemKey = { it.key },
                ) { item ->
                    LibraryCard(
                        model = item.toCardModel(
                            options = PreviewCardOptions,
                            sourceName = "MangaDex",
                            showPillMedia = false,
                            showSeasonsLeft = true,
                        ),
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
