package eu.kanade.tachiyomi.ui.history

import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import eu.kanade.presentation.history.HistoryDeleteAllDialog
import eu.kanade.presentation.history.HistoryMediaScreen
import eu.kanade.tachiyomi.ui.entries.anime.AnimeScreen
import eu.kanade.tachiyomi.ui.entries.manga.MangaScreen
import eu.kanade.tachiyomi.ui.history.anime.AnimeHistoryDialogs
import eu.kanade.tachiyomi.ui.history.anime.AnimeHistoryEventsEffect
import eu.kanade.tachiyomi.ui.history.anime.AnimeHistoryScreenModel
import eu.kanade.tachiyomi.ui.history.manga.MangaHistoryDialogs
import eu.kanade.tachiyomi.ui.history.manga.MangaHistoryEventsEffect
import eu.kanade.tachiyomi.ui.history.manga.MangaHistoryScreenModel
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import tachiyomi.core.common.i18n.stringResource
import tachiyomi.core.common.preference.Preference
import tachiyomi.presentation.core.util.collectAsStateWithLifecycle

@Composable
internal fun HistoryMediaContent(
    animeModel: AnimeHistoryScreenModel,
    mangaModel: MangaHistoryScreenModel,
    chipPreference: Preference<HistoryMedia>,
) {
    val context = LocalContext.current
    val navigator = LocalNavigator.currentOrThrow
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val animeState by animeModel.state.collectAsStateWithLifecycle()
    val mangaState by mangaModel.state.collectAsStateWithLifecycle()
    val query by animeModel.query.collectAsStateWithLifecycle()
    val media by chipPreference.collectAsStateWithLifecycle()
    var confirmClearAll by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) { mangaModel.search(animeModel.query.value) }

    val groups = remember(animeState.list, mangaState.list, media) {
        val animeLoading = animeState.list == null && media != HistoryMedia.MANGA
        val mangaLoading = mangaState.list == null && media != HistoryMedia.ANIME
        if (animeLoading || mangaLoading) {
            null
        } else {
            groupHistoryByDate(historyEntries(media, animeState.historyRows(), mangaState.historyRows()))
        }
    }

    HistoryMediaScreen(
        media = media,
        onSelectMedia = chipPreference::set,
        searchQuery = query,
        onSearchQueryChange = { searchBothHistories(it, animeModel::search, mangaModel::search) },
        groups = groups,
        snackbarHostState = snackbarHostState,
        onClickCover = { entry ->
            when (entry) {
                is HistoryEntry.Anime -> navigator.push(AnimeScreen(entry.history.animeId))
                is HistoryEntry.Manga -> navigator.push(MangaScreen(entry.history.mangaId))
            }
        },
        onClickResume = { entry ->
            when (entry) {
                is HistoryEntry.Anime -> animeModel.getNextEpisodeForAnime(
                    entry.history.animeId,
                    entry.history.episodeId,
                )
                is HistoryEntry.Manga -> mangaModel.getNextChapterForManga(
                    entry.history.mangaId,
                    entry.history.chapterId,
                )
            }
        },
        onClickFavorite = { entry ->
            when (entry) {
                is HistoryEntry.Anime -> animeModel.addFavorite(entry.history.animeId)
                is HistoryEntry.Manga -> mangaModel.addFavorite(entry.history.mangaId)
            }
        },
        onClickDelete = { entry ->
            when (entry) {
                is HistoryEntry.Anime -> animeModel.setDialog(AnimeHistoryScreenModel.Dialog.Delete(entry.history))
                is HistoryEntry.Manga -> mangaModel.setDialog(MangaHistoryScreenModel.Dialog.Delete(entry.history))
            }
        },
        onClickClearHistory = {
            when (media) {
                HistoryMedia.ALL -> confirmClearAll = true
                HistoryMedia.ANIME -> animeModel.setDialog(AnimeHistoryScreenModel.Dialog.DeleteAll)
                HistoryMedia.MANGA -> mangaModel.setDialog(MangaHistoryScreenModel.Dialog.DeleteAll)
            }
        },
    )

    AnimeHistoryDialogs(animeModel, animeState, newUi = true)
    MangaHistoryDialogs(mangaModel, mangaState, newUi = true)
    AnimeHistoryEventsEffect(animeModel, snackbarHostState)
    MangaHistoryEventsEffect(mangaModel, snackbarHostState)

    if (confirmClearAll) {
        HistoryDeleteAllDialog(
            onDismissRequest = { confirmClearAll = false },
            onDelete = {
                scope.launch {
                    val cleared = withContext(NonCancellable) {
                        clearAnimeAndMangaHistory(animeModel::clearHistory, mangaModel::clearHistory)
                    }
                    snackbarHostState.showSnackbar(context.stringResource(clearHistoryMessage(cleared)))
                }
            },
        )
    }
}
