package eu.kanade.tachiyomi.ui.browse.anime.source.browse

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
import eu.kanade.core.util.ifAnimeSourcesLoaded
import eu.kanade.presentation.browse.BrowseChipKind
import eu.kanade.presentation.browse.BrowseSourceDesignChip
import eu.kanade.presentation.browse.BrowseSourceIncognitoCard
import eu.kanade.presentation.browse.BrowseSourceScaffold
import eu.kanade.presentation.browse.RemoveEntryDialog
import eu.kanade.presentation.browse.SourceFilterSheet
import eu.kanade.presentation.browse.anime.BrowseAnimeSourceContent
import eu.kanade.presentation.browse.anime.MissingSourceScreen
import eu.kanade.presentation.browse.anime.components.BrowseAnimeSourceToolbar
import eu.kanade.presentation.category.components.ChangeCategoryDialog
import eu.kanade.presentation.entries.components.DuplicateEntryDialog
import eu.kanade.presentation.util.AssistContentScreen
import eu.kanade.presentation.util.Screen
import eu.kanade.presentation.util.sourceHelpUrl
import eu.kanade.tachiyomi.animesource.online.AnimeHttpSource
import eu.kanade.tachiyomi.data.migration.MigrationMedia
import eu.kanade.tachiyomi.di.appGraph
import eu.kanade.tachiyomi.ui.browse.anime.extension.details.AnimeSourcePreferencesScreen
import eu.kanade.tachiyomi.ui.browse.anime.migration.anime.season.MigrateSeasonSelectScreen
import eu.kanade.tachiyomi.ui.browse.anime.migration.search.MigrateAnimeDialog
import eu.kanade.tachiyomi.ui.browse.anime.migration.search.MigrateAnimeDialogScreenModel
import eu.kanade.tachiyomi.ui.browse.anime.source.browse.BrowseAnimeSourceScreenModel.Listing
import eu.kanade.tachiyomi.ui.browse.common.migration.MigrationCaller
import eu.kanade.tachiyomi.ui.browse.common.migration.applyMigrationSuccess
import eu.kanade.tachiyomi.ui.browse.common.migration.migrationSuccessStep
import eu.kanade.tachiyomi.ui.category.CategoriesTab
import eu.kanade.tachiyomi.ui.entries.anime.AnimeScreen
import eu.kanade.tachiyomi.ui.recovery.RecoveryMedia
import eu.kanade.tachiyomi.ui.recovery.RecoveryScreen
import eu.kanade.tachiyomi.ui.webview.WebViewScreen
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.receiveAsFlow
import mihon.presentation.core.util.collectAsLazyPagingItems
import tachiyomi.core.common.util.lang.launchIO
import tachiyomi.data.source.anime.AnimeSourceGateway
import tachiyomi.domain.source.anime.model.StubAnimeSource
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.components.material.padding
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.screens.LoadingScreen
import tachiyomi.source.local.entries.anime.LocalAnimeSource

data class BrowseAnimeSourceScreen(
    val sourceId: Long,
    private val listingQuery: String?,
) : Screen(), AssistContentScreen {

    private var assistUrl: String? = null

    override fun onProvideAssistUrl() = assistUrl

    @Composable
    override fun Content() {
        if (!ifAnimeSourcesLoaded()) {
            LoadingScreen()
            return
        }

        val screenModel =
            assistedMetroViewModel<BrowseAnimeSourceScreenModel, BrowseAnimeSourceScreenModel.Factory> {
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
        val isIncognito by remember(screenModel) { appGraph.getAnimeIncognitoState.subscribe(sourceId) }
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

        if (screenModel.source is StubAnimeSource) {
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

        val onHelpClick = { uriHandler.openUri(LocalAnimeSource.HELP_URL) }
        val onWebViewClick = f@{
            val source = screenModel.source as? AnimeHttpSource ?: return@f
            navigator.push(
                WebViewScreen(
                    url = AnimeSourceGateway.homeUrl(source),
                    initialTitle = source.name,
                    sourceId = source.id,
                ),
            )
        }

        LaunchedEffect(screenModel.source) {
            assistUrl = (screenModel.source as? AnimeHttpSource)?.let(AnimeSourceGateway::homeUrl)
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
                is BrowseAnimeSourceScreenModel.UndoAction.Added -> stringResource(
                    MR.strings.source_browse_added_to_library,
                    action.title,
                )
                is BrowseAnimeSourceScreenModel.UndoAction.Removed -> stringResource(
                    MR.strings.source_browse_removed_from_library,
                    action.title,
                )
            }
        }
        LaunchedEffect(state.undoAction) {
            val action = state.undoAction ?: return@LaunchedEffect
            val message = checkNotNull(undoMessage)
            when (undoSnackbarHostState.showSnackbar(message, undoActionLabel, duration = SnackbarDuration.Long)) {
                SnackbarResult.ActionPerformed -> screenModel.undoAnimeLibraryChange(action.token)
                SnackbarResult.Dismissed -> screenModel.dismissAnimeUndo(action.token)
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
                            appGraph.animeExtensionManager.getExtensionPackage(sourceId)?.let { packageName ->
                                appGraph.sourcePreferences.incognitoAnimeExtensions().set(
                                    appGraph.sourcePreferences.incognitoAnimeExtensions().get() - packageName,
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
                    BrowseAnimeSourceToolbar(
                        searchQuery = state.toolbarQuery,
                        onSearchQueryChange = screenModel::setToolbarQuery,
                        source = screenModel.source,
                        displayMode = screenModel.displayMode,
                        onDisplayModeChange = { screenModel.displayMode = it },
                        navigateUp = navigateUp,
                        onWebViewClick = onWebViewClick,
                        onHelpClick = onHelpClick,
                        onSettingsClick = { navigator.push(AnimeSourcePreferencesScreen(sourceId)) },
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
            BrowseAnimeSourceContent(
                source = screenModel.source,
                animeList = screenModel.animePagerFlowFlow.collectAsLazyPagingItems(),
                columns = screenModel.getColumnsPreference(LocalConfiguration.current.orientation),
                entries = screenModel.getColumnsPreferenceForCurrentOrientation(LocalConfiguration.current.orientation),
                topBarHeight = topBarHeight,
                displayMode = screenModel.displayMode,
                snackbarHostState = snackbarHostState,
                contentPadding = paddingValues,
                onWebViewClick = onWebViewClick,
                onHelpClick = { uriHandler.openUri(sourceHelpUrl(it)) },
                onLocalAnimeSourceHelpClick = onHelpClick,
                newUi = newUi == true,
                onMigrateClick = {
                    navigator.push(RecoveryScreen(RecoveryMedia.ANIME, sourceId, screenModel.source.name))
                }.takeIf { hasLibraryEntries },
                onAnimeClick = { navigator.push((AnimeScreen(it.id, true))) },
                onAnimeLongClick = { anime ->
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    scope.launchIO {
                        val duplicateAnime = screenModel.getDuplicateAnimelibAnime(anime)
                        when {
                            anime.favorite -> screenModel.setDialog(
                                BrowseAnimeSourceScreenModel.Dialog.RemoveAnime(anime),
                            )
                            duplicateAnime != null -> screenModel.setDialog(
                                BrowseAnimeSourceScreenModel.Dialog.AddDuplicateAnime(
                                    anime,
                                    duplicateAnime,
                                ),
                            )
                            else -> screenModel.addFavorite(anime)
                        }
                    }
                },
            )
        }

        val onDismissRequest = { screenModel.setDialog(null) }
        when (val dialog = state.dialog) {
            is BrowseAnimeSourceScreenModel.Dialog.Filter -> {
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
                    SourceFilterAnimeDialog(
                        onDismissRequest = onDismissRequest,
                        filters = state.filters,
                        onReset = screenModel::resetFilters,
                        onFilter = { screenModel.search(filters = state.filters) },
                        onUpdate = screenModel::setFilters,
                    )
                }
            }
            is BrowseAnimeSourceScreenModel.Dialog.AddDuplicateAnime -> {
                DuplicateEntryDialog(
                    onDismissRequest = onDismissRequest,
                    onConfirm = { screenModel.addFavorite(dialog.anime) },
                    onOpenEntry = { navigator.push(AnimeScreen(dialog.duplicate.id)) },
                    onMigrate = {
                        screenModel.setDialog(
                            BrowseAnimeSourceScreenModel.Dialog.Migrate(dialog.anime, dialog.duplicate),
                        )
                    },
                    isManga = false,
                    newUi = newUi == true,
                )
            }

            is BrowseAnimeSourceScreenModel.Dialog.Migrate -> {
                MigrateAnimeDialog(
                    oldAnime = dialog.oldAnime,
                    newAnime = dialog.newAnime,
                    screenModel = metroViewModel<MigrateAnimeDialogScreenModel>(),
                    onDismissRequest = onDismissRequest,
                    onClickTitle = { navigator.push(AnimeScreen(dialog.oldAnime.id)) },
                    onClickSeasons = { navigator.push(MigrateSeasonSelectScreen(dialog.oldAnime, dialog.newAnime)) },
                    onPopScreen = {
                        applyMigrationSuccess(
                            migrationSuccessStep(
                                MigrationCaller.BrowseSourceDuplicate,
                                MigrationMedia.Anime,
                                dialog.newAnime.id,
                            ),
                            navigator,
                            scope,
                            onDismissRequest,
                        )
                    },
                )
            }
            is BrowseAnimeSourceScreenModel.Dialog.RemoveAnime -> {
                RemoveEntryDialog(
                    onDismissRequest = onDismissRequest,
                    onConfirm = {
                        screenModel.removeAnimeFromLibrary(dialog.anime)
                    },
                    entryToRemove = dialog.anime.title,
                )
            }
            is BrowseAnimeSourceScreenModel.Dialog.ChangeAnimeCategory -> {
                ChangeCategoryDialog(
                    initialSelection = dialog.initialSelection,
                    onDismissRequest = onDismissRequest,
                    onEditCategories = { navigator.push(CategoriesTab) },
                    onConfirm = { include, _ ->
                        screenModel.addAnimeToLibrary(dialog.anime, include)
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
