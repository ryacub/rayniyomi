package eu.kanade.tachiyomi.ui.browse.anime.migration.anime.season

import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.paging.compose.LazyPagingItems
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import dev.zacsweers.metrox.viewmodel.assistedMetroViewModel
import dev.zacsweers.metrox.viewmodel.metroViewModel
import eu.kanade.core.util.ifAnimeSourcesLoaded
import eu.kanade.presentation.browse.anime.BrowseAnimeSourceContent
import eu.kanade.presentation.components.AppBar
import eu.kanade.presentation.util.Screen
import eu.kanade.presentation.util.sourceHelpUrl
import eu.kanade.tachiyomi.animesource.AnimeSource
import eu.kanade.tachiyomi.animesource.online.AnimeHttpSource
import eu.kanade.tachiyomi.data.migration.MigrationMedia
import eu.kanade.tachiyomi.di.appGraph
import eu.kanade.tachiyomi.ui.browse.anime.migration.search.MigrateAnimeDialog
import eu.kanade.tachiyomi.ui.browse.anime.migration.search.MigrateAnimeDialogScreenModel
import eu.kanade.tachiyomi.ui.browse.common.migration.MigrationCaller
import eu.kanade.tachiyomi.ui.browse.common.migration.applyMigrationSuccess
import eu.kanade.tachiyomi.ui.browse.common.migration.migrationSuccessStep
import eu.kanade.tachiyomi.ui.entries.anime.AnimeScreen
import eu.kanade.tachiyomi.ui.webview.WebViewScreen
import kotlinx.coroutines.flow.StateFlow
import mihon.presentation.core.util.collectAsLazyPagingItems
import tachiyomi.data.source.anime.AnimeSourceGateway
import tachiyomi.domain.entries.anime.model.Anime
import tachiyomi.domain.library.model.LibraryDisplayMode
import tachiyomi.presentation.core.components.material.Scaffold
import tachiyomi.presentation.core.screens.LoadingScreen
import tachiyomi.source.local.entries.anime.LocalAnimeSource

data class MigrateSeasonSelectScreen(
    private val oldAnime: Anime,
    private val anime: Anime,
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
            assistedMetroViewModel<MigrateSeasonSelectScreenModel, MigrateSeasonSelectScreenModel.Factory> {
                create(anime)
            }
        val state by screenModel.state.collectAsStateWithLifecycle()

        val snackbarHostState = remember { SnackbarHostState() }
        val newUiPreference = remember { appGraph.uiPreferences.newUi().changes() }
        val newUi by newUiPreference.collectAsStateWithLifecycle(initialValue = null)
        if (newUi == null) return

        val openMigrateDialog: (Anime) -> Unit = {
            screenModel.setDialog(MigrateSeasonSelectScreenModel.Dialog.Migrate(newAnime = it, oldAnime = oldAnime))
        }
        MigrateSeasonSelectContent(
            title = anime.title,
            source = screenModel.source,
            animeList = screenModel.seasonPagerFlowFlow.collectAsLazyPagingItems(),
            columns = screenModel.getColumnsPreference(LocalConfiguration.current.orientation),
            displayMode = screenModel.displayMode,
            snackbarHostState = snackbarHostState,
            onNavigateUp = navigator::pop,
            onWebViewClick = {
                val source = screenModel.source as? AnimeHttpSource ?: return@MigrateSeasonSelectContent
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

        val onDismissRequest = { screenModel.setDialog(null) }
        when (val dialog = state.dialog) {
            is MigrateSeasonSelectScreenModel.Dialog.Migrate -> {
                MigrateAnimeDialog(
                    oldAnime = dialog.oldAnime,
                    newAnime = dialog.newAnime,
                    screenModel = metroViewModel<MigrateAnimeDialogScreenModel>(),
                    onDismissRequest = onDismissRequest,
                    onClickTitle = { navigator.push(AnimeScreen(dialog.newAnime.id)) },
                    onClickSeasons = { navigator.push(MigrateSeasonSelectScreen(oldAnime, dialog.newAnime)) },
                    onPopScreen = {
                        applyMigrationSuccess(
                            migrationSuccessStep(
                                MigrationCaller.SeasonSelect,
                                MigrationMedia.Anime,
                                dialog.oldAnime.id,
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

@Composable
internal fun MigrateSeasonSelectContent(
    title: String,
    source: AnimeSource?,
    animeList: LazyPagingItems<StateFlow<Anime>>,
    columns: GridCells,
    displayMode: LibraryDisplayMode,
    snackbarHostState: SnackbarHostState,
    onNavigateUp: () -> Unit,
    onWebViewClick: () -> Unit,
    onHelpClick: (Throwable) -> Unit,
    onLocalAnimeSourceHelpClick: () -> Unit,
    onAnimeClick: (Anime) -> Unit,
    onAnimeLongClick: (Anime) -> Unit,
    newUi: Boolean = false,
) {
    Scaffold(
        topBar = { scrollBehavior ->
            if (newUi) {
                AppBar(
                    titleContent = {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Normal,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    },
                    backgroundColor = MaterialTheme.colorScheme.background,
                    navigateUp = onNavigateUp,
                    scrollBehavior = scrollBehavior,
                )
            } else {
                AppBar(
                    title = title,
                    navigateUp = onNavigateUp,
                    scrollBehavior = scrollBehavior,
                )
            }
        },
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
    ) { paddingValues ->
        BrowseAnimeSourceContent(
            source = source,
            animeList = animeList,
            columns = columns,
            displayMode = displayMode,
            snackbarHostState = snackbarHostState,
            contentPadding = paddingValues,
            onWebViewClick = onWebViewClick,
            onHelpClick = onHelpClick,
            onLocalAnimeSourceHelpClick = onLocalAnimeSourceHelpClick,
            onAnimeClick = onAnimeClick,
            onAnimeLongClick = onAnimeLongClick,
            newUi = newUi,
        )
    }
}
