package eu.kanade.tachiyomi.ui.browse.manga.source.browse

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Favorite
import androidx.compose.material.icons.outlined.FilterList
import androidx.compose.material.icons.outlined.NewReleases
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalUriHandler
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import cafe.adriel.voyager.core.lifecycle.DisposableEffectIgnoringConfiguration
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import dev.zacsweers.metrox.viewmodel.assistedMetroViewModel
import dev.zacsweers.metrox.viewmodel.metroViewModel
import eu.kanade.core.util.ifMangaSourcesLoaded
import eu.kanade.presentation.browse.BrowseChipKind
import eu.kanade.presentation.browse.BrowseSourceDesignChip
import eu.kanade.presentation.browse.SourceFilterSheet
import eu.kanade.presentation.browse.BrowseSourceIncognitoCard
import eu.kanade.presentation.browse.BrowseSourceScaffold
import eu.kanade.presentation.browse.RemoveEntryDialog
import eu.kanade.presentation.browse.manga.BrowseSourceContent
import eu.kanade.presentation.browse.manga.MissingSourceScreen
import eu.kanade.presentation.browse.manga.components.BrowseMangaSourceToolbar
import eu.kanade.presentation.category.components.ChangeCategoryDialog
import eu.kanade.presentation.entries.components.DuplicateEntryDialog
import eu.kanade.presentation.util.AssistContentScreen
import eu.kanade.presentation.util.Screen
import eu.kanade.presentation.util.sourceHelpUrl
import eu.kanade.tachiyomi.data.migration.MigrationMedia
import eu.kanade.tachiyomi.di.appGraph
import eu.kanade.tachiyomi.source.online.HttpSource
import eu.kanade.tachiyomi.ui.browse.common.migration.MigrationCaller
import eu.kanade.tachiyomi.ui.browse.common.migration.applyMigrationSuccess
import eu.kanade.tachiyomi.ui.browse.common.migration.migrationSuccessStep
import eu.kanade.tachiyomi.ui.browse.manga.extension.details.MangaSourcePreferencesScreen
import eu.kanade.tachiyomi.ui.browse.manga.migration.search.MigrateMangaDialog
import eu.kanade.tachiyomi.ui.browse.manga.migration.search.MigrateMangaDialogScreenModel
import eu.kanade.tachiyomi.ui.browse.manga.source.browse.BrowseMangaSourceScreenModel.Listing
import eu.kanade.tachiyomi.ui.category.CategoriesTab
import eu.kanade.tachiyomi.ui.entries.manga.MangaScreen
import eu.kanade.tachiyomi.ui.recovery.RecoveryMedia
import eu.kanade.tachiyomi.ui.recovery.RecoveryScreen
import eu.kanade.tachiyomi.ui.webview.WebViewScreen
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.receiveAsFlow
import mihon.presentation.core.util.collectAsLazyPagingItems
import tachiyomi.core.common.util.lang.launchIO
import tachiyomi.domain.source.manga.model.StubMangaSource
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.components.material.padding
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.screens.LoadingScreen
import tachiyomi.source.local.entries.manga.LocalMangaSource

data class BrowseMangaSourceScreen(
    val sourceId: Long,
    private val listingQuery: String?,
) : Screen(), AssistContentScreen {

    private var assistUrl: String? = null

    override fun onProvideAssistUrl() = assistUrl

    @Composable
    override fun Content() {
        if (!ifMangaSourcesLoaded()) {
            LoadingScreen()
            return
        }

        val screenModel =
            assistedMetroViewModel<BrowseMangaSourceScreenModel, BrowseMangaSourceScreenModel.Factory> {
                create(sourceId = sourceId, listingQuery = listingQuery)
            }
        val state by screenModel.state.collectAsStateWithLifecycle()
        val newUiPreference = remember { appGraph.uiPreferences.newUi().changes() }
        val newUi by newUiPreference.collectAsStateWithLifecycle(initialValue = null)
        if (newUi == null) return
        DisposableEffectIgnoringConfiguration(screenModel) {
            screenModel.onBrowseScreenEntered()
            onDispose(screenModel::onBrowseScreenExited)
        }
        val hasLibraryEntries by screenModel.hasLibraryEntries.collectAsStateWithLifecycle()
        val isIncognito by remember(screenModel) { appGraph.getMangaIncognitoState.subscribe(sourceId) }
            .collectAsStateWithLifecycle(initialValue = false)

        val navigator = LocalNavigator.currentOrThrow
        val navigateUp: () -> Unit = {
            when {
                !state.isUserQuery && state.toolbarQuery != null -> screenModel.setToolbarQuery(
                    null,
                )
                else -> navigator.pop()
            }
        }

        if (screenModel.source is StubMangaSource) {
            MissingSourceScreen(
                source = screenModel.source,
                navigateUp = navigateUp,
                newUi = newUi == true,
            )
            return
        }

        val scope = rememberCoroutineScope()
        val haptic = LocalHapticFeedback.current
        val uriHandler = LocalUriHandler.current
        val snackbarHostState = remember { SnackbarHostState() }
        val undoSnackbarHostState = remember { SnackbarHostState() }

        val onHelpClick = { uriHandler.openUri(LocalMangaSource.HELP_URL) }
        val onWebViewClick = f@{
            val source = screenModel.source as? HttpSource ?: return@f
            navigator.push(
                WebViewScreen(
                    url = source.getHomeUrl(),
                    initialTitle = source.name,
                    sourceId = source.id,
                ),
            )
        }

        LaunchedEffect(screenModel.source) {
            assistUrl = (screenModel.source as? HttpSource)?.getHomeUrl()
        }

        val filtersUnavailableMessage = stringResource(MR.strings.source_filters_unavailable)
        LaunchedEffect(state.filtersFailed) {
            if (state.filtersFailed) {
                snackbarHostState.showSnackbar(filtersUnavailableMessage)
                screenModel.onFiltersFailureShown()
            }
        }
        val undoActionLabel = stringResource(MR.strings.action_undo)
        val undoMessage = state.undoAction?.let { action ->
            when (action) {
                is BrowseMangaSourceScreenModel.UndoAction.Added -> stringResource(
                    MR.strings.source_browse_added_to_library,
                    action.title,
                )
                is BrowseMangaSourceScreenModel.UndoAction.Removed -> stringResource(
                    MR.strings.source_browse_removed_from_library,
                    action.title,
                )
            }
        }
        LaunchedEffect(state.undoAction) {
            val action = state.undoAction ?: return@LaunchedEffect
            val message = checkNotNull(undoMessage)
            when (undoSnackbarHostState.showSnackbar(message, undoActionLabel, duration = SnackbarDuration.Long)) {
                SnackbarResult.ActionPerformed -> screenModel.undoMangaLibraryChange(action.token)
                SnackbarResult.Dismissed -> screenModel.dismissMangaUndo(action.token)
            }
        }

        var topBarHeight by remember { mutableIntStateOf(0) }
        BrowseSourceScaffold(
            newUi = newUi == true,
            bottomBar = {
                if (newUi == true && isIncognito) {
                    BrowseSourceIncognitoCard(
                        onDisable = {
                            appGraph.basePreferences.incognitoMode().set(false)
                            appGraph.mangaExtensionManager.getExtensionPackage(sourceId)?.let { packageName ->
                                appGraph.sourcePreferences.incognitoMangaExtensions().set(
                                    appGraph.sourcePreferences.incognitoMangaExtensions().get() - packageName,
                                )
                            }
                            navigator.popUntilRoot()
                        },
                    )
                }
            },
            topBar = {
                Column(
                    modifier = Modifier
                        .background(MaterialTheme.colorScheme.surface)
                        .onSizeChanged { topBarHeight = it.height },
                ) {
                    BrowseMangaSourceToolbar(
                        searchQuery = state.toolbarQuery,
                        onSearchQueryChange = screenModel::setToolbarQuery,
                        source = screenModel.source,
                        displayMode = screenModel.displayMode,
                        onDisplayModeChange = { screenModel.displayMode = it },
                        navigateUp = navigateUp,
                        onWebViewClick = onWebViewClick,
                        onHelpClick = onHelpClick,
                        onSettingsClick = { navigator.push(MangaSourcePreferencesScreen(sourceId)) },
                        onSearch = screenModel::search,
                        newUi = newUi == true,
                    )

                    val showFilterAction = if (newUi == true) state.filterSheet != null else state.filters.isNotEmpty()
                    Row(
                        modifier = Modifier
                            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal))
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = MaterialTheme.padding.small),
                        horizontalArrangement = Arrangement.spacedBy(MaterialTheme.padding.small),
                    ) {
                        if (newUi == true) {
                            BrowseSourceDesignChip(
                                label = stringResource(MR.strings.popular),
                                selected = state.listing == Listing.Popular,
                                onClick = {
                                    screenModel.resetFilters()
                                    screenModel.setListing(Listing.Popular)
                                },
                                leadingIcon = Icons.Outlined.Favorite,
                            )
                        } else {
                            FilterChip(
                                selected = state.listing == Listing.Popular,
                                onClick = {
                                    screenModel.resetFilters()
                                    screenModel.setListing(Listing.Popular)
                                },
                                leadingIcon = { Icon(Icons.Outlined.Favorite, contentDescription = null) },
                                label = { Text(stringResource(MR.strings.popular)) },
                            )
                        }
                        if (screenModel.source.supportsLatest) {
                            if (newUi == true) {
                                BrowseSourceDesignChip(
                                    label = stringResource(MR.strings.latest),
                                    selected = state.listing == Listing.Latest,
                                    onClick = {
                                        screenModel.resetFilters()
                                        screenModel.setListing(Listing.Latest)
                                    },
                                    leadingIcon = Icons.Outlined.NewReleases,
                                )
                            } else {
                                FilterChip(
                                    selected = state.listing == Listing.Latest,
                                    onClick = {
                                        screenModel.resetFilters()
                                        screenModel.setListing(Listing.Latest)
                                    },
                                    leadingIcon = { Icon(Icons.Outlined.NewReleases, contentDescription = null) },
                                    label = { Text(stringResource(MR.strings.latest)) },
                                )
                            }
                        }
                        if (showFilterAction) {
                            if (newUi == true) {
                                BrowseSourceDesignChip(
                                    label = stringResource(MR.strings.action_filter),
                                    selected = state.listing is Listing.Search,
                                    onClick = screenModel::openSourceFilterSheet,
                                    leadingIcon = Icons.Outlined.FilterList,
                                    kind = BrowseChipKind.TOGGLE,
                                )
                            } else {
                                FilterChip(
                                    selected = state.listing is Listing.Search,
                                    onClick = screenModel::openFilterSheet,
                                    leadingIcon = { Icon(Icons.Outlined.FilterList, contentDescription = null) },
                                    label = { Text(stringResource(MR.strings.action_filter)) },
                                )
                            }
                        }
                    }

                    HorizontalDivider()
                }
            },
            snackbarHost = {
                if (newUi == true && undoSnackbarHostState.currentSnackbarData != null) {
                    SnackbarHost(hostState = undoSnackbarHostState)
                } else {
                    SnackbarHost(hostState = snackbarHostState)
                }
            },
        ) { paddingValues ->
            BrowseSourceContent(
                source = screenModel.source,
                mangaList = screenModel.mangaPagerFlowFlow.collectAsLazyPagingItems(),
                columns = screenModel.getColumnsPreference(LocalConfiguration.current.orientation),
                entries = screenModel.getColumnsPreferenceForCurrentOrientation(LocalConfiguration.current.orientation),
                topBarHeight = topBarHeight,
                displayMode = screenModel.displayMode,
                snackbarHostState = snackbarHostState,
                contentPadding = paddingValues,
                onWebViewClick = onWebViewClick,
                onHelpClick = { uriHandler.openUri(sourceHelpUrl(it)) },
                onLocalSourceHelpClick = onHelpClick,
                newUi = newUi == true,
                onMigrateClick = {
                    navigator.push(RecoveryScreen(RecoveryMedia.MANGA, sourceId, screenModel.source.name))
                }.takeIf { hasLibraryEntries },
                onMangaClick = { navigator.push((MangaScreen(it.id, true))) },
                onMangaLongClick = { manga ->
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    scope.launchIO {
                        val duplicateManga = screenModel.getDuplicateLibraryManga(manga)
                        when {
                            manga.favorite -> screenModel.setDialog(
                                BrowseMangaSourceScreenModel.Dialog.RemoveManga(manga),
                            )
                            duplicateManga != null -> screenModel.setDialog(
                                BrowseMangaSourceScreenModel.Dialog.AddDuplicateManga(
                                    manga,
                                    duplicateManga,
                                ),
                            )
                            else -> screenModel.addFavorite(manga)
                        }
                    }
                },
            )
        }

        val onDismissRequest = { screenModel.setDialog(null) }
        when (val dialog = state.dialog) {
            is BrowseMangaSourceScreenModel.Dialog.Filter -> {
                if (newUi == true) {
                    state.filterSheet?.let { draft ->
                        SourceFilterSheet(
                            draft = draft,
                            onEdit = screenModel::editSheetFilter,
                            onReset = screenModel::resetSheetFilters,
                            onFilter = screenModel::applySheetFilters,
                            onDismissRequest = onDismissRequest,
                        )
                    }
                } else {
                    SourceFilterMangaDialog(
                        onDismissRequest = onDismissRequest,
                        filters = state.filters,
                        onReset = screenModel::resetFilters,
                        onFilter = { screenModel.search(filters = state.filters) },
                        onUpdate = screenModel::setFilters,
                    )
                }
            }
            is BrowseMangaSourceScreenModel.Dialog.AddDuplicateManga -> {
                DuplicateEntryDialog(
                    onDismissRequest = onDismissRequest,
                    onConfirm = { screenModel.addFavorite(dialog.manga) },
                    onOpenEntry = { navigator.push(MangaScreen(dialog.duplicate.id)) },
                    onMigrate = {
                        screenModel.setDialog(
                            BrowseMangaSourceScreenModel.Dialog.Migrate(dialog.manga, dialog.duplicate),
                        )
                    },
                    isManga = true,
                    newUi = newUi == true,
                )
            }

            is BrowseMangaSourceScreenModel.Dialog.Migrate -> {
                MigrateMangaDialog(
                    oldManga = dialog.oldManga,
                    newManga = dialog.newManga,
                    screenModel = metroViewModel<MigrateMangaDialogScreenModel>(),
                    onDismissRequest = onDismissRequest,
                    onClickTitle = { navigator.push(MangaScreen(dialog.oldManga.id)) },
                    onPopScreen = {
                        applyMigrationSuccess(
                            migrationSuccessStep(
                                MigrationCaller.BrowseSourceDuplicate,
                                MigrationMedia.Manga,
                                dialog.newManga.id,
                            ),
                            navigator,
                            scope,
                            onDismissRequest,
                        )
                    },
                )
            }
            is BrowseMangaSourceScreenModel.Dialog.RemoveManga -> {
                RemoveEntryDialog(
                    onDismissRequest = onDismissRequest,
                    onConfirm = {
                        screenModel.removeMangaFromLibrary(dialog.manga)
                    },
                    entryToRemove = dialog.manga.title,
                )
            }
            is BrowseMangaSourceScreenModel.Dialog.ChangeMangaCategory -> {
                ChangeCategoryDialog(
                    initialSelection = dialog.initialSelection,
                    onDismissRequest = onDismissRequest,
                    onEditCategories = {
                        navigator.push(CategoriesTab)
                        CategoriesTab.showMangaCategory()
                    },
                    onConfirm = { include, _ ->
                        screenModel.addMangaToLibrary(dialog.manga, include)
                    },
                    editLabel = if (newUi == true) MR.strings.action_edit_categories else MR.strings.action_edit,
                )
            }
            else -> {}
        }

        LaunchedEffect(Unit) {
            queryEvent.receiveAsFlow()
                .collectLatest {
                    when (it) {
                        is SearchType.Genre -> screenModel.searchGenre(it.txt)
                        is SearchType.Text -> screenModel.search(it.txt)
                    }
                }
        }
    }

    suspend fun search(query: String) = queryEvent.send(SearchType.Text(query))
    suspend fun searchGenre(name: String) = queryEvent.send(SearchType.Genre(name))

    companion object {
        private val queryEvent = Channel<SearchType>()
    }

    sealed class SearchType(val txt: String) {
        class Text(txt: String) : SearchType(txt)
        class Genre(txt: String) : SearchType(txt)
    }
}
