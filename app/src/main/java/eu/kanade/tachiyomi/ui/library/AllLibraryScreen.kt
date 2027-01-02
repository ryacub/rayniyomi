package eu.kanade.tachiyomi.ui.library

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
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
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.work.WorkManager
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import dev.zacsweers.metrox.viewmodel.metroViewModel
import eu.kanade.presentation.category.components.ChangeCategoryDialog
import eu.kanade.presentation.entries.components.LibraryBottomActionMenu
import eu.kanade.presentation.library.DeleteLibraryEntryDialog
import eu.kanade.presentation.library.all.AllEmptyState
import eu.kanade.presentation.library.all.AllLibraryContent
import eu.kanade.presentation.library.all.AllLibrarySettingsDialog
import eu.kanade.presentation.library.all.AllUpdateStatus
import eu.kanade.presentation.library.all.EMPTY_LIBRARY_FACE
import eu.kanade.presentation.library.all.EmptyLibraryTopPadding
import eu.kanade.presentation.library.components.LibrarySearchHelpDialog
import eu.kanade.presentation.library.components.LibrarySheetInfo
import eu.kanade.presentation.library.components.LibraryToolbar
import eu.kanade.presentation.library.components.LibraryToolbarProgress
import eu.kanade.presentation.library.components.LibraryToolbarTitle
import eu.kanade.presentation.library.components.LibraryUpdateSummarySheet
import eu.kanade.presentation.library.components.shownCount
import eu.kanade.presentation.more.onboarding.GETTING_STARTED_URL
import eu.kanade.presentation.more.settings.screen.SettingsLibraryScreen
import eu.kanade.presentation.util.LibraryCoverKey
import eu.kanade.presentation.util.LocalLibraryCoverTransition
import eu.kanade.tachiyomi.data.library.LibraryUpdateMedia
import eu.kanade.tachiyomi.data.library.anime.AnimeLibraryUpdateJob
import eu.kanade.tachiyomi.data.library.launchLibraryUpdateCancellation
import eu.kanade.tachiyomi.data.library.manga.MangaLibraryUpdateJob
import eu.kanade.tachiyomi.data.library.mergeUpdateSummaries
import eu.kanade.tachiyomi.data.library.toLibraryUpdateProgressOrNull
import eu.kanade.tachiyomi.di.appGraph
import eu.kanade.tachiyomi.ui.browse.globalsearch.GlobalSearchMedia
import eu.kanade.tachiyomi.ui.browse.globalsearch.globalSearchScreen
import eu.kanade.tachiyomi.ui.category.CategoriesTab
import eu.kanade.tachiyomi.ui.entries.anime.AnimeScreen
import eu.kanade.tachiyomi.ui.entries.manga.MangaScreen
import eu.kanade.tachiyomi.ui.home.HomeScreen
import eu.kanade.tachiyomi.ui.library.all.ALL_DEFAULT_CATEGORY_KEY
import eu.kanade.tachiyomi.ui.library.all.AllCategory
import eu.kanade.tachiyomi.ui.library.all.AllLibraryItem
import eu.kanade.tachiyomi.ui.library.all.AllLibraryScreenModel
import eu.kanade.tachiyomi.ui.library.all.AllLibrarySettingsScreenModel
import eu.kanade.tachiyomi.ui.library.all.AllSettingsPage
import eu.kanade.tachiyomi.ui.library.all.SelectionWords
import eu.kanade.tachiyomi.ui.library.all.UpdateSnackbar
import eu.kanade.tachiyomi.ui.library.all.allBottomBar
import eu.kanade.tachiyomi.ui.library.all.layoutToggleTarget
import eu.kanade.tachiyomi.ui.library.all.selectionKind
import eu.kanade.tachiyomi.ui.library.all.selectionWords
import eu.kanade.tachiyomi.ui.library.all.sumProgress
import eu.kanade.tachiyomi.ui.library.all.title
import eu.kanade.tachiyomi.ui.library.all.updateSnackbar
import eu.kanade.tachiyomi.ui.library.all.updateTargets
import eu.kanade.tachiyomi.ui.main.MainActivity
import eu.kanade.tachiyomi.ui.reader.ReaderActivity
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
import tachiyomi.domain.category.model.Category
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.components.material.Scaffold
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.screens.LoadingScreen

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun AllLibraryTabContent(
    screenModel: AllLibraryScreenModel,
    chipRow: @Composable () -> Unit,
) {
    val navigator = LocalNavigator.currentOrThrow
    val coverTransition = LocalLibraryCoverTransition.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current
    val state by screenModel.state.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val libraryTitle = stringResource(MR.strings.label_library)
    val settingsScreenModel = metroViewModel<AllLibrarySettingsScreenModel>()

    val animeProgressFlow = remember(context) {
        WorkManager.getInstance(context).getWorkInfosByTagFlow(AnimeLibraryUpdateJob.TAG)
            .map { it.toLibraryUpdateProgressOrNull() }
    }
    val mangaProgressFlow = remember(context) {
        WorkManager.getInstance(context).getWorkInfosByTagFlow(MangaLibraryUpdateJob.TAG)
            .map { it.toLibraryUpdateProgressOrNull() }
    }
    val animeProgress by animeProgressFlow.collectAsStateWithLifecycle(initialValue = null)
    val mangaProgress by mangaProgressFlow.collectAsStateWithLifecycle(initialValue = null)
    val updateProgress = sumProgress(animeProgress, mangaProgress)

    val summaryStore = remember { appGraph.libraryUpdateSummaryStore }
    val animeSummaryFlow = remember(summaryStore) { summaryStore.changes(LibraryUpdateMedia.ANIME) }
    val mangaSummaryFlow = remember(summaryStore) { summaryStore.changes(LibraryUpdateMedia.MANGA) }
    val animeSummary by animeSummaryFlow.collectAsStateWithLifecycle(
        initialValue = summaryStore.get(LibraryUpdateMedia.ANIME),
    )
    val mangaSummary by mangaSummaryFlow.collectAsStateWithLifecycle(
        initialValue = summaryStore.get(LibraryUpdateMedia.MANGA),
    )
    val updateSummary = remember(animeSummary, mangaSummary) { mergeUpdateSummaries(animeSummary, mangaSummary) }
    var showUpdateSummary by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(updateSummary?.executionId) {
        if (updateSummary == null) showUpdateSummary = false
    }

    val onRefresh: (AllCategory?) -> Boolean = { category ->
        val targets = updateTargets(category)
        fun categoryWithId(id: Long?, categories: List<Category>): Category? = categories.firstOrNull { it.id == id }
        val animeStarted = targets.anime?.let { target ->
            val animeCategory = categoryWithId(target.categoryId, state.animeCategories)
            if (target.categoryId != null && animeCategory == null) {
                false
            } else {
                AnimeLibraryUpdateJob.startNow(context, animeCategory)
            }
        }
        val mangaStarted = targets.manga?.let { target ->
            val mangaCategory = categoryWithId(target.categoryId, state.mangaCategories)
            if (target.categoryId != null && mangaCategory == null) {
                false
            } else {
                MangaLibraryUpdateJob.startNow(context, mangaCategory)
            }
        }
        val message = when (updateSnackbar(animeStarted, mangaStarted, isCategory = category != null)) {
            UpdateSnackbar.UPDATING_LIBRARY -> MR.strings.updating_library
            UpdateSnackbar.UPDATING_CATEGORY -> MR.strings.updating_category
            UpdateSnackbar.ALREADY_RUNNING -> MR.strings.update_already_running
        }
        scope.launch { snackbarHostState.showSnackbar(context.stringResource(message)) }
        animeStarted == true || mangaStarted == true
    }

    fun open(item: AllLibraryItem) {
        val isManga = item is AllLibraryItem.Manga
        val detail = if (isManga) MangaScreen(item.id) else AnimeScreen(item.id)
        if (coverTransition == null) {
            navigator.push(detail)
        } else {
            coverTransition.open(navigator, detail, LibraryCoverKey(isManga, item.id))
        }
    }

    fun resume(item: AllLibraryItem) {
        scope.launchIO {
            when (item) {
                is AllLibraryItem.Anime -> {
                    val episode = screenModel.getNextUnseenEpisode(item.item.libraryAnime.anime)
                    if (episode != null) {
                        val extPlayer = appGraph.playerPreferences.alwaysUseExternalPlayer().get()
                        MainActivity.startPlayerActivity(context, episode.animeId, episode.id, extPlayer)
                    }
                }
                is AllLibraryItem.Manga -> {
                    val chapter = screenModel.getNextUnreadChapter(item.item.libraryManga.manga)
                    if (chapter != null) {
                        context.startActivity(ReaderActivity.newIntent(context, chapter.mangaId, chapter.id))
                    } else {
                        snackbarHostState.showSnackbar(context.stringResource(MR.strings.no_next_chapter))
                    }
                }
            }
        }
    }

    val updateStatus: @Composable () -> Unit = {
        AllUpdateStatus(
            progress = updateProgress?.let { LibraryToolbarProgress(it.activeTitles, it.completed, it.total) },
            summary = updateSummary,
            onClickCancelUpdate = {
                scope.launchLibraryUpdateCancellation {
                    AnimeLibraryUpdateJob.stop(context)
                    MangaLibraryUpdateJob.stop(context)
                }
            },
            onClickSummaryInfo = { showUpdateSummary = true },
            onClickCloseSummary = {
                animeSummary?.let { summaryStore.close(LibraryUpdateMedia.ANIME, it.executionId) }
                mangaSummary?.let { summaryStore.close(LibraryUpdateMedia.MANGA, it.executionId) }
            },
        )
    }

    val topBarScrollBehavior = if (state.searchQuery == null && !state.selectionMode) {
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
            LibraryToolbar(
                hasActiveFilters = state.hasActiveFilters,
                selectedCount = state.selection.size,
                title = LibraryToolbarTitle(libraryTitle),
                onClickUnselectAll = screenModel::clearSelection,
                onClickSelectAll = { screenModel.selectAll(screenModel.activeCategoryIndex) },
                onClickInvertSelection = { screenModel.invertSelection(screenModel.activeCategoryIndex) },
                onClickFilter = screenModel::showSettingsDialog,
                onClickDisplayOptions = { screenModel.showSettingsDialog(AllSettingsPage.DISPLAY) },
                showFilterAction = false,
                onClickSearchHelp = screenModel::showSearchHelp,
                onClickRefresh = { onRefresh(state.categories.getOrNull(screenModel.activeCategoryIndex)) },
                onClickGlobalUpdate = { onRefresh(null) },
                onClickOpenRandomEntry = {
                    scope.launch {
                        val random = screenModel.getRandomEntryForCurrentCategory()
                        if (random != null) {
                            navigator.push(
                                if (random is AllLibraryItem.Manga) MangaScreen(random.id) else AnimeScreen(random.id),
                            )
                        } else {
                            snackbarHostState.showSnackbar(
                                context.stringResource(MR.strings.information_no_entries_found),
                            )
                        }
                    }
                },
                searchQuery = state.searchQuery,
                onSearchQueryChange = screenModel::search,
                scrollBehavior = scrollBehavior,
            )
        },
        bottomBar = {
            val kind = selectionKind(state.selection)
            val words = selectionWords(kind)
            val bar = allBottomBar(kind, state.selectionContainsLocal)
            LibraryBottomActionMenu(
                visible = state.selectionMode,
                onChangeCategoryClicked = screenModel::openChangeCategoryDialog.takeIf { bar.showSetCategories },
                onMarkAsViewedClicked = { screenModel.markViewedSelection(true) },
                onMarkAsUnviewedClicked = { screenModel.markViewedSelection(false) },
                onDownloadClicked = screenModel::runDownloadActionSelection.takeIf { bar.showDownload },
                onDeleteClicked = screenModel::openDeleteDialog,
                isManga = words == SelectionWords.MANGA,
                mixed = words == SelectionWords.MIXED,
                shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
            )
        },
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
    ) { scaffoldPadding ->
        when {
            state.isLoading -> LoadingScreen(Modifier.padding(scaffoldPadding))
            state.searchQuery.isNullOrEmpty() && !state.hasActiveFilters && state.isLibraryEmpty -> {
                val handler = LocalUriHandler.current
                val layoutDirection = LocalLayoutDirection.current
                Column(modifier = Modifier.padding(top = scaffoldPadding.calculateTopPadding())) {
                    if (!state.selectionMode) chipRow()
                    updateStatus()
                    AllEmptyState(
                        face = EMPTY_LIBRARY_FACE,
                        message = stringResource(MR.strings.information_empty_library),
                        topPadding = EmptyLibraryTopPadding,
                        modifier = Modifier.padding(
                            PaddingValues(
                                start = scaffoldPadding.calculateStartPadding(layoutDirection),
                                end = scaffoldPadding.calculateEndPadding(layoutDirection),
                                bottom = scaffoldPadding.calculateBottomPadding(),
                            ),
                        ).verticalScroll(rememberScrollState()),
                        onClickGuide = { handler.openUri(GETTING_STARTED_URL) },
                    )
                }
            }
            else -> AllLibraryContent(
                state = state,
                contentPadding = scaffoldPadding,
                chipRow = chipRow.takeIf { !state.selectionMode },
                updateStatus = updateStatus,
                currentPage = { screenModel.activeCategoryIndex },
                onChangeCurrentPage = { screenModel.activeCategoryIndex = it },
                columnsFor = { isLandscape ->
                    if (isLandscape) screenModel.landscapeColumns.value else screenModel.portraitColumns.value
                },
                onClickItem = ::open,
                onToggleSelection = screenModel::toggleSelection,
                onToggleRangeSelection = {
                    screenModel.toggleRangeSelection(it)
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                },
                onClickContinueEntry = ::resume,
                onClickCoverContinue = ::resume,
                onOpenHistory = { scope.launch { HomeScreen.openTab(HomeScreen.Tab.History) } },
                onRefresh = onRefresh,
                onGlobalSearchClicked = {
                    navigator.push(
                        globalSearchScreen(GlobalSearchMedia.ALL, state.searchQuery.orEmpty(), newUi = true),
                    )
                },
                onClickSort = { screenModel.showSettingsDialog(AllSettingsPage.SORT) },
                onClickFilter = { screenModel.showSettingsDialog(AllSettingsPage.FILTER) },
                onClickLayout = { screenModel.setDisplayMode(layoutToggleTarget(state.displayMode)) },
            )
        }
    }

    val visibleSummary = updateSummary.takeIf { showUpdateSummary }
    if (visibleSummary != null) {
        LibraryUpdateSummarySheet(
            summary = visibleSummary,
            onDismissRequest = { showUpdateSummary = false },
            onOpenEntry = { entry ->
                showUpdateSummary = false
                navigator.push(
                    if (entry.media == LibraryUpdateMedia.MANGA) MangaScreen(entry.id) else AnimeScreen(entry.id),
                )
            },
            onOpenSettings = {
                showUpdateSummary = false
                navigator.push(SettingsLibraryScreen)
            },
            onRecoverFailed = { entries ->
                showUpdateSummary = false
                val media = if (entries.firstOrNull()?.media == LibraryUpdateMedia.MANGA) {
                    RecoveryMedia.MANGA
                } else {
                    RecoveryMedia.ANIME
                }
                navigator.push(RecoveryScreen(media, originalIds = entries.map { it.id }))
            },
        )
    }

    val onDismissRequest = screenModel::closeDialog
    when (val dialog = state.dialog) {
        is AllLibraryScreenModel.Dialog.SettingsSheet -> AllLibrarySettingsDialog(
            page = dialog.page,
            onDismissRequest = onDismissRequest,
            screenModel = settingsScreenModel,
            sheetInfo = state.allSheetInfo(screenModel.activeCategoryIndex),
        )
        AllLibraryScreenModel.Dialog.SearchHelp -> LibrarySearchHelpDialog(
            onDismissRequest = onDismissRequest,
            onConfirm = onDismissRequest,
        )
        is AllLibraryScreenModel.Dialog.ChangeCategory -> ChangeCategoryDialog(
            initialSelection = dialog.initialSelection,
            onDismissRequest = onDismissRequest,
            onEditCategories = {
                screenModel.clearSelection()
                navigator.push(CategoriesTab)
            },
            onConfirm = { include, exclude ->
                screenModel.setCategories(dialog.target, include, exclude)
            },
        )
        is AllLibraryScreenModel.Dialog.Delete -> {
            val words = selectionWords(selectionKind(state.selection))
            DeleteLibraryEntryDialog(
                containsLocalEntry = dialog.containsLocalEntry,
                onDismissRequest = onDismissRequest,
                onConfirm = screenModel::removeSelection,
                isManga = words == SelectionWords.MANGA,
                mixed = words == SelectionWords.MIXED,
            )
        }
        null -> Unit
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

    LaunchedEffect(Unit) {
        AllLibrarySettingsRequests.events.receiveAsFlow().collectLatest { screenModel.showSettingsDialog() }
    }

    LaunchedEffect(state.isLoading) {
        if (!state.isLoading) {
            (context as? MainActivity)?.ready = true
        }
    }
}

internal object AllLibrarySettingsRequests {
    val events = Channel<Unit>()

    suspend fun request() = events.send(Unit)
}

internal fun AllLibraryScreenModel.State.allSheetInfo(page: Int): LibrarySheetInfo {
    val category = categories.getOrNull(page)
    val items = itemsForPage(page)
    val total = if (category?.key == ALL_DEFAULT_CATEGORY_KEY) {
        (unfilteredAnimeCategoryCounts[Category.UNCATEGORIZED_ID] ?: 0) +
            (unfilteredMangaCategoryCounts[Category.UNCATEGORIZED_ID] ?: 0)
    } else if (category != null) {
        (category.animeCategoryId?.let { unfilteredAnimeCategoryCounts[it] } ?: 0) +
            (category.mangaCategoryId?.let { unfilteredMangaCategoryCounts[it] } ?: 0)
    } else {
        0
    }
    return LibrarySheetInfo(
        count = shownCount(items.size, total),
        firstTitle = items.firstOrNull()?.title,
        covers = category?.key?.let(unfilteredCoversByCategory::get) ?: persistentListOf(),
        searchActive = !searchQuery.isNullOrEmpty(),
    )
}
