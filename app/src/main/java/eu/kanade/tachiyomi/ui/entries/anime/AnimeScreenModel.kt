package eu.kanade.tachiyomi.ui.entries.anime

import android.content.Context
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.Immutable
import androidx.compose.ui.util.fastAny
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.flowWithLifecycle
import androidx.lifecycle.viewModelScope
import aniyomi.domain.anime.SeasonAnime
import aniyomi.domain.anime.SeasonDisplayMode
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Assisted
import dev.zacsweers.metro.AssistedFactory
import dev.zacsweers.metro.AssistedInject
import dev.zacsweers.metro.ContributesIntoMap
import dev.zacsweers.metrox.viewmodel.ManualViewModelAssistedFactory
import dev.zacsweers.metrox.viewmodel.ManualViewModelAssistedFactoryKey
import eu.kanade.domain.entries.anime.interactor.SetAnimeViewerFlags
import eu.kanade.domain.entries.anime.interactor.SyncRelatedAnimeWithSource
import eu.kanade.domain.entries.anime.interactor.UpdateAnime
import eu.kanade.domain.entries.anime.model.downloadedFilter
import eu.kanade.domain.entries.anime.model.episodesFiltered
import eu.kanade.domain.entries.anime.model.seasonDownloadedFilter
import eu.kanade.domain.items.episode.interactor.SetSeenStatus
import eu.kanade.domain.track.anime.interactor.AddAnimeTracks
import eu.kanade.domain.track.anime.interactor.RefreshAnimeTracks
import eu.kanade.domain.track.anime.interactor.TrackEpisode
import eu.kanade.domain.track.model.AutoTrackState
import eu.kanade.domain.track.service.TrackPreferences
import eu.kanade.presentation.entries.DownloadAction
import eu.kanade.presentation.entries.anime.components.EpisodeDownloadAction
import eu.kanade.presentation.entries.components.countsAsDownloaded
import eu.kanade.presentation.util.StateViewModel
import eu.kanade.presentation.util.formattedMessage
import eu.kanade.tachiyomi.animesource.AnimeSource
import eu.kanade.tachiyomi.animesource.model.AnimeUpdateStrategy
import eu.kanade.tachiyomi.animesource.model.FetchType
import eu.kanade.tachiyomi.animesource.model.SAnime
import eu.kanade.tachiyomi.animesource.model.Video
import eu.kanade.tachiyomi.data.download.anime.AnimeDownloadCache
import eu.kanade.tachiyomi.data.download.anime.AnimeDownloadManager
import eu.kanade.tachiyomi.data.download.anime.model.AnimeDownload
import eu.kanade.tachiyomi.data.download.model.isPaused
import eu.kanade.tachiyomi.data.library.AutoUpdateCandidate
import eu.kanade.tachiyomi.data.library.EntryUpdateContext
import eu.kanade.tachiyomi.data.library.isEntryListOutdated
import eu.kanade.tachiyomi.data.track.EnhancedAnimeTracker
import eu.kanade.tachiyomi.data.track.TrackerManager
import eu.kanade.tachiyomi.di.ViewModelIoDispatcher
import eu.kanade.tachiyomi.network.HttpException
import eu.kanade.tachiyomi.ui.entries.anime.track.AnimeTrackItem
import eu.kanade.tachiyomi.ui.entries.common.EntryCategoryActions
import eu.kanade.tachiyomi.ui.entries.common.EntryDownloadProgress
import eu.kanade.tachiyomi.ui.entries.common.EntryDownloadStateUpdater
import eu.kanade.tachiyomi.ui.entries.common.EntryListGapSeparator
import eu.kanade.tachiyomi.ui.entries.common.EntryNumberRange
import eu.kanade.tachiyomi.ui.entries.common.EntrySelectionController
import eu.kanade.tachiyomi.ui.entries.common.EntryTrackingSummaryObserver
import eu.kanade.tachiyomi.ui.entries.common.SelectableEntryItem
import eu.kanade.tachiyomi.ui.entries.common.entryUpdateContextFlow
import eu.kanade.tachiyomi.ui.entries.common.fetchWindowFlow
import eu.kanade.tachiyomi.ui.entries.common.selectedIds
import eu.kanade.tachiyomi.ui.library.all.AllSettingsPage
import eu.kanade.tachiyomi.ui.player.settings.GesturePreferences
import eu.kanade.tachiyomi.ui.player.settings.PlayerPreferences
import eu.kanade.tachiyomi.util.episode.getNextUnseen
import eu.kanade.tachiyomi.util.removeCovers
import eu.kanade.tachiyomi.util.system.toast
import kotlinx.collections.immutable.ImmutableList
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import logcat.LogPriority
import tachiyomi.core.common.i18n.stringResource
import tachiyomi.core.common.preference.CheckboxState
import tachiyomi.core.common.preference.TriState
import tachiyomi.core.common.util.lang.launchIO
import tachiyomi.core.common.util.lang.launchNonCancellable
import tachiyomi.core.common.util.lang.withUIContext
import tachiyomi.core.common.util.system.logcat
import tachiyomi.domain.category.anime.interactor.GetAnimeCategories
import tachiyomi.domain.category.anime.interactor.SetAnimeCategories
import tachiyomi.domain.category.model.Category
import tachiyomi.domain.download.service.DownloadPreferences
import tachiyomi.domain.entries.anime.interactor.AnimeFetchInterval
import tachiyomi.domain.entries.anime.interactor.GetAnimeWithEpisodesAndSeasons
import tachiyomi.domain.entries.anime.interactor.GetDuplicateLibraryAnime
import tachiyomi.domain.entries.anime.interactor.GetRelatedAnime
import tachiyomi.domain.entries.anime.interactor.SetAnimeEpisodeFlags
import tachiyomi.domain.entries.anime.interactor.SetAnimeSeasonFlags
import tachiyomi.domain.entries.anime.model.Anime
import tachiyomi.domain.entries.anime.model.NoSeasonsException
import tachiyomi.domain.entries.anime.repository.AnimeRepository
import tachiyomi.domain.entries.applyFilter
import tachiyomi.domain.items.episode.interactor.GetEpisodesByAnimeId
import tachiyomi.domain.items.episode.interactor.SetAnimeDefaultEpisodeFlags
import tachiyomi.domain.items.episode.interactor.UpdateEpisode
import tachiyomi.domain.items.episode.model.Episode
import tachiyomi.domain.items.episode.model.EpisodeUpdate
import tachiyomi.domain.items.episode.model.NoEpisodesException
import tachiyomi.domain.items.episode.service.calculateEpisodeGap
import tachiyomi.domain.items.episode.service.getEpisodeSort
import tachiyomi.domain.items.season.interactor.SetAnimeDefaultSeasonFlags
import tachiyomi.domain.items.season.service.getSeasonSortComparator
import tachiyomi.domain.items.season.service.seasonSortAlphabetically
import tachiyomi.domain.library.service.LibraryPreferences
import tachiyomi.domain.source.anime.service.AnimeSourceManager
import tachiyomi.domain.track.anime.interactor.GetAnimeTracks
import tachiyomi.i18n.MR
import tachiyomi.i18n.aniyomi.AYMR
import tachiyomi.source.local.entries.anime.isLocal
import java.time.Clock
import java.util.Calendar

@AssistedInject
class AnimeScreenModel(
    @Assisted private val context: Context,
    @Assisted private val lifecycle: Lifecycle,
    @Assisted private val animeId: Long,
    @Assisted private val isFromSource: Boolean,
    private val downloadPreferences: DownloadPreferences,
    private val libraryPreferences: LibraryPreferences,
    private val trackPreferences: TrackPreferences,
    internal val playerPreferences: PlayerPreferences,
    internal val gesturePreferences: GesturePreferences,
    private val trackerManager: TrackerManager,
    private val trackEpisode: TrackEpisode,
    private val sourceManager: AnimeSourceManager,
    private val downloadManager: AnimeDownloadManager,
    private val downloadCache: AnimeDownloadCache,
    private val getAnimeAndEpisodesAndSeasons: GetAnimeWithEpisodesAndSeasons,
    private val getDuplicateLibraryAnime: GetDuplicateLibraryAnime,
    private val setAnimeEpisodeFlags: SetAnimeEpisodeFlags,
    private val setAnimeDefaultEpisodeFlags: SetAnimeDefaultEpisodeFlags,
    private val setAnimeSeasonFlags: SetAnimeSeasonFlags,
    private val setAnimeDefaultSeasonFlags: SetAnimeDefaultSeasonFlags,
    private val setSeenStatus: SetSeenStatus,
    private val updateEpisode: UpdateEpisode,
    private val updateAnime: UpdateAnime,
    private val getCategories: GetAnimeCategories,
    private val getTracks: GetAnimeTracks,
    private val addTracks: AddAnimeTracks,
    private val setAnimeCategories: SetAnimeCategories,
    private val animeRepository: AnimeRepository,
    private val getEpisodesByAnimeId: GetEpisodesByAnimeId,
    internal val setAnimeViewerFlags: SetAnimeViewerFlags,
    private val fetchInterval: AnimeFetchInterval,
    private val entryRefresher: AnimeEntryRefresher,
    getRelatedAnime: GetRelatedAnime,
    private val syncRelatedAnimeWithSource: SyncRelatedAnimeWithSource,
    private val clock: Clock = Clock.systemDefaultZone(),
    @ViewModelIoDispatcher private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
    val snackbarHostState: SnackbarHostState = SnackbarHostState(),
    private val refreshTracksInteractor: RefreshAnimeTracks,
) : StateViewModel<AnimeScreenModel.State>(State.Loading) {

    @AssistedFactory
    @ManualViewModelAssistedFactoryKey
    @ContributesIntoMap(AppScope::class)
    fun interface Factory : ManualViewModelAssistedFactory {
        fun create(context: Context, lifecycle: Lifecycle, animeId: Long, isFromSource: Boolean): AnimeScreenModel
    }

    private val successState: State.Success?
        get() = state.value as? State.Success

    val anime: Anime?
        get() = successState?.anime

    private val updateContext = entryUpdateContextFlow(
        restrictions = libraryPreferences.autoUpdateItemRestrictions().changes(),
        includedCategories = libraryPreferences.animeUpdateCategories().changes(),
        excludedCategories = libraryPreferences.animeUpdateCategoriesExclude().changes(),
        entryCategoryIds = getCategories.subscribe(animeId).map { categories -> categories.map { it.id } },
        fetchWindow = fetchWindowFlow(fetchInterval::getWindow, clock, lifecycle),
    )
        .flowOn(ioDispatcher)
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    val source: AnimeSource?
        get() = successState?.source

    private val isFavorited: Boolean
        get() = anime?.favorite ?: false

    private val processedEpisodes: List<EpisodeList.Item>?
        get() = successState?.processedEpisodes

    val episodeSwipeStartAction = libraryPreferences.swipeEpisodeEndAction().get()
    val episodeSwipeEndAction = libraryPreferences.swipeEpisodeStartAction().get()
    var autoTrackState = trackPreferences.autoUpdateTrackOnMarkRead().get()

    val showNextEpisodeAirTime = trackPreferences.showNextEpisodeAiringTime().get()
    val alwaysUseExternalPlayer = playerPreferences.alwaysUseExternalPlayer().get()
    val useExternalDownloader = downloadPreferences.useExternalDownloader().get()

    private val selectionController = EntrySelectionController(mutableSetOf())
    private val flagWriteDispatcher = ioDispatcher.limitedParallelism(1)
    private val flagWriteLock = Mutex()

    internal var isFromChangeCategory: Boolean = false

    private var libraryChange: Job? = null

    internal val autoOpenTrack: Boolean
        get() = successState?.hasLoggedInTrackers == true && trackPreferences.trackOnAddingToLibrary().get()

    /**
     * Helper function to update the UI state only if it's currently in success state
     */
    private inline fun updateSuccessState(func: (State.Success) -> State.Success) {
        mutableState.update {
            when (it) {
                State.Loading -> it
                is State.Success -> func(it)
            }
        }
    }

    private inline fun updateSelection(func: (State.Success) -> State.Success) {
        updateSuccessState {
            selectionController.restart(it.episodes)
            func(it)
        }
    }

    val relatedAnime = getRelatedAnime.subscribe(animeId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val relatedRefresh = Mutex()

    init {
        viewModelScope.launch(ioDispatcher) {
            combine(
                getAnimeAndEpisodesAndSeasons.subscribe(animeId).distinctUntilChanged(),
                downloadCache.changes,
                downloadManager.queueState,
            ) { animeAndEpisodesAndSeasons, _, _ -> animeAndEpisodesAndSeasons }
                .flowWithLifecycle(lifecycle)
                .collectLatest { (anime, episodes, seasons) ->
                    updateSuccessState {
                        it.copy(
                            anime = anime,
                            episodes = episodes.toEpisodeListItems(anime, it.episodes.selectedIds()),
                            seasons = seasons.toAnimeSeasonItems(),
                        )
                    }
                }
        }

        viewModelScope.launch(ioDispatcher) {
            updateContext.collectLatest { context ->
                updateSuccessState { it.copy(updateContext = context) }
            }
        }

        observeDownloads()

        viewModelScope.launch(ioDispatcher) {
            val anime = getAnimeAndEpisodesAndSeasons.awaitAnime(animeId)
            val source = sourceManager.getOrStub(anime.source)

            val episodes = if (anime.fetchType == FetchType.Seasons) {
                emptyList()
            } else {
                getAnimeAndEpisodesAndSeasons.awaitEpisodes(animeId)
                    .toEpisodeListItems(anime)
            }

            val seasons = if (anime.fetchType == FetchType.Episodes) {
                emptyList()
            } else {
                getAnimeAndEpisodesAndSeasons.awaitSeasons(animeId)
                    .toAnimeSeasonItems()
            }

            if (!anime.favorite) {
                setAnimeDefaultEpisodeFlags.await(anime)
                setAnimeDefaultSeasonFlags.await(anime)
            }

            val needRefreshInfo = !anime.initialized
            val needRefreshEpisode = episodes.isEmpty() && anime.fetchType == FetchType.Episodes
            val needRefreshSeason = seasons.isEmpty() && anime.fetchType == FetchType.Seasons
            val runningRefresh = entryRefresher.running(animeId)

            // Show what we have earlier
            mutableState.update {
                State.Success(
                    anime = anime,
                    source = source,
                    isFromSource = isFromSource,
                    episodes = episodes,
                    seasons = seasons,
                    isRefreshingData = needRefreshInfo || needRefreshEpisode || needRefreshSeason ||
                        runningRefresh != null,
                    dialog = null,
                    updateContext = updateContext.value,
                )
            }
            // Start observe tracking since it only needs animeId
            observeTrackers()
            refreshRelatedAnime(anime, forceRefresh = false)

            if (viewModelScope.isActive && runningRefresh == null) {
                val (detailsError, itemsError) = entryRefresher.fetchFromSource(
                    source,
                    anime,
                    fetchDetails = needRefreshInfo,
                    fetchItems = needRefreshEpisode || needRefreshSeason,
                )
                showRefreshErrors(detailsError, itemsError)
            }
            runningRefresh?.let { showRefresh(it) }

            // Initial loading finished
            updateSuccessState { it.copy(isRefreshingData = false) }
        }
    }

    fun fetchAllFromSource() {
        val state = successState?.takeUnless { it.isRefreshingData } ?: return
        val refresh = entryRefresher.refresh(state.source, state.anime, state.trackItems)
        refreshRelatedAnime(state.anime, forceRefresh = true)
        viewModelScope.launch { showRefresh(refresh) }
    }

    private fun refreshRelatedAnime(anime: Anime, forceRefresh: Boolean) {
        viewModelScope.launch {
            if (!relatedRefresh.tryLock()) return@launch
            try {
                withContext(ioDispatcher) { syncRelatedAnimeWithSource.await(anime, forceRefresh) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                logcat(LogPriority.WARN, e)
            } finally {
                relatedRefresh.unlock()
            }
        }
    }

    private suspend fun showRefresh(refresh: Deferred<AnimeRefreshResult>) {
        updateSuccessState { it.copy(isRefreshingData = true) }
        val result = refresh.await()
        showRefreshErrors(result.detailsError, result.itemsError)
        updateSuccessState {
            it.copy(isRefreshingData = false, nextAiringEpisode = result.nextAiringEpisode)
        }
    }

    // Anime info - start

    private suspend fun showRefreshErrors(detailsError: Throwable?, itemsError: Throwable?) {
        detailsError?.let(::showDetailsFetchError)
        itemsError?.let { showItemsFetchError(it) }
    }

    private fun showDetailsFetchError(e: Throwable) {
        // Ignore early hints "errors" that aren't handled by OkHttp
        if (e is HttpException && e.code == 103) return

        logcat(LogPriority.ERROR, e)
        viewModelScope.launch { showSourceFailure(with(context) { e.formattedMessage }) }
    }

    private val recoveryChannel = Channel<Long>(Channel.BUFFERED)
    val recoveryRequests: Flow<Long> = recoveryChannel.receiveAsFlow()

    private suspend fun showSourceFailure(message: String) {
        val entry = successState?.anime
        if (entry?.favorite != true) {
            snackbarHostState.showSnackbar(message = message)
            return
        }
        val result = snackbarHostState.showSnackbar(
            message = message,
            actionLabel = context.stringResource(MR.strings.recovery_title),
            duration = SnackbarDuration.Long,
        )
        if (result == SnackbarResult.ActionPerformed) recoveryChannel.send(entry.source)
    }

    fun toggleFavorite() {
        toggleFavorite(
            onRemoved = {
                viewModelScope.launch {
                    if (!hasDownloads()) return@launch
                    val result = snackbarHostState.showSnackbar(
                        message = context.stringResource(AYMR.strings.delete_downloads_for_anime),
                        actionLabel = context.stringResource(MR.strings.action_delete),
                        withDismissAction = true,
                    )
                    if (result == SnackbarResult.ActionPerformed) {
                        deleteDownloads()
                    }
                }
            },
        )
    }

    /**
     * Update favorite status of anime, (removes / adds) anime (to / from) library.
     */
    fun toggleFavorite(
        onRemoved: () -> Unit,
        checkDuplicate: Boolean = true,
    ) {
        val state = successState ?: return
        if (libraryChange?.isActive == true) return
        libraryChange = viewModelScope.launch(ioDispatcher) {
            val anime = state.anime
            val retry = { toggleFavorite(onRemoved, checkDuplicate) }

            if (isFavorited) {
                // Remove from library
                if (!updateAnime.awaitUpdateFavorite(anime.id, false)) {
                    showLibraryChangeFailure(adding = false, retry)
                    return@launch
                }
                confirmLibraryChange(favorite = false)
                // Remove covers and update last modified in db
                if (anime.removeCovers() != anime) {
                    updateAnime.awaitUpdateCoverLastModified(anime.id)
                }
                withUIContext { onRemoved() }
            } else {
                // Add to library
                // First, check if duplicate exists if callback is provided
                if (checkDuplicate) {
                    val duplicate = getDuplicateLibraryAnime.await(anime).firstOrNull()
                    if (duplicate != null) {
                        updateSuccessState { it.copy(dialog = Dialog.DuplicateAnime(anime, duplicate)) }
                        return@launch
                    }
                }

                // Now check if user previously set categories, when available
                val categories = getCategories()
                val defaultCategoryId = libraryPreferences.defaultAnimeCategory().get().toLong()
                val defaultCategory = categories.find { it.id == defaultCategoryId }
                if (defaultCategory == null && defaultCategoryId != 0L && categories.isNotEmpty()) {
                    isFromChangeCategory = true
                    showChangeCategoryDialog()
                } else {
                    if (!updateAnime.awaitUpdateFavorite(anime.id, true)) {
                        showLibraryChangeFailure(adding = true, retry)
                        return@launch
                    }
                    confirmLibraryChange(favorite = true)
                    moveAnimeToCategory(defaultCategory)
                }

                // Finally match with enhanced tracking when available
                viewModelScope.launch(ioDispatcher) {
                    addTracks.bindEnhancedTrackers(anime, state.source)
                    if (autoOpenTrack) {
                        showTrackDialog()
                    }
                }
            }
        }
    }

    fun showChangeCategoryDialog() {
        val anime = successState?.anime ?: return
        viewModelScope.launch {
            val categories = getCategories()
            val selection = getAnimeCategoryIds(anime)
            updateSuccessState { successState ->
                successState.copy(
                    dialog = Dialog.ChangeCategory(
                        anime = anime,
                        initialSelection = EntryCategoryActions.buildInitialSelection(categories, selection),
                    ),
                )
            }
        }
    }

    fun showSetAnimeFetchIntervalDialog() {
        val anime = successState?.anime ?: return
        updateSuccessState {
            it.copy(dialog = Dialog.SetAnimeFetchInterval(anime))
        }
    }

    fun setFetchInterval(anime: Anime, interval: Int) {
        viewModelScope.launchIO {
            if (
                updateAnime.awaitUpdateFetchInterval(
                    // Custom intervals are negative
                    anime.copy(fetchInterval = -interval),
                )
            ) {
                val updatedAnime = animeRepository.getAnimeById(anime.id)
                updateSuccessState { it.copy(anime = updatedAnime) }
            }
        }
    }

    /**
     * Returns true if the anime has any downloads.
     */
    private fun hasDownloads(): Boolean {
        val anime = successState?.anime ?: return false
        return downloadManager.getDownloadCount(anime) > 0
    }

    /**
     * Deletes all the downloads for the anime.
     */
    private fun deleteDownloads() {
        val state = successState ?: return
        downloadManager.deleteAnime(state.anime, state.source)
    }

    /**
     * Get user categories.
     *
     * @return List of categories, not including the default category
     */
    suspend fun getCategories(): List<Category> {
        return getCategories.await().filterNot { it.isSystemCategory }
    }

    /**
     * Gets the category id's the anime is in, if the anime is not in a category, returns the default id.
     *
     * @param anime the anime to get categories from.
     * @return Array of category ids the anime is in, if none returns default id
     */
    private suspend fun getAnimeCategoryIds(anime: Anime): List<Long> {
        return getCategories.await(anime.id)
            .map { it.id }
    }

    fun moveAnimeToCategoriesAndAddToLibrary(anime: Anime, categories: List<Long>) {
        moveAnimeToCategory(categories)
        if (anime.favorite || libraryChange?.isActive == true) return

        libraryChange = viewModelScope.launch(ioDispatcher) {
            if (updateAnime.awaitUpdateFavorite(anime.id, true)) {
                confirmLibraryChange(favorite = true)
            } else {
                showLibraryChangeFailure(adding = true) { moveAnimeToCategoriesAndAddToLibrary(anime, categories) }
            }
        }
    }

    private fun confirmLibraryChange(favorite: Boolean) {
        updateSuccessState {
            it.copy(
                anime = it.anime.copy(favorite = favorite),
                libraryConfirmations = it.libraryConfirmations + 1,
            )
        }
    }

    private fun showLibraryChangeFailure(adding: Boolean, retry: () -> Unit) {
        viewModelScope.launch {
            val result = snackbarHostState.showSnackbar(
                message = context.stringResource(
                    if (adding) MR.strings.library_add_failed else MR.strings.library_remove_failed,
                ),
                actionLabel = context.stringResource(MR.strings.action_retry),
                withDismissAction = true,
            )
            if (result == SnackbarResult.ActionPerformed && isFavorited != adding) retry()
        }
    }

    /**
     * Move the given anime to categories.
     *
     * @param categories the selected categories.
     */
    private fun moveAnimeToCategories(categories: List<Category>) {
        val categoryIds = categories.map { it.id }
        moveAnimeToCategory(categoryIds)
    }

    private fun moveAnimeToCategory(categoryIds: List<Long>) {
        viewModelScope.launch(ioDispatcher) {
            setAnimeCategories.await(animeId, categoryIds)
        }
    }

    /**
     * Move the given anime to the category.
     *
     * @param category the selected category, or null for default category.
     */
    private fun moveAnimeToCategory(category: Category?) {
        moveAnimeToCategories(listOfNotNull(category))
    }

    // Anime info - end

    // Episodes list - start

    private fun observeDownloads() {
        viewModelScope.launch(ioDispatcher) {
            downloadManager.statusFlow()
                .filter { it.anime.id == successState?.anime?.id }
                .catch { error -> logcat(LogPriority.ERROR, error) }
                .flowWithLifecycle(lifecycle)
                .collect {
                    withUIContext {
                        updateDownloadState(it)
                    }
                }
        }
    }

    private fun updateDownloadState(download: AnimeDownload) {
        updateSuccessState { successState ->
            val newEpisodes = EntryDownloadStateUpdater.update(
                items = successState.episodes,
                entryId = download.episode.id,
                idSelector = { it.id },
                updateItem = {
                    it.copy(
                        downloadState = download.status,
                        downloadPaused = download.displayStatus.isPaused,
                        downloadProgress = download.titleProgressFlow.value,
                        downloadProgressSource = EntryDownloadProgress(download.titleProgressFlow) {
                            download.titleProgressFlow.value
                        },
                    )
                },
            )
            if (newEpisodes === successState.episodes) return@updateSuccessState successState
            successState.copy(episodes = newEpisodes)
        }
    }

    private fun List<Episode>.toEpisodeListItems(
        anime: Anime,
        selectedIds: Set<Long> = emptySet(),
    ): List<EpisodeList.Item> {
        val isLocal = anime.isLocal()
        val queuedDownloadsById = if (isLocal || isEmpty()) {
            emptyMap()
        } else {
            downloadManager.queueState.value.asReversed().associateBy { it.episode.id }
        }
        return map { episode ->
            val activeDownload = queuedDownloadsById[episode.id]
            val downloaded = if (isLocal) {
                true
            } else {
                downloadManager.isEpisodeDownloaded(
                    episode.name,
                    episode.scanlator,
                    anime.title,
                    anime.source,
                )
            }
            val downloadState = when {
                activeDownload != null -> activeDownload.status
                downloaded -> AnimeDownload.State.DOWNLOADED
                else -> AnimeDownload.State.NOT_DOWNLOADED
            }

            EpisodeList.Item(
                episode = episode,
                downloadState = downloadState,
                downloadProgress = activeDownload?.titleProgressFlow?.value ?: -1,
                downloadPaused = activeDownload?.displayStatus?.isPaused == true,
                downloadProgressSource = activeDownload?.let {
                    EntryDownloadProgress(it.titleProgressFlow) { it.titleProgressFlow.value }
                },
                selected = episode.id in selectedIds,
            )
        }
    }

    private fun List<SeasonAnime>.toAnimeSeasonItems(): List<AnimeSeasonItem> {
        return map { seasonAnime ->
            AnimeSeasonItem(
                seasonAnime = seasonAnime,
                downloadCount = downloadManager.getDownloadCount(seasonAnime.anime).toLong(),
                unseenCount = seasonAnime.unseenCount,
                isLocal = seasonAnime.anime.isLocal(),
                sourceLanguage = sourceManager.getOrStub(seasonAnime.anime.source).lang,
                showContinueOverlay = false,
            )
        }
    }

    private suspend fun showItemsFetchError(e: Throwable) {
        val message = when (e) {
            is NoEpisodesException -> context.stringResource(AYMR.strings.no_episodes_error)
            is NoSeasonsException -> context.stringResource(AYMR.strings.no_seasons_error)
            else -> {
                logcat(LogPriority.ERROR, e)
                with(context) { e.formattedMessage }
            }
        }

        viewModelScope.launch { showSourceFailure(message) }
        val newAnime = animeRepository.getAnimeById(animeId)
        updateSuccessState { it.copy(anime = newAnime, isRefreshingData = false) }
    }

    /**
     * @throws IllegalStateException if the swipe action is [LibraryPreferences.EpisodeSwipeAction.Disabled]
     */
    fun episodeSwipe(episodeItem: EpisodeList.Item, swipeAction: LibraryPreferences.EpisodeSwipeAction) {
        viewModelScope.launch {
            executeEpisodeSwipeAction(episodeItem, swipeAction)
        }
    }

    /**
     * @throws IllegalStateException if the swipe action is [LibraryPreferences.EpisodeSwipeAction.Disabled]
     */
    private fun executeEpisodeSwipeAction(
        episodeItem: EpisodeList.Item,
        swipeAction: LibraryPreferences.EpisodeSwipeAction,
    ) {
        val episode = episodeItem.episode
        when (swipeAction) {
            LibraryPreferences.EpisodeSwipeAction.ToggleSeen -> {
                markEpisodesSeen(listOf(episode), !episode.seen)
            }
            LibraryPreferences.EpisodeSwipeAction.ToggleBookmark -> {
                bookmarkEpisodes(listOf(episode), !episode.bookmark)
            }
            LibraryPreferences.EpisodeSwipeAction.ToggleFillermark -> {
                fillermarkEpisodes(listOf(episode), !episode.fillermark)
            }
            LibraryPreferences.EpisodeSwipeAction.Download -> {
                val downloadAction: EpisodeDownloadAction = when (episodeItem.downloadState) {
                    AnimeDownload.State.ERROR,
                    AnimeDownload.State.NOT_DOWNLOADED,
                    -> EpisodeDownloadAction.START_NOW
                    AnimeDownload.State.QUEUE,
                    AnimeDownload.State.DOWNLOADING,
                    -> EpisodeDownloadAction.CANCEL
                    AnimeDownload.State.DOWNLOADED -> EpisodeDownloadAction.DELETE
                }
                runEpisodeDownloadActions(
                    items = listOf(episodeItem),
                    action = downloadAction,
                )
            }
            LibraryPreferences.EpisodeSwipeAction.Disabled -> throw IllegalStateException()
        }
    }

    suspend fun getNextUnseenEpisode(anime: Anime): Episode? {
        return getEpisodesByAnimeId.await(anime.id).getNextUnseen(anime, downloadManager)
    }

    /**
     * Returns the next unseen episode or null if everything is seen.
     */
    fun getNextUnseenEpisode(): Episode? {
        val successState = successState ?: return null
        return successState.episodes.getNextUnseen(successState.anime)
    }

    private fun getUnseenEpisodes(): List<Episode> {
        return successState?.processedEpisodes
            ?.filter { (episode, dlStatus) -> !episode.seen && dlStatus == AnimeDownload.State.NOT_DOWNLOADED }
            ?.map { it.episode }
            ?.toList()
            ?: emptyList()
    }

    private fun getUnseenEpisodesSorted(): List<Episode> {
        val anime = successState?.anime ?: return emptyList()
        val episodes = getUnseenEpisodes().sortedWith(getEpisodeSort(anime))
        return if (anime.sortDescending()) episodes.reversed() else episodes
    }

    private fun startDownload(
        episodes: List<Episode>,
        startNow: Boolean,
        video: Video? = null,
    ) {
        val successState = successState ?: return

        viewModelScope.launch(ioDispatcher) {
            withContext(NonCancellable) {
                if (startNow) {
                    val episodeId = episodes.singleOrNull()?.id ?: return@withContext
                    downloadManager.startDownloadNow(episodeId)
                } else {
                    downloadEpisodes(episodes, false, video)
                }
                if (!isFavorited && !successState.hasPromptedToAddBefore) {
                    updateSuccessState { state ->
                        state.copy(hasPromptedToAddBefore = true)
                    }
                    val result = snackbarHostState.showSnackbar(
                        message = context.stringResource(AYMR.strings.snack_add_to_anime_library),
                        actionLabel = context.stringResource(MR.strings.action_add),
                        withDismissAction = true,
                    )
                    if (result == SnackbarResult.ActionPerformed && !isFavorited) {
                        withUIContext { toggleFavorite() }
                    }
                }
            }
        }
    }

    fun runEpisodeDownloadActions(
        items: List<EpisodeList.Item>,
        action: EpisodeDownloadAction,
    ) {
        when (action) {
            EpisodeDownloadAction.START -> {
                startDownload(items.map { it.episode }, false)
                if (items.any { it.downloadState == AnimeDownload.State.ERROR }) {
                    downloadManager.startDownloads()
                }
            }
            EpisodeDownloadAction.START_NOW -> {
                val episode = items.singleOrNull()?.episode ?: return
                startDownload(listOf(episode), true)
            }
            EpisodeDownloadAction.CANCEL -> {
                val episodeId = items.singleOrNull()?.id ?: return
                cancelDownload(episodeId)
            }
            EpisodeDownloadAction.DELETE -> {
                deleteEpisodes(items.map { it.episode })
            }
            EpisodeDownloadAction.SHOW_QUALITIES -> {
                val episode = items.singleOrNull()?.episode ?: return
                showQualitiesDialog(episode)
            }
        }
    }

    fun runDownloadAction(action: DownloadAction) {
        val episodesToDownload = when (action) {
            DownloadAction.NEXT_1_ITEM -> getUnseenEpisodesSorted().take(1)
            DownloadAction.NEXT_5_ITEMS -> getUnseenEpisodesSorted().take(5)
            DownloadAction.NEXT_10_ITEMS -> getUnseenEpisodesSorted().take(10)
            DownloadAction.NEXT_25_ITEMS -> getUnseenEpisodesSorted().take(25)

            DownloadAction.UNVIEWED_ITEMS -> getUnseenEpisodes()
        }
        if (episodesToDownload.isNotEmpty()) {
            startDownload(episodesToDownload, false)
        }
    }

    private fun cancelDownload(episodeId: Long) {
        val activeDownload = downloadManager.getQueuedDownloadOrNull(episodeId) ?: return
        downloadManager.cancelQueuedDownloads(listOf(activeDownload))
        updateDownloadState(activeDownload.apply { status = AnimeDownload.State.NOT_DOWNLOADED })
    }

    fun markPreviousEpisodeSeen(pointer: Episode) {
        val anime = successState?.anime ?: return
        val episodes = processedEpisodes.orEmpty().map { it.episode }.toList()
        val prevEpisodes = if (anime.sortDescending()) episodes.asReversed() else episodes
        val pointerPos = prevEpisodes.indexOf(pointer)
        if (pointerPos != -1) markEpisodesSeen(prevEpisodes.take(pointerPos), true)
    }

    /**
     * Mark the selected episode list as seen/unseen.
     * @param episodes the list of selected episodes.
     * @param seen whether to mark episodes as seen or unseen.
     */
    fun markEpisodesSeen(episodes: List<Episode>, seen: Boolean) {
        toggleAllSelection(false)
        if (episodes.isEmpty()) return
        viewModelScope.launch(ioDispatcher) {
            setSeenStatus.await(
                seen = seen,
                episodes = episodes.toTypedArray(),
            )

            if (!seen || successState?.hasLoggedInTrackers == false || autoTrackState == AutoTrackState.NEVER) {
                return@launch
            }

            refreshTrackers()

            val tracks = getTracks.await(animeId)
            val maxEpisodeNumber = episodes.maxOf { it.episodeNumber }
            val shouldPromptTrackingUpdate = tracks.any { track -> maxEpisodeNumber > track.lastEpisodeSeen }

            if (!shouldPromptTrackingUpdate) return@launch

            if (autoTrackState == AutoTrackState.ALWAYS) {
                trackEpisode.await(context, animeId, maxEpisodeNumber)
                withUIContext {
                    context.toast(
                        context.stringResource(AYMR.strings.trackers_updated_summary_anime, maxEpisodeNumber.toInt()),
                    )
                }
                return@launch
            }

            val result = snackbarHostState.showSnackbar(
                message = context.stringResource(AYMR.strings.confirm_tracker_update_anime, maxEpisodeNumber.toInt()),
                actionLabel = context.stringResource(MR.strings.action_ok),
                duration = SnackbarDuration.Short,
                withDismissAction = true,
            )

            if (result == SnackbarResult.ActionPerformed) {
                trackEpisode.await(context, animeId, maxEpisodeNumber)
            }
        }
    }

    private suspend fun refreshTrackers(
        refreshTracks: RefreshAnimeTracks = refreshTracksInteractor,
    ) {
        refreshTracks.await(animeId)
            .filter { it.first != null }
            .forEach { (track, e) ->
                logcat(LogPriority.ERROR, e) {
                    "Failed to refresh track data animeId=$animeId for service ${track!!.id}"
                }
                withUIContext {
                    context.toast(
                        context.stringResource(
                            MR.strings.track_error,
                            track!!.name,
                            e.message ?: "",
                        ),
                    )
                }
            }
    }

    /**
     * Downloads the given list of episodes with the manager.
     * @param episodes the list of episodes to download.
     */
    private fun downloadEpisodes(
        episodes: List<Episode>,
        alt: Boolean = false,
        video: Video? = null,
    ) {
        val anime = successState?.anime ?: return
        downloadManager.downloadEpisodes(anime, episodes, true, alt, video)
        toggleAllSelection(false)
    }

    /**
     * Bookmarks the given list of episodes.
     * @param episodes the list of episodes to bookmark.
     */
    fun bookmarkEpisodes(episodes: List<Episode>, bookmarked: Boolean) {
        viewModelScope.launchIO {
            episodes
                .filterNot { it.bookmark == bookmarked }
                .map { EpisodeUpdate(id = it.id, bookmark = bookmarked) }
                .let { updateEpisode.awaitAll(it) }
        }
        toggleAllSelection(false)
    }

    /**
     * Fillermarks the given list of episodes.
     * @param episodes the list of episodes to fillermark.
     */
    fun fillermarkEpisodes(episodes: List<Episode>, fillermarked: Boolean) {
        viewModelScope.launchIO {
            episodes
                .filterNot { it.fillermark == fillermarked }
                .map { EpisodeUpdate(id = it.id, fillermark = fillermarked) }
                .let { updateEpisode.awaitAll(it) }
        }
        toggleAllSelection(false)
    }

    /**
     * Deletes the given list of episode.
     *
     * @param episodes the list of episodes to delete.
     */
    fun deleteEpisodes(episodes: List<Episode>) {
        viewModelScope.launchNonCancellable {
            try {
                successState?.let { state ->
                    downloadManager.deleteEpisodes(
                        episodes,
                        state.anime,
                        state.source,
                    )
                }
            } catch (e: Throwable) {
                logcat(LogPriority.ERROR, e)
            }
        }
    }

    /** Runs in tap order, one read and write at a time. */
    private fun launchFlagWrite(write: suspend () -> Unit) {
        viewModelScope.launch(flagWriteDispatcher) {
            withContext(NonCancellable) {
                flagWriteLock.withLock { write() }
            }
        }
    }

    /**
     * Sets the seen filter and requests an UI update.
     * @param state whether to display only unseen episodes or all episodes.
     */
    fun setUnseenFilter(state: TriState) {
        val anime = successState?.anime ?: return

        val flag = when (state) {
            TriState.DISABLED -> Anime.SHOW_ALL
            TriState.ENABLED_IS -> Anime.EPISODE_SHOW_UNSEEN
            TriState.ENABLED_NOT -> Anime.EPISODE_SHOW_SEEN
        }
        launchFlagWrite {
            setAnimeEpisodeFlags.awaitSetUnseenFilter(anime, flag)
        }
    }

    /**
     * Sets the download filter and requests an UI update.
     * @param state whether to display only downloaded episodes or all episodes.
     */
    fun setDownloadedFilter(state: TriState) {
        val anime = successState?.anime ?: return

        val flag = when (state) {
            TriState.DISABLED -> Anime.SHOW_ALL
            TriState.ENABLED_IS -> Anime.EPISODE_SHOW_DOWNLOADED
            TriState.ENABLED_NOT -> Anime.EPISODE_SHOW_NOT_DOWNLOADED
        }

        launchFlagWrite {
            setAnimeEpisodeFlags.awaitSetDownloadedFilter(anime, flag)
        }
    }

    /**
     * Sets the bookmark filter and requests an UI update.
     * @param state whether to display only bookmarked episodes or all episodes.
     */
    fun setBookmarkedFilter(state: TriState) {
        val anime = successState?.anime ?: return

        val flag = when (state) {
            TriState.DISABLED -> Anime.SHOW_ALL
            TriState.ENABLED_IS -> Anime.EPISODE_SHOW_BOOKMARKED
            TriState.ENABLED_NOT -> Anime.EPISODE_SHOW_NOT_BOOKMARKED
        }

        launchFlagWrite {
            setAnimeEpisodeFlags.awaitSetBookmarkFilter(anime, flag)
        }
    }

    /**
     * Sets the fillermark filter and requests an UI update.
     * @param state whether to display only fillermarked episodes or all episodes.
     */
    fun setFillermarkedFilter(state: TriState) {
        val anime = successState?.anime ?: return

        val flag = when (state) {
            TriState.DISABLED -> Anime.SHOW_ALL
            TriState.ENABLED_IS -> Anime.EPISODE_SHOW_FILLERMARKED
            TriState.ENABLED_NOT -> Anime.EPISODE_SHOW_NOT_FILLERMARKED
        }

        launchFlagWrite {
            setAnimeEpisodeFlags.awaitSetFillermarkFilter(anime, flag)
        }
    }

    fun setEpisodeRange(range: EntryNumberRange?) = updateSuccessState { it.copy(episodeRange = range) }

    /**
     * Resets the episode filters in one write, keeping the sort and display modes.
     * @param keepDownloaded whether to leave the stored downloaded bits in place.
     */
    fun resetEpisodeFilters(keepDownloaded: Boolean) {
        val anime = successState?.anime ?: return
        setEpisodeRange(null)

        launchFlagWrite {
            setAnimeEpisodeFlags.awaitResetFilters(anime, keepDownloaded)
        }
    }

    /**
     * Sets the active display mode.
     * @param mode the mode to set.
     */
    fun setDisplayMode(mode: Long) {
        val anime = successState?.anime ?: return

        launchFlagWrite {
            setAnimeEpisodeFlags.awaitSetDisplayMode(anime, mode)
        }
    }

    /**
     * Sets the sorting method and requests an UI update.
     * @param sort the sorting mode.
     */
    fun setSorting(sort: Long) {
        val anime = successState?.anime ?: return

        launchFlagWrite {
            setAnimeEpisodeFlags.awaitSetSortingModeOrFlipOrder(anime, sort)
        }
    }

    fun resetEpisodeSort() {
        val anime = successState?.anime ?: return
        launchFlagWrite {
            setAnimeEpisodeFlags.awaitSetSortingModeAndOrder(
                anime = anime,
                sortingMode = libraryPreferences.sortEpisodeBySourceOrNumber().get(),
                sortingDirection = libraryPreferences.sortEpisodeByAscendingOrDescending().get(),
            )
        }
    }

    /**
     * Sets whether previews are to be shown or not.
     * @param flag to show previews.
     */
    fun showEpisodePreviews(flag: Long) {
        val anime = successState?.anime ?: return

        launchFlagWrite {
            setAnimeEpisodeFlags.awaitShowEpisodePreviews(anime, flag)
        }
    }

    /**
     * Sets whether summaries are to be shown or not.
     * @param flag to show summaries.
     */
    fun showEpisodeSummaries(flag: Long) {
        val anime = successState?.anime ?: return

        launchFlagWrite {
            setAnimeEpisodeFlags.awaitShowEpisodeSummaries(anime, flag)
        }
    }

    fun setCurrentSettingsAsDefault(applyToExisting: Boolean) {
        val anime = successState?.anime ?: return
        viewModelScope.launch(ioDispatcher) {
            withContext(NonCancellable) {
                libraryPreferences.setEpisodeSettingsDefault(anime)
                if (applyToExisting) {
                    setAnimeDefaultEpisodeFlags.awaitAll()
                }
                snackbarHostState.showSnackbar(
                    message = context.stringResource(AYMR.strings.episode_settings_updated),
                )
            }
        }
    }

    /**
     * Sets the season download filter and requests an UI update.
     * @param state whether to display only downloaded seasons or all seasons.
     */
    fun setSeasonDownloadedFilter(state: TriState) {
        val anime = successState?.anime ?: return

        val flag = when (state) {
            TriState.DISABLED -> Anime.SHOW_ALL
            TriState.ENABLED_IS -> Anime.SEASON_SHOW_DOWNLOADED
            TriState.ENABLED_NOT -> Anime.SEASON_SHOW_NOT_DOWNLOADED
        }

        launchFlagWrite {
            setAnimeSeasonFlags.awaitSetDownloadedFilter(anime, flag)
        }
    }

    /**
     * Sets the season seen filter and requests an UI update.
     * @param state whether to display only unseen seasons or all seasons.
     */
    fun setSeasonUnseenFilter(state: TriState) {
        val anime = successState?.anime ?: return

        val flag = when (state) {
            TriState.DISABLED -> Anime.SHOW_ALL
            TriState.ENABLED_IS -> Anime.SEASON_SHOW_UNSEEN
            TriState.ENABLED_NOT -> Anime.SEASON_SHOW_SEEN
        }

        launchFlagWrite {
            setAnimeSeasonFlags.awaitSetUnseenFilter(anime, flag)
        }
    }

    /**
     * Sets the season started filter and requests an UI update.
     * @param state whether to display only started seasons or all seasons.
     */
    fun setSeasonStartedFilter(state: TriState) {
        val anime = successState?.anime ?: return

        val flag = when (state) {
            TriState.DISABLED -> Anime.SHOW_ALL
            TriState.ENABLED_IS -> Anime.SEASON_SHOW_STARTED
            TriState.ENABLED_NOT -> Anime.SEASON_SHOW_NOT_STARTED
        }

        launchFlagWrite {
            setAnimeSeasonFlags.awaitSetStartedFilter(anime, flag)
        }
    }

    /**
     * Sets the season bookmarked filter and requests an UI update.
     * @param state whether to display only bookmarked seasons or all seasons.
     */
    fun setSeasonBookmarkedFilter(state: TriState) {
        val anime = successState?.anime ?: return

        val flag = when (state) {
            TriState.DISABLED -> Anime.SHOW_ALL
            TriState.ENABLED_IS -> Anime.SEASON_SHOW_BOOKMARKED
            TriState.ENABLED_NOT -> Anime.SEASON_SHOW_NOT_BOOKMARKED
        }

        launchFlagWrite {
            setAnimeSeasonFlags.awaitSetBookmarkedFilter(anime, flag)
        }
    }

    /**
     * Sets the season fillermarked filter and requests an UI update.
     * @param state whether to display only fillermarked seasons or all seasons.
     */
    fun setSeasonFillermarkedFilter(state: TriState) {
        val anime = successState?.anime ?: return

        val flag = when (state) {
            TriState.DISABLED -> Anime.SHOW_ALL
            TriState.ENABLED_IS -> Anime.SEASON_SHOW_FILLERMARKED
            TriState.ENABLED_NOT -> Anime.SEASON_SHOW_NOT_FILLERMARKED
        }

        launchFlagWrite {
            setAnimeSeasonFlags.awaitSetFillermarkedFilter(anime, flag)
        }
    }

    /**
     * Sets the season completed filter and requests an UI update.
     * @param state whether to display only completed seasons or all seasons.
     */
    fun setSeasonCompletedFilter(state: TriState) {
        val anime = successState?.anime ?: return

        val flag = when (state) {
            TriState.DISABLED -> Anime.SHOW_ALL
            TriState.ENABLED_IS -> Anime.SEASON_SHOW_COMPLETED
            TriState.ENABLED_NOT -> Anime.SEASON_SHOW_NOT_COMPLETED
        }

        launchFlagWrite {
            setAnimeSeasonFlags.awaitSetCompletedFilter(anime, flag)
        }
    }

    /**
     * Sets the season sorting method and requests an UI update.
     * @param sort the sorting mode.
     */
    fun setSeasonSorting(sort: Long) {
        val anime = successState?.anime ?: return

        launchFlagWrite {
            setAnimeSeasonFlags.awaitSetSortingModeOrFlipOrder(anime, sort)
        }
    }

    /**
     * Sets the season grid display method and requests an UI update.
     * @param mode the display mode.
     */
    fun setSeasonDisplayGridMode(mode: SeasonDisplayMode) {
        val anime = successState?.anime ?: return

        launchFlagWrite {
            setAnimeSeasonFlags.awaitSetGridMode(anime, mode)
        }
    }

    /**
     * Sets the season grid size and requests an UI update.
     * @param size the size.
     */
    fun setSeasonDisplayGridSize(size: Int) {
        val anime = successState?.anime ?: return

        launchFlagWrite {
            setAnimeSeasonFlags.awaitSetGridSize(anime, size)
        }
    }

    /**
     * Sets the season download overlay and requests an UI update.
     * @param visible the visibility.
     */
    fun setSeasonDownloadOverlay(visible: Boolean) {
        val anime = successState?.anime ?: return

        launchFlagWrite {
            setAnimeSeasonFlags.awaitSetDownloadedOverlay(anime, visible)
        }
    }

    /**
     * Sets the season unseen overlay and requests an UI update.
     * @param visible the visibility.
     */
    fun setSeasonUnseenOverlay(visible: Boolean) {
        val anime = successState?.anime ?: return

        launchFlagWrite {
            setAnimeSeasonFlags.awaitSetUnseenOverlay(anime, visible)
        }
    }

    /**
     * Sets the season local overlay and requests an UI update.
     * @param visible the visibility.
     */
    fun setSeasonLocalOverlay(visible: Boolean) {
        val anime = successState?.anime ?: return

        launchFlagWrite {
            setAnimeSeasonFlags.awaitSetLocalOverlay(anime, visible)
        }
    }

    /**
     * Sets the season lang overlay and requests an UI update.
     * @param visible the visibility.
     */
    fun setSeasonLangOverlay(visible: Boolean) {
        val anime = successState?.anime ?: return

        launchFlagWrite {
            setAnimeSeasonFlags.awaitSetLangOverlay(anime, visible)
        }
    }

    /**
     * Sets the season continue overlay and requests an UI update.
     * @param visible the visibility.
     */
    fun setSeasonContinueOverlay(visible: Boolean) {
        val anime = successState?.anime ?: return

        launchFlagWrite {
            setAnimeSeasonFlags.awaitSetContinueOverlay(anime, visible)
        }
    }

    /**
     * Sets the active season display mode.
     * @param mode the mode to set.
     */
    fun setSeasonDisplayMode(mode: Long) {
        val anime = successState?.anime ?: return

        launchFlagWrite {
            setAnimeSeasonFlags.awaitSetDisplayMode(anime, mode)
        }
    }

    fun resetSeasonFilters(keepDownloaded: Boolean) {
        val anime = successState?.anime ?: return
        launchFlagWrite {
            setAnimeSeasonFlags.awaitResetFilters(anime, keepDownloaded)
        }
    }

    fun resetSeasonSort() {
        val anime = successState?.anime ?: return
        launchFlagWrite {
            setAnimeSeasonFlags.awaitSetSortingModeAndOrder(
                anime = anime,
                sortingMode = libraryPreferences.sortSeasonBySourceOrNumber().get(),
                sortingDirection = libraryPreferences.sortSeasonByAscendingOrDescending().get(),
            )
        }
    }

    fun setSeasonCurrentSettingsAsDefault(applyToExisting: Boolean) {
        val anime = successState?.anime ?: return

        viewModelScope.launchNonCancellable {
            libraryPreferences.setSeasonSettingsDefault(anime)
            if (applyToExisting) {
                setAnimeDefaultSeasonFlags.awaitAll()
            }
            snackbarHostState.showSnackbar(
                message = context.stringResource(AYMR.strings.season_settings_updated),
            )
        }
    }

    fun toggleSelection(
        item: EpisodeList.Item,
        selected: Boolean,
        userSelected: Boolean = false,
        fromLongPress: Boolean = false,
    ) {
        updateSelection { successState ->
            val newEpisodes = selectionController.toggleSelection(
                visibleItems = successState.processedEpisodes,
                allItems = successState.episodes,
                itemId = item.id,
                selected = selected,
                userSelected = userSelected,
                fromLongPress = fromLongPress,
                updateSelection = { value, selectedValue -> value.copy(selected = selectedValue) },
            )
            if (newEpisodes === successState.episodes) return@updateSelection successState
            successState.copy(episodes = newEpisodes)
        }
    }

    fun toggleAllSelection(selected: Boolean) {
        updateSelection { successState ->
            val newEpisodes = selectionController.toggleAllSelection(
                items = successState.episodes,
                selected = selected,
                updateSelection = { value, selectedValue -> value.copy(selected = selectedValue) },
            )
            successState.copy(episodes = newEpisodes)
        }
    }

    fun invertSelection() {
        updateSelection { successState ->
            val newEpisodes = selectionController.invertSelection(
                items = successState.episodes,
                updateSelection = { value, selectedValue -> value.copy(selected = selectedValue) },
            )
            successState.copy(episodes = newEpisodes)
        }
    }

    // Episodes list - end

    // Track sheet - start

    private fun observeTrackers() {
        val anime = successState?.anime ?: return

        viewModelScope.launch(ioDispatcher) {
            combine(
                getTracks.subscribe(anime.id).catch { logcat(LogPriority.ERROR, it) },
                trackerManager.loggedInTrackersFlow(),
            ) { animeTracks, loggedInTrackers ->
                EntryTrackingSummaryObserver.summarize(
                    tracks = animeTracks,
                    loggedInTrackers = loggedInTrackers,
                    trackId = { it.trackerId },
                    isTrackerSupported = { (it as? EnhancedAnimeTracker)?.accept(source!!) ?: true },
                )
            }
                .flowWithLifecycle(lifecycle)
                .distinctUntilChanged()
                .collectLatest { trackingSummary ->
                    updateSuccessState {
                        it.copy(
                            trackingCount = trackingSummary.trackingCount,
                            hasLoggedInTrackers = trackingSummary.hasLoggedInTrackers,
                        )
                    }
                }
        }

        viewModelScope.launch(ioDispatcher) {
            combine(
                getTracks.subscribe(anime.id).catch { logcat(LogPriority.ERROR, it) },
                trackerManager.loggedInTrackersFlow(),
            ) { animeTracks, loggedInTrackers ->
                loggedInTrackers
                    .map { service -> AnimeTrackItem(animeTracks.find { it.trackerId == service.id }, service) }
            }
                .distinctUntilChanged()
                .collectLatest { trackItems ->
                    updateAiringTime(anime, trackItems, manualFetch = false)
                }
        }
    }

    private suspend fun updateAiringTime(
        anime: Anime,
        trackItems: List<AnimeTrackItem>,
        manualFetch: Boolean,
    ) {
        val airingEpisodeData = entryRefresher.updateAiringTime(anime, trackItems, manualFetch)
        updateSuccessState { it.copy(nextAiringEpisode = airingEpisodeData) }
    }

    // Track sheet - end

    sealed interface Dialog {
        data class ChangeCategory(
            val anime: Anime,
            val initialSelection: ImmutableList<CheckboxState<Category>>,
        ) : Dialog
        data class DeleteEpisodes(val episodes: List<Episode>) : Dialog
        data class DuplicateAnime(val anime: Anime, val duplicate: Anime) : Dialog
        data class Migrate(val newAnime: Anime, val oldAnime: Anime) : Dialog
        data class SetAnimeFetchInterval(val anime: Anime) : Dialog
        data class ShowQualities(val episode: Episode, val anime: Anime, val source: AnimeSource) : Dialog
        data object ChangeAnimeSkipIntro : Dialog
        data class EpisodeSettingsSheet(val page: AllSettingsPage = AllSettingsPage.FILTER) : Dialog
        data class SeasonSettingsSheet(val page: AllSettingsPage = AllSettingsPage.FILTER) : Dialog
        data object TrackSheet : Dialog
        data object FullImages : Dialog
    }

    fun dismissDialog() {
        updateSuccessState { it.copy(dialog = null) }
    }

    fun showDeleteEpisodeDialog(episodes: List<Episode>) {
        updateSuccessState { it.copy(dialog = Dialog.DeleteEpisodes(episodes)) }
    }

    fun showSettingsDialog(page: AllSettingsPage = AllSettingsPage.FILTER) {
        updateSuccessState {
            when (it.anime.fetchType) {
                FetchType.Seasons -> it.copy(dialog = Dialog.SeasonSettingsSheet(page))
                FetchType.Episodes -> it.copy(dialog = Dialog.EpisodeSettingsSheet(page))
            }
        }
    }

    fun showTrackDialog() {
        updateSuccessState { it.copy(dialog = Dialog.TrackSheet) }
    }

    fun showImagesDialog() {
        updateSuccessState { it.copy(dialog = Dialog.FullImages) }
    }

    fun showMigrateDialog(duplicate: Anime) {
        val anime = successState?.anime ?: return
        updateSuccessState { it.copy(dialog = Dialog.Migrate(newAnime = anime, oldAnime = duplicate)) }
    }

    fun showAnimeSkipIntroDialog() {
        updateSuccessState { it.copy(dialog = Dialog.ChangeAnimeSkipIntro) }
    }

    private fun showQualitiesDialog(episode: Episode) {
        updateSuccessState { it.copy(dialog = Dialog.ShowQualities(episode, it.anime, it.source)) }
    }

    sealed interface State {
        @Immutable
        data object Loading : State

        @Immutable
        data class Success(
            val anime: Anime,
            val source: AnimeSource,
            val isFromSource: Boolean,
            val episodes: List<EpisodeList.Item>,
            val seasons: List<AnimeSeasonItem>,
            val trackingCount: Int = 0,
            val hasLoggedInTrackers: Boolean = false,
            val isRefreshingData: Boolean = false,
            val dialog: Dialog? = null,
            val hasPromptedToAddBefore: Boolean = false,
            val libraryConfirmations: Int = 0,
            val trackItems: List<AnimeTrackItem> = emptyList(),
            val nextAiringEpisode: Pair<Int, Long> = Pair(
                anime.nextEpisodeToAir,
                anime.nextEpisodeAiringAt,
            ),
            val updateContext: EntryUpdateContext? = null,
            val episodeRange: EntryNumberRange? = null,
        ) : State {

            val isListOutdated by lazy {
                val context = updateContext ?: return@lazy false
                if (isRefreshingData || anime.fetchType == FetchType.Seasons) return@lazy false
                isEntryListOutdated(autoUpdateCandidate(), anime.favorite, context)
            }

            private fun autoUpdateCandidate() = AutoUpdateCandidate(
                alwaysUpdate = anime.updateStrategy == AnimeUpdateStrategy.ALWAYS_UPDATE,
                isCompleted = anime.status == SAnime.COMPLETED.toLong(),
                hasUnviewed = episodes.any { !it.episode.seen },
                hasStarted = episodes.any { it.episode.seen },
                totalCount = episodes.size.toLong(),
                nextUpdate = anime.nextUpdate,
            )

            val processedSeasons = seasons.applySeasonFilters(anime).toList()

            val episodesBeforeRange = episodes.applyFilters(anime).toList()

            val isAnySelected by lazy { episodes.fastAny { it.selected } }

            val processedEpisodes = episodeRange?.let { range ->
                episodesBeforeRange.filter { it.episode.episodeNumber in range }
            } ?: episodesBeforeRange

            val episodeListItems = EntryListGapSeparator.withMissingCount(
                items = processedEpisodes,
                sortDescending = anime.sortDescending(),
                itemId = { it.id },
                itemNumber = { it.episode.episodeNumber },
                calculateGap = { higher, lower -> calculateEpisodeGap(higher.episode, lower.episode) },
                mapItem = { it },
                mapMissing = { id, count -> EpisodeList.MissingCount(id = id, count = count) },
            )

            val filterActive: Boolean
                get() = episodeRange != null || anime.episodesFiltered()

            val trackingAvailable: Boolean
                get() = trackItems.isNotEmpty()

            val airingEpisodeNumber: Double
                get() = nextAiringEpisode.first.toDouble()

            val airingTime: Long
                get() = nextAiringEpisode.second.times(1000L).minus(
                    Calendar.getInstance().timeInMillis,
                )
            val showPreviews: Boolean
                get() = anime.showPreviews()

            val showSummaries: Boolean
                get() = anime.showSummaries()

            /**
             * Applies the view filters to the list of episodes obtained from the database.
             * @return an observable of the list of episodes filtered and sorted.
             */
            private fun List<EpisodeList.Item>.applyFilters(anime: Anime): Sequence<EpisodeList.Item> {
                val isLocalAnime = anime.isLocal()
                val unseenFilter = anime.unseenFilter
                val downloadedFilter = anime.downloadedFilter
                val bookmarkedFilter = anime.bookmarkedFilter
                val fillermarkedFilter = anime.fillermarkedFilter
                val comparator = getEpisodeSort(anime)
                return asSequence()
                    .filter { (episode) -> applyFilter(unseenFilter) { !episode.seen } }
                    .filter { (episode) -> applyFilter(bookmarkedFilter) { episode.bookmark } }
                    .filter { (episode) -> applyFilter(fillermarkedFilter) { episode.fillermark } }
                    .filter { applyFilter(downloadedFilter) { it.isDownloaded || isLocalAnime } }
                    .sortedWith { (episode1), (episode2) ->
                        comparator.invoke(
                            episode1,
                            episode2,
                        )
                    }
            }

            private fun List<AnimeSeasonItem>.applySeasonFilters(anime: Anime): Sequence<AnimeSeasonItem> {
                val unseenFilter = anime.seasonUnseenFilter
                val downloadedFilter = anime.seasonDownloadedFilter
                val startedFilter = anime.seasonStartedFilter
                val completedFilter = anime.seasonCompletedFilter
                val bookmarkedFilter = anime.seasonBookmarkedFilter
                val fillermarkedFilter = anime.seasonFillermarkedFilter

                val comparator = getSeasonSortComparator(anime)
                    .let { if (anime.seasonSortDescending()) it.reversed() else it }
                    .thenComparator(seasonSortAlphabetically)

                return asSequence()
                    .filter { (season) -> applyFilter(unseenFilter) { !season.seen } }
                    .filter { (season) -> applyFilter(startedFilter) { season.hasStarted } }
                    .filter { (season) ->
                        applyFilter(completedFilter) { season.anime.status.toInt() == SAnime.COMPLETED }
                    }
                    .filter { (season) -> applyFilter(bookmarkedFilter) { season.hasBookmarks } }
                    .filter { (season) -> applyFilter(fillermarkedFilter) { season.hasFillermarks } }
                    .filter { applyFilter(downloadedFilter) { it.countsAsDownloaded() } }
                    .sortedWith(compareBy(comparator) { it.seasonAnime })
                    .map {
                        val itemAnime = it.seasonAnime.anime
                        AnimeSeasonItem(
                            seasonAnime = it.seasonAnime,
                            downloadCount = if (anime.seasonDownloadedOverlay) it.downloadCount else -1L,
                            unseenCount = if (anime.seasonUnseenOverlay) it.unseenCount else -1L,
                            isLocal = anime.seasonLocalOverlay && it.isLocal,
                            sourceLanguage = if (anime.seasonLangOverlay) it.sourceLanguage else "",
                            showContinueOverlay =
                            anime.seasonContinueOverlay &&
                                it.unseenCount > 0 &&
                                itemAnime.fetchType == FetchType.Episodes,
                        )
                    }
            }
        }
    }
}

@Immutable
sealed class EpisodeList {
    @Immutable
    data class MissingCount(
        val id: String,
        val count: Int,
    ) : EpisodeList()

    @Immutable
    data class Item(
        val episode: Episode,
        val downloadState: AnimeDownload.State,
        val downloadProgress: Int,
        override val selected: Boolean = false,
        val downloadProgressSource: EntryDownloadProgress? = null,
        val downloadPaused: Boolean = false,
    ) : EpisodeList(), SelectableEntryItem {
        override val id: Long
            get() = episode.id
        val isDownloaded = downloadState == AnimeDownload.State.DOWNLOADED
    }
}
