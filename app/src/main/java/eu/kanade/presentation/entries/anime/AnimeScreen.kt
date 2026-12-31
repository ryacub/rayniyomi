package eu.kanade.presentation.entries.anime

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.gestures.LocalBringIntoViewSpec
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.offset
import androidx.compose.ui.util.fastAll
import androidx.compose.ui.util.fastAny
import androidx.compose.ui.util.fastMap
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import aniyomi.domain.anime.SeasonAnime
import aniyomi.domain.anime.SeasonDisplayMode
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import eu.kanade.domain.entries.anime.model.downloadedFilter
import eu.kanade.domain.entries.anime.model.seasonDownloadedFilter
import eu.kanade.domain.entries.anime.model.seasonsFiltered
import eu.kanade.presentation.components.relativeDateTimeText
import eu.kanade.presentation.entries.DownloadAction
import eu.kanade.presentation.entries.EntryScreenItem
import eu.kanade.presentation.entries.anime.components.AnimeActionRow
import eu.kanade.presentation.entries.anime.components.AnimeEpisodeListItem
import eu.kanade.presentation.entries.anime.components.AnimeInfoBox
import eu.kanade.presentation.entries.anime.components.AnimeSeasonListItem
import eu.kanade.presentation.entries.anime.components.EpisodeDownloadAction
import eu.kanade.presentation.entries.anime.components.ExpandableAnimeDescription
import eu.kanade.presentation.entries.anime.components.NextEpisodeAiringListItem
import eu.kanade.presentation.entries.anime.components.RelatedAnimeRows
import eu.kanade.presentation.entries.components.EntryBottomActionMenu
import eu.kanade.presentation.entries.components.EntryToolbar
import eu.kanade.presentation.entries.components.EntryToolsRow
import eu.kanade.presentation.entries.components.ItemHeader
import eu.kanade.presentation.entries.components.MissingItemCountListItem
import eu.kanade.presentation.entries.components.ResumeFabText
import eu.kanade.presentation.entries.components.ToolsRowFocusScroll
import eu.kanade.presentation.entries.components.activeFilterCount
import eu.kanade.presentation.entries.components.entrySortShortName
import eu.kanade.presentation.entries.components.entryToolbarColor
import eu.kanade.presentation.entries.components.episodeSortKind
import eu.kanade.presentation.entries.components.paneSoftEdge
import eu.kanade.presentation.entries.components.rememberEntryToolsRowState
import eu.kanade.presentation.entries.components.seasonSortKind
import eu.kanade.presentation.entries.components.seasonSortShortName
import eu.kanade.presentation.theme.cover.EntryDynamicCoverTheme
import eu.kanade.presentation.theme.cover.animeCoverThemeKey
import eu.kanade.presentation.util.formatEpisodeNumber
import eu.kanade.presentation.util.padItemNumber
import eu.kanade.tachiyomi.animesource.ConfigurableAnimeSource
import eu.kanade.tachiyomi.animesource.model.FetchType
import eu.kanade.tachiyomi.animesource.model.SAnime
import eu.kanade.tachiyomi.data.download.anime.model.AnimeDownload
import eu.kanade.tachiyomi.di.appGraph
import eu.kanade.tachiyomi.source.anime.getNameForAnimeInfo
import eu.kanade.tachiyomi.ui.browse.anime.extension.details.AnimeSourcePreferencesScreen
import eu.kanade.tachiyomi.ui.entries.anime.AnimeScreenModel
import eu.kanade.tachiyomi.ui.entries.anime.AnimeSeasonItem
import eu.kanade.tachiyomi.ui.entries.anime.EpisodeList
import eu.kanade.tachiyomi.util.episode.resumeEpisode
import eu.kanade.tachiyomi.util.system.copyToClipboard
import kotlinx.coroutines.delay
import tachiyomi.domain.entries.anime.model.Anime
import tachiyomi.domain.entries.anime.model.AnimeRelationGroup
import tachiyomi.domain.items.episode.model.Episode
import tachiyomi.domain.items.episode.service.missingEntriesCount
import tachiyomi.domain.library.service.LibraryPreferences
import tachiyomi.domain.source.anime.model.StubAnimeSource
import tachiyomi.i18n.MR
import tachiyomi.i18n.aniyomi.AYMR
import tachiyomi.presentation.core.components.FastScrollLazyVerticalGrid
import tachiyomi.presentation.core.components.Scroller
import tachiyomi.presentation.core.components.TwoPanelBox
import tachiyomi.presentation.core.components.material.ExtendedFloatingActionButton
import tachiyomi.presentation.core.components.material.PullRefresh
import tachiyomi.presentation.core.components.material.Scaffold
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.util.collectAsStateWithLifecycle
import tachiyomi.presentation.core.util.shouldExpandFAB
import tachiyomi.source.local.entries.anime.isLocal
import java.time.Instant
import java.util.concurrent.TimeUnit

@Composable
fun AnimeScreen(
    state: AnimeScreenModel.State.Success,
    relatedAnime: List<AnimeRelationGroup>,
    onRelatedClick: (Anime) -> Unit,
    onRelatedLongClick: (Anime) -> Unit,
    snackbarHostState: SnackbarHostState,
    nextUpdate: Instant?,
    isTabletUi: Boolean,
    episodeSwipeStartAction: LibraryPreferences.EpisodeSwipeAction,
    episodeSwipeEndAction: LibraryPreferences.EpisodeSwipeAction,
    showNextEpisodeAirTime: Boolean,
    alwaysUseExternalPlayer: Boolean,
    navigateUp: () -> Unit,
    onEpisodeClicked: (episode: Episode, alt: Boolean) -> Unit,
    onDownloadEpisode: ((List<EpisodeList.Item>, EpisodeDownloadAction) -> Unit)?,
    onAddToLibraryClicked: () -> Unit,
    onWebViewClicked: (() -> Unit)?,
    onWebViewLongClicked: (() -> Unit)?,
    onTrackingClicked: (() -> Unit)?,

    // For tags menu
    onTagSearch: (String) -> Unit,

    onFilterButtonClicked: () -> Unit,
    onSortButtonClicked: () -> Unit,
    onDisplayOptionsClicked: () -> Unit,
    onRefresh: () -> Unit,
    onContinueWatching: () -> Unit,
    onSearch: (query: String, global: Boolean) -> Unit,

    // For cover dialog
    onCoverClicked: () -> Unit,

    // For top action menu
    onShareClicked: (() -> Unit)?,
    onDownloadActionClicked: ((DownloadAction) -> Unit)?,
    onEditCategoryClicked: (() -> Unit)?,
    onEditFetchIntervalClicked: (() -> Unit)?,
    onMigrateClicked: (() -> Unit)?,
    changeAnimeSkipIntro: (() -> Unit)?,

    // For bottom action menu
    onMultiBookmarkClicked: (List<Episode>, bookmarked: Boolean) -> Unit,
    onMultiFillermarkClicked: (List<Episode>, fillermarked: Boolean) -> Unit,
    onMultiMarkAsSeenClicked: (List<Episode>, markAsSeen: Boolean) -> Unit,
    onMarkPreviousAsSeenClicked: (Episode) -> Unit,
    onMultiDeleteClicked: (List<Episode>) -> Unit,

    // For episode swipe
    onEpisodeSwipe: (EpisodeList.Item, LibraryPreferences.EpisodeSwipeAction) -> Unit,

    // Episode selection
    onEpisodeSelected: (EpisodeList.Item, Boolean, Boolean, Boolean) -> Unit,
    onAllEpisodeSelected: (Boolean) -> Unit,
    onInvertSelection: () -> Unit,

    // Season clicked
    onSeasonClicked: (SeasonAnime) -> Unit,
    onContinueWatchingClicked: ((SeasonAnime) -> Unit)?,
) {
    val context = LocalContext.current
    val onCopyTagToClipboard: (tag: String) -> Unit = {
        if (it.isNotEmpty()) {
            context.copyToClipboard(it, it)
        }
    }

    val navigator = LocalNavigator.currentOrThrow
    val onSettingsClicked: (() -> Unit)? = {
        navigator.push(AnimeSourcePreferencesScreen(state.source.id))
    }.takeIf { state.source is ConfigurableAnimeSource }
    val uiPreferences = remember { appGraph.uiPreferences }
    val dynamicCoverThemeEnabled by uiPreferences.dynamicEntryCoverTheming().collectAsStateWithLifecycle()
    val newUi by uiPreferences.newUi().collectAsStateWithLifecycle()
    val amoledTheme by uiPreferences.themeDarkAmoled().collectAsStateWithLifecycle()
    val coverThemeCacheKey = remember(state.anime) {
        animeCoverThemeKey(state.anime)
    }

    EntryDynamicCoverTheme(
        enabled = dynamicCoverThemeEnabled,
        coverData = state.anime,
        cacheKey = coverThemeCacheKey,
        strongestHue = newUi,
        amoled = amoledTheme,
    ) {
        if (!isTabletUi) {
            AnimeScreenSmallImpl(
                state = state,
                relatedAnime = relatedAnime,
                onRelatedClick = onRelatedClick,
                onRelatedLongClick = onRelatedLongClick,
                snackbarHostState = snackbarHostState,
                newUi = newUi,
                nextUpdate = nextUpdate,
                episodeSwipeStartAction = episodeSwipeStartAction,
                episodeSwipeEndAction = episodeSwipeEndAction,
                showNextEpisodeAirTime = showNextEpisodeAirTime,
                alwaysUseExternalPlayer = alwaysUseExternalPlayer,
                navigateUp = navigateUp,
                onEpisodeClicked = onEpisodeClicked,
                onDownloadEpisode = onDownloadEpisode,
                onAddToLibraryClicked = onAddToLibraryClicked,
                onWebViewClicked = onWebViewClicked,
                onWebViewLongClicked = onWebViewLongClicked,
                onTrackingClicked = onTrackingClicked,
                onTagSearch = onTagSearch,
                onCopyTagToClipboard = onCopyTagToClipboard,
                onFilterClicked = onFilterButtonClicked,
                onSortButtonClicked = onSortButtonClicked,
                onDisplayOptionsClicked = onDisplayOptionsClicked,
                onRefresh = onRefresh,
                onContinueWatching = onContinueWatching,
                onSearch = onSearch,
                onCoverClicked = onCoverClicked,
                onShareClicked = onShareClicked,
                onDownloadActionClicked = onDownloadActionClicked,
                onEditCategoryClicked = onEditCategoryClicked,
                onEditIntervalClicked = onEditFetchIntervalClicked,
                onMigrateClicked = onMigrateClicked,
                changeAnimeSkipIntro = changeAnimeSkipIntro,
                onMultiBookmarkClicked = onMultiBookmarkClicked,
                onMultiFillermarkClicked = onMultiFillermarkClicked,
                onMultiMarkAsSeenClicked = onMultiMarkAsSeenClicked,
                onMarkPreviousAsSeenClicked = onMarkPreviousAsSeenClicked,
                onMultiDeleteClicked = onMultiDeleteClicked,
                onEpisodeSwipe = onEpisodeSwipe,
                onEpisodeSelected = onEpisodeSelected,
                onAllEpisodeSelected = onAllEpisodeSelected,
                onInvertSelection = onInvertSelection,
                onSettingsClicked = onSettingsClicked,
                onSeasonClicked = onSeasonClicked,
                onClickContinueWatching = onContinueWatchingClicked,
            )
        } else {
            AnimeScreenLargeImpl(
                state = state,
                relatedAnime = relatedAnime,
                onRelatedClick = onRelatedClick,
                onRelatedLongClick = onRelatedLongClick,
                snackbarHostState = snackbarHostState,
                newUi = newUi,
                nextUpdate = nextUpdate,
                episodeSwipeStartAction = episodeSwipeStartAction,
                episodeSwipeEndAction = episodeSwipeEndAction,
                showNextEpisodeAirTime = showNextEpisodeAirTime,
                alwaysUseExternalPlayer = alwaysUseExternalPlayer,
                navigateUp = navigateUp,
                onEpisodeClicked = onEpisodeClicked,
                onDownloadEpisode = onDownloadEpisode,
                onAddToLibraryClicked = onAddToLibraryClicked,
                onWebViewClicked = onWebViewClicked,
                onWebViewLongClicked = onWebViewLongClicked,
                onTrackingClicked = onTrackingClicked,
                onTagSearch = onTagSearch,
                onCopyTagToClipboard = onCopyTagToClipboard,
                onFilterButtonClicked = onFilterButtonClicked,
                onSortButtonClicked = onSortButtonClicked,
                onDisplayOptionsClicked = onDisplayOptionsClicked,
                onRefresh = onRefresh,
                onContinueWatching = onContinueWatching,
                onSearch = onSearch,
                onCoverClicked = onCoverClicked,
                onShareClicked = onShareClicked,
                onDownloadActionClicked = onDownloadActionClicked,
                onEditCategoryClicked = onEditCategoryClicked,
                onEditIntervalClicked = onEditFetchIntervalClicked,
                changeAnimeSkipIntro = changeAnimeSkipIntro,
                onMigrateClicked = onMigrateClicked,
                onMultiBookmarkClicked = onMultiBookmarkClicked,
                onMultiFillermarkClicked = onMultiFillermarkClicked,
                onMultiMarkAsSeenClicked = onMultiMarkAsSeenClicked,
                onMarkPreviousAsSeenClicked = onMarkPreviousAsSeenClicked,
                onMultiDeleteClicked = onMultiDeleteClicked,
                onEpisodeSwipe = onEpisodeSwipe,
                onEpisodeSelected = onEpisodeSelected,
                onAllEpisodeSelected = onAllEpisodeSelected,
                onInvertSelection = onInvertSelection,
                onSettingsClicked = onSettingsClicked,
                onSeasonClicked = onSeasonClicked,
                onClickContinueWatching = onContinueWatchingClicked,
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AnimeScreenSmallImpl(
    state: AnimeScreenModel.State.Success,
    relatedAnime: List<AnimeRelationGroup>,
    onRelatedClick: (Anime) -> Unit,
    onRelatedLongClick: (Anime) -> Unit,
    snackbarHostState: SnackbarHostState,
    newUi: Boolean,
    nextUpdate: Instant?,
    episodeSwipeStartAction: LibraryPreferences.EpisodeSwipeAction,
    episodeSwipeEndAction: LibraryPreferences.EpisodeSwipeAction,
    showNextEpisodeAirTime: Boolean,
    alwaysUseExternalPlayer: Boolean,
    navigateUp: () -> Unit,
    onEpisodeClicked: (Episode, Boolean) -> Unit,
    onDownloadEpisode: ((List<EpisodeList.Item>, EpisodeDownloadAction) -> Unit)?,
    onAddToLibraryClicked: () -> Unit,
    onWebViewClicked: (() -> Unit)?,
    onWebViewLongClicked: (() -> Unit)?,
    onTrackingClicked: (() -> Unit)?,

    // For tags menu
    onTagSearch: (String) -> Unit,
    onCopyTagToClipboard: (tag: String) -> Unit,

    onFilterClicked: () -> Unit,
    onSortButtonClicked: () -> Unit,
    onDisplayOptionsClicked: () -> Unit,
    onRefresh: () -> Unit,
    onContinueWatching: () -> Unit,
    onSearch: (query: String, global: Boolean) -> Unit,

    // For cover dialog
    onCoverClicked: () -> Unit,

    // For top action menu
    onShareClicked: (() -> Unit)?,
    onDownloadActionClicked: ((DownloadAction) -> Unit)?,
    onEditCategoryClicked: (() -> Unit)?,
    onEditIntervalClicked: (() -> Unit)?,
    onMigrateClicked: (() -> Unit)?,
    changeAnimeSkipIntro: (() -> Unit)?,
    onSettingsClicked: (() -> Unit)?,

    // For bottom action menu
    onMultiBookmarkClicked: (List<Episode>, bookmarked: Boolean) -> Unit,
    onMultiFillermarkClicked: (List<Episode>, fillermarked: Boolean) -> Unit,
    onMultiMarkAsSeenClicked: (List<Episode>, markAsSeen: Boolean) -> Unit,
    onMarkPreviousAsSeenClicked: (Episode) -> Unit,
    onMultiDeleteClicked: (List<Episode>) -> Unit,

    // For episode swipe
    onEpisodeSwipe: (EpisodeList.Item, LibraryPreferences.EpisodeSwipeAction) -> Unit,

    // Episode selection
    onEpisodeSelected: (EpisodeList.Item, Boolean, Boolean, Boolean) -> Unit,
    onAllEpisodeSelected: (Boolean) -> Unit,
    onInvertSelection: () -> Unit,

    // Season clicked
    onSeasonClicked: (SeasonAnime) -> Unit,
    onClickContinueWatching: ((SeasonAnime) -> Unit)?,
) {
    val density = LocalDensity.current
    val offsetGridPaddingPx = with(density) { GRID_PADDING.roundToPx() }
    val gridSize = remember(state.anime) { state.anime.seasonDisplayGridSize }

    val itemListState = rememberLazyGridState()
    val toolsRowState = rememberEntryToolsRowState()

    val seasons = remember(state) { state.processedSeasons }
    val episodes = remember(state) { state.processedEpisodes }
    val resumeEpisode = remember(state.episodes, state.anime) { state.episodes.resumeEpisode(state.anime) }
    val listItem = remember(state) { state.episodeListItems }
    val hasFilters = remember(state) {
        when (state.anime.fetchType) {
            FetchType.Seasons -> state.anime.seasonsFiltered()
            FetchType.Episodes -> state.filterActive
        }
    }

    var toolbarHeight by remember { mutableIntStateOf(0) }

    val isAnySelected = state.isAnySelected

    BackHandler(onBack = {
        if (isAnySelected) {
            onAllEpisodeSelected(false)
        } else {
            navigateUp()
        }
    })

    BoxWithConstraints {
        val density = LocalDensity.current
        val containerHeightPx = with(density) { this@BoxWithConstraints.maxHeight.roundToPx() }
        Scaffold(
            topBar = {
                val selectedEpisodeCount: Int = remember(episodes) {
                    episodes.count { it.selected }
                }
                val isFirstItemVisible by remember {
                    derivedStateOf { itemListState.firstVisibleItemIndex == 0 }
                }
                val isFirstItemScrolled by remember {
                    derivedStateOf { itemListState.firstVisibleItemScrollOffset > 0 }
                }
                val titleAlpha by animateFloatAsState(
                    if (!isFirstItemVisible) 1f else 0f,
                    label = "Top Bar Title",
                )
                val backgroundAlpha by animateFloatAsState(
                    if (!isFirstItemVisible || isFirstItemScrolled) 1f else 0f,
                    label = "Top Bar Background",
                )
                EntryToolbar(
                    title = state.anime.title,
                    hasFilters = hasFilters,
                    navigateUp = navigateUp,
                    onClickFilter = if (newUi) null else onFilterClicked,
                    onClickDisplayOptions = if (newUi) onDisplayOptionsClicked else null,
                    onClickShare = onShareClicked,
                    onClickDownload = onDownloadActionClicked,
                    onClickEditCategory = onEditCategoryClicked,
                    onClickRefresh = onRefresh,
                    onClickMigrate = onMigrateClicked,
                    onClickSettings = onSettingsClicked,
                    changeAnimeSkipIntro = changeAnimeSkipIntro,
                    actionModeCounter = selectedEpisodeCount,
                    onCancelActionMode = { onAllEpisodeSelected(false) },
                    onSelectAll = { onAllEpisodeSelected(true) },
                    onInvertSelection = { onInvertSelection() },
                    titleAlphaProvider = { titleAlpha },
                    backgroundAlphaProvider = { backgroundAlpha },
                    isManga = false,
                    modifier = Modifier.onSizeChanged { toolbarHeight = it.height },
                    softEdge = newUi,
                    softEdgeLimit = { toolsRowState.rowTop.toFloat() },
                )
            },
            bottomBar = {
                val selectedEpisodes = remember(episodes) {
                    episodes.filter { it.selected }
                }
                SharedAnimeBottomActionMenu(
                    selected = selectedEpisodes,
                    onEpisodeClicked = onEpisodeClicked,
                    onMultiBookmarkClicked = onMultiBookmarkClicked,
                    onMultiFillermarkClicked = onMultiFillermarkClicked,
                    onMultiMarkAsSeenClicked = onMultiMarkAsSeenClicked,
                    onMarkPreviousAsSeenClicked = onMarkPreviousAsSeenClicked,
                    onDownloadEpisode = onDownloadEpisode,
                    onMultiDeleteClicked = onMultiDeleteClicked,
                    fillFraction = 1f,
                    alwaysUseExternalPlayer = alwaysUseExternalPlayer,
                )
            },
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            floatingActionButton = {
                val isFABVisible = remember(state, isAnySelected) { state.showsContinue(isAnySelected) }
                AnimatedVisibility(
                    visible = isFABVisible,
                    enter = fadeIn(),
                    exit = fadeOut(),
                ) {
                    ExtendedFloatingActionButton(
                        text = {
                            ResumeEpisodeFabText(state.anime, resumeEpisode)
                        },
                        icon = {
                            Icon(
                                imageVector = Icons.Filled.PlayArrow,
                                contentDescription = null,
                            )
                        },
                        onClick = onContinueWatching,
                        expanded = itemListState.shouldExpandFAB(),
                    )
                }
            },
        ) { contentPadding ->
            val topPadding = contentPadding.calculateTopPadding()
            val toolsRowHeight = with(density) { toolsRowState.rowHeight.toDp() }

            PullRefresh(
                refreshing = state.isRefreshingData,
                onRefresh = onRefresh,
                enabled = !isAnySelected,
                indicatorPadding = PaddingValues(top = topPadding),
            ) {
                val layoutDirection = LocalLayoutDirection.current
                ToolsRowFocusScroll(
                    enabled = newUi,
                    toolbarBottom = topPadding,
                    state = toolsRowState,
                ) { outerSpec ->
                    FastScrollLazyVerticalGrid(
                        modifier = Modifier.fillMaxHeight(),
                        state = itemListState,
                        columns = if (gridSize == 0) GridCells.Adaptive(128.dp) else GridCells.Fixed(gridSize),
                        topContentPadding = if (newUi) topPadding + toolsRowHeight else topPadding,
                        contentPadding = PaddingValues(
                            start = GRID_PADDING + contentPadding.calculateStartPadding(layoutDirection),
                            end = GRID_PADDING + contentPadding.calculateEndPadding(layoutDirection),
                            bottom = contentPadding.calculateBottomPadding(),
                        ),
                    ) {
                        item(
                            key = EntryScreenItem.INFO_BOX,
                            contentType = EntryScreenItem.INFO_BOX,
                            span = { GridItemSpan(maxLineSpan) },
                        ) {
                            AnimeInfoBox(
                                isTabletUi = false,
                                appBarPadding = topPadding,
                                anime = state.anime,
                                sourceName = remember { state.source.getNameForAnimeInfo() },
                                isStubSource = remember { state.source is StubAnimeSource },
                                onCoverClick = onCoverClicked,
                                doSearch = onSearch,
                                modifier = Modifier.ignorePadding(offsetGridPaddingPx),
                            )
                        }

                        item(
                            key = EntryScreenItem.ACTION_ROW,
                            contentType = EntryScreenItem.ACTION_ROW,
                            span = { GridItemSpan(maxLineSpan) },
                        ) {
                            AnimeActionRow(
                                favorite = state.anime.favorite,
                                libraryConfirmations = state.libraryConfirmations,
                                trackingCount = state.trackingCount,
                                nextUpdate = nextUpdate,
                                isUserIntervalMode = state.anime.fetchInterval < 0,
                                onAddToLibraryClicked = onAddToLibraryClicked,
                                onWebViewClicked = onWebViewClicked,
                                onWebViewLongClicked = onWebViewLongClicked,
                                onTrackingClicked = onTrackingClicked,
                                onEditIntervalClicked = onEditIntervalClicked,
                                onEditCategory = onEditCategoryClicked,
                                modifier = Modifier.ignorePadding(offsetGridPaddingPx),
                            )
                        }

                        item(
                            key = EntryScreenItem.DESCRIPTION_WITH_TAG,
                            contentType = EntryScreenItem.DESCRIPTION_WITH_TAG,
                            span = { GridItemSpan(maxLineSpan) },
                        ) {
                            CompositionLocalProvider(LocalBringIntoViewSpec provides outerSpec) {
                                ExpandableAnimeDescription(
                                    defaultExpandState = state.isFromSource,
                                    description = state.anime.description,
                                    tagsProvider = { state.anime.genre },
                                    onTagSearch = onTagSearch,
                                    onCopyTagToClipboard = onCopyTagToClipboard,
                                    modifier = Modifier.ignorePadding(offsetGridPaddingPx),
                                )
                            }
                        }

                        if (relatedAnime.isNotEmpty()) {
                            item(key = "related-anime", span = { GridItemSpan(maxLineSpan) }) {
                                CompositionLocalProvider(LocalBringIntoViewSpec provides outerSpec) {
                                    RelatedAnimeRows(relatedAnime, onRelatedClick, onRelatedLongClick)
                                }
                            }
                        }

                        item(
                            key = EntryScreenItem.ITEM_HEADER,
                            contentType = EntryScreenItem.ITEM_HEADER,
                            span = { GridItemSpan(maxLineSpan) },
                        ) {
                            val missingEpisodesCount = remember(episodes) {
                                episodes.map { it.episode.episodeNumber }.missingEntriesCount()
                            }
                            val missingSeasonsCount = remember(seasons) {
                                seasons.map { it.seasonAnime.anime.seasonNumber }.missingEntriesCount()
                            }
                            ItemHeader(
                                enabled = !isAnySelected,
                                itemCount = when (state.anime.fetchType) {
                                    FetchType.Seasons -> seasons.size
                                    FetchType.Episodes -> episodes.size
                                },
                                missingItemsCount = maxOf(missingEpisodesCount, missingSeasonsCount),
                                onClick = if (newUi) null else onFilterClicked,
                                isManga = false,
                                fetchType = state.anime.fetchType,
                                onRefreshOutdatedList = onRefresh.takeIf { state.isListOutdated },
                                modifier = Modifier.ignorePadding(offsetGridPaddingPx),
                            )
                        }

                        if (newUi) {
                            stickyHeader(key = "${Scroller.STICKY_HEADER_KEY_PREFIX}tools-row") {
                                val sortName = stringResource(
                                    when (state.anime.fetchType) {
                                        FetchType.Seasons -> seasonSortShortName(
                                            seasonSortKind(state.anime.seasonSorting),
                                        )
                                        FetchType.Episodes -> entrySortShortName(
                                            episodeSortKind(state.anime.sorting),
                                        )
                                    },
                                )
                                val filterCount = when (state.anime.fetchType) {
                                    FetchType.Seasons -> activeFilterCount(
                                        listOf(
                                            state.anime.seasonDownloadedFilter,
                                            state.anime.seasonUnseenFilter,
                                            state.anime.seasonStartedFilter,
                                            state.anime.seasonCompletedFilter,
                                            state.anime.seasonBookmarkedFilter,
                                            state.anime.seasonFillermarkedFilter,
                                        ),
                                    )
                                    FetchType.Episodes -> activeFilterCount(
                                        listOf(
                                            state.anime.downloadedFilter,
                                            state.anime.unseenFilter,
                                            state.anime.bookmarkedFilter,
                                            state.anime.fillermarkedFilter,
                                        ),
                                        rangeActive = state.episodeRange != null,
                                    )
                                }
                                EntryToolsRow(
                                    sortName = sortName,
                                    activeFilterCount = filterCount,
                                    enabled = !isAnySelected,
                                    hasItems = when (state.anime.fetchType) {
                                        FetchType.Seasons -> seasons.isNotEmpty()
                                        FetchType.Episodes -> episodes.isNotEmpty()
                                    },
                                    toolbarBottom = topPadding,
                                    state = toolsRowState,
                                    onClickSort = onSortButtonClicked,
                                    onClickFilter = onFilterClicked,
                                    modifier = Modifier.ignorePadding(offsetGridPaddingPx),
                                )
                            }
                        }

                        when (state.anime.fetchType) {
                            FetchType.Seasons -> {
                                sharedSeasons(
                                    anime = state.anime,
                                    seasons = seasons,
                                    containerHeight = containerHeightPx - toolbarHeight,
                                    onSeasonClicked = onSeasonClicked,
                                    onClickContinueWatching = onClickContinueWatching,
                                    listItemModifier = Modifier.ignorePadding(offsetGridPaddingPx),
                                )
                            }

                            FetchType.Episodes -> {
                                if (state.airingTime > 0L) {
                                    item(
                                        key = EntryScreenItem.AIRING_TIME,
                                        contentType = EntryScreenItem.AIRING_TIME,
                                        span = { GridItemSpan(maxLineSpan) },
                                    ) {
                                        // Handles the second by second countdown
                                        var timer by remember { mutableLongStateOf(state.airingTime) }
                                        LaunchedEffect(key1 = timer) {
                                            if (timer > 0L) {
                                                delay(1000L)
                                                timer -= 1000L
                                            }
                                        }
                                        if (timer > 0L &&
                                            showNextEpisodeAirTime &&
                                            state.anime.status.toInt() != SAnime.COMPLETED
                                        ) {
                                            NextEpisodeAiringListItem(
                                                title = stringResource(
                                                    AYMR.strings.display_mode_episode,
                                                    formatEpisodeNumber(state.airingEpisodeNumber),
                                                ),
                                                date = formatTime(state.airingTime, useDayFormat = true),
                                                modifier = Modifier.ignorePadding(offsetGridPaddingPx),
                                            )
                                        }
                                    }
                                }

                                sharedEpisodeItems(
                                    anime = state.anime,
                                    episodes = listItem,
                                    resumeEpisodeId = resumeEpisode?.id,
                                    isAnyEpisodeSelected = episodes.fastAny { it.selected },
                                    showSummaries = state.showSummaries,
                                    showPreviews = state.showPreviews,
                                    episodeSwipeStartAction = episodeSwipeStartAction,
                                    episodeSwipeEndAction = episodeSwipeEndAction,
                                    onEpisodeClicked = onEpisodeClicked,
                                    onDownloadEpisode = onDownloadEpisode,
                                    onEpisodeSelected = onEpisodeSelected,
                                    onEpisodeSwipe = onEpisodeSwipe,
                                    itemModifier = Modifier.ignorePadding(offsetGridPaddingPx),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AnimeScreenLargeImpl(
    state: AnimeScreenModel.State.Success,
    relatedAnime: List<AnimeRelationGroup>,
    onRelatedClick: (Anime) -> Unit,
    onRelatedLongClick: (Anime) -> Unit,
    snackbarHostState: SnackbarHostState,
    newUi: Boolean,
    nextUpdate: Instant?,
    episodeSwipeStartAction: LibraryPreferences.EpisodeSwipeAction,
    episodeSwipeEndAction: LibraryPreferences.EpisodeSwipeAction,
    showNextEpisodeAirTime: Boolean,
    alwaysUseExternalPlayer: Boolean,
    navigateUp: () -> Unit,
    onEpisodeClicked: (Episode, Boolean) -> Unit,
    onDownloadEpisode: ((List<EpisodeList.Item>, EpisodeDownloadAction) -> Unit)?,
    onAddToLibraryClicked: () -> Unit,
    onWebViewClicked: (() -> Unit)?,
    onWebViewLongClicked: (() -> Unit)?,
    onTrackingClicked: (() -> Unit)?,

    // For tags menu
    onTagSearch: (String) -> Unit,
    onCopyTagToClipboard: (tag: String) -> Unit,

    onFilterButtonClicked: () -> Unit,
    onSortButtonClicked: () -> Unit,
    onDisplayOptionsClicked: () -> Unit,
    onRefresh: () -> Unit,
    onContinueWatching: () -> Unit,
    onSearch: (query: String, global: Boolean) -> Unit,

    // For cover dialog
    onCoverClicked: () -> Unit,

    // For top action menu
    onShareClicked: (() -> Unit)?,
    onDownloadActionClicked: ((DownloadAction) -> Unit)?,
    onEditCategoryClicked: (() -> Unit)?,
    onEditIntervalClicked: (() -> Unit)?,
    onMigrateClicked: (() -> Unit)?,
    changeAnimeSkipIntro: (() -> Unit)?,
    onSettingsClicked: (() -> Unit)?,

    // For bottom action menu
    onMultiBookmarkClicked: (List<Episode>, bookmarked: Boolean) -> Unit,
    onMultiFillermarkClicked: (List<Episode>, fillermarked: Boolean) -> Unit,
    onMultiMarkAsSeenClicked: (List<Episode>, markAsSeen: Boolean) -> Unit,
    onMarkPreviousAsSeenClicked: (Episode) -> Unit,
    onMultiDeleteClicked: (List<Episode>) -> Unit,

    // For swipe actions
    onEpisodeSwipe: (EpisodeList.Item, LibraryPreferences.EpisodeSwipeAction) -> Unit,

    // Episode selection
    onEpisodeSelected: (EpisodeList.Item, Boolean, Boolean, Boolean) -> Unit,
    onAllEpisodeSelected: (Boolean) -> Unit,
    onInvertSelection: () -> Unit,

    // Season clicked
    onSeasonClicked: (SeasonAnime) -> Unit,
    onClickContinueWatching: ((SeasonAnime) -> Unit)?,
) {
    val toolbarColor = entryToolbarColor()
    val layoutDirection = LocalLayoutDirection.current
    val density = LocalDensity.current

    val seasons = remember(state) { state.processedSeasons }
    val episodes = remember(state) { state.processedEpisodes }
    val resumeEpisode = remember(state.episodes, state.anime) { state.episodes.resumeEpisode(state.anime) }
    val listItem = remember(state) { state.episodeListItems }

    val isAnySelected = state.isAnySelected

    val insetPadding = WindowInsets.systemBars.only(WindowInsetsSides.Horizontal).asPaddingValues()
    var topBarHeight by remember { mutableIntStateOf(0) }
    val offsetGridPaddingPx = with(density) { GRID_PADDING.roundToPx() }
    val gridSize = remember(state.anime) { state.anime.seasonDisplayGridSize }

    val itemListState = rememberLazyGridState()
    val toolsRowState = rememberEntryToolsRowState()
    val hasFilters = remember(state) {
        when (state.anime.fetchType) {
            FetchType.Seasons -> state.anime.seasonsFiltered()
            FetchType.Episodes -> state.filterActive
        }
    }

    BackHandler(onBack = {
        if (isAnySelected) {
            onAllEpisodeSelected(false)
        } else {
            navigateUp()
        }
    })

    BoxWithConstraints {
        val density = LocalDensity.current
        val containerHeightPx = with(density) { this@BoxWithConstraints.maxHeight.roundToPx() }
        Scaffold(
            topBar = {
                val selectedChapterCount = remember(episodes) {
                    episodes.count { it.selected }
                }
                EntryToolbar(
                    modifier = Modifier.onSizeChanged { topBarHeight = it.height },
                    title = state.anime.title,
                    hasFilters = hasFilters,
                    navigateUp = navigateUp,
                    onClickFilter = if (newUi) null else onFilterButtonClicked,
                    onClickDisplayOptions = if (newUi) onDisplayOptionsClicked else null,
                    onClickShare = onShareClicked,
                    onClickDownload = onDownloadActionClicked,
                    onClickEditCategory = onEditCategoryClicked,
                    onClickRefresh = onRefresh,
                    onClickMigrate = onMigrateClicked,
                    onCancelActionMode = { onAllEpisodeSelected(false) },
                    onClickSettings = onSettingsClicked,
                    changeAnimeSkipIntro = changeAnimeSkipIntro,
                    actionModeCounter = selectedChapterCount,
                    onSelectAll = { onAllEpisodeSelected(true) },
                    onInvertSelection = { onInvertSelection() },
                    titleAlphaProvider = { 1f },
                    backgroundAlphaProvider = { 1f },
                    isManga = false,
                )
            },
            bottomBar = {
                Box(
                    modifier = Modifier.fillMaxWidth(),
                    contentAlignment = Alignment.BottomEnd,
                ) {
                    val selectedEpisodes = remember(episodes) {
                        episodes.filter { it.selected }
                    }
                    SharedAnimeBottomActionMenu(
                        selected = selectedEpisodes,
                        onEpisodeClicked = onEpisodeClicked,
                        onMultiBookmarkClicked = onMultiBookmarkClicked,
                        onMultiFillermarkClicked = onMultiFillermarkClicked,
                        onMultiMarkAsSeenClicked = onMultiMarkAsSeenClicked,
                        onMarkPreviousAsSeenClicked = onMarkPreviousAsSeenClicked,
                        onDownloadEpisode = onDownloadEpisode,
                        onMultiDeleteClicked = onMultiDeleteClicked,
                        fillFraction = 0.5f,
                        alwaysUseExternalPlayer = alwaysUseExternalPlayer,
                    )
                }
            },
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            floatingActionButton = {
                val isFABVisible = remember(state, isAnySelected) { state.showsContinue(isAnySelected) }
                AnimatedVisibility(
                    visible = isFABVisible,
                    enter = fadeIn(),
                    exit = fadeOut(),
                ) {
                    ExtendedFloatingActionButton(
                        text = {
                            ResumeEpisodeFabText(state.anime, resumeEpisode)
                        },
                        icon = { Icon(imageVector = Icons.Filled.PlayArrow, contentDescription = null) },
                        onClick = onContinueWatching,
                        expanded = itemListState.shouldExpandFAB(),
                    )
                }
            },
        ) { contentPadding ->
            val topPadding = contentPadding.calculateTopPadding()
            val toolsRowHeight = with(density) { toolsRowState.rowHeight.toDp() }
            PullRefresh(
                refreshing = state.isRefreshingData,
                onRefresh = onRefresh,
                enabled = !isAnySelected,
                indicatorPadding = PaddingValues(
                    start = insetPadding.calculateStartPadding(layoutDirection),
                    top = with(density) { topBarHeight.toDp() },
                    end = insetPadding.calculateEndPadding(layoutDirection),
                ),
            ) {
                TwoPanelBox(
                    modifier = Modifier.padding(
                        start = contentPadding.calculateStartPadding(layoutDirection),
                        end = contentPadding.calculateEndPadding(layoutDirection),
                    ),
                    startContent = {
                        val infoPaneScrollState = rememberScrollState()
                        Column(
                            modifier = Modifier
                                .paneSoftEdge(
                                    newUi,
                                    toolbarColor,
                                    contentPadding.calculateTopPadding(),
                                    infoPaneScrollState,
                                )
                                .verticalScroll(infoPaneScrollState)
                                .padding(bottom = contentPadding.calculateBottomPadding()),
                        ) {
                            AnimeInfoBox(
                                isTabletUi = true,
                                appBarPadding = contentPadding.calculateTopPadding(),
                                anime = state.anime,
                                sourceName = remember { state.source.getNameForAnimeInfo() },
                                isStubSource = remember { state.source is StubAnimeSource },
                                onCoverClick = onCoverClicked,
                                doSearch = onSearch,
                            )
                            AnimeActionRow(
                                favorite = state.anime.favorite,
                                libraryConfirmations = state.libraryConfirmations,
                                trackingCount = state.trackingCount,
                                nextUpdate = nextUpdate,
                                isUserIntervalMode = state.anime.fetchInterval < 0,
                                onAddToLibraryClicked = onAddToLibraryClicked,
                                onWebViewClicked = onWebViewClicked,
                                onWebViewLongClicked = onWebViewLongClicked,
                                onTrackingClicked = onTrackingClicked,
                                onEditIntervalClicked = onEditIntervalClicked,
                                onEditCategory = onEditCategoryClicked,
                            )
                            ExpandableAnimeDescription(
                                defaultExpandState = true,
                                description = state.anime.description,
                                tagsProvider = { state.anime.genre },
                                onTagSearch = onTagSearch,
                                onCopyTagToClipboard = onCopyTagToClipboard,
                            )
                            if (relatedAnime.isNotEmpty()) {
                                RelatedAnimeRows(relatedAnime, onRelatedClick, onRelatedLongClick)
                            }
                        }
                    },
                    endContent = {
                        ToolsRowFocusScroll(
                            enabled = newUi,
                            toolbarBottom = topPadding,
                            state = toolsRowState,
                        ) {
                            FastScrollLazyVerticalGrid(
                                modifier = Modifier
                                    .fillMaxHeight()
                                    .paneSoftEdge(
                                        newUi,
                                        toolbarColor,
                                        topPadding,
                                        itemListState,
                                        limit = { toolsRowState.rowTop.toFloat() },
                                    ),
                                state = itemListState,
                                columns = if (gridSize == 0) GridCells.Adaptive(128.dp) else GridCells.Fixed(gridSize),
                                topContentPadding = if (newUi) topPadding + toolsRowHeight else topPadding,
                                contentPadding = PaddingValues(
                                    start = GRID_PADDING,
                                    end = GRID_PADDING,
                                    top = contentPadding.calculateTopPadding(),
                                    bottom = contentPadding.calculateBottomPadding(),
                                ),
                            ) {
                                item(
                                    key = EntryScreenItem.ITEM_HEADER,
                                    contentType = EntryScreenItem.ITEM_HEADER,
                                    span = { GridItemSpan(maxLineSpan) },
                                ) {
                                    val missingEpisodesCount = remember(episodes) {
                                        episodes.map { it.episode.episodeNumber }.missingEntriesCount()
                                    }
                                    val missingSeasonsCount = remember(seasons) {
                                        seasons.map { it.seasonAnime.anime.seasonNumber }.missingEntriesCount()
                                    }
                                    ItemHeader(
                                        enabled = !isAnySelected,
                                        itemCount = when (state.anime.fetchType) {
                                            FetchType.Seasons -> seasons.size
                                            FetchType.Episodes -> episodes.size
                                        },
                                        missingItemsCount = maxOf(missingEpisodesCount, missingSeasonsCount),
                                        onClick = if (newUi) null else onFilterButtonClicked,
                                        isManga = false,
                                        fetchType = state.anime.fetchType,
                                        onRefreshOutdatedList = onRefresh.takeIf { state.isListOutdated },
                                        modifier = Modifier.ignorePadding(offsetGridPaddingPx),
                                    )
                                }

                                if (newUi) {
                                    stickyHeader(key = "${Scroller.STICKY_HEADER_KEY_PREFIX}tools-row") {
                                        val sortName = stringResource(
                                            when (state.anime.fetchType) {
                                                FetchType.Seasons -> seasonSortShortName(
                                                    seasonSortKind(state.anime.seasonSorting),
                                                )
                                                FetchType.Episodes -> entrySortShortName(
                                                    episodeSortKind(state.anime.sorting),
                                                )
                                            },
                                        )
                                        val filterCount = when (state.anime.fetchType) {
                                            FetchType.Seasons -> activeFilterCount(
                                                listOf(
                                                    state.anime.seasonDownloadedFilter,
                                                    state.anime.seasonUnseenFilter,
                                                    state.anime.seasonStartedFilter,
                                                    state.anime.seasonCompletedFilter,
                                                    state.anime.seasonBookmarkedFilter,
                                                    state.anime.seasonFillermarkedFilter,
                                                ),
                                            )
                                            FetchType.Episodes -> activeFilterCount(
                                                listOf(
                                                    state.anime.downloadedFilter,
                                                    state.anime.unseenFilter,
                                                    state.anime.bookmarkedFilter,
                                                    state.anime.fillermarkedFilter,
                                                ),
                                                rangeActive = state.episodeRange != null,
                                            )
                                        }
                                        EntryToolsRow(
                                            sortName = sortName,
                                            activeFilterCount = filterCount,
                                            enabled = !isAnySelected,
                                            hasItems = when (state.anime.fetchType) {
                                                FetchType.Seasons -> seasons.isNotEmpty()
                                                FetchType.Episodes -> episodes.isNotEmpty()
                                            },
                                            toolbarBottom = topPadding,
                                            state = toolsRowState,
                                            onClickSort = onSortButtonClicked,
                                            onClickFilter = onFilterButtonClicked,
                                            modifier = Modifier.ignorePadding(offsetGridPaddingPx),
                                        )
                                    }
                                }

                                when (state.anime.fetchType) {
                                    FetchType.Seasons -> {
                                        sharedSeasons(
                                            anime = state.anime,
                                            seasons = seasons,
                                            containerHeight = containerHeightPx - topBarHeight,
                                            onSeasonClicked = onSeasonClicked,
                                            onClickContinueWatching = onClickContinueWatching,
                                            listItemModifier = Modifier.ignorePadding(offsetGridPaddingPx),
                                        )
                                    }

                                    FetchType.Episodes -> {
                                        if (state.airingTime > 0L) {
                                            item(
                                                key = EntryScreenItem.AIRING_TIME,
                                                contentType = EntryScreenItem.AIRING_TIME,
                                            ) {
                                                // Handles the second by second countdown reseting
                                                var timer by remember { mutableLongStateOf(state.airingTime) }
                                                LaunchedEffect(key1 = timer) {
                                                    if (timer > 0L) {
                                                        delay(1000L)
                                                        timer -= 1000L
                                                    }
                                                }
                                                if (timer > 0L &&
                                                    showNextEpisodeAirTime &&
                                                    state.anime.status.toInt() != SAnime.COMPLETED
                                                ) {
                                                    NextEpisodeAiringListItem(
                                                        title = stringResource(
                                                            AYMR.strings.display_mode_episode,
                                                            formatEpisodeNumber(state.airingEpisodeNumber),
                                                        ),
                                                        date = formatTime(state.airingTime, useDayFormat = true),
                                                        modifier = Modifier.ignorePadding(offsetGridPaddingPx),
                                                    )
                                                }
                                            }
                                        }

                                        sharedEpisodeItems(
                                            anime = state.anime,
                                            episodes = listItem,
                                            resumeEpisodeId = resumeEpisode?.id,
                                            isAnyEpisodeSelected = episodes.fastAny { it.selected },
                                            showSummaries = state.showSummaries,
                                            showPreviews = state.showPreviews,
                                            episodeSwipeStartAction = episodeSwipeStartAction,
                                            episodeSwipeEndAction = episodeSwipeEndAction,
                                            onEpisodeClicked = onEpisodeClicked,
                                            onDownloadEpisode = onDownloadEpisode,
                                            onEpisodeSelected = onEpisodeSelected,
                                            onEpisodeSwipe = onEpisodeSwipe,
                                            itemModifier = Modifier.ignorePadding(offsetGridPaddingPx),
                                        )
                                    }
                                }
                            }
                        }
                    },
                )
            }
        }
    }
}

private fun AnimeScreenModel.State.Success.showsContinue(isAnySelected: Boolean) =
    !isAnySelected && episodesBeforeRange.fastAny { !it.episode.seen }

@Composable
private fun SharedAnimeBottomActionMenu(
    selected: List<EpisodeList.Item>,
    onEpisodeClicked: (Episode, Boolean) -> Unit,
    onMultiBookmarkClicked: (List<Episode>, bookmarked: Boolean) -> Unit,
    onMultiFillermarkClicked: (List<Episode>, fillermarked: Boolean) -> Unit,
    onMultiMarkAsSeenClicked: (List<Episode>, markAsSeen: Boolean) -> Unit,
    onMarkPreviousAsSeenClicked: (Episode) -> Unit,
    onDownloadEpisode: ((List<EpisodeList.Item>, EpisodeDownloadAction) -> Unit)?,
    onMultiDeleteClicked: (List<Episode>) -> Unit,
    fillFraction: Float,
    alwaysUseExternalPlayer: Boolean,
    modifier: Modifier = Modifier,
) {
    EntryBottomActionMenu(
        visible = selected.isNotEmpty(),
        modifier = modifier.fillMaxWidth(fillFraction),
        onBookmarkClicked = {
            onMultiBookmarkClicked.invoke(selected.fastMap { it.episode }, true)
        }.takeIf { selected.fastAny { !it.episode.bookmark } },
        onRemoveBookmarkClicked = {
            onMultiBookmarkClicked.invoke(selected.fastMap { it.episode }, false)
        }.takeIf { selected.fastAll { it.episode.bookmark } },
        onFillermarkClicked = {
            onMultiFillermarkClicked.invoke(selected.fastMap { it.episode }, true)
        }.takeIf { selected.fastAny { !it.episode.fillermark } },
        onRemoveFillermarkClicked = {
            onMultiFillermarkClicked.invoke(selected.fastMap { it.episode }, false)
        }.takeIf { selected.fastAll { it.episode.fillermark } },
        onMarkAsViewedClicked = {
            onMultiMarkAsSeenClicked(selected.fastMap { it.episode }, true)
        }.takeIf { selected.fastAny { !it.episode.seen } },
        onMarkAsUnviewedClicked = {
            onMultiMarkAsSeenClicked(selected.fastMap { it.episode }, false)
        }.takeIf { selected.fastAny { it.episode.seen || it.episode.lastSecondSeen > 0L } },
        onMarkPreviousAsViewedClicked = {
            onMarkPreviousAsSeenClicked(selected[0].episode)
        }.takeIf { selected.size == 1 },
        onDownloadClicked = {
            onDownloadEpisode!!(selected.toList(), EpisodeDownloadAction.START)
        }.takeIf {
            onDownloadEpisode != null && selected.fastAny { it.downloadState != AnimeDownload.State.DOWNLOADED }
        },
        onDeleteClicked = {
            onMultiDeleteClicked(selected.fastMap { it.episode })
        }.takeIf {
            onDownloadEpisode != null && selected.fastAny { it.downloadState == AnimeDownload.State.DOWNLOADED }
        },
        onExternalClicked = {
            onEpisodeClicked(selected.fastMap { it.episode }.first(), true)
        }.takeIf { !alwaysUseExternalPlayer && selected.size == 1 },
        onInternalClicked = {
            onEpisodeClicked(selected.fastMap { it.episode }.first(), true)
        }.takeIf { alwaysUseExternalPlayer && selected.size == 1 },
        isManga = false,
    )
}

private fun LazyGridScope.sharedSeasons(
    anime: Anime,
    seasons: List<AnimeSeasonItem>,
    containerHeight: Int,
    onSeasonClicked: (SeasonAnime) -> Unit,
    onClickContinueWatching: ((SeasonAnime) -> Unit)?,
    listItemModifier: Modifier = Modifier,
) {
    items(
        items = seasons,
        key = { season -> "season-${season.seasonAnime.id}" },
        span = { GridItemSpan(if (anime.seasonDisplayGridMode == SeasonDisplayMode.List) maxLineSpan else 1) },
    ) { item ->
        Box(modifier = Modifier.animateItem(fadeInSpec = null, fadeOutSpec = null)) {
            AnimeSeasonListItem(
                anime = anime,
                item = item,
                containerHeight = containerHeight,
                onSeasonClicked = onSeasonClicked,
                onClickContinueWatching = onClickContinueWatching,
                listItemModifier = listItemModifier,
            )
        }
    }
}

private fun LazyGridScope.sharedEpisodeItems(
    anime: Anime,
    episodes: List<EpisodeList>,
    resumeEpisodeId: Long?,
    isAnyEpisodeSelected: Boolean,
    showSummaries: Boolean,
    showPreviews: Boolean,
    episodeSwipeStartAction: LibraryPreferences.EpisodeSwipeAction,
    episodeSwipeEndAction: LibraryPreferences.EpisodeSwipeAction,
    onEpisodeClicked: (Episode, Boolean) -> Unit,
    onDownloadEpisode: ((List<EpisodeList.Item>, EpisodeDownloadAction) -> Unit)?,
    onEpisodeSelected: (EpisodeList.Item, Boolean, Boolean, Boolean) -> Unit,
    onEpisodeSwipe: (EpisodeList.Item, LibraryPreferences.EpisodeSwipeAction) -> Unit,
    itemModifier: Modifier = Modifier,
) {
    items(
        items = episodes,
        key = { episodeItem ->
            when (episodeItem) {
                is EpisodeList.MissingCount -> "missing-count-${episodeItem.id}"
                is EpisodeList.Item -> "episode-${episodeItem.id}"
            }
        },
        contentType = { EntryScreenItem.ITEM },
        span = { GridItemSpan(maxLineSpan) },
    ) { episodeItem ->
        val haptic = LocalHapticFeedback.current
        val rowModifier = Modifier.animateItem(fadeInSpec = null, fadeOutSpec = null).then(itemModifier)

        when (episodeItem) {
            is EpisodeList.MissingCount -> {
                MissingItemCountListItem(
                    count = episodeItem.count,
                    modifier = rowModifier,
                )
            }
            is EpisodeList.Item -> {
                val progressSource = episodeItem.downloadProgressSource
                val progress by progressSource?.flow?.collectAsStateWithLifecycle(initialValue = progressSource.value)
                    ?: rememberUpdatedState(episodeItem.downloadProgress)
                AnimeEpisodeListItem(
                    title = episodeTitle(anime, episodeItem.episode),
                    date = relativeDateTimeText(episodeItem.episode.dateUpload),
                    watchProgress = episodeItem.episode.lastSecondSeen
                        .takeIf { !episodeItem.episode.seen && it > 0L }
                        ?.let {
                            stringResource(
                                AYMR.strings.episode_progress,
                                formatTime(it),
                                formatTime(episodeItem.episode.totalSeconds),
                            )
                        },
                    isResumeTarget = episodeItem.episode.id == resumeEpisodeId,
                    scanlator = episodeItem.episode.scanlator.takeIf { !it.isNullOrBlank() },
                    summary = episodeItem.episode.summary.takeIf { !it.isNullOrBlank() && showSummaries },
                    previewUrl = episodeItem.episode.previewUrl.takeIf { !it.isNullOrBlank() && showPreviews },
                    seen = episodeItem.episode.seen,
                    bookmark = episodeItem.episode.bookmark,
                    fillermark = episodeItem.episode.fillermark,
                    selected = episodeItem.selected,
                    isAnyEpisodeSelected = isAnyEpisodeSelected,
                    downloadIndicatorEnabled = !isAnyEpisodeSelected && !anime.isLocal(),
                    downloadStateProvider = { episodeItem.downloadState },
                    downloadProgressProvider = { progress },
                    downloadPaused = episodeItem.downloadPaused,
                    episodeSwipeStartAction = episodeSwipeStartAction,
                    episodeSwipeEndAction = episodeSwipeEndAction,
                    onLongClick = {
                        onEpisodeSelected(episodeItem, !episodeItem.selected, true, true)
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    },
                    onClick = {
                        onEpisodeItemClick(
                            episodeItem = episodeItem,
                            isAnyEpisodeSelected = isAnyEpisodeSelected,
                            onToggleSelection = { onEpisodeSelected(episodeItem, !episodeItem.selected, true, false) },
                            onEpisodeClicked = onEpisodeClicked,
                        )
                    },
                    onDownloadClick = if (onDownloadEpisode != null) {
                        { onDownloadEpisode(listOf(episodeItem), it) }
                    } else {
                        null
                    },
                    onEpisodeSwipe = {
                        onEpisodeSwipe(episodeItem, it)
                    },
                    modifier = rowModifier,
                )
            }
        }
    }
}

private fun onEpisodeItemClick(
    episodeItem: EpisodeList.Item,
    isAnyEpisodeSelected: Boolean,
    onToggleSelection: (Boolean) -> Unit,
    onEpisodeClicked: (Episode, Boolean) -> Unit,
) {
    when {
        episodeItem.selected -> onToggleSelection(false)
        isAnyEpisodeSelected -> onToggleSelection(true)
        else -> onEpisodeClicked(episodeItem.episode, false)
    }
}

private val episodeCodePattern =
    Regex("""\bS([0-9]+)\s*-?\s*E([0-9]+(?:\.[0-9]+)?)(?:v[0-9]+)?\b""", RegexOption.IGNORE_CASE)

@Composable
private fun ResumeEpisodeFabText(anime: Anime, episode: Episode?) {
    ResumeFabText(
        canResume = episode != null,
        detail = episode?.let { resumeEpisodeCode(anime.seasonNumber, it) },
    )
}

private fun resumeEpisodeCode(seasonNumber: Double, episode: Episode): String? {
    episodeCodePattern.find(episode.name)?.destructured?.let { (season, number) ->
        return "S${season.padStart(2, '0')}E${number.padItemNumber()}"
    }
    if (!episode.isRecognizedNumber) return null

    val episodeCode = "E${formatEpisodeNumber(episode.episodeNumber).padItemNumber()}"
    val season = seasonNumber.toInt()
    return if (season >= 0 && season.toDouble() == seasonNumber) {
        "S${season.toString().padStart(2, '0')}$episodeCode"
    } else {
        episodeCode
    }
}

@Composable
private fun episodeTitle(anime: Anime, episode: Episode): String {
    return if (anime.displayMode == Anime.EPISODE_DISPLAY_NUMBER) {
        stringResource(AYMR.strings.display_mode_episode, formatEpisodeNumber(episode.episodeNumber))
    } else {
        episode.name
    }
}

private fun formatTime(milliseconds: Long, useDayFormat: Boolean = false): String {
    return if (useDayFormat) {
        String.format(
            "Airing in %02dd %02dh %02dm %02ds",
            TimeUnit.MILLISECONDS.toDays(milliseconds),
            TimeUnit.MILLISECONDS.toHours(milliseconds) -
                TimeUnit.DAYS.toHours(TimeUnit.MILLISECONDS.toDays(milliseconds)),
            TimeUnit.MILLISECONDS.toMinutes(milliseconds) -
                TimeUnit.HOURS.toMinutes(TimeUnit.MILLISECONDS.toHours(milliseconds)),
            TimeUnit.MILLISECONDS.toSeconds(milliseconds) -
                TimeUnit.MINUTES.toSeconds(TimeUnit.MILLISECONDS.toMinutes(milliseconds)),
        )
    } else if (milliseconds > 3600000L) {
        String.format(
            "%d:%02d:%02d",
            TimeUnit.MILLISECONDS.toHours(milliseconds),
            TimeUnit.MILLISECONDS.toMinutes(milliseconds) -
                TimeUnit.HOURS.toMinutes(TimeUnit.MILLISECONDS.toHours(milliseconds)),
            TimeUnit.MILLISECONDS.toSeconds(milliseconds) -
                TimeUnit.MINUTES.toSeconds(TimeUnit.MILLISECONDS.toMinutes(milliseconds)),
        )
    } else {
        String.format(
            "%d:%02d",
            TimeUnit.MILLISECONDS.toMinutes(milliseconds),
            TimeUnit.MILLISECONDS.toSeconds(milliseconds) -
                TimeUnit.MINUTES.toSeconds(TimeUnit.MILLISECONDS.toMinutes(milliseconds)),
        )
    }
}

private val GRID_PADDING = 14.dp
private fun Modifier.ignorePadding(gridPadding: Int) = layout { measurable, constraints ->
    val looseConstraints = constraints.offset(gridPadding * 2, 0)
    val placeable = measurable.measure(looseConstraints)

    layout(placeable.width, placeable.height) {
        placeable.placeRelative(0, 0)
    }
}
