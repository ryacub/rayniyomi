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
import eu.kanade.presentation.components.TabContent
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
import tachiyomi.presentation.core.util.collectAsStateWithLifecycle

data object BrowseTab : Tab {

    private val reselectTargetResolver = BrowseReselectTargetResolver()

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
        when (reselectTargetResolver.resolvedTarget()) {
            BrowseSearchTarget.ANIME -> navigator.push(GlobalAnimeSearchScreen())
            BrowseSearchTarget.MANGA -> navigator.push(GlobalMangaSearchScreen())
            BrowseSearchTarget.UNKNOWN -> navigator.push(GlobalAnimeSearchScreen())
        }
    }

    private val switchToTabNumberChannel = Channel<Int>(1, BufferOverflow.DROP_OLDEST)

    fun showExtension() {
        switchToTabNumberChannel.trySend(3) // Manga extensions: tab no. 3
    }

    fun showAnimeExtension() {
        switchToTabNumberChannel.trySend(2) // Anime extensions: tab no. 2
    }

    @Composable
    override fun Content() {
        val newUi by remember { appGraph.uiPreferences.newUi() }.collectAsStateWithLifecycle()
        if (newUi) BrowseRedesignContent() else BrowseLegacyContent()
    }

    @Composable
    private fun BrowseLegacyContent() {
        val context = LocalContext.current

        // Hoisted for extensions tab's search bar
        val mangaExtensionsScreenModel = metroViewModel<MangaExtensionsScreenModel>()
        val mangaExtensionsState by mangaExtensionsScreenModel.state.collectAsStateWithLifecycle()

        val animeExtensionsScreenModel = metroViewModel<AnimeExtensionsScreenModel>()
        val animeExtensionsState by animeExtensionsScreenModel.state.collectAsStateWithLifecycle()
        val lightNovelPluginStateManager = appGraph.lightNovelPluginStateManager
        val lightNovelUiState by lightNovelPluginStateManager.uiState.collectAsStateWithLifecycle()

        val tabs = buildList {
            add(animeSourcesTab())
            add(mangaSourcesTab())
            add(animeExtensionsTab(animeExtensionsScreenModel))
            add(mangaExtensionsTab(mangaExtensionsScreenModel))
            add(migrateAnimeSourceTab())
            add(migrateMangaSourceTab())
            if (shouldShowNovelSourcesTab(lightNovelUiState)) {
                add(novelSourcesTab())
            }
        }.toPersistentList()

        val state = rememberPagerState { tabs.size }

        TabbedScreen(
            titleRes = MR.strings.browse,
            tabs = tabs,
            state = state,
            mangaSearchQuery = mangaExtensionsState.searchQuery,
            onChangeMangaSearchQuery = mangaExtensionsScreenModel::search,
            animeSearchQuery = animeExtensionsState.searchQuery,
            onChangeAnimeSearchQuery = animeExtensionsScreenModel::search,
            scrollable = true,
        )
        LaunchedEffect(tabs.size) {
            val maxIndex = tabs.lastIndex
            if (maxIndex >= 0 && state.currentPage > maxIndex) {
                state.scrollToPage(maxIndex)
            }
        }

        LaunchedEffect(tabs.size) {
            switchToTabNumberChannel.receiveAsFlow()
                .collectLatest { page ->
                    val maxIndex = tabs.lastIndex.coerceAtLeast(0)
                    state.scrollToPage(page.coerceIn(0, maxIndex))
                }
        }

        LaunchedEffect(state) {
            snapshotFlow { state.currentPage }
                .collectLatest { page ->
                    reselectTargetResolver.updateForPage(page)
                }
        }

        LaunchedEffect(Unit) {
            (context as? MainActivity)?.ready = true
        }
    }

    @Composable
    private fun BrowseRedesignContent() {
        val context = LocalContext.current
        val navigator = LocalNavigator.currentOrThrow
        val screenModel = metroViewModel<BrowseScreenModel>()
        val state by screenModel.state.collectAsStateWithLifecycle()

        val mangaExtensionsScreenModel = metroViewModel<MangaExtensionsScreenModel>()
        val mangaExtensionsState by mangaExtensionsScreenModel.state.collectAsStateWithLifecycle()
        val animeExtensionsScreenModel = metroViewModel<AnimeExtensionsScreenModel>()
        val animeExtensionsState by animeExtensionsScreenModel.state.collectAsStateWithLifecycle()
        val animeQuery = state.queryFor(BrowseSection.EXTENSIONS, BrowseMedia.ANIME)
        val mangaQuery = state.queryFor(BrowseSection.EXTENSIONS, BrowseMedia.MANGA)
        LaunchedEffect(animeQuery) { animeExtensionsScreenModel.search(animeQuery) }
        LaunchedEffect(mangaQuery) { mangaExtensionsScreenModel.search(mangaQuery) }
        val pages = BrowsePages(
            animeSources = animeSourcesTab(),
            mangaSources = mangaSourcesTab(),
            animeExtensions = animeExtensionsTab(animeExtensionsScreenModel),
            mangaExtensions = mangaExtensionsTab(mangaExtensionsScreenModel),
            animeMigration = migrateAnimeSourceTab(),
            mangaMigration = migrateMangaSourceTab(),
            novelSources = novelSourcesTab(),
        )

        val extensionsMedia = state.shownMedia(BrowseSection.EXTENSIONS)
        val extensionsBadge = when (extensionsMedia) {
            BrowseMedia.MANGA -> mangaExtensionsState.updates
            else -> animeExtensionsState.updates
        }.takeIf { it > 0 }
        val page = { section: BrowseSection, media: BrowseMedia ->
            when (section) {
                BrowseSection.SOURCES -> when (media) {
                    BrowseMedia.ANIME -> pages.animeSources
                    BrowseMedia.MANGA -> pages.mangaSources
                    BrowseMedia.NOVELS -> pages.novelSources
                }
                BrowseSection.EXTENSIONS -> if (media ==
                    BrowseMedia.MANGA
                ) {
                    pages.mangaExtensions
                } else {
                    pages.animeExtensions
                }
                BrowseSection.MIGRATE -> if (media == BrowseMedia.MANGA) pages.mangaMigration else pages.animeMigration
            }
        }
        val actions = if (state.section == BrowseSection.EXTENSIONS) {
            extensionActions(
                onFilter = {
                    navigator.push(
                        if (extensionsMedia ==
                            BrowseMedia.MANGA
                        ) {
                            MangaExtensionFilterScreen()
                        } else {
                            AnimeExtensionFilterScreen()
                        },
                    )
                },
                onRepos = {
                    navigator.push(
                        if (extensionsMedia ==
                            BrowseMedia.MANGA
                        ) {
                            MangaExtensionReposScreen()
                        } else {
                            AnimeExtensionReposScreen()
                        },
                    )
                },
            )
        } else {
            page(state.section, state.shownMedia(state.section)).actions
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

        LaunchedEffect(state.selectedMedia) {
            reselectTargetResolver.updateForMedia(state.selectedMedia)
        }

        LaunchedEffect(screenModel) {
            switchToTabNumberChannel.receiveAsFlow().collect { page ->
                browseMediaForExtensionsPage(page)?.let(screenModel::showExtensions)
            }
        }

        LaunchedEffect(Unit) {
            (context as? MainActivity)?.ready = true
        }
    }
}

private class BrowsePages(
    val animeSources: TabContent,
    val mangaSources: TabContent,
    val animeExtensions: TabContent,
    val mangaExtensions: TabContent,
    val animeMigration: TabContent,
    val mangaMigration: TabContent,
    val novelSources: TabContent,
)

@Composable
private fun extensionActions(onFilter: () -> Unit, onRepos: () -> Unit): ImmutableList<AppBar.AppBarAction> {
    val filterTitle = stringResource(MR.strings.action_filter)
    val reposTitle = stringResource(MR.strings.label_extension_repos)
    return persistentListOf(
        AppBar.Action(title = filterTitle, icon = Icons.Outlined.FilterList, onClick = onFilter),
        AppBar.OverflowAction(title = reposTitle, onClick = onRepos),
    )
}

private const val ANIME_EXTENSIONS_PAGE = 2
private const val MANGA_EXTENSIONS_PAGE = 3

internal fun browseMediaForExtensionsPage(page: Int): BrowseMedia? {
    return when (page) {
        ANIME_EXTENSIONS_PAGE -> BrowseMedia.ANIME
        MANGA_EXTENSIONS_PAGE -> BrowseMedia.MANGA
        else -> null
    }
}

internal fun shouldShowNovelSourcesTab(uiState: LightNovelPluginUiState): Boolean {
    return uiState is LightNovelPluginUiState.Ready
}
