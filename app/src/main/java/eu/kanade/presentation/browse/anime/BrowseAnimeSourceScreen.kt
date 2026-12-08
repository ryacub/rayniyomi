package eu.kanade.presentation.browse.anime

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.HelpOutline
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.paging.LoadState
import androidx.paging.compose.LazyPagingItems
import eu.kanade.presentation.browse.BrowseSourceDesignError
import eu.kanade.presentation.browse.BrowseSourceMissingMessage
import eu.kanade.presentation.browse.anime.components.BrowseAnimeSourceComfortableGrid
import eu.kanade.presentation.browse.anime.components.BrowseAnimeSourceCompactGrid
import eu.kanade.presentation.browse.anime.components.BrowseAnimeSourceList
import eu.kanade.presentation.components.AppBar
import eu.kanade.presentation.util.SourceErrorAction
import eu.kanade.presentation.util.browseSourceErrorActions
import eu.kanade.presentation.util.formattedMessage
import eu.kanade.presentation.util.toEmptyScreenAction
import eu.kanade.tachiyomi.animesource.AnimeSource
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.flow.StateFlow
import tachiyomi.core.common.i18n.stringResource
import tachiyomi.domain.entries.anime.model.Anime
import tachiyomi.domain.library.model.LibraryDisplayMode
import tachiyomi.domain.source.anime.model.StubAnimeSource
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.components.material.Scaffold
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.screens.EmptyScreen
import tachiyomi.presentation.core.screens.EmptyScreenAction
import tachiyomi.presentation.core.screens.LoadingScreen
import tachiyomi.source.local.entries.anime.LocalAnimeSource

@Composable
fun BrowseAnimeSourceContent(
    source: AnimeSource?,
    animeList: LazyPagingItems<StateFlow<Anime>>,
    columns: GridCells,
    entries: Int = 0,
    topBarHeight: Int = 0,
    displayMode: LibraryDisplayMode,
    snackbarHostState: SnackbarHostState,
    contentPadding: PaddingValues,
    onWebViewClick: () -> Unit,
    onHelpClick: (Throwable) -> Unit,
    onLocalAnimeSourceHelpClick: () -> Unit,
    onAnimeClick: (Anime) -> Unit,
    onAnimeLongClick: (Anime) -> Unit,
    onMigrateClick: (() -> Unit)? = null,
    newUi: Boolean = false,
) {
    val context = LocalContext.current

    val errorState = animeList.loadState.refresh.takeIf { it is LoadState.Error }
        ?: animeList.loadState.append.takeIf { it is LoadState.Error }

    val getErrorMessage: (LoadState.Error) -> String = { state ->
        with(context) { state.error.formattedMessage }
    }

    LaunchedEffect(errorState) {
        if (animeList.itemCount > 0 && errorState != null && errorState is LoadState.Error) {
            val result = snackbarHostState.showSnackbar(
                message = getErrorMessage(errorState),
                actionLabel = context.stringResource(MR.strings.action_retry),
                withDismissAction = newUi,
                duration = SnackbarDuration.Indefinite,
            )
            when (result) {
                SnackbarResult.Dismissed -> Unit
                SnackbarResult.ActionPerformed -> animeList.retry()
            }
        }
    }

    if (animeList.itemCount <= 0 && errorState != null && errorState is LoadState.Error) {
        val onErrorHelpClick = { onHelpClick(errorState.error) }
        val actions = if (source is LocalAnimeSource) {
            persistentListOf(
                EmptyScreenAction(
                    stringRes = MR.strings.local_source_help_guide,
                    icon = Icons.AutoMirrored.Outlined.HelpOutline,
                    onClick = onLocalAnimeSourceHelpClick,
                ),
            )
        } else {
            browseSourceErrorActions(canMigrate = onMigrateClick != null)
                .map { action ->
                    action.toEmptyScreenAction(
                        onClick = when (action) {
                            SourceErrorAction.Retry -> animeList::refresh
                            SourceErrorAction.OpenInWebView -> onWebViewClick
                            SourceErrorAction.Help -> onErrorHelpClick
                            SourceErrorAction.Migrate -> checkNotNull(onMigrateClick)
                        },
                    )
                }
                .toImmutableList()
        }
        val message = getErrorMessage(errorState)
        val footer = stringResource(MR.strings.source_error_guidance).takeIf { source !is LocalAnimeSource }
        if (newUi) {
            BrowseSourceDesignError(message, actions, footer, modifier = Modifier.padding(contentPadding))
        } else {
            EmptyScreen(
                modifier = Modifier.padding(contentPadding),
                message = message,
                actions = actions,
                footer = footer,
            )
        }

        return
    }

    if (animeList.itemCount == 0 && animeList.loadState.refresh is LoadState.Loading) {
        LoadingScreen(
            modifier = Modifier.padding(contentPadding),
        )
        return
    }

    when (displayMode) {
        LibraryDisplayMode.ComfortableGrid, LibraryDisplayMode.CardGrid -> {
            if (newUi) {
                BrowseAnimeSourceCompactGrid(
                    animeList = animeList,
                    columns = columns,
                    displayMode = displayMode,
                    newUi = true,
                    contentPadding = contentPadding,
                    onAnimeClick = onAnimeClick,
                    onAnimeLongClick = onAnimeLongClick,
                )
            } else {
                BrowseAnimeSourceComfortableGrid(
                    animeList = animeList,
                    columns = columns,
                    contentPadding = contentPadding,
                    onAnimeClick = onAnimeClick,
                    onAnimeLongClick = onAnimeLongClick,
                )
            }
        }
        LibraryDisplayMode.List -> {
            BrowseAnimeSourceList(
                animeList = animeList,
                entries = entries,
                topBarHeight = topBarHeight,
                contentPadding = contentPadding,
                newUi = newUi,
                onAnimeClick = onAnimeClick,
                onAnimeLongClick = onAnimeLongClick,
            )
        }
        LibraryDisplayMode.CompactGrid, LibraryDisplayMode.CoverOnlyGrid -> {
            BrowseAnimeSourceCompactGrid(
                animeList = animeList,
                columns = columns,
                displayMode = displayMode,
                newUi = newUi,
                contentPadding = contentPadding,
                onAnimeClick = onAnimeClick,
                onAnimeLongClick = onAnimeLongClick,
            )
        }
    }
}

@Composable
internal fun MissingSourceScreen(
    source: StubAnimeSource,
    navigateUp: () -> Unit,
    newUi: Boolean = false,
) {
    Scaffold(
        topBar = { scrollBehavior ->
            AppBar(
                title = source.name,
                navigateUp = navigateUp,
                scrollBehavior = scrollBehavior,
            )
        },
    ) { paddingValues ->
        val message = stringResource(MR.strings.source_not_installed, source.toString())
        if (newUi) {
            BrowseSourceMissingMessage(message, modifier = Modifier.padding(paddingValues))
        } else {
            EmptyScreen(message = message, modifier = Modifier.padding(paddingValues))
        }
    }
}
