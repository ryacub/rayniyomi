package eu.kanade.tachiyomi.ui.library

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.HelpOutline
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalUriHandler
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import eu.kanade.presentation.library.all.AllLibraryContent
import eu.kanade.presentation.library.components.LibrarySearchHelpDialog
import eu.kanade.presentation.library.components.LibraryToolbar
import eu.kanade.presentation.library.components.LibraryToolbarTitle
import eu.kanade.presentation.more.onboarding.GETTING_STARTED_URL
import eu.kanade.presentation.util.LibraryCoverKey
import eu.kanade.presentation.util.LocalLibraryCoverTransition
import eu.kanade.tachiyomi.data.library.anime.AnimeLibraryUpdateJob
import eu.kanade.tachiyomi.data.library.manga.MangaLibraryUpdateJob
import eu.kanade.tachiyomi.di.appGraph
import eu.kanade.tachiyomi.ui.browse.globalsearch.GlobalSearchMedia
import eu.kanade.tachiyomi.ui.browse.globalsearch.globalSearchScreen
import eu.kanade.tachiyomi.ui.entries.anime.AnimeScreen
import eu.kanade.tachiyomi.ui.entries.manga.MangaScreen
import eu.kanade.tachiyomi.ui.home.HomeScreen
import eu.kanade.tachiyomi.ui.library.all.AllCategory
import eu.kanade.tachiyomi.ui.library.all.AllLibraryItem
import eu.kanade.tachiyomi.ui.library.all.AllLibraryScreenModel
import eu.kanade.tachiyomi.ui.library.all.UpdateSnackbar
import eu.kanade.tachiyomi.ui.library.all.layoutToggleTarget
import eu.kanade.tachiyomi.ui.library.all.updateSnackbar
import eu.kanade.tachiyomi.ui.library.all.updateTargets
import eu.kanade.tachiyomi.ui.main.MainActivity
import eu.kanade.tachiyomi.ui.reader.ReaderActivity
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.launch
import tachiyomi.core.common.i18n.stringResource
import tachiyomi.core.common.util.lang.launchIO
import tachiyomi.domain.category.model.Category
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.components.material.Scaffold
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.screens.EmptyScreen
import tachiyomi.presentation.core.screens.EmptyScreenAction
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

    val onRefresh: (AllCategory?) -> Boolean = { category ->
        val targets = updateTargets(category)
        fun category(id: Long?, categories: List<Category>): Category? = categories.firstOrNull { it.id == id }
        val animeStarted = targets.anime?.let { target ->
            val animeCategory = category(target.categoryId, state.animeCategories)
            if (target.categoryId != null && animeCategory == null) {
                false
            } else {
                AnimeLibraryUpdateJob.startNow(context, animeCategory)
            }
        }
        val mangaStarted = targets.manga?.let { target ->
            val mangaCategory = category(target.categoryId, state.mangaCategories)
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

    Scaffold(
        topBar = { scrollBehavior ->
            LibraryToolbar(
                hasActiveFilters = state.hasActiveFilters,
                selectedCount = state.selection.size,
                title = LibraryToolbarTitle(libraryTitle),
                onClickUnselectAll = screenModel::clearSelection,
                onClickSelectAll = { screenModel.selectAll(screenModel.activeCategoryIndex) },
                onClickInvertSelection = { screenModel.invertSelection(screenModel.activeCategoryIndex) },
                onClickFilter = screenModel::showSettingsDialog,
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
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
    ) { scaffoldPadding ->
        when {
            state.isLoading -> LoadingScreen(Modifier.padding(scaffoldPadding))
            state.searchQuery.isNullOrEmpty() && !state.hasActiveFilters && state.isLibraryEmpty -> {
                val handler = LocalUriHandler.current
                val layoutDirection = LocalLayoutDirection.current
                Column(modifier = Modifier.padding(top = scaffoldPadding.calculateTopPadding())) {
                    if (!state.selectionMode) chipRow()
                    EmptyScreen(
                        stringRes = MR.strings.information_empty_library,
                        modifier = Modifier.padding(
                            PaddingValues(
                                start = scaffoldPadding.calculateStartPadding(layoutDirection),
                                end = scaffoldPadding.calculateEndPadding(layoutDirection),
                                bottom = scaffoldPadding.calculateBottomPadding(),
                            ),
                        ),
                        actions = persistentListOf(
                            EmptyScreenAction(
                                stringRes = MR.strings.getting_started_guide,
                                icon = Icons.AutoMirrored.Outlined.HelpOutline,
                                onClick = { handler.openUri(GETTING_STARTED_URL) },
                            ),
                        ),
                    )
                }
            }
            else -> AllLibraryContent(
                state = state,
                contentPadding = scaffoldPadding,
                chipRow = chipRow.takeIf { !state.selectionMode },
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
                onClickSort = {},
                onClickLayout = { screenModel.setDisplayMode(layoutToggleTarget(state.displayMode)) },
            )
        }
    }

    when (state.dialog) {
        AllLibraryScreenModel.Dialog.SearchHelp -> LibrarySearchHelpDialog(
            onDismissRequest = screenModel::closeDialog,
            onConfirm = screenModel::closeDialog,
        )
        else -> Unit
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
}
