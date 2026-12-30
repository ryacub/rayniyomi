package eu.kanade.tachiyomi.ui.library.anime

import androidx.activity.compose.BackHandler
import androidx.compose.animation.graphics.ExperimentalAnimationGraphicsApi
import androidx.compose.animation.graphics.res.animatedVectorResource
import androidx.compose.animation.graphics.res.rememberAnimatedVectorPainter
import androidx.compose.animation.graphics.vector.AnimatedImageVector
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.HelpOutline
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberTopAppBarState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.fastAll
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.work.WorkManager
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.Navigator
import cafe.adriel.voyager.navigator.currentOrThrow
import cafe.adriel.voyager.navigator.tab.LocalTabNavigator
import cafe.adriel.voyager.navigator.tab.TabOptions
import dev.zacsweers.metrox.viewmodel.metroViewModel
import eu.kanade.presentation.category.components.ChangeCategoryDialog
import eu.kanade.presentation.category.visualName
import eu.kanade.presentation.entries.components.LibraryBottomActionMenu
import eu.kanade.presentation.library.DeleteLibraryEntryDialog
import eu.kanade.presentation.library.anime.AnimeLibraryContent
import eu.kanade.presentation.library.anime.AnimeLibrarySettingsDialog
import eu.kanade.presentation.library.components.LibraryHeroCard
import eu.kanade.presentation.library.components.LibraryNewLayout
import eu.kanade.presentation.library.components.LibrarySearchHelpDialog
import eu.kanade.presentation.library.components.LibraryToolbar
import eu.kanade.presentation.library.components.LibraryToolbarProgress
import eu.kanade.presentation.library.components.LibraryToolbarTitle
import eu.kanade.presentation.library.components.LibraryToolsRow
import eu.kanade.presentation.library.components.LibraryUpdateSummarySheet
import eu.kanade.presentation.library.components.heroVisible
import eu.kanade.presentation.more.onboarding.GETTING_STARTED_URL
import eu.kanade.presentation.more.settings.screen.SettingsLibraryScreen
import eu.kanade.presentation.util.LibraryCoverKey
import eu.kanade.presentation.util.LocalLibraryCoverTransition
import eu.kanade.presentation.util.Tab
import eu.kanade.tachiyomi.R
import eu.kanade.tachiyomi.animesource.model.FetchType
import eu.kanade.tachiyomi.data.library.LibraryUpdateMedia
import eu.kanade.tachiyomi.data.library.anime.AnimeLibraryUpdateJob
import eu.kanade.tachiyomi.data.library.launchLibraryUpdateCancellation
import eu.kanade.tachiyomi.data.library.toLibraryUpdateProgressOrNull
import eu.kanade.tachiyomi.di.appGraph
import eu.kanade.tachiyomi.ui.browse.globalsearch.GlobalSearchMedia
import eu.kanade.tachiyomi.ui.browse.globalsearch.globalSearchScreen
import eu.kanade.tachiyomi.ui.category.CategoriesTab
import eu.kanade.tachiyomi.ui.entries.anime.AnimeScreen
import eu.kanade.tachiyomi.ui.home.HomeScreen
import eu.kanade.tachiyomi.ui.library.all.AllSettingsPage
import eu.kanade.tachiyomi.ui.library.all.animeSortShortLabel
import eu.kanade.tachiyomi.ui.library.all.layoutButtonShowsList
import eu.kanade.tachiyomi.ui.library.all.layoutToggleTarget
import eu.kanade.tachiyomi.ui.main.MainActivity
import eu.kanade.tachiyomi.ui.player.settings.PlayerPreferences
import eu.kanade.tachiyomi.ui.recovery.RecoveryMedia
import eu.kanade.tachiyomi.ui.recovery.RecoveryScreen
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch
import tachiyomi.core.common.i18n.stringResource
import tachiyomi.core.common.util.lang.launchIO
import tachiyomi.core.common.util.lang.withUIContext
import tachiyomi.domain.category.model.Category
import tachiyomi.domain.entries.anime.model.Anime
import tachiyomi.domain.items.episode.model.Episode
import tachiyomi.domain.library.anime.LibraryAnime
import tachiyomi.domain.library.anime.model.sort
import tachiyomi.domain.library.service.LibraryPreferences
import tachiyomi.i18n.MR
import tachiyomi.i18n.aniyomi.AYMR
import tachiyomi.presentation.core.components.material.Scaffold
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.screens.EmptyScreen
import tachiyomi.presentation.core.screens.EmptyScreenAction
import tachiyomi.presentation.core.screens.LoadingScreen
import tachiyomi.presentation.core.util.collectAsStateWithLifecycle
import tachiyomi.source.local.entries.anime.isLocal

data object AnimeLibraryTab : Tab {

    @OptIn(ExperimentalAnimationGraphicsApi::class)
    override val options: TabOptions
        @Composable
        get() {
            val title = AYMR.strings.label_anime_library
            val isSelected = LocalTabNavigator.current.current.key == key
            val image = AnimatedImageVector.animatedVectorResource(
                R.drawable.anim_animelibrary_leave,
            )
            return TabOptions(
                index = 0u,
                title = stringResource(title),
                icon = rememberAnimatedVectorPainter(image, isSelected),
            )
        }

    override suspend fun onReselect(navigator: Navigator) {
        requestOpenSettingsSheet()
    }

    @Composable
    override fun Content() {
        LibraryContent(chipRow = null)
    }

    @OptIn(ExperimentalMaterial3Api::class)
    @Composable
    internal fun LibraryContent(chipRow: (@Composable () -> Unit)?) {
        val navigator = LocalNavigator.currentOrThrow
        val coverTransition = LocalLibraryCoverTransition.current
        val context = LocalContext.current
        val scope = rememberCoroutineScope()
        val haptic = LocalHapticFeedback.current

        val newUi = chipRow != null

        val screenModel = metroViewModel<AnimeLibraryScreenModel>()
        val settingsScreenModel = metroViewModel<AnimeLibrarySettingsScreenModel>()
        val state by screenModel.state.collectAsStateWithLifecycle()
        val shownDisplayMode by screenModel.shownDisplayMode.collectAsStateWithLifecycle()
        val updateProgressFlow = remember(context) {
            WorkManager.getInstance(context).getWorkInfosByTagFlow(AnimeLibraryUpdateJob.TAG)
                .map { it.toLibraryUpdateProgressOrNull() }
        }
        val updateProgress by updateProgressFlow.collectAsStateWithLifecycle(initialValue = null)
        val summaryStore = remember { appGraph.libraryUpdateSummaryStore }
        val updateSummaryFlow = remember(summaryStore) { summaryStore.changes(LibraryUpdateMedia.ANIME) }
        val updateSummary by updateSummaryFlow.collectAsStateWithLifecycle(
            initialValue = summaryStore.get(LibraryUpdateMedia.ANIME),
        )
        var showUpdateSummary by rememberSaveable { mutableStateOf(false) }

        LaunchedEffect(updateSummary?.executionId) {
            if (updateSummary == null) showUpdateSummary = false
        }

        val snackbarHostState = remember { SnackbarHostState() }

        val onClickRefresh: (Category?) -> Boolean = { category ->
            val started = AnimeLibraryUpdateJob.startNow(context, category)
            scope.launch {
                val msgRes = when {
                    !started -> MR.strings.update_already_running
                    category == null -> MR.strings.updating_library
                    else -> MR.strings.updating_category
                }
                snackbarHostState.showSnackbar(context.stringResource(msgRes))
            }
            started
        }

        suspend fun openEpisode(episode: Episode) {
            val playerPreferences: PlayerPreferences by lazy { appGraph.playerPreferences }
            val extPlayer = playerPreferences.alwaysUseExternalPlayer().get()
            MainActivity.startPlayerActivity(context, episode.animeId, episode.id, extPlayer)
        }

        val libraryPreferences: LibraryPreferences by lazy { appGraph.libraryPreferences }
        val libraryListSize by libraryPreferences.libraryListSize().collectAsStateWithLifecycle()

        val defaultTitle = stringResource(AYMR.strings.label_anime_library)

        val visibleSummary = updateSummary.takeIf { showUpdateSummary }
        if (visibleSummary != null) {
            LibraryUpdateSummarySheet(
                summary = visibleSummary,
                onDismissRequest = { showUpdateSummary = false },
                onOpenEntry = { entry ->
                    showUpdateSummary = false
                    navigator.push(AnimeScreen(entry.id))
                },
                onOpenSettings = {
                    showUpdateSummary = false
                    navigator.push(SettingsLibraryScreen)
                },
                onRecoverFailed = { entries ->
                    showUpdateSummary = false
                    navigator.push(RecoveryScreen(RecoveryMedia.ANIME, originalIds = entries.map { it.id }))
                },
            )
        }

        val newLayout = if (newUi) {
            LibraryNewLayout(
                hero = {
                    val hero = state.hero
                    if (hero != null && heroVisible(hero, state.searchQuery, state.selectionMode)) {
                        LibraryHeroCard(
                            hero = hero,
                            onResume = {
                                scope.launchIO {
                                    val next = screenModel.heroNextEpisode()
                                    if (next != null) {
                                        openEpisode(next)
                                    } else {
                                        snackbarHostState.showSnackbar(
                                            context.stringResource(AYMR.strings.no_next_episode),
                                        )
                                    }
                                }
                            },
                            onOpenList = { navigator.push(AnimeScreen(hero.id)) },
                        )
                    }
                },
                categoryNameLine = { page ->
                    val categories = state.categories
                    val categoriesById = categories.associateBy { it.id }
                    val categoryName = categories.getOrNull(page)?.visualName(categoriesById, context).orEmpty()
                    state.collectionHeader(page, categoryName)?.let { name ->
                        Text(
                            text = name,
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                },
                toolsRow = { page, isListScrolled ->
                    val category = state.categories.getOrNull(page)
                    LibraryToolsRow(
                        sortLabel = stringResource(animeSortShortLabel(category.sort.type)),
                        activeFilterCount = state.activeFilterCount,
                        showsListIcon = layoutButtonShowsList(shownDisplayMode),
                        isListScrolled = isListScrolled,
                        onClickSort = { screenModel.showSettingsDialog(AllSettingsPage.SORT) },
                        onClickFilter = { screenModel.showSettingsDialog(AllSettingsPage.FILTER) },
                        onClickLayout = { libraryPreferences.displayMode().set(layoutToggleTarget(shownDisplayMode)) },
                    )
                },
            )
        } else {
            null
        }

        val topBarScrollBehavior = if (newUi && state.searchQuery == null && !state.selectionMode) {
            TopAppBarDefaults.enterAlwaysScrollBehavior(rememberTopAppBarState())
        } else {
            TopAppBarDefaults.pinnedScrollBehavior(rememberTopAppBarState())
        }
        LaunchedEffect(state.searchQuery, state.selectionMode) {
            topBarScrollBehavior.state.heightOffset = 0f
        }
        Scaffold(
            topBarScrollBehavior = topBarScrollBehavior,
            topBar = { scrollBehavior ->
                val title = if (newUi) {
                    LibraryToolbarTitle(stringResource(MR.strings.label_library))
                } else {
                    state.getToolbarTitle(
                        defaultTitle = defaultTitle,
                        defaultCategoryTitle = stringResource(MR.strings.label_default),
                        page = screenModel.activeCategoryIndex,
                    )
                }
                val tabVisible = state.showCategoryTabs && state.categories.size > 1
                LibraryToolbar(
                    hasActiveFilters = state.hasActiveFilters,
                    selectedCount = state.selection.size,
                    title = title,
                    onClickUnselectAll = screenModel::clearSelection,
                    onClickSelectAll = { screenModel.selectAll(screenModel.activeCategoryIndex) },
                    onClickInvertSelection = {
                        screenModel.invertSelection(
                            screenModel.activeCategoryIndex,
                        )
                    },
                    onClickFilter = screenModel::showSettingsDialog,
                    showFilterAction = !newUi,
                    onClickDisplayOptions = { screenModel.showSettingsDialog(AllSettingsPage.DISPLAY) }
                        .takeIf { newUi },
                    onClickSearchHelp = screenModel::showSearchHelp,
                    onClickRefresh = {
                        onClickRefresh(
                            state.categories[screenModel.activeCategoryIndex],
                        )
                    },
                    onClickGlobalUpdate = { onClickRefresh(null) },
                    onClickOpenRandomEntry = {
                        scope.launch {
                            val randomItem = screenModel.getRandomAnimelibItemForCurrentCategory()
                            if (randomItem != null) {
                                navigator.push(AnimeScreen(randomItem.libraryAnime.anime.id))
                            } else {
                                snackbarHostState.showSnackbar(
                                    context.stringResource(MR.strings.information_no_entries_found),
                                )
                            }
                        }
                    },
                    searchQuery = state.searchQuery,
                    onSearchQueryChange = screenModel::search,
                    scrollBehavior = scrollBehavior.takeIf { newUi || !tabVisible }, // For scroll overlay when no tab
                    updateProgress = updateProgress?.let {
                        LibraryToolbarProgress(it.activeTitles, it.completed, it.total)
                    },
                    updateSummary = updateSummary,
                    onClickCancelUpdate = {
                        scope.launchLibraryUpdateCancellation { AnimeLibraryUpdateJob.stop(context) }
                    },
                    onClickUpdateSummaryInfo = { showUpdateSummary = true },
                    onClickCloseUpdateSummary = {
                        updateSummary?.let {
                            summaryStore.close(LibraryUpdateMedia.ANIME, it.executionId)
                        }
                    },
                )
            },
            bottomBar = {
                LibraryBottomActionMenu(
                    visible = state.selectionMode,
                    onChangeCategoryClicked = screenModel::openChangeCategoryDialog,
                    onMarkAsViewedClicked = { screenModel.markSeenSelection(true) },
                    onMarkAsUnviewedClicked = { screenModel.markSeenSelection(false) },
                    onDownloadClicked = screenModel::runDownloadActionSelection
                        .takeIf { state.selection.fastAll { !it.anime.isLocal() } },
                    onDeleteClicked = screenModel::openDeleteAnimeDialog,
                    isManga = false,
                )
            },
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        ) { scaffoldPadding ->
            val hasActiveFilters = if (newUi) state.activeFilterCount > 0 else state.hasActiveFilters
            val showEmptyLibrary = state.searchQuery.isNullOrEmpty() && state.isLibraryEmpty && !state.hasActiveFilters
            val body: @Composable (PaddingValues) -> Unit = { contentPadding ->
                when {
                    state.isLoading -> LoadingScreen(Modifier.padding(contentPadding))
                    showEmptyLibrary -> {
                        val handler = LocalUriHandler.current
                        EmptyScreen(
                            stringRes = MR.strings.information_empty_library,
                            modifier = Modifier.padding(contentPadding),
                            actions = persistentListOf(
                                EmptyScreenAction(
                                    stringRes = MR.strings.getting_started_guide,
                                    icon = Icons.AutoMirrored.Outlined.HelpOutline,
                                    onClick = { handler.openUri(GETTING_STARTED_URL) },
                                ),
                            ),
                        )
                    }
                    else -> {
                        AnimeLibraryContent(
                            chipRow = chipRow.takeIf { newUi && !state.selectionMode },
                            categories = state.categories,
                            searchQuery = state.searchQuery,
                            selection = state.selection,
                            contentPadding = contentPadding,
                            currentPage = { screenModel.activeCategoryIndex },
                            hasActiveFilters = hasActiveFilters,
                            showPageTabs = state.showCategoryTabs || (!newUi && !state.searchQuery.isNullOrEmpty()),
                            onChangeCurrentPage = { screenModel.activeCategoryIndex = it },
                            onAnimeClicked = {
                                val detail = AnimeScreen(it)
                                if (coverTransition == null) {
                                    navigator.push(detail)
                                } else {
                                    coverTransition.open(navigator, detail, LibraryCoverKey(false, it))
                                }
                            },
                            onContinueWatchingClicked = { it: LibraryAnime ->
                                scope.launchIO {
                                    when (val resume = screenModel.coverResume(it.anime)) {
                                        is CoverResume.OpenEpisode -> openEpisode(resume.episode)
                                        CoverResume.OpenSeasons -> withUIContext { navigator.push(AnimeScreen(it.id)) }
                                        CoverResume.NoNext -> snackbarHostState.showSnackbar(
                                            context.stringResource(AYMR.strings.no_next_episode),
                                        )
                                    }
                                }
                                Unit
                            }.takeIf { state.cardOptions.showContinue },
                            onToggleSelection = screenModel::toggleSelection,
                            onToggleRangeSelection = {
                                screenModel.toggleRangeSelection(it)
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            },
                            onRefresh = onClickRefresh,
                            onGlobalSearchClicked = {
                                navigator.push(
                                    globalSearchScreen(
                                        GlobalSearchMedia.ANIME,
                                        screenModel.state.value.searchQuery ?: "",
                                        newUi = appGraph.uiPreferences.newUi().get(),
                                    ),
                                )
                            },
                            getNumberOfAnimeForCategory = { state.getAnimeCountForCategory(it) },
                            getColumnsForOrientation = {
                                screenModel.getColumnsPreferenceForCurrentOrientation(
                                    it,
                                )
                            },
                            libraryListSize = libraryListSize,
                            newLayout = newLayout,
                            displayMode = shownDisplayMode,
                            cardOptions = state.cardOptions,
                        ) { state.getAnimelibItemsByPage(it) }
                    }
                }
            }
            val visibleChipRow = chipRow?.takeIf {
                !state.selectionMode && (!newUi || state.isLoading || showEmptyLibrary)
            }
            if (visibleChipRow == null) {
                body(scaffoldPadding)
            } else {
                val layoutDirection = LocalLayoutDirection.current
                Column {
                    Box(Modifier.padding(top = scaffoldPadding.calculateTopPadding())) { visibleChipRow() }
                    body(
                        PaddingValues(
                            start = scaffoldPadding.calculateStartPadding(layoutDirection),
                            end = scaffoldPadding.calculateEndPadding(layoutDirection),
                            bottom = scaffoldPadding.calculateBottomPadding(),
                        ),
                    )
                }
            }
        }

        val onDismissRequest = screenModel::closeDialog
        when (val dialog = state.dialog) {
            is AnimeLibraryScreenModel.Dialog.SettingsSheet -> run {
                // With the new UI the sheet keeps the category it opened on, looked up fresh so
                // sort changes show even while a filter hides that category (for example Default).
                val category = if (newUi) {
                    state.settingsCategory(dialog)
                } else {
                    state.categories.getOrNull(screenModel.activeCategoryIndex)
                }
                if (category == null) {
                    onDismissRequest()
                    return@run
                }
                AnimeLibrarySettingsDialog(
                    onDismissRequest = onDismissRequest,
                    screenModel = settingsScreenModel,
                    category = category,
                    shownDisplayMode = shownDisplayMode,
                    initialPage = dialog.page.index,
                    newUi = newUi,
                    sheetInfo = remember(state, category) { state.sheetInfo(category) },
                )
            }
            is AnimeLibraryScreenModel.Dialog.SearchHelp -> {
                LibrarySearchHelpDialog(
                    onDismissRequest = onDismissRequest,
                    onConfirm = onDismissRequest,
                )
            }
            is AnimeLibraryScreenModel.Dialog.ChangeCategory -> {
                ChangeCategoryDialog(
                    initialSelection = dialog.initialSelection,
                    onDismissRequest = onDismissRequest,
                    onEditCategories = {
                        screenModel.clearSelection()
                        navigator.push(CategoriesTab)
                    },
                    onConfirm = { include, exclude ->
                        screenModel.clearSelection()
                        screenModel.setAnimeCategories(dialog.anime, include, exclude)
                    },
                )
            }
            is AnimeLibraryScreenModel.Dialog.DeleteAnime -> {
                DeleteLibraryEntryDialog(
                    containsLocalEntry = dialog.anime.any(Anime::isLocal),
                    onDismissRequest = onDismissRequest,
                    onConfirm = { deleteAnime, deleteEpisode ->
                        screenModel.removeAnimes(dialog.anime, deleteAnime, deleteEpisode)
                        screenModel.clearSelection()
                    },
                    isManga = false,
                )
            }
            null -> {}
        }

        BackHandler(enabled = state.selectionMode || state.searchQuery != null) {
            when {
                state.selectionMode -> screenModel.clearSelection()
                state.searchQuery != null -> screenModel.search(null)
            }
        }

        LaunchedEffect(state.selectionMode, state.dialog) {
            HomeScreen.showBottomNav(!state.selectionMode)
        }

        LaunchedEffect(state.isLoading) {
            if (!state.isLoading) {
                (context as? MainActivity)?.ready = true
            }
        }

        LaunchedEffect(Unit) {
            launch { queryEvent.receiveAsFlow().collect(screenModel::search) }
            launch { requestSettingsSheetEvent.receiveAsFlow().collectLatest { screenModel.showSettingsDialog() } }
        }
    }

    // For invoking search from other screen
    private val queryEvent = Channel<String>()
    suspend fun search(query: String) = queryEvent.send(query)

    // For opening settings sheet in LibraryController
    private val requestSettingsSheetEvent = Channel<Unit>()
    internal suspend fun requestOpenSettingsSheet() = requestSettingsSheetEvent.send(Unit)
}
