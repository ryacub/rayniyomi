package eu.kanade.tachiyomi.ui.browse.globalsearch

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import dev.zacsweers.metrox.viewmodel.assistedMetroViewModel
import eu.kanade.core.util.ifAnimeSourcesLoaded
import eu.kanade.core.util.ifMangaSourcesLoaded
import eu.kanade.presentation.browse.globalsearch.GlobalSearchRedesignScreen
import eu.kanade.presentation.util.Screen
import eu.kanade.tachiyomi.ui.browse.anime.source.browse.BrowseAnimeSourceScreen
import eu.kanade.tachiyomi.ui.browse.manga.source.browse.BrowseMangaSourceScreen
import eu.kanade.tachiyomi.ui.entries.anime.AnimeScreen
import eu.kanade.tachiyomi.ui.entries.manga.MangaScreen
import eu.kanade.tachiyomi.ui.webview.sourceWebViewScreen
import tachiyomi.presentation.core.screens.LoadingScreen

class GlobalSearchScreen(
    private val searchQuery: String = "",
    private val extensionFilter: String? = null,
    private val startMedia: GlobalSearchMedia = GlobalSearchMedia.ALL,
) : Screen() {

    @Composable
    override fun Content() {
        val animeLoaded = ifAnimeSourcesLoaded()
        val mangaLoaded = ifMangaSourcesLoaded()
        if (!animeLoaded || !mangaLoaded) {
            LoadingScreen()
            return
        }

        val navigator = LocalNavigator.currentOrThrow

        val screenModel = assistedMetroViewModel<GlobalSearchScreenModel, GlobalSearchScreenModel.Factory> {
            create(initialQuery = searchQuery, initialExtensionFilter = extensionFilter, startMedia = startMedia)
        }
        remember(screenModel) { screenModel.start() }
        val state by screenModel.state.collectAsStateWithLifecycle()
        var showSingleLoadingScreen by remember {
            mutableStateOf(
                searchQuery.isNotEmpty() && !extensionFilter.isNullOrEmpty() && state.total == 1,
            )
        }

        if (showSingleLoadingScreen) {
            LoadingScreen()

            LaunchedEffect(state.items) {
                when (val result = state.items.values.singleOrNull()) {
                    SearchResult.Loading -> return@LaunchedEffect
                    is SearchResult.AnimeSuccess -> {
                        val anime = result.result.singleOrNull()
                        if (anime != null) {
                            navigator.replace(AnimeScreen(anime.id, true))
                        } else {
                            // Backoff to result screen
                            showSingleLoadingScreen = false
                        }
                    }
                    is SearchResult.MangaSuccess -> {
                        val manga = result.result.singleOrNull()
                        if (manga != null) {
                            navigator.replace(MangaScreen(manga.id, true))
                        } else {
                            // Backoff to result screen
                            showSingleLoadingScreen = false
                        }
                    }
                    else -> showSingleLoadingScreen = false
                }
            }
        } else {
            GlobalSearchRedesignScreen(
                state = state,
                navigateUp = navigator::pop,
                onChangeSearchQuery = screenModel::updateSearchQuery,
                onSearch = { screenModel.search() },
                onChangeMedia = screenModel::setMedia,
                onChangeSourceFilter = screenModel::setSourceFilter,
                onToggleResults = screenModel::toggleFilterResults,
                getAnime = { screenModel.getAnime(it) },
                getManga = { screenModel.getManga(it) },
                onClickSource = { source ->
                    when (source) {
                        is SearchSource.Anime -> navigator.push(BrowseAnimeSourceScreen(source.id, state.searchQuery))
                        is SearchSource.Manga -> navigator.push(BrowseMangaSourceScreen(source.id, state.searchQuery))
                    }
                },
                onRetrySource = screenModel::retrySource,
                onWebViewSource = { source ->
                    val webView = when (source) {
                        is SearchSource.Anime -> sourceWebViewScreen(source.source)
                        is SearchSource.Manga -> sourceWebViewScreen(source.source)
                    }
                    webView?.let(navigator::push)
                },
                onClickAnime = { navigator.push(AnimeScreen(it.id, true)) },
                onClickManga = { navigator.push(MangaScreen(it.id, true)) },
            )
        }
    }
}
