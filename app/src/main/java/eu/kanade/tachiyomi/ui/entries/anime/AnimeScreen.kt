package eu.kanade.tachiyomi.ui.entries.anime

import android.content.Context
import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.core.net.toUri
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.Navigator
import cafe.adriel.voyager.navigator.currentOrThrow
import dev.zacsweers.metrox.viewmodel.assistedMetroViewModel
import dev.zacsweers.metrox.viewmodel.metroViewModel
import eu.kanade.core.util.ifAnimeSourcesLoaded
import eu.kanade.domain.entries.anime.model.hasCustomBackground
import eu.kanade.domain.entries.anime.model.hasCustomCover
import eu.kanade.domain.entries.anime.model.toSAnime
import eu.kanade.presentation.category.components.ChangeCategoryDialog
import eu.kanade.presentation.components.NavigatorAdaptiveSheet
import eu.kanade.presentation.entries.EditCoverAction
import eu.kanade.presentation.entries.anime.AnimeScreen
import eu.kanade.presentation.entries.anime.EpisodeOptionsDialogScreen
import eu.kanade.presentation.entries.anime.EpisodeSettingsDialog
import eu.kanade.presentation.entries.anime.SeasonSettingsDialog
import eu.kanade.presentation.entries.anime.components.AnimeImagesDialog
import eu.kanade.presentation.entries.components.DeleteItemsDialog
import eu.kanade.presentation.entries.components.DuplicateEntryDialog
import eu.kanade.presentation.entries.components.EntrySheetCoverTheme
import eu.kanade.presentation.entries.components.SetIntervalDialog
import eu.kanade.presentation.entries.components.episodeSortIsDefault
import eu.kanade.presentation.entries.components.seasonSortIsDefault
import eu.kanade.presentation.more.settings.screen.player.PlayerSettingsGesturesScreen.SkipIntroLengthDialog
import eu.kanade.presentation.theme.cover.coverThemeCacheKey
import eu.kanade.presentation.util.AssistContentScreen
import eu.kanade.presentation.util.Screen
import eu.kanade.presentation.util.formatEpisodeNumber
import eu.kanade.presentation.util.isTabletUi
import eu.kanade.tachiyomi.animesource.AnimeSource
import eu.kanade.tachiyomi.animesource.model.FetchType
import eu.kanade.tachiyomi.animesource.online.AnimeHttpSource
import eu.kanade.tachiyomi.data.migration.MigrationMedia
import eu.kanade.tachiyomi.di.appGraph
import eu.kanade.tachiyomi.ui.browse.anime.migration.anime.season.MigrateSeasonSelectScreen
import eu.kanade.tachiyomi.ui.browse.anime.migration.search.MigrateAnimeDialog
import eu.kanade.tachiyomi.ui.browse.anime.migration.search.MigrateAnimeDialogScreenModel
import eu.kanade.tachiyomi.ui.browse.anime.migration.search.MigrateAnimeSearchScreen
import eu.kanade.tachiyomi.ui.browse.anime.source.browse.BrowseAnimeSourceScreen
import eu.kanade.tachiyomi.ui.browse.common.migration.MigrationCaller
import eu.kanade.tachiyomi.ui.browse.common.migration.applyMigrationSuccess
import eu.kanade.tachiyomi.ui.browse.common.migration.migrationSuccessStep
import eu.kanade.tachiyomi.ui.browse.globalsearch.GlobalSearchMedia
import eu.kanade.tachiyomi.ui.browse.globalsearch.globalSearchScreen
import eu.kanade.tachiyomi.ui.category.CategoriesTab
import eu.kanade.tachiyomi.ui.entries.track.EntryType
import eu.kanade.tachiyomi.ui.entries.track.TrackInfoDialogHomeScreen
import eu.kanade.tachiyomi.ui.home.HomeScreen
import eu.kanade.tachiyomi.ui.library.all.AllSettingsPage
import eu.kanade.tachiyomi.ui.library.anime.AnimeLibraryTab
import eu.kanade.tachiyomi.ui.main.MainActivity
import eu.kanade.tachiyomi.ui.recovery.RecoveryMedia
import eu.kanade.tachiyomi.ui.recovery.RecoveryScreen
import eu.kanade.tachiyomi.ui.setting.SettingsScreen
import eu.kanade.tachiyomi.ui.setting.pushSettings
import eu.kanade.tachiyomi.ui.webview.WebViewScreen
import eu.kanade.tachiyomi.util.system.copyToClipboard
import eu.kanade.tachiyomi.util.system.toShareIntent
import eu.kanade.tachiyomi.util.system.toast
import kotlinx.coroutines.launch
import logcat.LogPriority
import tachiyomi.core.common.i18n.stringResource
import tachiyomi.core.common.util.lang.launchIO
import tachiyomi.core.common.util.lang.withIOContext
import tachiyomi.core.common.util.system.logcat
import tachiyomi.data.source.anime.AnimeSourceGateway
import tachiyomi.domain.entries.anime.model.Anime
import tachiyomi.domain.items.episode.model.Episode
import tachiyomi.i18n.MR
import tachiyomi.i18n.aniyomi.AYMR
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.screens.LoadingScreen

class AnimeScreen(
    private val animeId: Long,
    val fromSource: Boolean = false,
) : Screen(), AssistContentScreen {

    private var assistUrl: String? = null

    override fun onProvideAssistUrl() = assistUrl

    @Composable
    override fun Content() {
        if (!ifAnimeSourcesLoaded()) {
            LoadingScreen()
            return
        }

        val navigator = LocalNavigator.currentOrThrow
        val context = LocalContext.current
        val scope = rememberCoroutineScope()
        val lifecycleOwner = LocalLifecycleOwner.current
        val screenModel =
            assistedMetroViewModel<AnimeScreenModel, AnimeScreenModel.Factory> {
                create(context, lifecycleOwner.lifecycle, animeId, fromSource)
            }
        val state by screenModel.state.collectAsStateWithLifecycle()

        if (state is AnimeScreenModel.State.Loading) {
            LoadingScreen()
            return
        }

        val successState = state as AnimeScreenModel.State.Success
        val relatedAnime by screenModel.relatedAnime.collectAsStateWithLifecycle()
        val isAnimeHttpSource = remember { successState.source is AnimeHttpSource }

        LaunchedEffect(successState.anime, screenModel.source) {
            if (isAnimeHttpSource) {
                try {
                    withIOContext {
                        assistUrl = getAnimeUrl(screenModel.anime, screenModel.source)
                    }
                } catch (e: Exception) {
                    logcat(LogPriority.ERROR, e) { "Failed to get anime URL" }
                }
            }
        }

        LaunchedEffect(screenModel) {
            screenModel.recoveryRequests.collect { sourceId ->
                navigator.push(RecoveryScreen(RecoveryMedia.ANIME, sourceId, screenModel.source?.name))
            }
        }

        AnimeScreen(
            state = successState,
            relatedAnime = relatedAnime,
            onRelatedClick = { navigator.push(AnimeScreen(it.id, fromSource = !it.favorite)) },
            onRelatedLongClick = {
                navigator.push(
                    globalSearchScreen(GlobalSearchMedia.ANIME, it.title, newUi = appGraph.uiPreferences.newUi().get()),
                )
            },
            snackbarHostState = screenModel.snackbarHostState,
            nextUpdate = successState.anime.expectedNextUpdate,
            isTabletUi = isTabletUi(),
            episodeSwipeStartAction = screenModel.episodeSwipeStartAction,
            episodeSwipeEndAction = screenModel.episodeSwipeEndAction,
            showNextEpisodeAirTime = screenModel.showNextEpisodeAirTime,
            alwaysUseExternalPlayer = screenModel.alwaysUseExternalPlayer,
            navigateUp = navigator::pop,
            onEpisodeClicked = { episode, alt ->
                scope.launchIO {
                    val extPlayer = screenModel.alwaysUseExternalPlayer != alt
                    openEpisode(context, episode, extPlayer)
                }
            },
            onDownloadEpisode = screenModel::runEpisodeDownloadActions.takeIf {
                isAnimeHttpSource && successState.anime.fetchType == FetchType.Episodes
            },
            onAddToLibraryClicked = { screenModel.toggleFavorite() },
            onWebViewClicked = {
                openAnimeInWebView(
                    navigator,
                    screenModel.anime,
                    screenModel.source,
                )
            }.takeIf { isAnimeHttpSource },
            onWebViewLongClicked = {
                copyAnimeUrl(
                    context,
                    screenModel.anime,
                    screenModel.source,
                )
            }.takeIf { isAnimeHttpSource },
            onTrackingClicked = {
                if (!successState.hasLoggedInTrackers) {
                    navigator.pushSettings(SettingsScreen(SettingsScreen.Destination.Tracking))
                } else {
                    screenModel.showTrackDialog()
                }
            }.takeIf { successState.anime.fetchType == FetchType.Episodes },
            onTagSearch = { scope.launch { performGenreSearch(navigator, it, screenModel.source!!) } },
            onFilterButtonClicked = { screenModel.showSettingsDialog() },
            onSortButtonClicked = { screenModel.showSettingsDialog(AllSettingsPage.SORT) },
            onDisplayOptionsClicked = { screenModel.showSettingsDialog(AllSettingsPage.DISPLAY) },
            onRefresh = screenModel::fetchAllFromSource,
            onContinueWatching = {
                scope.launchIO {
                    val extPlayer = screenModel.alwaysUseExternalPlayer
                    continueWatching(context, screenModel.getNextUnseenEpisode(), extPlayer)
                }
            },
            onSearch = { query, global -> scope.launch { performSearch(navigator, query, global) } },
            onCoverClicked = screenModel::showImagesDialog,
            onShareClicked = {
                shareAnime(
                    context,
                    screenModel.anime,
                    screenModel.source,
                )
            }.takeIf { isAnimeHttpSource },
            onDownloadActionClicked = screenModel::runDownloadAction.takeIf {
                isAnimeHttpSource && successState.anime.fetchType == FetchType.Episodes
            },
            onEditCategoryClicked = screenModel::showChangeCategoryDialog.takeIf { successState.anime.favorite },
            onEditFetchIntervalClicked = screenModel::showSetAnimeFetchIntervalDialog.takeIf {
                successState.anime.favorite
            },
            onMigrateClicked = {
                navigator.push(MigrateAnimeSearchScreen(successState.anime.id))
            }.takeIf { successState.anime.favorite },
            changeAnimeSkipIntro = screenModel::showAnimeSkipIntroDialog
                .takeIf { successState.anime.favorite && successState.anime.fetchType == FetchType.Episodes },
            onMultiBookmarkClicked = screenModel::bookmarkEpisodes,
            onMultiFillermarkClicked = screenModel::fillermarkEpisodes,
            onMultiMarkAsSeenClicked = screenModel::markEpisodesSeen,
            onMarkPreviousAsSeenClicked = screenModel::markPreviousEpisodeSeen,
            onMultiDeleteClicked = screenModel::showDeleteEpisodeDialog,
            onEpisodeSwipe = screenModel::episodeSwipe,
            onEpisodeSelected = screenModel::toggleSelection,
            onAllEpisodeSelected = screenModel::toggleAllSelection,
            onInvertSelection = screenModel::invertSelection,
            onSeasonClicked = {
                navigator.push(AnimeScreen(it.id))
            },
            onContinueWatchingClicked = {
                scope.launchIO {
                    val episode = screenModel.getNextUnseenEpisode(it.anime)
                    episode?.let { ep ->
                        openEpisode(context, ep, screenModel.alwaysUseExternalPlayer)
                    }
                }
            },
        )

        val onDismissRequest = {
            screenModel.dismissDialog()
            if (screenModel.autoOpenTrack && screenModel.isFromChangeCategory) {
                screenModel.isFromChangeCategory = false
                screenModel.showTrackDialog()
            }
        }
        when (val dialog = successState.dialog) {
            null -> {}
            is AnimeScreenModel.Dialog.ChangeCategory -> {
                ChangeCategoryDialog(
                    initialSelection = dialog.initialSelection,
                    onDismissRequest = onDismissRequest,
                    onEditCategories = { navigator.push(CategoriesTab) },
                    onConfirm = { include, _ ->
                        screenModel.moveAnimeToCategoriesAndAddToLibrary(dialog.anime, include)
                    },
                )
            }
            is AnimeScreenModel.Dialog.DeleteEpisodes -> {
                DeleteItemsDialog(
                    onDismissRequest = onDismissRequest,
                    onConfirm = {
                        screenModel.toggleAllSelection(false)
                        screenModel.deleteEpisodes(dialog.episodes)
                    },
                    isManga = false,
                )
            }

            is AnimeScreenModel.Dialog.DuplicateAnime -> {
                DuplicateEntryDialog(
                    onDismissRequest = onDismissRequest,
                    onConfirm = { screenModel.toggleFavorite(onRemoved = {}, checkDuplicate = false) },
                    onOpenEntry = { navigator.push(AnimeScreen(dialog.duplicate.id)) },
                    onMigrate = {
                        screenModel.showMigrateDialog(dialog.duplicate)
                    },
                    isManga = false,
                )
            }

            is AnimeScreenModel.Dialog.Migrate -> {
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
                                MigrationCaller.EntryDuplicate,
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
            is AnimeScreenModel.Dialog.EpisodeSettingsSheet -> {
                val newUi = appGraph.uiPreferences.newUi().get()
                val libraryPreferences = remember { appGraph.libraryPreferences }
                EntrySheetCoverTheme(
                    coverData = successState.anime,
                    cacheKey = coverThemeCacheKey(successState.anime),
                ) {
                    EpisodeSettingsDialog(
                        onDismissRequest = onDismissRequest,
                        anime = successState.anime,
                        onDownloadFilterChanged = screenModel::setDownloadedFilter,
                        onUnseenFilterChanged = screenModel::setUnseenFilter,
                        onBookmarkedFilterChanged = screenModel::setBookmarkedFilter,
                        onFillermarkedFilterChanged = screenModel::setFillermarkedFilter,
                        onSortModeChanged = screenModel::setSorting,
                        onDisplayModeChanged = screenModel::setDisplayMode,
                        onShowPreviewsEnabled = screenModel::showEpisodePreviews,
                        onShowSummariesEnabled = screenModel::showEpisodeSummaries,
                        onSetAsDefault = screenModel::setCurrentSettingsAsDefault,
                        episodes = successState.episodes,
                        visibleEpisodes = successState.processedEpisodes,
                        onResetFilters = screenModel::resetEpisodeFilters,
                        episodesBeforeRange = successState.episodesBeforeRange,
                        range = successState.episodeRange,
                        onRangeChanged = screenModel::setEpisodeRange,
                        sortIsDefault = episodeSortIsDefault(successState.anime, libraryPreferences),
                        onResetSort = screenModel::resetEpisodeSort,
                        newUi = newUi,
                        page = dialog.page,
                    )
                }
            }
            is AnimeScreenModel.Dialog.SeasonSettingsSheet -> {
                val newUi = appGraph.uiPreferences.newUi().get()
                val libraryPreferences = remember { appGraph.libraryPreferences }
                EntrySheetCoverTheme(
                    coverData = successState.anime,
                    cacheKey = coverThemeCacheKey(successState.anime),
                ) {
                    SeasonSettingsDialog(
                        onDismissRequest = onDismissRequest,
                        anime = successState.anime,
                        onDownloadFilterChanged = screenModel::setSeasonDownloadedFilter,
                        onUnseenFilterChanged = screenModel::setSeasonUnseenFilter,
                        onStartedFilterChanged = screenModel::setSeasonStartedFilter,
                        onCompletedFilterChanged = screenModel::setSeasonCompletedFilter,
                        onBookmarkedFilterChanged = screenModel::setSeasonBookmarkedFilter,
                        onFillermarkedFilterChanged = screenModel::setSeasonFillermarkedFilter,
                        onSortModeChanged = screenModel::setSeasonSorting,
                        onDisplayGridModeChanged = screenModel::setSeasonDisplayGridMode,
                        onDisplayGridSizeChanged = screenModel::setSeasonDisplayGridSize,
                        onOverlayDownloadedChanged = screenModel::setSeasonDownloadOverlay,
                        onOverlayUnseenChanged = screenModel::setSeasonUnseenOverlay,
                        onOverlayLocalChanged = screenModel::setSeasonLocalOverlay,
                        onOverlayLangChanged = screenModel::setSeasonLangOverlay,
                        onOverlayContinueChanged = screenModel::setSeasonContinueOverlay,
                        onDisplayModeChanged = screenModel::setSeasonDisplayMode,
                        onSetAsDefault = screenModel::setSeasonCurrentSettingsAsDefault,
                        seasons = successState.seasons,
                        visibleSeasons = successState.processedSeasons,
                        onResetFilters = screenModel::resetSeasonFilters,
                        sortIsDefault = seasonSortIsDefault(successState.anime, libraryPreferences),
                        onResetSort = screenModel::resetSeasonSort,
                        newUi = newUi,
                        page = dialog.page,
                    )
                }
            }
            AnimeScreenModel.Dialog.TrackSheet -> {
                EntrySheetCoverTheme(
                    coverData = successState.anime,
                    cacheKey = coverThemeCacheKey(successState.anime),
                ) {
                    NavigatorAdaptiveSheet(
                        screen = TrackInfoDialogHomeScreen(
                            entryId = successState.anime.id,
                            entryTitle = successState.anime.title,
                            sourceId = successState.source.id,
                            type = EntryType.ANIME,
                        ),
                        enableSwipeDismiss = { it.lastItem is TrackInfoDialogHomeScreen },
                        onDismissRequest = onDismissRequest,
                    )
                }
            }
            AnimeScreenModel.Dialog.FullImages -> {
                val sm = assistedMetroViewModel<AnimeImageScreenModel, AnimeImageScreenModel.Factory> {
                    create(successState.anime.id)
                }
                val anime by sm.state.collectAsStateWithLifecycle()
                if (anime != null) {
                    val getContent = rememberLauncherForActivityResult(
                        ActivityResultContracts.GetContent(),
                    ) {
                        if (it == null) return@rememberLauncherForActivityResult
                        sm.editImage(context, it)
                    }
                    AnimeImagesDialog(
                        anime = anime!!,
                        snackbarHostState = sm.snackbarHostState,
                        pagerState = sm.pagerState,
                        isCustomCover = remember(anime) { anime!!.hasCustomCover() },
                        isCustomBackground = remember(anime) { anime!!.hasCustomBackground() },
                        onShareClick = { sm.shareImage(context) },
                        onSaveClick = { sm.saveImage(context) },
                        onEditClick = {
                            when (it) {
                                EditCoverAction.EDIT -> getContent.launch("image/*")
                                EditCoverAction.DELETE -> sm.deleteCustomImage(context)
                            }
                        },
                        onDismissRequest = onDismissRequest,
                    )
                } else {
                    LoadingScreen(Modifier.systemBarsPadding())
                }
            }
            is AnimeScreenModel.Dialog.SetAnimeFetchInterval -> {
                SetIntervalDialog(
                    interval = dialog.anime.fetchInterval,
                    nextUpdate = dialog.anime.expectedNextUpdate,
                    onDismissRequest = onDismissRequest,
                    isManga = false,
                    onValueChanged = { interval: Int -> screenModel.setFetchInterval(dialog.anime, interval) },
                )
            }
            AnimeScreenModel.Dialog.ChangeAnimeSkipIntro -> {
                fun updateSkipIntroLength(newLength: Long) {
                    scope.launchIO {
                        screenModel.setAnimeViewerFlags.awaitSetSkipIntroLength(animeId, newLength)
                    }
                }
                SkipIntroLengthDialog(
                    initialSkipIntroLength = if (!successState.anime.skipIntroDisable &&
                        successState.anime.skipIntroLength == 0
                    ) {
                        screenModel.gesturePreferences.defaultIntroLength().get()
                    } else {
                        successState.anime.skipIntroLength
                    },
                    onDismissRequest = onDismissRequest,
                    onValueChanged = {
                        updateSkipIntroLength(it.toLong())
                        onDismissRequest()
                    },
                )
            }
            is AnimeScreenModel.Dialog.ShowQualities -> {
                EpisodeOptionsDialogScreen.onDismissDialog = onDismissRequest
                val episodeTitle = if (dialog.anime.displayMode == Anime.EPISODE_DISPLAY_NUMBER) {
                    stringResource(
                        AYMR.strings.display_mode_episode,
                        formatEpisodeNumber(dialog.episode.episodeNumber),
                    )
                } else {
                    dialog.episode.name
                }
                EntrySheetCoverTheme(
                    coverData = successState.anime,
                    cacheKey = coverThemeCacheKey(successState.anime),
                ) {
                    NavigatorAdaptiveSheet(
                        screen = EpisodeOptionsDialogScreen(
                            useExternalDownloader = screenModel.useExternalDownloader,
                            episodeTitle = episodeTitle,
                            episodeId = dialog.episode.id,
                            animeId = dialog.anime.id,
                            sourceId = dialog.source.id,
                        ),
                        onDismissRequest = onDismissRequest,
                    )
                }
            }
        }
    }

    private suspend fun continueWatching(
        context: Context,
        unseenEpisode: Episode?,
        useExternalPlayer: Boolean,
    ) {
        if (unseenEpisode != null) openEpisode(context, unseenEpisode, useExternalPlayer)
    }

    private suspend fun openEpisode(context: Context, episode: Episode, useExternalPlayer: Boolean) {
        withIOContext {
            MainActivity.startPlayerActivity(
                context,
                episode.animeId,
                episode.id,
                useExternalPlayer,
            )
        }
    }

    private fun getAnimeUrl(anime_: Anime?, source_: AnimeSource?): String? {
        val anime = anime_ ?: return null
        val source = source_ as? AnimeHttpSource ?: return null

        return try {
            AnimeSourceGateway.animeUrl(source, anime.toSAnime())
        } catch (e: Exception) {
            null
        }
    }

    private fun openAnimeInWebView(navigator: Navigator, anime_: Anime?, source_: AnimeSource?) {
        getAnimeUrl(anime_, source_)?.let { url ->
            navigator.push(
                WebViewScreen(
                    url = url,
                    initialTitle = anime_?.title,
                    sourceId = source_?.id,
                ),
            )
        }
    }

    private fun shareAnime(context: Context, anime_: Anime?, source_: AnimeSource?) {
        try {
            getAnimeUrl(anime_, source_)?.let { url ->
                val intent = url.toUri().toShareIntent(context, type = "text/plain")
                context.startActivity(
                    Intent.createChooser(
                        intent,
                        context.stringResource(MR.strings.action_share),
                    ),
                )
            }
        } catch (e: Exception) {
            context.toast(e.message)
        }
    }

    /**
     * Perform a search using the provided query.
     *
     * @param query the search query to the parent controller
     */
    private suspend fun performSearch(navigator: Navigator, query: String, global: Boolean) {
        if (global) {
            navigator.push(
                globalSearchScreen(GlobalSearchMedia.ANIME, query, newUi = appGraph.uiPreferences.newUi().get()),
            )
            return
        }

        if (navigator.size < 2) {
            return
        }

        when (val previousController = navigator.items[navigator.size - 2]) {
            is HomeScreen -> {
                navigator.pop()
                if (appGraph.uiPreferences.newUi().get()) HomeScreen.openTab(HomeScreen.Tab.AnimeLib())
                AnimeLibraryTab.search(query)
            }
            is BrowseAnimeSourceScreen -> {
                navigator.pop()
                previousController.search(query)
            }
        }
    }

    /**
     * Performs a genre search using the provided genre name.
     *
     * @param genreName the search genre to the parent controller
     */
    private suspend fun performGenreSearch(
        navigator: Navigator,
        genreName: String,
        source: AnimeSource,
    ) {
        if (navigator.size < 2) {
            return
        }

        val previousController = navigator.items[navigator.size - 2]
        if (previousController is BrowseAnimeSourceScreen && source is AnimeHttpSource) {
            navigator.pop()
            previousController.searchGenre(genreName)
        } else {
            performSearch(navigator, genreName, global = false)
        }
    }

    /**
     * Copy Anime URL to Clipboard
     */
    private fun copyAnimeUrl(context: Context, anime_: Anime?, source_: AnimeSource?) {
        val anime = anime_ ?: return
        val source = source_ as? AnimeHttpSource ?: return
        val url = AnimeSourceGateway.animeUrl(source, anime.toSAnime())
        context.copyToClipboard(url, url)
    }
}
