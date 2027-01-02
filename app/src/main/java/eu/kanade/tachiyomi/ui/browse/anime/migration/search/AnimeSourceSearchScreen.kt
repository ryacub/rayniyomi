package eu.kanade.tachiyomi.ui.browse.anime.migration.search

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.FilterList
import androidx.compose.material3.Icon
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalUriHandler
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import dev.zacsweers.metrox.viewmodel.assistedMetroViewModel
import dev.zacsweers.metrox.viewmodel.metroViewModel
import eu.kanade.core.util.ifAnimeSourcesLoaded
import eu.kanade.presentation.browse.BrowseSourceDesignToolbar
import eu.kanade.presentation.browse.SourceFilterSheet
import eu.kanade.presentation.browse.anime.BrowseAnimeSourceContent
import eu.kanade.presentation.components.SearchToolbar
import eu.kanade.presentation.util.Screen
import eu.kanade.presentation.util.sourceHelpUrl
import eu.kanade.tachiyomi.animesource.online.AnimeHttpSource
import eu.kanade.tachiyomi.data.migration.MigrationMedia
import eu.kanade.tachiyomi.di.appGraph
import eu.kanade.tachiyomi.ui.browse.anime.migration.anime.season.MigrateSeasonSelectScreen
import eu.kanade.tachiyomi.ui.browse.anime.source.browse.BrowseAnimeSourceScreenModel
import eu.kanade.tachiyomi.ui.browse.anime.source.browse.SourceFilterAnimeDialog
import eu.kanade.tachiyomi.ui.browse.common.migration.MigrationCaller
import eu.kanade.tachiyomi.ui.browse.common.migration.applyMigrationSuccess
import eu.kanade.tachiyomi.ui.browse.common.migration.migrationSuccessStep
import eu.kanade.tachiyomi.ui.entries.anime.AnimeScreen
import eu.kanade.tachiyomi.ui.webview.WebViewScreen
import mihon.presentation.core.util.collectAsLazyPagingItems
import tachiyomi.data.source.anime.AnimeSourceGateway
import tachiyomi.domain.entries.anime.model.Anime
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.components.material.ExtendedFloatingActionButton
import tachiyomi.presentation.core.components.material.Scaffold
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.screens.LoadingScreen
import tachiyomi.source.local.entries.anime.LocalAnimeSource

data class AnimeSourceSearchScreen(
    private val oldAnime: Anime,
    private val sourceId: Long,
    private val query: String?,
) : Screen() {

    @Composable
    override fun Content() {
        if (!ifAnimeSourcesLoaded()) {
            LoadingScreen()
            return
        }

        val uriHandler = LocalUriHandler.current
        val navigator = LocalNavigator.currentOrThrow
        val scope = rememberCoroutineScope()

        val screenModel =
            assistedMetroViewModel<BrowseAnimeSourceScreenModel, BrowseAnimeSourceScreenModel.Factory> {
                create(sourceId = sourceId, listingQuery = query)
            }
        val state by screenModel.state.collectAsStateWithLifecycle()

        val snackbarHostState = remember { SnackbarHostState() }
        val newUiPreference = remember { appGraph.uiPreferences.newUi().changes() }
        val newUi by newUiPreference.collectAsStateWithLifecycle(initialValue = null)
        if (newUi == null) return

        val filtersUnavailableMessage = stringResource(MR.strings.source_filters_unavailable)
        LaunchedEffect(state.filtersFailed, newUi) {
            if (state.filtersFailed && newUi == true) {
                snackbarHostState.showSnackbar(filtersUnavailableMessage)
                screenModel.onFiltersFailureShown()
            }
        }
        val showFilterAction = if (newUi == true) state.filterSheet != null else state.filters.isNotEmpty()

        Scaffold(
            topBar = { scrollBehavior ->
                if (newUi == true) {
                    BrowseSourceDesignToolbar(
                        title = screenModel.source.name,
                        searchQuery = state.toolbarQuery ?: "",
                        onSearchQueryChange = screenModel::setToolbarQuery,
                        navigateUp = navigator::pop,
                        onSearch = screenModel::search,
                        scrollBehavior = scrollBehavior,
                        actions = {},
                    )
                } else {
                    SearchToolbar(
                        searchQuery = state.toolbarQuery ?: "",
                        onChangeSearchQuery = screenModel::setToolbarQuery,
                        onClickCloseSearch = navigator::pop,
                        onSearch = screenModel::search,
                        scrollBehavior = scrollBehavior,
                    )
                }
            },
            floatingActionButton = {
                AnimatedVisibility(visible = showFilterAction) {
                    ExtendedFloatingActionButton(
                        text = { Text(text = stringResource(MR.strings.action_filter)) },
                        icon = { Icon(Icons.Outlined.FilterList, contentDescription = "") },
                        onClick = if (newUi ==
                            true
                        ) {
                            screenModel::openSourceFilterSheet
                        } else {
                            screenModel::openFilterSheet
                        },
                    )
                }
            },
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        ) { paddingValues ->
            val openMigrateDialog: (Anime) -> Unit = {
                screenModel.setDialog(BrowseAnimeSourceScreenModel.Dialog.Migrate(newAnime = it, oldAnime = oldAnime))
            }
            BrowseAnimeSourceContent(
                source = screenModel.source,
                animeList = screenModel.animePagerFlowFlow.collectAsLazyPagingItems(),
                columns = screenModel.getColumnsPreference(LocalConfiguration.current.orientation),
                displayMode = screenModel.displayMode,
                snackbarHostState = snackbarHostState,
                contentPadding = paddingValues,
                onWebViewClick = {
                    val source = screenModel.source as? AnimeHttpSource ?: return@BrowseAnimeSourceContent
                    navigator.push(
                        WebViewScreen(
                            url = AnimeSourceGateway.homeUrl(source),
                            initialTitle = source.name,
                            sourceId = source.id,
                        ),
                    )
                },
                onHelpClick = { uriHandler.openUri(sourceHelpUrl(it)) },
                onLocalAnimeSourceHelpClick = { uriHandler.openUri(LocalAnimeSource.HELP_URL) },
                onAnimeClick = openMigrateDialog,
                onAnimeLongClick = { navigator.push(AnimeScreen(it.id, true)) },
                newUi = newUi == true,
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
            is BrowseAnimeSourceScreenModel.Dialog.Migrate -> {
                MigrateAnimeDialog(
                    oldAnime = oldAnime,
                    newAnime = dialog.newAnime,
                    screenModel = metroViewModel<MigrateAnimeDialogScreenModel>(),
                    onDismissRequest = onDismissRequest,
                    onClickTitle = { navigator.push(AnimeScreen(dialog.newAnime.id)) },
                    onClickSeasons = { navigator.push(MigrateSeasonSelectScreen(oldAnime, dialog.newAnime)) },
                    onPopScreen = {
                        applyMigrationSuccess(
                            migrationSuccessStep(
                                MigrationCaller.SourceSearch,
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
            else -> {}
        }
    }
}
