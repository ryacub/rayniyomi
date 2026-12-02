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
import cafe.adriel.voyager.core.screen.Screen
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
import kotlinx.coroutines.flow.Flow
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

    internal val extensionRequests: Flow<BrowseMedia> = showExtensionsChannel.receiveAsFlow()

    @Composable
    override fun Content() {
        val context = LocalContext.current
        val newUiChanges = remember { appGraph.uiPreferences.newUi().changes() }
        val newUi by newUiChanges.collectAsStateWithLifecycle(initialValue = null)
        val screenModel = metroViewModel<BrowseScreenModel>()

        if (newUi == null) return
        if (newUi == true) {
            BrowseRedesignContent(screenModel)
        } else {
            BrowseLegacyContent(screenModel)
        }

        LaunchedEffect(Unit) {
            (context as? MainActivity)?.ready = true
        }
    }
}

private class BrowsePages(
    val animeExtensions: TabContent,
    val mangaExtensions: TabContent,
    val animeMigration: TabContent,
    val mangaMigration: TabContent,
    val novelSources: TabContent,
)

@Composable
private fun Screen.browsePages(
    animeExtensionsScreenModel: AnimeExtensionsScreenModel,
    mangaExtensionsScreenModel: MangaExtensionsScreenModel,
    animeSearchQuery: String?,
    mangaSearchQuery: String?,
): BrowsePages {
    LaunchedEffect(animeSearchQuery) { animeExtensionsScreenModel.search(animeSearchQuery) }
    LaunchedEffect(mangaSearchQuery) { mangaExtensionsScreenModel.search(mangaSearchQuery) }
    return BrowsePages(
        animeExtensions = animeExtensionsTab(animeExtensionsScreenModel, animeSearchQuery),
        mangaExtensions = mangaExtensionsTab(mangaExtensionsScreenModel, mangaSearchQuery),
        animeMigration = migrateAnimeSourceTab(),
        mangaMigration = migrateMangaSourceTab(),
        novelSources = novelSourcesTab(),
    )
}

@Composable
private fun Screen.BrowseLegacyContent(screenModel: BrowseScreenModel) {
    val state by screenModel.state.collectAsStateWithLifecycle()

    // Hoisted for extensions tab's search bar
    val mangaExtensionsScreenModel = metroViewModel<MangaExtensionsScreenModel>()
    val animeExtensionsScreenModel = metroViewModel<AnimeExtensionsScreenModel>()
    val pages = browsePages(
        animeExtensionsScreenModel = animeExtensionsScreenModel,
        mangaExtensionsScreenModel = mangaExtensionsScreenModel,
        animeSearchQuery = state.legacyQueries[BrowseMedia.ANIME],
        mangaSearchQuery = state.legacyQueries[BrowseMedia.MANGA],
    )

    val tabs = buildList {
        add(animeSourcesTab())
        add(mangaSourcesTab())
        add(pages.animeExtensions)
        add(pages.mangaExtensions)
        add(pages.animeMigration)
        add(pages.mangaMigration)
        if (state.novelsReady) {
            add(pages.novelSources)
        }
    }.toPersistentList()

    val pagerState = rememberPagerState { tabs.size }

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
    LaunchedEffect(tabs.size) {
        val maxIndex = tabs.lastIndex
        if (maxIndex >= 0 && pagerState.currentPage > maxIndex) {
            pagerState.scrollToPage(maxIndex)
        }
    }

    LaunchedEffect(tabs.size) {
        BrowseTab.extensionRequests.collectLatest { media ->
            val page = if (media == BrowseMedia.MANGA) MANGA_EXTENSIONS_PAGE else ANIME_EXTENSIONS_PAGE
            pagerState.scrollToPage(page.coerceIn(0, tabs.lastIndex.coerceAtLeast(0)))
        }
    }

    LaunchedEffect(pagerState) {
        snapshotFlow { pagerState.currentPage }
            .collectLatest { page -> screenModel.onLegacyPageChanged(page) }
    }
}

@Composable
private fun Screen.BrowseRedesignContent(screenModel: BrowseScreenModel) {
    val navigator = LocalNavigator.currentOrThrow
    val state by screenModel.state.collectAsStateWithLifecycle()

    val mangaExtensionsScreenModel = metroViewModel<MangaExtensionsScreenModel>()
    val mangaExtensionsState by mangaExtensionsScreenModel.state.collectAsStateWithLifecycle()
    val animeExtensionsScreenModel = metroViewModel<AnimeExtensionsScreenModel>()
    val animeExtensionsState by animeExtensionsScreenModel.state.collectAsStateWithLifecycle()
    val pages = browsePages(
        animeExtensionsScreenModel = animeExtensionsScreenModel,
        mangaExtensionsScreenModel = mangaExtensionsScreenModel,
        animeSearchQuery = state.queryFor(BrowseSection.EXTENSIONS, BrowseMedia.ANIME),
        mangaSearchQuery = state.queryFor(BrowseSection.EXTENSIONS, BrowseMedia.MANGA),
    )

    val extensionsMedia = state.shownMedia(BrowseSection.EXTENSIONS)
    val extensionsBadge = when (extensionsMedia) {
        BrowseMedia.MANGA -> mangaExtensionsState.updates
        else -> animeExtensionsState.updates
    }.takeIf { it > 0 }
    val sourcesMedia = state.shownMedia(BrowseSection.SOURCES)
    val sources = redesignedSourcesTab(
        media = sourcesMedia,
        query = state.queryFor(BrowseSection.SOURCES, sourcesMedia).orEmpty(),
        active = state.section == BrowseSection.SOURCES,
        errors = screenModel.sourceLoadErrors,
        novels = pages.novelSources,
    )
    val page = { section: BrowseSection, media: BrowseMedia ->
        when (section) {
            BrowseSection.SOURCES -> sources
            BrowseSection.EXTENSIONS -> if (media == BrowseMedia.MANGA) pages.mangaExtensions else pages.animeExtensions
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

    LaunchedEffect(screenModel) {
        screenModel.restoreRedesignSearchTarget()
        screenModel.collectExtensionRequests(BrowseTab.extensionRequests)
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

internal suspend fun BrowseScreenModel.collectExtensionRequests(requests: Flow<BrowseMedia>) {
    requests.collect { showExtensions(it) }
}

private const val ANIME_EXTENSIONS_PAGE = 2
private const val MANGA_EXTENSIONS_PAGE = 3

internal fun shouldShowNovelSourcesTab(uiState: LightNovelPluginUiState): Boolean {
    return uiState is LightNovelPluginUiState.Ready
}
