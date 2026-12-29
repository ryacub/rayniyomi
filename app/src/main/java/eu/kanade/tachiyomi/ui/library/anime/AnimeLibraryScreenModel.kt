package eu.kanade.tachiyomi.ui.library.anime

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.util.fastAny
import androidx.compose.ui.util.fastDistinctBy
import androidx.compose.ui.util.fastFilter
import androidx.compose.ui.util.fastMap
import androidx.compose.ui.util.fastMapNotNull
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesIntoMap
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.binding
import dev.zacsweers.metrox.viewmodel.ViewModelKey
import eu.kanade.core.preference.PreferenceMutableState
import eu.kanade.core.preference.asState
import eu.kanade.core.util.fastFilterNot
import eu.kanade.core.util.fastPartition
import eu.kanade.domain.base.BasePreferences
import eu.kanade.domain.entries.anime.interactor.UpdateAnime
import eu.kanade.domain.items.episode.interactor.SetSeenStatus
import eu.kanade.domain.ui.UiPreferences
import eu.kanade.presentation.components.SEARCH_DEBOUNCE_MILLIS
import eu.kanade.presentation.entries.DownloadAction
import eu.kanade.presentation.library.components.LibraryHero
import eu.kanade.presentation.library.components.LibraryToolbarTitle
import eu.kanade.presentation.library.components.TILE_COVERS
import eu.kanade.presentation.library.components.shownTrackerScores
import eu.kanade.presentation.util.StateViewModel
import eu.kanade.tachiyomi.animesource.model.FetchType
import eu.kanade.tachiyomi.animesource.online.AnimeHttpSource
import eu.kanade.tachiyomi.data.cache.AnimeBackgroundCache
import eu.kanade.tachiyomi.data.cache.AnimeCoverCache
import eu.kanade.tachiyomi.data.download.anime.AnimeDownloadCache
import eu.kanade.tachiyomi.data.download.anime.AnimeDownloadManager
import eu.kanade.tachiyomi.data.track.TrackerManager
import eu.kanade.tachiyomi.di.ViewModelIoDispatcher
import eu.kanade.tachiyomi.ui.library.all.AllLibraryItem
import eu.kanade.tachiyomi.ui.library.all.AllSettingsPage
import eu.kanade.tachiyomi.ui.library.all.CardOptions
import eu.kanade.tachiyomi.ui.library.all.categoryNameLine
import eu.kanade.tachiyomi.ui.library.all.firstContinueWithNext
import eu.kanade.tachiyomi.ui.library.libraryFilterCount
import eu.kanade.tachiyomi.ui.library.toLibraryHero
import eu.kanade.tachiyomi.util.episode.getNextUnseen
import eu.kanade.tachiyomi.util.removeBackgrounds
import eu.kanade.tachiyomi.util.removeCovers
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.PersistentList
import kotlinx.collections.immutable.mutate
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import tachiyomi.core.common.preference.CheckboxState
import tachiyomi.core.common.preference.TriState
import tachiyomi.core.common.util.lang.compareToWithCollator
import tachiyomi.core.common.util.lang.launchIO
import tachiyomi.core.common.util.lang.launchNonCancellable
import tachiyomi.core.common.util.lang.withIOContext
import tachiyomi.domain.category.anime.interactor.GetVisibleAnimeCategories
import tachiyomi.domain.category.anime.interactor.SetAnimeCategories
import tachiyomi.domain.category.model.Category
import tachiyomi.domain.category.model.flattenForDisplay
import tachiyomi.domain.category.model.prefixedDisplayName
import tachiyomi.domain.entries.anime.interactor.GetLibraryAnime
import tachiyomi.domain.entries.anime.model.Anime
import tachiyomi.domain.entries.anime.model.AnimeUpdate
import tachiyomi.domain.entries.anime.model.asAnimeCover
import tachiyomi.domain.entries.applyFilter
import tachiyomi.domain.history.anime.interactor.GetNextEpisodes
import tachiyomi.domain.items.episode.interactor.GetEpisodesByAnimeId
import tachiyomi.domain.items.episode.model.Episode
import tachiyomi.domain.library.anime.LibraryAnime
import tachiyomi.domain.library.anime.model.AnimeLibrarySort
import tachiyomi.domain.library.anime.model.sort
import tachiyomi.domain.library.model.LibraryDisplayMode
import tachiyomi.domain.library.model.LibraryFilter
import tachiyomi.domain.library.model.shownDisplayMode
import tachiyomi.domain.library.service.LibraryPreferences
import tachiyomi.domain.source.anime.service.AnimeSourceManager
import tachiyomi.domain.track.anime.interactor.GetTracksPerAnime
import tachiyomi.domain.track.anime.model.AnimeTrack
import tachiyomi.source.local.entries.anime.isLocal
import kotlin.random.Random

/**
 * Typealias for the library anime, using the category as keys, and list of anime as values.
 */
typealias AnimeLibraryMap = Map<Category, List<AnimeLibraryItem>>

@Inject
@ViewModelKey
@ContributesIntoMap(AppScope::class, binding<ViewModel>())
class AnimeLibraryScreenModel(
    private val getLibraryAnime: GetLibraryAnime,
    private val getCategories: GetVisibleAnimeCategories,
    private val actions: AnimeLibraryActions,
    private val getTracksPerAnime: GetTracksPerAnime,
    private val preferences: BasePreferences,
    private val libraryPreferences: LibraryPreferences,
    private val uiPreferences: UiPreferences,
    private val sourceManager: AnimeSourceManager,
    private val downloadManager: AnimeDownloadManager,
    private val downloadCache: AnimeDownloadCache,
    private val trackerManager: TrackerManager,
    @ViewModelIoDispatcher private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) : StateViewModel<AnimeLibraryScreenModel.State>(State()) {

    var activeCategoryIndex: Int by libraryPreferences.lastUsedAnimeCategory().asState(
        viewModelScope,
    )

    val shownDisplayMode: StateFlow<LibraryDisplayMode> = combine(
        libraryPreferences.displayMode().changes(),
        uiPreferences.newUi().changes(),
    ) { _, newUi -> shownDisplayMode(libraryPreferences.displayMode(), newUi) }
        .stateIn(
            viewModelScope,
            SharingStarted.Eagerly,
            shownDisplayMode(libraryPreferences.displayMode(), uiPreferences.newUi().get()),
        )
    private val unsearchedLibrary = MutableStateFlow<AnimeLibraryMap>(emptyMap())
    private val portraitColumns = libraryPreferences.animePortraitColumns().asState(viewModelScope)
    private val landscapeColumns = libraryPreferences.animeLandscapeColumns().asState(viewModelScope)

    init {
        viewModelScope.launch(ioDispatcher) {
            combine(
                state.map { it.searchQuery }.distinctUntilChanged().debounce(SEARCH_DEBOUNCE_MILLIS),
                getAnimelibItemPreferencesFlow().flatMapLatest { prefs ->
                    val downloadedOnly = prefs.globalFilterDownloaded
                    val dbFilter = LibraryFilter(
                        filterUnread = prefs.filterUnseen,
                        filterStarted = prefs.filterStarted,
                        filterBookmarked = prefs.filterBookmarked,
                        filterCompleted = prefs.filterCompleted,
                        filterIntervalCustom = prefs.filterIntervalCustom,
                    )
                    getLibraryFlow(dbFilter, downloadedOnly)
                },
                getTracksPerAnime.subscribe(),
                getTrackingFilterFlow(),
            ) { searchQuery, library, tracks, trackingFilter ->
                val searchMatcher = librarySearchMatcher(searchQuery)
                val unsearched = library
                    .applyRemainingFilters(tracks, trackingFilter)
                    .applySort(tracks, trackingFilter.keys)
                unsearchedLibrary.value = unsearched
                unsearched
                    .mapValues { (_, value) ->
                        if (searchQuery != null) value.filter(searchMatcher) else value
                    }
            }
                .collectLatest {
                    mutableState.update { state ->
                        state.copy(
                            isLoading = false,
                            library = it,
                        )
                    }
                }
        }

        uiPreferences.newUi().changes()
            .flatMapLatest { newUi ->
                if (newUi) unsearchedLibrary.mapLatest { library -> heroFor(library) } else flowOf(null)
            }
            .flowOn(ioDispatcher)
            .onEach { hero -> mutableState.update { it.copy(hero = hero) } }
            .launchIn(viewModelScope)

        uiPreferences.newUi().changes()
            .flatMapLatest { newUi -> if (newUi) getLibraryAnime.subscribe(LibraryFilter()) else flowOf(emptyList()) }
            .map { animes ->
                val totals = animes.groupingBy { it.category }.eachCount()
                val covers = animes.asSequence().distinctBy { it.id }.take(TILE_COVERS)
                    .map<LibraryAnime, Any> { it.anime.asAnimeCover() }.toImmutableList()
                totals to covers
            }
            .flowOn(ioDispatcher)
            .onEach { (totals, covers) -> mutableState.update { it.copy(categoryTotals = totals, covers = covers) } }
            .launchIn(viewModelScope)

        uiPreferences.newUi().changes()
            .flatMapLatest { newUi -> if (newUi) getCategories.subscribe() else flowOf(emptyList()) }
            .onEach { categories -> mutableState.update { it.copy(allCategories = categories) } }
            .launchIn(viewModelScope)

        uiPreferences.newUi().changes()
            .flatMapLatest { newUi ->
                if (newUi) {
                    combine(
                        getTracksPerAnime.subscribe(),
                        getTrackingFilterFlow().map { it.keys }.distinctUntilChanged(),
                    ) { tracks, trackerIds -> shownTrackerScores(meanScores(tracks, trackerIds)) }
                } else {
                    flowOf(emptyMap())
                }
            }
            .flowOn(ioDispatcher)
            .onEach { scores -> mutableState.update { it.copy(trackerScores = scores) } }
            .launchIn(viewModelScope)

        combine(
            libraryPreferences.unreadBadge().changes(),
            libraryPreferences.downloadBadge().changes(),
            libraryPreferences.localBadge().changes(),
            libraryPreferences.languageBadge().changes(),
            libraryPreferences.showContinueViewingButton().changes(),
        ) { unread, downloads, local, language, continueButton ->
            CardOptions(unread, downloads, local, language, continueButton)
        }
            .onEach { options -> mutableState.update { it.copy(cardOptions = options) } }
            .launchIn(viewModelScope)

        combine(
            libraryPreferences.categoryTabs().changes(),
            libraryPreferences.categoryNumberOfItems().changes(),
        ) { a, b -> a to b }
            .onEach { (showCategoryTabs, showAnimeCount) ->
                mutableState.update { state ->
                    state.copy(
                        showCategoryTabs = showCategoryTabs,
                        showAnimeCount = showAnimeCount,
                    )
                }
            }
            .launchIn(viewModelScope)

        combine(
            getAnimelibItemPreferencesFlow(),
            getTrackingFilterFlow(),
        ) { prefs, trackFilter ->
            val activeFilters = listOf(
                prefs.filterDownloaded,
                prefs.filterUnseen,
                prefs.filterStarted,
                prefs.filterBookmarked,
                prefs.filterCompleted,
                prefs.filterIntervalCustom,
            ) + trackFilter.values
            val count = libraryFilterCount(
                prefs.globalFilterDownloaded,
                prefs.filterDownloaded,
                listOf(
                    prefs.filterUnseen,
                    prefs.filterStarted,
                    prefs.filterBookmarked,
                    prefs.filterCompleted,
                    prefs.filterIntervalCustom,
                ),
                trackFilter.values,
            )
            activeFilters.any { it != TriState.DISABLED } to count
        }
            .distinctUntilChanged()
            .onEach { (hasActiveFilters, activeFilterCount) ->
                mutableState.update { state ->
                    state.copy(hasActiveFilters = hasActiveFilters, activeFilterCount = activeFilterCount)
                }
            }
            .launchIn(viewModelScope)
    }

    /**
     * Applies filters that cannot be pushed to the DB layer:
     * - Download filter (relies on in-memory DownloadManager/DownloadCache)
     * - Tracking filters (requires in-memory tracker state)
     *
     * Filters for unseen, started, bookmarked, completed, and custom interval
     * are handled at the DB layer via [getLibraryFlow].
     */
    private suspend fun AnimeLibraryMap.applyRemainingFilters(
        trackMap: Map<Long, List<AnimeTrack>>,
        trackingFilter: Map<Long, TriState>,
    ): AnimeLibraryMap {
        val prefs = getAnimelibItemPreferencesFlow().first()
        val downloadedOnly = prefs.globalFilterDownloaded
        val filterDownloaded = if (downloadedOnly) TriState.ENABLED_IS else prefs.filterDownloaded

        val isNotLoggedInAnyTrack = trackingFilter.isEmpty()

        val excludedTracks = trackingFilter.mapNotNull { if (it.value == TriState.ENABLED_NOT) it.key else null }
        val includedTracks = trackingFilter.mapNotNull { if (it.value == TriState.ENABLED_IS) it.key else null }
        val trackFiltersIsIgnored = includedTracks.isEmpty() && excludedTracks.isEmpty()

        val filterFnDownloaded: (AnimeLibraryItem) -> Boolean = {
            applyFilter(filterDownloaded) {
                it.libraryAnime.anime.isLocal() ||
                    it.downloadCount > 0 ||
                    downloadManager.getDownloadCount(it.libraryAnime.anime) > 0
            }
        }

        val trackerIdsByEntry = trackMap.mapValues { entry -> entry.value.map { it.trackerId } }
        val filterFnTracking: (AnimeLibraryItem) -> Boolean = tracking@{ item ->
            if (isNotLoggedInAnyTrack || trackFiltersIsIgnored) return@tracking true

            val animeTracks = trackerIdsByEntry[item.libraryAnime.id].orEmpty()

            val isExcluded = excludedTracks.isNotEmpty() && animeTracks.fastAny { it in excludedTracks }
            val isIncluded = includedTracks.isEmpty() || animeTracks.fastAny { it in includedTracks }

            !isExcluded && isIncluded
        }

        val filterFn: (AnimeLibraryItem) -> Boolean = {
            filterFnDownloaded(it) &&
                filterFnTracking(it)
        }

        return mapValues { (_, value) -> value.fastFilter(filterFn) }
    }

    /** The mean 10-point score of each tracked title. A title with no score has null or NaN. */
    private fun meanScores(trackMap: Map<Long, List<AnimeTrack>>, loggedInTrackerIds: Set<Long>): Map<Long, Double?> {
        val trackerMap = trackerManager.getAll(loggedInTrackerIds).associateBy { e -> e.id }
        return trackMap.mapValues { entry ->
            when {
                entry.value.isEmpty() -> null
                else ->
                    entry.value
                        .mapNotNull { trackerMap[it.trackerId]?.animeService?.get10PointScore(it) }
                        .average()
            }
        }
    }

    private fun AnimeLibraryMap.applySort(
        trackMap: Map<Long, List<AnimeTrack>>,
        loggedInTrackerIds: Set<Long>,
    ): AnimeLibraryMap {
        val sortAlphabetically: (AnimeLibraryItem, AnimeLibraryItem) -> Int = { i1, i2 ->
            i1.sortTitle.compareToWithCollator(i2.sortTitle)
        }

        val defaultTrackerScoreSortValue = -1.0
        val trackerScores by lazy { meanScores(trackMap, loggedInTrackerIds) }

        fun AnimeLibrarySort.comparator(): Comparator<AnimeLibraryItem> = Comparator { i1, i2 ->
            when (this.type) {
                AnimeLibrarySort.Type.Alphabetical -> {
                    sortAlphabetically(i1, i2)
                }
                AnimeLibrarySort.Type.LastSeen -> {
                    i1.libraryAnime.lastSeen.compareTo(i2.libraryAnime.lastSeen)
                }
                AnimeLibrarySort.Type.LastUpdate -> {
                    i1.libraryAnime.anime.lastUpdate.compareTo(i2.libraryAnime.anime.lastUpdate)
                }
                AnimeLibrarySort.Type.UnseenCount -> when {
                    // Ensure unseen content comes first
                    i1.libraryAnime.unseenCount == i2.libraryAnime.unseenCount -> 0
                    i1.libraryAnime.unseenCount == 0L -> if (this.isAscending) 1 else -1
                    i2.libraryAnime.unseenCount == 0L -> if (this.isAscending) -1 else 1
                    else -> i1.libraryAnime.unseenCount.compareTo(i2.libraryAnime.unseenCount)
                }
                AnimeLibrarySort.Type.TotalEpisodes -> {
                    i1.libraryAnime.totalCount.compareTo(i2.libraryAnime.totalCount)
                }
                AnimeLibrarySort.Type.LatestEpisode -> {
                    i1.libraryAnime.latestUpload.compareTo(i2.libraryAnime.latestUpload)
                }
                AnimeLibrarySort.Type.EpisodeFetchDate -> {
                    i1.libraryAnime.episodeFetchedAt.compareTo(i2.libraryAnime.episodeFetchedAt)
                }
                AnimeLibrarySort.Type.DateAdded -> {
                    i1.libraryAnime.anime.dateAdded.compareTo(i2.libraryAnime.anime.dateAdded)
                }
                AnimeLibrarySort.Type.TrackerMean -> {
                    val item1Score = trackerScores[i1.libraryAnime.id] ?: defaultTrackerScoreSortValue
                    val item2Score = trackerScores[i2.libraryAnime.id] ?: defaultTrackerScoreSortValue
                    item1Score.compareTo(item2Score)
                }
                AnimeLibrarySort.Type.AiringTime -> when {
                    i1.libraryAnime.unseenCount != i2.libraryAnime.unseenCount ->
                        i1.libraryAnime.unseenCount.compareTo(i2.libraryAnime.unseenCount)
                    i1.libraryAnime.anime.nextEpisodeAiringAt == i2.libraryAnime.anime.nextEpisodeAiringAt -> 0
                    i1.libraryAnime.anime.nextEpisodeAiringAt == 0L -> if (this.isAscending) 1 else -1
                    i2.libraryAnime.anime.nextEpisodeAiringAt == 0L -> if (this.isAscending) -1 else 1
                    else -> i1.libraryAnime.anime.nextEpisodeAiringAt.compareTo(
                        i2.libraryAnime.anime.nextEpisodeAiringAt,
                    )
                }
                AnimeLibrarySort.Type.Random -> {
                    error("Why Are We Still Here? Just To Suffer?")
                }
            }
        }

        return mapValues { (key, value) ->
            if (key.sort.type == AnimeLibrarySort.Type.Random) {
                return@mapValues value.shuffled(Random(libraryPreferences.randomAnimeSortSeed().get()))
            }

            val comparator = key.sort.comparator()
                .let { if (key.sort.isAscending) it else it.reversed() }
                .thenComparator(sortAlphabetically)

            value.sortedWith(comparator)
        }
    }

    private fun getAnimelibItemPreferencesFlow(): Flow<ItemPreferences> {
        return combine<Any, ItemPreferences>(
            preferences.downloadedOnly().changes(),
            libraryPreferences.filterDownloadedAnime().changes(),
            libraryPreferences.filterUnseen().changes(),
            libraryPreferences.filterStartedAnime().changes(),
            libraryPreferences.filterBookmarkedAnime().changes(),
            libraryPreferences.filterCompletedAnime().changes(),
            libraryPreferences.filterIntervalCustom().changes(),
            transform = {
                ItemPreferences(
                    globalFilterDownloaded = it[0] as Boolean,
                    filterDownloaded = it[1] as TriState,
                    filterUnseen = it[2] as TriState,
                    filterStarted = it[3] as TriState,
                    filterBookmarked = it[4] as TriState,
                    filterCompleted = it[5] as TriState,
                    filterIntervalCustom = it[6] as TriState,
                )
            },
        )
    }

    /**
     * Get the categories and all its anime from the database with DB-layer filtering applied.
     *
     * @param dbFilter DB-level filters (unseen, started, bookmarked, completed, custom interval).
     * @param downloadedOnly Whether the global "downloaded only" setting is enabled.
     */
    private fun getLibraryFlow(dbFilter: LibraryFilter, downloadedOnly: Boolean): Flow<AnimeLibraryMap> {
        val animelibAnimesFlow = combine(
            getLibraryAnime.subscribe(dbFilter),
            downloadCache.changes,
        ) { animelibAnimeList, _ ->
            animelibAnimeList
                .map { animelibAnime ->
                    // Display mode based on user preference: take it from global library setting or category
                    AnimeLibraryItem(
                        animelibAnime,
                        downloadCount = downloadManager.getDownloadCount(animelibAnime.anime).toLong(),
                        unseenCount = animelibAnime.unseenCount,
                        isLocal = animelibAnime.anime.isLocal(),
                        sourceLanguage = sourceManager.getOrStub(animelibAnime.anime.source).lang,
                    )
                }
                .groupBy { it.libraryAnime.category }
        }

        return combine(getCategories.subscribe(), animelibAnimesFlow) { categories, animelibAnime ->
            val displayCategories = if (animelibAnime.isNotEmpty() && !animelibAnime.containsKey(0)) {
                categories.fastFilterNot { it.isSystemCategory }
            } else {
                categories
            }

            displayCategories
                .flattenForDisplay()
                .associateWith { animelibAnime[it.id].orEmpty() }
        }
    }

    /**
     * Flow of tracking filter preferences
     *
     * @return map of track id with the filter value
     */
    private fun getTrackingFilterFlow(): Flow<Map<Long, TriState>> {
        return trackerManager.loggedInTrackersFlow().flatMapLatest { loggedInTrackers ->
            if (loggedInTrackers.isEmpty()) return@flatMapLatest flowOf(emptyMap())

            val prefFlows = loggedInTrackers.map { tracker ->
                libraryPreferences.filterTrackedAnime(tracker.id.toInt()).changes()
            }
            combine(prefFlows) {
                loggedInTrackers
                    .mapIndexed { index, tracker -> tracker.id to it[index] }
                    .toMap()
            }
        }
    }

    suspend fun coverResume(anime: Anime): CoverResume {
        return coverResume(anime.fetchType == FetchType.Seasons, actions.getNextUnseenEpisode(anime))
    }

    suspend fun heroNextEpisode(): Episode? {
        val id = state.value.hero?.id ?: return null
        val anime = unsearchedLibrary.value.values.firstNotNullOfOrNull { items ->
            items.firstOrNull { it.libraryAnime.id == id }
        }?.libraryAnime?.anime ?: return null
        return actions.getNextUnseenEpisode(anime)
    }

    private suspend fun heroFor(library: AnimeLibraryMap): LibraryHero? {
        val items = library.values.flatten().map(AllLibraryItem::Anime)
        val pick = firstContinueWithNext(items) { actions.getNextUnseenEpisode(it.item.libraryAnime.anime) }
            ?: return null
        return toLibraryHero(pick.item.item, pick.next)
    }

    fun runDownloadActionSelection(action: DownloadAction) {
        val selection = state.value.selection
        val animes = selection.map { it.anime }.toList()
        when (action) {
            DownloadAction.NEXT_1_ITEM -> downloadUnseenEpisodes(animes, 1)
            DownloadAction.NEXT_5_ITEMS -> downloadUnseenEpisodes(animes, 5)
            DownloadAction.NEXT_10_ITEMS -> downloadUnseenEpisodes(animes, 10)
            DownloadAction.NEXT_25_ITEMS -> downloadUnseenEpisodes(animes, 25)
            DownloadAction.UNVIEWED_ITEMS -> downloadUnseenEpisodes(animes, null)
        }
        clearSelection()
    }

    /**
     * Queues the amount specified of unseen episodes from the list of animes given.
     *
     * @param animes the list of anime.
     * @param amount the amount to queue or null to queue all
     */
    private fun downloadUnseenEpisodes(animes: List<Anime>, amount: Int?) {
        viewModelScope.launchNonCancellable {
            actions.downloadUnseenEpisodes(animes, amount)
        }
    }

    /**
     * Marks animes' episodes seen status.
     */
    fun markSeenSelection(seen: Boolean) {
        val animes = state.value.selection.map { it.anime }
        viewModelScope.launchNonCancellable {
            actions.markSeen(animes, seen)
        }
        clearSelection()
    }

    /**
     * Remove the selected anime.
     *
     * @param animeList the list of anime to delete.
     * @param deleteFromLibrary whether to delete anime from library.
     * @param deleteEpisodes whether to delete downloaded episodes.
     */
    fun removeAnimes(animeList: List<Anime>, deleteFromLibrary: Boolean, deleteEpisodes: Boolean) {
        viewModelScope.launchNonCancellable {
            actions.removeAnimes(animeList, deleteFromLibrary, deleteEpisodes)
        }
    }

    /**
     * Bulk update categories of anime using old and new common categories.
     *
     * @param animeList the list of anime to move.
     * @param addCategories the categories to add for all animes.
     * @param removeCategories the categories to remove in all animes.
     */
    fun setAnimeCategories(
        animeList: List<Anime>,
        addCategories: List<Long>,
        removeCategories: List<Long>,
    ) {
        viewModelScope.launchNonCancellable {
            actions.setCategories(animeList, addCategories, removeCategories)
        }
    }

    fun getColumnsPreferenceForCurrentOrientation(isLandscape: Boolean): PreferenceMutableState<Int> =
        if (isLandscape) landscapeColumns else portraitColumns

    suspend fun getRandomAnimelibItemForCurrentCategory(): AnimeLibraryItem? {
        if (state.value.categories.isEmpty()) return null

        return withIOContext {
            state.value
                .getAnimelibItemsByCategoryId(state.value.categories[activeCategoryIndex].id)
                ?.randomOrNull()
        }
    }

    fun showSettingsDialog(page: AllSettingsPage = AllSettingsPage.FILTER) {
        val categories = state.value.categories
        val categoryId = (categories.getOrNull(activeCategoryIndex) ?: categories.lastOrNull())?.id ?: -1L
        mutableState.update { it.copy(dialog = Dialog.SettingsSheet(page, categoryId)) }
    }

    fun showSearchHelp() {
        mutableState.update { it.copy(dialog = Dialog.SearchHelp) }
    }

    fun clearSelection() {
        mutableState.update { it.copy(selection = persistentListOf()) }
    }

    fun toggleSelection(anime: LibraryAnime) {
        mutableState.update { state ->
            val newSelection = state.selection.mutate { list ->
                if (list.fastAny { it.id == anime.id }) {
                    list.removeAll { it.id == anime.id }
                } else {
                    list.add(anime)
                }
            }
            state.copy(selection = newSelection)
        }
    }

    /**
     * Selects all nimes between and including the given anime and the last pressed anime from the
     * same category as the given anime
     */
    fun toggleRangeSelection(anime: LibraryAnime) {
        mutableState.update { state ->
            val newSelection = state.selection.mutate { list ->
                val lastSelected = list.lastOrNull()
                if (lastSelected?.category != anime.category) {
                    list.add(anime)
                    return@mutate
                }

                val items = state.getAnimelibItemsByCategoryId(anime.category)
                    ?.fastMap { it.libraryAnime }.orEmpty()
                val lastAnimeIndex = items.indexOf(lastSelected)
                val curAnimeIndex = items.indexOf(anime)

                val selectedIds = list.mapTo(HashSet()) { it.id }
                val selectionRange = when {
                    lastAnimeIndex < curAnimeIndex -> IntRange(lastAnimeIndex, curAnimeIndex)
                    curAnimeIndex < lastAnimeIndex -> IntRange(curAnimeIndex, lastAnimeIndex)
                    // We shouldn't reach this point
                    else -> return@mutate
                }
                val newSelections = selectionRange.mapNotNull { index ->
                    items[index].takeUnless { it.id in selectedIds }
                }
                list.addAll(newSelections)
            }
            state.copy(selection = newSelection)
        }
    }

    fun selectAll(index: Int) {
        mutableState.update { state ->
            val newSelection = state.selection.mutate { list ->
                val categoryId = state.categories.getOrNull(index)?.id ?: -1
                val selectedIds = list.mapTo(HashSet()) { it.id }
                state.getAnimelibItemsByCategoryId(categoryId)
                    ?.fastMapNotNull { item ->
                        item.libraryAnime.takeUnless { it.id in selectedIds }
                    }
                    ?.let { list.addAll(it) }
            }
            state.copy(selection = newSelection)
        }
    }

    fun invertSelection(index: Int) {
        mutableState.update { state ->
            val newSelection = state.selection.mutate { list ->
                val categoryId = state.categories[index].id
                val items = state.getAnimelibItemsByCategoryId(categoryId)?.fastMap { it.libraryAnime }.orEmpty()
                val selectedIds = list.mapTo(HashSet()) { it.id }
                val (toRemove, toAdd) = items.fastPartition { it.id in selectedIds }
                val toRemoveIds = toRemove.mapTo(HashSet()) { it.id }
                list.removeAll { it.id in toRemoveIds }
                list.addAll(toAdd)
            }
            state.copy(selection = newSelection)
        }
    }

    fun search(query: String?) {
        mutableState.update { it.copy(searchQuery = query) }
    }

    fun openChangeCategoryDialog() {
        viewModelScope.launchIO {
            // Create a copy of selected anime
            val animeList = state.value.selection.map { it.anime }

            // Hide the default category because it has a different behavior than the ones from db.
            val categories = state.value.categories.filter { it.id != 0L }

            // Get indexes of the common categories to preselect.
            val common = actions.getCommonCategories(animeList)
            // Get indexes of the mix categories to preselect.
            val mix = actions.getMixCategories(animeList)
            val preselected = categories
                .map {
                    when (it) {
                        in common -> CheckboxState.State.Checked(it)
                        in mix -> CheckboxState.TriState.Exclude(it)
                        else -> CheckboxState.State.None(it)
                    }
                }
                .toImmutableList()
            mutableState.update { it.copy(dialog = Dialog.ChangeCategory(animeList, preselected)) }
        }
    }

    fun openDeleteAnimeDialog() {
        val nimeList = state.value.selection.map { it.anime }
        mutableState.update { it.copy(dialog = Dialog.DeleteAnime(nimeList)) }
    }

    fun closeDialog() {
        mutableState.update { it.copy(dialog = null) }
    }

    sealed interface Dialog {
        data class SettingsSheet(
            val page: AllSettingsPage = AllSettingsPage.FILTER,
            val categoryId: Long = -1L,
        ) : Dialog
        data object SearchHelp : Dialog
        data class ChangeCategory(
            val anime: List<Anime>,
            val initialSelection: ImmutableList<CheckboxState<Category>>,
        ) : Dialog
        data class DeleteAnime(val anime: List<Anime>) : Dialog
    }

    @Immutable
    private data class ItemPreferences(
        val globalFilterDownloaded: Boolean,
        val filterDownloaded: TriState,
        val filterUnseen: TriState,
        val filterStarted: TriState,
        val filterBookmarked: TriState,
        val filterCompleted: TriState,
        val filterIntervalCustom: TriState,
    )

    @Immutable
    data class State(
        val isLoading: Boolean = true,
        val library: AnimeLibraryMap = emptyMap(),
        val searchQuery: String? = null,
        val selection: PersistentList<LibraryAnime> = persistentListOf(),
        val hasActiveFilters: Boolean = false,
        val activeFilterCount: Int = 0,
        val showCategoryTabs: Boolean = false,
        val cardOptions: CardOptions = CardOptions(
            showUnread = false,
            showDownloads = false,
            showLocal = false,
            showLanguage = false,
            showContinue = false,
        ),
        val showAnimeCount: Boolean = false,
        val hero: LibraryHero? = null,
        val categoryTotals: Map<Long, Int> = emptyMap(),
        val covers: ImmutableList<Any> = persistentListOf(),
        val trackerScores: Map<Long, Double> = emptyMap(),
        val dialog: Dialog? = null,
        val allCategories: List<Category> = emptyList(),
    ) {
        val libraryCount by lazy {
            library.values
                .flatten()
                .fastDistinctBy { it.libraryAnime.anime.id }
                .size
        }

        val isLibraryEmpty by lazy { libraryCount == 0 }

        val selectionMode = selection.isNotEmpty()

        val categories = library.keys.toList()
        private val categoriesById = categories.associateBy { it.id }

        fun settingsCategory(dialog: Dialog.SettingsSheet): Category? =
            allCategories.firstOrNull { it.id == dialog.categoryId }
                ?: categories.firstOrNull { it.id == dialog.categoryId }

        fun getAnimelibItemsByCategoryId(categoryId: Long): List<AnimeLibraryItem>? {
            return library.firstNotNullOfOrNull { (k, v) -> v.takeIf { k.id == categoryId } }
        }

        fun getAnimelibItemsByPage(page: Int): List<AnimeLibraryItem> {
            return library.values.toTypedArray().getOrNull(page).orEmpty()
        }

        fun getAnimeCountForCategory(category: Category): Int? {
            return if (showAnimeCount || !searchQuery.isNullOrEmpty()) library[category]?.size else null
        }

        fun collectionHeader(page: Int, categoryName: String): String? = categoryNameLine(
            selectorVisible = showCategoryTabs && categories.size > 1,
            categoryCount = categories.size,
            name = categoryName,
            itemCount = getAnimelibItemsByPage(page).size,
            showCount = showAnimeCount,
        )

        fun getToolbarTitle(
            defaultTitle: String,
            defaultCategoryTitle: String,
            page: Int,
        ): LibraryToolbarTitle {
            val category = categories.getOrNull(page) ?: return LibraryToolbarTitle(defaultTitle)
            val categoryName = category.let {
                if (it.isSystemCategory) defaultCategoryTitle else it.prefixedDisplayName(categoriesById)
            }
            val title = if (showCategoryTabs) defaultTitle else categoryName
            val count = when {
                !showAnimeCount -> null
                !showCategoryTabs -> getAnimeCountForCategory(category)
                // Whole library count
                else -> libraryCount
            }

            return LibraryToolbarTitle(title, count)
        }
    }
}
