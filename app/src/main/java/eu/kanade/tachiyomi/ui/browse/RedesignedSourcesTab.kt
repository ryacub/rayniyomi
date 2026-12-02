package eu.kanade.tachiyomi.ui.browse

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.FilterList
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import dev.zacsweers.metrox.viewmodel.metroViewModel
import eu.kanade.presentation.browse.BrowseGlobalSearchCard
import eu.kanade.presentation.browse.BrowseSourcesContent
import eu.kanade.presentation.browse.anime.AnimeSourceOptionsDialog
import eu.kanade.presentation.browse.manga.MangaSourceOptionsDialog
import eu.kanade.presentation.components.AppBar
import eu.kanade.presentation.components.TabContent
import eu.kanade.tachiyomi.di.appGraph
import eu.kanade.tachiyomi.ui.browse.anime.source.AnimeSourcesScreenModel
import eu.kanade.tachiyomi.ui.browse.anime.source.browse.BrowseAnimeSourceScreen
import eu.kanade.tachiyomi.ui.browse.anime.source.globalsearch.GlobalAnimeSearchScreen
import eu.kanade.tachiyomi.ui.browse.manga.source.MangaSourcesScreenModel
import eu.kanade.tachiyomi.ui.browse.manga.source.browse.BrowseMangaSourceScreen
import eu.kanade.tachiyomi.ui.browse.manga.source.globalsearch.GlobalMangaSearchScreen
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.launch
import tachiyomi.i18n.MR
import tachiyomi.i18n.aniyomi.AYMR
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.util.collectAsStateWithLifecycle
import eu.kanade.tachiyomi.ui.browse.anime.source.browse.BrowseAnimeSourceScreenModel.Listing as AnimeListing
import eu.kanade.tachiyomi.ui.browse.manga.source.browse.BrowseMangaSourceScreenModel.Listing as MangaListing
import tachiyomi.core.common.i18n.stringResource as contextStringResource

private const val ANIME_ERROR = 1
private const val MANGA_ERROR = 2
private const val CLOUDSTREAM_PACKAGE = "xyz.rayniyomi.cloudstream"

@Composable
internal fun redesignedSourcesTab(
    media: BrowseMedia,
    query: String,
    active: Boolean,
    novels: TabContent,
    reselectTargetResolver: BrowseReselectTargetResolver,
): TabContent {
    val navigator = LocalNavigator.currentOrThrow
    val graph = appGraph
    val context = LocalContext.current
    val animeModel = metroViewModel<AnimeSourcesScreenModel>()
    val mangaModel = metroViewModel<MangaSourcesScreenModel>()
    val animeState by animeModel.state.collectAsStateWithLifecycle()
    val mangaState by mangaModel.state.collectAsStateWithLifecycle()
    val animeTime by remember { graph.sourcePreferences.lastUsedAnimeSourceTime() }.collectAsStateWithLifecycle()
    val mangaTime by remember { graph.sourcePreferences.lastUsedMangaSourceTime() }.collectAsStateWithLifecycle()
    val anime = remember(animeState) { animeState.browseSources() }
    val manga = remember(mangaState) { mangaState.browseSources() }
    val scope = rememberCoroutineScope()
    var shownErrors by rememberSaveable { mutableStateOf(0) }

    val globalSearch: () -> Unit = {
        val target = when (media) {
            BrowseMedia.ANIME -> BrowseSearchTarget.ANIME
            BrowseMedia.MANGA -> BrowseSearchTarget.MANGA
            else -> reselectTargetResolver.resolvedTarget()
        }
        when (target) {
            BrowseSearchTarget.MANGA -> navigator.push(GlobalMangaSearchScreen(query))
            else -> navigator.push(GlobalAnimeSearchScreen(query))
        }
    }

    if (media == BrowseMedia.NOVELS) {
        return TabContent(
            titleRes = novels.titleRes,
            content = { padding, snackbar ->
                Column {
                    if (query.isNotEmpty()) {
                        BrowseGlobalSearchCard(
                            query,
                            globalSearch,
                            Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                        )
                    }
                    novels.content(padding, snackbar)
                }
            },
        )
    }

    val list = remember(media, anime, manga) {
        when (media) {
            BrowseMedia.ANIME -> anime.list
            BrowseMedia.MANGA -> manga.list
            else -> mergeBrowseLists(anime.list, manga.list, sourceNameOrder)
        }
    }
    val lastUsed = when (media) {
        BrowseMedia.ANIME -> anime.lastUsed
        BrowseMedia.MANGA -> manga.lastUsed
        else -> latestBrowseSource(anime.lastUsed, animeTime, manga.lastUsed, mangaTime)
    }
    val filter = stringResource(MR.strings.action_filter)
    val undo = stringResource(MR.strings.action_undo)
    val internalError = stringResource(MR.strings.internal_error)

    fun setPin(source: BrowseSourceRow, pinned: Boolean) {
        when (source) {
            is BrowseSourceRow.Anime -> animeModel.setSourcePinned(source.source, pinned)
            is BrowseSourceRow.Manga -> mangaModel.setSourcePinned(source.source, pinned)
        }
    }

    fun setEnabled(source: BrowseSourceRow, enabled: Boolean) {
        when (source) {
            is BrowseSourceRow.Anime -> animeModel.setSourceEnabled(source.source, enabled)
            is BrowseSourceRow.Manga -> mangaModel.setSourceEnabled(source.source, enabled)
        }
    }

    fun showUndo(host: SnackbarHostState, message: String, onUndo: () -> Unit) {
        scope.launch {
            host.currentSnackbarData?.dismiss()
            if (host.showSnackbar(message, undo, duration = SnackbarDuration.Short) == SnackbarResult.ActionPerformed) {
                onUndo()
            }
        }
    }

    return TabContent(
        titleRes = MR.strings.label_sources,
        actions = persistentListOf(
            AppBar.Action(
                title = filter,
                icon = Icons.Outlined.FilterList,
                onClick = { navigator.push(RedesignedSourcesFilterScreen(media)) },
            ),
        ),
        content = { padding, snackbar ->
            var dialogKey by rememberSaveable { mutableStateOf<String?>(null) }
            val dialogSource = list.rows.firstOrNull { it.key == dialogKey }
            val unpinned = stringResource(AYMR.strings.browse_source_unpinned, dialogSource?.name.orEmpty())
            val disabled = stringResource(AYMR.strings.browse_source_disabled, dialogSource?.name.orEmpty())
            val errors = (if (anime.list.hasError && media != BrowseMedia.MANGA) ANIME_ERROR else 0) or
                (if (manga.list.hasError && media != BrowseMedia.ANIME) MANGA_ERROR else 0)

            LaunchedEffect(active, list.isLoading, errors) {
                if (active && !list.isLoading && errors and shownErrors.inv() != 0) {
                    shownErrors = shownErrors or errors
                    scope.launch { snackbar.showSnackbar(internalError) }
                }
            }
            BrowseSourcesContent(
                media = media,
                load = list,
                lastUsed = lastUsed,
                query = query,
                contentPadding = padding,
                dataSaverEnabled = mangaState.dataSaverEnabled,
                isCloudStream = { source ->
                    val installed = when (source) {
                        is BrowseSourceRow.Anime -> graph.animeExtensionManager.getExtensionPackage(source.id)
                        is BrowseSourceRow.Manga -> graph.mangaExtensionManager.getExtensionPackage(source.id)
                    }
                    installed == CLOUDSTREAM_PACKAGE
                },
                onGlobalSearch = globalSearch,
                onOpen = { source, latest ->
                    when (source) {
                        is BrowseSourceRow.Anime -> {
                            val listing = if (latest) AnimeListing.Latest else AnimeListing.Popular
                            navigator.push(BrowseAnimeSourceScreen(source.id, listing.query))
                        }
                        is BrowseSourceRow.Manga -> {
                            val listing = if (latest) MangaListing.Latest else MangaListing.Popular
                            navigator.push(BrowseMangaSourceScreen(source.id, listing.query))
                        }
                    }
                },
                onPin = { source ->
                    setPin(source, pinned = !source.isPinned)
                    if (source.isPinned) {
                        val message = context.contextStringResource(AYMR.strings.browse_source_unpinned, source.name)
                        showUndo(snackbar, message) { setPin(source, pinned = true) }
                    }
                },
                onOptions = { dialogKey = it.key },
            )
            if (dialogSource != null) {
                val onDismiss = { dialogKey = null }
                val onPin = {
                    onDismiss()
                    setPin(dialogSource, pinned = !dialogSource.isPinned)
                    if (dialogSource.isPinned) showUndo(snackbar, unpinned) { setPin(dialogSource, pinned = true) }
                }
                val onDisable = {
                    onDismiss()
                    setEnabled(dialogSource, enabled = false)
                    showUndo(snackbar, disabled) { setEnabled(dialogSource, enabled = true) }
                }
                when (dialogSource) {
                    is BrowseSourceRow.Anime -> AnimeSourceOptionsDialog(
                        source = dialogSource.source,
                        onClickPin = onPin,
                        onClickDisable = onDisable,
                        onDismiss = onDismiss,
                    )
                    is BrowseSourceRow.Manga -> MangaSourceOptionsDialog(
                        source = dialogSource.source,
                        onClickPin = onPin,
                        onClickDisable = onDisable,
                        onClickToggleDataSaver = {
                            onDismiss()
                            mangaModel.toggleExcludeFromMangaDataSaver(dialogSource.source)
                        }.takeIf { mangaState.dataSaverEnabled },
                        onDismiss = onDismiss,
                    )
                }
            }
        },
    )
}
