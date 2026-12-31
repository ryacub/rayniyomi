package eu.kanade.presentation.entries

import android.app.Application
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.test.core.app.ApplicationProvider
import cafe.adriel.voyager.core.screen.Screen
import eu.kanade.domain.base.BasePreferences
import eu.kanade.domain.source.service.SourcePreferences
import eu.kanade.domain.ui.UiPreferences
import eu.kanade.presentation.entries.anime.AnimeScreen
import eu.kanade.presentation.entries.manga.MangaScreen
import eu.kanade.tachiyomi.data.download.anime.model.AnimeDownload
import eu.kanade.tachiyomi.data.download.manga.model.MangaDownload
import eu.kanade.tachiyomi.di.AppGraph
import eu.kanade.tachiyomi.di.AppGraphHolder
import eu.kanade.tachiyomi.ui.entries.anime.AnimeScreenModel
import eu.kanade.tachiyomi.ui.entries.anime.EpisodeList
import eu.kanade.tachiyomi.ui.entries.manga.ChapterList
import eu.kanade.tachiyomi.ui.entries.manga.MangaScreenModel
import eu.kanade.tachiyomi.ui.player.settings.PlayerPreferences
import eu.kanade.tachiyomi.ui.updates.InMemoryPreferenceStore
import io.mockk.every
import io.mockk.mockk
import tachiyomi.domain.items.chapter.model.Chapter
import tachiyomi.domain.items.episode.model.Episode
import tachiyomi.domain.library.service.LibraryPreferences

internal fun installEntryScreenGraph(): UiPreferences {
    val store = InMemoryPreferenceStore()
    val context = ApplicationProvider.getApplicationContext<Application>()
    val basePreferences = BasePreferences(context, store)
    val uiPreferences = UiPreferences(store).apply { dynamicEntryCoverTheming().set(false) }
    val playerPreferences = PlayerPreferences(store)
    val sourcePreferences = SourcePreferences(store)
    AppGraphHolder.graph = mockk<AppGraph>(relaxed = true) {
        every { this@mockk.basePreferences } returns basePreferences
        every { this@mockk.uiPreferences } returns uiPreferences
        every { this@mockk.playerPreferences } returns playerPreferences
        every { this@mockk.sourcePreferences } returns sourcePreferences
    }
    return uiPreferences
}

internal fun testEpisode(id: Long, name: String = "Episode $id") = EpisodeList.Item(
    episode = Episode.create().copy(id = id, animeId = 1L, name = name, episodeNumber = id.toDouble()),
    downloadState = AnimeDownload.State.NOT_DOWNLOADED,
    downloadProgress = 0,
)

internal fun testChapter(id: Long) = ChapterList.Item(
    chapter = Chapter.create().copy(id = id, mangaId = 1L, name = "Chapter $id", chapterNumber = id.toDouble()),
    downloadState = MangaDownload.State.NOT_DOWNLOADED,
    downloadProgress = 0,
)

internal class EntryHostScreen(private val content: @Composable () -> Unit) : Screen {
    override val key = "host"

    @Composable
    override fun Content() = content()
}

@Composable
internal fun TestAnimeScreen(
    state: AnimeScreenModel.State.Success,
    isTabletUi: Boolean,
    navigateUp: () -> Unit = {},
    onAllEpisodeSelected: (Boolean) -> Unit = {},
    onFilterButtonClicked: () -> Unit = {},
    onSortButtonClicked: () -> Unit = {},
    onDisplayOptionsClicked: () -> Unit = {},
    onEpisodeClicked: () -> Unit = {},
) {
    AnimeScreen(
        state = state,
        relatedAnime = emptyList(),
        onRelatedClick = {},
        onRelatedLongClick = {},
        snackbarHostState = SnackbarHostState(),
        nextUpdate = null,
        isTabletUi = isTabletUi,
        episodeSwipeStartAction = LibraryPreferences.EpisodeSwipeAction.Disabled,
        episodeSwipeEndAction = LibraryPreferences.EpisodeSwipeAction.Disabled,
        showNextEpisodeAirTime = false,
        alwaysUseExternalPlayer = false,
        navigateUp = navigateUp,
        onEpisodeClicked = { _, _ -> onEpisodeClicked() },
        onDownloadEpisode = null,
        onAddToLibraryClicked = {},
        onWebViewClicked = null,
        onWebViewLongClicked = null,
        onTrackingClicked = null,
        onTagSearch = {},
        onFilterButtonClicked = onFilterButtonClicked,
        onSortButtonClicked = onSortButtonClicked,
        onDisplayOptionsClicked = onDisplayOptionsClicked,
        onRefresh = {},
        onContinueWatching = {},
        onSearch = { _, _ -> },
        onCoverClicked = {},
        onShareClicked = null,
        onDownloadActionClicked = null,
        onEditCategoryClicked = null,
        onEditFetchIntervalClicked = null,
        onMigrateClicked = null,
        changeAnimeSkipIntro = null,
        onMultiBookmarkClicked = { _, _ -> },
        onMultiFillermarkClicked = { _, _ -> },
        onMultiMarkAsSeenClicked = { _, _ -> },
        onMarkPreviousAsSeenClicked = {},
        onMultiDeleteClicked = {},
        onEpisodeSwipe = { _, _ -> },
        onEpisodeSelected = { _, _, _, _ -> },
        onAllEpisodeSelected = onAllEpisodeSelected,
        onInvertSelection = {},
        onSeasonClicked = {},
        onContinueWatchingClicked = null,
    )
}

@Composable
internal fun TestMangaScreen(
    state: MangaScreenModel.State.Success,
    isTabletUi: Boolean,
    navigateUp: () -> Unit = {},
    onChapterClicked: () -> Unit = {},
    onAllChapterSelected: (Boolean) -> Unit = {},
    onFilterButtonClicked: () -> Unit = {},
    onSortButtonClicked: () -> Unit = {},
    onDisplayOptionsClicked: () -> Unit = {},
) {
    MangaScreen(
        state = state,
        snackbarHostState = SnackbarHostState(),
        nextUpdate = null,
        isTabletUi = isTabletUi,
        chapterSwipeStartAction = LibraryPreferences.ChapterSwipeAction.Disabled,
        chapterSwipeEndAction = LibraryPreferences.ChapterSwipeAction.Disabled,
        navigateUp = navigateUp,
        onChapterClicked = { _, _ -> onChapterClicked() },
        onDownloadChapter = null,
        onAddToLibraryClicked = {},
        onWebViewClicked = null,
        onWebViewLongClicked = null,
        onTrackingClicked = {},
        onTagSearch = {},
        onFilterButtonClicked = onFilterButtonClicked,
        onSortButtonClicked = onSortButtonClicked,
        onDisplayOptionsClicked = onDisplayOptionsClicked,
        onRefresh = {},
        onContinueReading = {},
        onSearch = { _, _ -> },
        onCoverClicked = {},
        onShareClicked = null,
        onDownloadActionClicked = null,
        onEditCategoryClicked = null,
        onEditFetchIntervalClicked = null,
        onMigrateClicked = null,
        onMultiBookmarkClicked = { _, _ -> },
        onMultiMarkAsReadClicked = { _, _ -> },
        onMarkPreviousAsReadClicked = {},
        onMultiDeleteClicked = {},
        onChapterSwipe = { _, _ -> },
        onTranslationChapter = null,
        onChapterSelected = { _, _, _, _ -> },
        onAllChapterSelected = onAllChapterSelected,
        onInvertSelection = {},
    )
}
