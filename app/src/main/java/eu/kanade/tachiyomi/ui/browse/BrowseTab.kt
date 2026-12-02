package eu.kanade.tachiyomi.ui.browse

import androidx.compose.animation.graphics.res.animatedVectorResource
import androidx.compose.animation.graphics.res.rememberAnimatedVectorPainter
import androidx.compose.animation.graphics.vector.AnimatedImageVector
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.FilterList
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.Navigator
import cafe.adriel.voyager.navigator.currentOrThrow
import cafe.adriel.voyager.navigator.tab.LocalTabNavigator
import cafe.adriel.voyager.navigator.tab.TabOptions
import dev.zacsweers.metrox.viewmodel.metroViewModel
import eu.kanade.presentation.browse.BrowseRedesignScreen
import eu.kanade.presentation.components.AppBar
import eu.kanade.presentation.components.TabbedScreen
import eu.kanade.presentation.more.settings.screen.browse.AnimeExtensionReposScreen
import eu.kanade.presentation.more.settings.screen.browse.MangaExtensionReposScreen
import eu.kanade.presentation.util.Tab
import eu.kanade.tachiyomi.R
import eu.kanade.tachiyomi.di.appGraph
import eu.kanade.tachiyomi.feature.novel.LightNovelPluginUiState
import eu.kanade.tachiyomi.ui.browse.anime.extension.AnimeExtensionFilterScreen
import eu.kanade.tachiyomi.ui.browse.anime.extension.AnimeExtensionsScreenModel
import eu.kanade.tachiyomi.ui.browse.anime.extension.animeExtensionsTab
import eu.kanade.tachiyomi.ui.browse.anime.migration.sources.migrateAnimeSourceTab
import eu.kanade.tachiyomi.ui.browse.anime.source.animeSourcesTab
import eu.kanade.tachiyomi.ui.browse.anime.source.globalsearch.GlobalAnimeSearchScreen
import eu.kanade.tachiyomi.ui.browse.manga.extension.MangaExtensionFilterScreen
import eu.kanade.tachiyomi.ui.browse.manga.extension.MangaExtensionsScreenModel
import eu.kanade.tachiyomi.ui.browse.manga.extension.mangaExtensionsTab
import eu.kanade.tachiyomi.ui.browse.manga.migration.sources.migrateMangaSourceTab
import eu.kanade.tachiyomi.ui.browse.manga.source.globalsearch.GlobalMangaSearchScreen
import eu.kanade.tachiyomi.ui.browse.manga.source.mangaSourcesTab
import eu.kanade.tachiyomi.ui.browse.novel.source.novelSourcesTab
import eu.kanade.tachiyomi.ui.main.MainActivity
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toPersistentList
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.receiveAsFlow
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.i18n.stringResource

data object BrowseTab : Tab {

    override val options: TabOptions
        @Composable
        get() {
            val isSelected = LocalTabNavigator.current.current is BrowseTab
            val image = AnimatedImageVector.animatedVectorResource(R.drawable.anim_browse_enter)
            return TabOptions(
                index = 3u,
                title = stringResource(MR.strings.browse),
                icon = rememberAnimatedVectorPainter(image, isSelected),
            )
        }

    override suspend fun onReselect(navigator: Navigator) {
        when (appGraph.browseReselectTargetResolver.resolvedTarget()) {
            BrowseSearchTarget.ANIME -> navigator.push(GlobalAnimeSearchScreen())
            BrowseSearchTarget.MANGA -> navigator.push(GlobalMangaSearchScreen())
            BrowseSearchTarget.UNKNOWN -> navigator.push(GlobalAnimeSearchScreen())
        }
    }

    private val showExtensionsChannel = Channel<BrowseMedia>(1, BufferOverflow.DROP_OLDEST)

    fun showExtension() {
        showExtensionsChannel.trySend(BrowseMedia.MANGA)
    }

    fun showAnimeExtension() {
        showExtensionsChannel.trySend(BrowseMedia.ANIME)
    }

    @Composable
    override fun Content() {
        val context = LocalContext.current
        val navigator = LocalNavigator.currentOrThrow
        val uiPreferences = appGraph.uiPreferences
        val newUi by remember { uiPreferences.newUi().changes() }
            .collectAsStateWithLifecycle(uiPreferences.newUi().get())

        val screenModel = metroViewModel<BrowseScreenModel>()
        val state by screenModel.state.collectAsStateWithLifecycle()

        // Hoisted for extensions tab's search bar
        val mangaExtensionsScreenModel = metroViewModel<MangaExtensionsScreenModel>()
        val mangaExtensionsState by mangaExtensionsScreenModel.state.collectAsStateWithLifecycle()

        val animeExtensionsScreenModel = metroViewModel<AnimeExtensionsScreenModel>()
        val animeExtensionsState by animeExtensionsScreenModel.state.collectAsStateWithLifecycle()

        val animeSearchQuery = if (newUi) {
            state.queryFor(BrowseSection.EXTENSIONS, BrowseMedia.ANIME)
        } else {
            state.legacyQueries[BrowseMedia.ANIME]
        }
        val mangaSearchQuery = if (newUi) {
            state.queryFor(BrowseSection.EXTENSIONS, BrowseMedia.MANGA)
        } else {
            state.legacyQueries[BrowseMedia.MANGA]
        }
        LaunchedEffect(animeSearchQuery) { animeExtensionsScreenModel.search(animeSearchQuery) }
        LaunchedEffect(mangaSearchQuery) { mangaExtensionsScreenModel.search(mangaSearchQuery) }

        val animeSources = animeSourcesTab()
        val mangaSources = mangaSourcesTab()
        val animeExtensions = animeExtensionsTab(animeExtensionsScreenModel, animeSearchQuery)
        val mangaExtensions = mangaExtensionsTab(mangaExtensionsScreenModel, mangaSearchQuery)
        val animeMigration = migrateAnimeSourceTab()
        val mangaMigration = migrateMangaSourceTab()
        val novelSources = novelSourcesTab()

        val tabs = buildList {
            add(animeSources)
            add(mangaSources)
            add(animeExtensions)
            add(mangaExtensions)
            add(animeMigration)
            add(mangaMigration)
            if (state.novelsReady) {
                add(novelSources)
            }
        }.toPersistentList()

        val pagerState = rememberPagerState { tabs.size }

        if (newUi) {
            val shownMedia = state.shownMedia(state.section)
            val extensionsMedia = state.shownMedia(BrowseSection.EXTENSIONS)
            val extensionsBadge = when (extensionsMedia) {
                BrowseMedia.MANGA -> mangaExtensionsState.updates
                else -> animeExtensionsState.updates
            }.takeIf { it > 0 }
            val page = { section: BrowseSection, media: BrowseMedia ->
                when (section) {
                    BrowseSection.SOURCES -> when (media) {
                        BrowseMedia.ANIME -> animeSources
                        BrowseMedia.MANGA -> mangaSources
                        BrowseMedia.NOVELS -> novelSources
                    }
                    BrowseSection.EXTENSIONS -> if (media == BrowseMedia.MANGA) mangaExtensions else animeExtensions
                    BrowseSection.MIGRATE -> if (media == BrowseMedia.MANGA) mangaMigration else animeMigration
                }
            }
            val actions = if (state.section == BrowseSection.EXTENSIONS) {
                extensionActions(
                    onFilter = {
                        navigator.push(
                            if (extensionsMedia == BrowseMedia.MANGA) {
                                MangaExtensionFilterScreen()
                            } else {
                                AnimeExtensionFilterScreen()
                            },
                        )
                    },
                    onRepos = {
                        navigator.push(
                            if (extensionsMedia == BrowseMedia.MANGA) {
                                MangaExtensionReposScreen()
                            } else {
                                AnimeExtensionReposScreen()
                            },
                        )
                    },
                )
            } else {
                page(state.section, shownMedia).actions
            }
            BrowseRedesignScreen(
                state = state,
                page = page,
                extensionsBadge = extensionsBadge,
                actions = actions,
                onSelectSection = screenModel::selectSection,
                onSelectMedia = screenModel::selectMedia,
                onSearch = screenModel::search,
            )
            LaunchedEffect(shownMedia) { screenModel.onMediaShown(shownMedia) }
        } else {
            TabbedScreen(
                titleRes = MR.strings.browse,
                tabs = tabs,
                state = pagerState,
                mangaSearchQuery = state.legacyQueries[BrowseMedia.MANGA],
                onChangeMangaSearchQuery = { screenModel.legacySearch(BrowseMedia.MANGA, it) },
                animeSearchQuery = state.legacyQueries[BrowseMedia.ANIME],
                onChangeAnimeSearchQuery = { screenModel.legacySearch(BrowseMedia.ANIME, it) },
                scrollable = true,
            )
        }
        LaunchedEffect(tabs.size) {
            val maxIndex = tabs.lastIndex
            if (maxIndex >= 0 && pagerState.currentPage > maxIndex) {
                pagerState.scrollToPage(maxIndex)
            }
        }

        LaunchedEffect(tabs.size) {
            showExtensionsChannel.receiveAsFlow()
                .collectLatest { media ->
                    if (uiPreferences.newUi().get()) {
                        screenModel.showExtensions(media)
                    } else {
                        val page = if (media == BrowseMedia.MANGA) MANGA_EXTENSIONS_PAGE else ANIME_EXTENSIONS_PAGE
                        pagerState.scrollToPage(page.coerceIn(0, tabs.lastIndex.coerceAtLeast(0)))
                    }
                }
        }

        LaunchedEffect(pagerState, newUi) {
            if (!newUi) {
                snapshotFlow { pagerState.currentPage }
                    .collectLatest { page -> screenModel.onLegacyPageChanged(page) }
            }
        }

        LaunchedEffect(Unit) {
            (context as? MainActivity)?.ready = true
        }
    }

    @Composable
    private fun extensionActions(onFilter: () -> Unit, onRepos: () -> Unit): ImmutableList<AppBar.AppBarAction> {
        val filterTitle = stringResource(MR.strings.action_filter)
        val reposTitle = stringResource(MR.strings.label_extension_repos)
        return persistentListOf(
            AppBar.Action(title = filterTitle, icon = Icons.Outlined.FilterList, onClick = onFilter),
            AppBar.OverflowAction(title = reposTitle, onClick = onRepos),
        )
    }
}

private const val ANIME_EXTENSIONS_PAGE = 2
private const val MANGA_EXTENSIONS_PAGE = 3

internal fun shouldShowNovelSourcesTab(uiState: LightNovelPluginUiState): Boolean {
    return uiState is LightNovelPluginUiState.Ready
}
