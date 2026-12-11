package eu.kanade.presentation.library.anime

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
import eu.kanade.tachiyomi.animesource.AnimeSource
import eu.kanade.tachiyomi.animesource.model.FetchType
import eu.kanade.tachiyomi.animesource.online.AnimeHttpSource
import eu.kanade.tachiyomi.ui.library.all.AllLibraryItem
import eu.kanade.tachiyomi.ui.library.all.CardOptions
import eu.kanade.tachiyomi.ui.library.all.toCardModel
import eu.kanade.tachiyomi.ui.library.anime.AnimeLibraryItem
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import tachiyomi.core.common.preference.InMemoryPreferenceStore
import tachiyomi.domain.entries.anime.model.Anime
import tachiyomi.domain.library.anime.LibraryAnime
import tachiyomi.domain.library.model.LibraryDisplayMode
import tachiyomi.domain.library.service.LibraryPreferences
import tachiyomi.domain.source.anime.model.StubAnimeSource
import tachiyomi.domain.source.anime.service.AnimeSourceManager

private object PreviewAnimeSourceManager : AnimeSourceManager {
    override val isInitialized: StateFlow<Boolean> get() = error(NOT_USED)
    override val catalogueSources: Flow<List<AnimeSource>> get() = error(NOT_USED)
    override fun get(sourceKey: Long): AnimeSource? = error(NOT_USED)
    override fun getOrStub(sourceKey: Long): AnimeSource = error(NOT_USED)
    override fun getOnlineSources(): List<AnimeHttpSource> = error(NOT_USED)
    override fun getCatalogueSources(): List<AnimeSource> = error(NOT_USED)
    override fun getStubSources(): List<StubAnimeSource> = error(NOT_USED)
}

private const val NOT_USED = "Not used by previews"

private fun previewAnime(
    id: Long,
    title: String,
    total: Long,
    seen: Long,
    status: Long = 0,
    fetchType: FetchType = FetchType.Episodes,
    downloadCount: Long = -1,
): AllLibraryItem.Anime {
    val library = LibraryAnime(
        anime = Anime.create().copy(id = id, title = title, status = status, fetchType = fetchType),
        category = 0,
        totalCount = total,
        seenCount = seen,
        bookmarkCount = 0,
        fillermarkCount = 0,
        latestUpload = 0,
        episodeFetchedAt = 0,
        lastSeen = 0,
    )
    return AllLibraryItem.Anime(
        AnimeLibraryItem(library, downloadCount = downloadCount, sourceManager = PreviewAnimeSourceManager),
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
    previewAnime(1, "Frieren: Beyond Journey's End", total = 28, seen = 24),
    previewAnime(2, "Attack on Titan", total = 4, seen = 1, fetchType = FetchType.Seasons),
    previewAnime(3, "Cowboy Bebop", total = 26, seen = 26),
    previewAnime(4, "Mushishi", total = 26, seen = 20, downloadCount = 3),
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
                    itemKey = { it.key },
                ) { item ->
                    LibraryCard(
                        model = item.toCardModel(
                            options = PreviewCardOptions,
                            sourceName = "AnimeKai",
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
private fun AnimeDisplayPageNewInterfacePreview() = DisplayPagePreview(true, LibraryDisplayMode.CardGrid)

@TallBoardWidthPreview
@Composable
private fun AnimeDisplayPageOldInterfacePreview() = DisplayPagePreview(false, LibraryDisplayMode.ComfortableGrid)
