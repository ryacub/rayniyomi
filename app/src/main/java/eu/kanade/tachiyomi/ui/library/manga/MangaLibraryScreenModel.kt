package eu.kanade.tachiyomi.ui.library.manga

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
import eu.kanade.domain.entries.manga.interactor.UpdateManga
import eu.kanade.domain.items.chapter.interactor.SetReadStatus
import eu.kanade.domain.ui.UiPreferences
import eu.kanade.presentation.components.SEARCH_DEBOUNCE_MILLIS
import eu.kanade.presentation.entries.DownloadAction
import eu.kanade.presentation.library.components.LibraryHero
import eu.kanade.presentation.library.components.LibraryToolbarTitle
import eu.kanade.presentation.library.components.TILE_COVERS
import eu.kanade.presentation.library.components.shownTrackerScores
import eu.kanade.presentation.util.StateViewModel
import eu.kanade.tachiyomi.data.cache.MangaCoverCache
import eu.kanade.tachiyomi.data.download.manga.MangaDownloadCache
import eu.kanade.tachiyomi.data.download.manga.MangaDownloadManager
import eu.kanade.tachiyomi.data.track.TrackerManager
import eu.kanade.tachiyomi.di.ViewModelIoDispatcher
import eu.kanade.tachiyomi.source.online.HttpSource
import eu.kanade.tachiyomi.ui.library.all.AllLibraryItem
import eu.kanade.tachiyomi.ui.library.all.AllSettingsPage
import eu.kanade.tachiyomi.ui.library.all.CardOptions
import eu.kanade.tachiyomi.ui.library.all.categoryNameLine
import eu.kanade.tachiyomi.ui.library.all.firstContinueWithNext
import eu.kanade.tachiyomi.ui.library.libraryFilterCount
import eu.kanade.tachiyomi.ui.library.toLibraryHero
import eu.kanade.tachiyomi.util.chapter.getNextUnread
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
import tachiyomi.domain.category.manga.interactor.GetVisibleMangaCategories
import tachiyomi.domain.category.manga.interactor.SetMangaCategories
import tachiyomi.domain.category.model.Category
import tachiyomi.domain.category.model.flattenForDisplay
import tachiyomi.domain.category.model.prefixedDisplayName
import tachiyomi.domain.entries.applyFilter
import tachiyomi.domain.entries.manga.interactor.GetLibraryManga
import tachiyomi.domain.entries.manga.model.Manga
import tachiyomi.domain.entries.manga.model.MangaUpdate
import tachiyomi.domain.entries.manga.model.asMangaCover
import tachiyomi.domain.history.manga.interactor.GetNextChapters
import tachiyomi.domain.items.chapter.interactor.GetChaptersByMangaId
import tachiyomi.domain.items.chapter.model.Chapter
import tachiyomi.domain.library.manga.LibraryManga
import tachiyomi.domain.library.manga.model.MangaLibrarySort
import tachiyomi.domain.library.manga.model.sort
import tachiyomi.domain.library.model.LibraryDisplayMode
import tachiyomi.domain.library.model.LibraryFilter
import tachiyomi.domain.library.model.shownDisplayMode
import tachiyomi.domain.library.service.LibraryPreferences
import tachiyomi.domain.source.manga.service.MangaSourceManager
import tachiyomi.domain.track.manga.interactor.GetTracksPerManga
import tachiyomi.domain.track.manga.model.MangaTrack
import tachiyomi.source.local.entries.manga.isLocal
import kotlin.random.Random

/**
 * Typealias for the library manga, using the category as keys, and list of manga as values.
 */
typealias MangaLibraryMap = Map<Category, List<MangaLibraryItem>>

@Inject
@ViewModelKey
@ContributesIntoMap(AppScope::class, binding<ViewModel>())
class MangaLibraryScreenModel(
    private val getLibraryManga: GetLibraryManga,
    private val getCategories: GetVisibleMangaCategories,
    private val actions: MangaLibraryActions,
    private val getTracksPerManga: GetTracksPerManga,
    private val preferences: BasePreferences,
    private val libraryPreferences: LibraryPreferences,
    private val uiPreferences: UiPreferences,
    private val sourceManager: MangaSourceManager,
    private val downloadManager: MangaDownloadManager,
    private val downloadCache: MangaDownloadCache,
    private val trackerManager: TrackerManager,
    @ViewModelIoDispatcher private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) : StateViewModel<MangaLibraryScreenModel.State>(State()) {

    var activeCategoryIndex: Int by libraryPreferences.lastUsedMangaCategory().asState(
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
    private val unsearchedLibrary = MutableStateFlow<MangaLibraryMap>(emptyMap())
    private val portraitColumns = libraryPreferences.mangaPortraitColumns().asState(viewModelScope)
    private val landscapeColumns = libraryPreferences.mangaLandscapeColumns().asState(viewModelScope)

    init {
        viewModelScope.launch(ioDispatcher) {
            combine(
                state.map { it.searchQuery }.distinctUntilChanged().debounce(SEARCH_DEBOUNCE_MILLIS),
                getLibraryItemPreferencesFlow().flatMapLatest { prefs ->
                    val downloadedOnly = prefs.globalFilterDownloaded
                    val dbFilter = LibraryFilter(
                        filterUnread = prefs.filterUnread,
                        filterStarted = prefs.filterStarted,
                        filterBookmarked = prefs.filterBookmarked,
                        filterCompleted = prefs.filterCompleted,
                        filterIntervalCustom = prefs.filterIntervalCustom,
                    )
                    getLibraryFlow(dbFilter, downloadedOnly)
                },
                getTracksPerManga.subscribe(),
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
            .flatMapLatest { newUi -> if (newUi) getLibraryManga.subscribe(LibraryFilter()) else flowOf(emptyList()) }
            .map { mangas ->
                val totals = mangas.groupingBy { it.category }.eachCount()
                val covers = mangas.asSequence().distinctBy { it.id }.take(TILE_COVERS)
                    .map<LibraryManga, Any> { it.manga.asMangaCover() }.toImmutableList()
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
                        getTracksPerManga.subscribe(),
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
            .onEach { (showCategoryTabs, showMangaCount) ->
                mutableState.update { state ->
                    state.copy(
                        showCategoryTabs = showCategoryTabs,
                        showMangaCount = showMangaCount,
                    )
                }
            }
            .launchIn(viewModelScope)

        combine(
            getLibraryItemPreferencesFlow(),
            getTrackingFilterFlow(),
        ) { prefs, trackFilter ->
            val activeFilters = listOf(
                prefs.filterDownloaded,
                prefs.filterUnread,
                prefs.filterStarted,
                prefs.filterBookmarked,
                prefs.filterCompleted,
                prefs.filterIntervalCustom,
            ) + trackFilter.values
            val count = libraryFilterCount(
                prefs.globalFilterDownloaded,
                prefs.filterDownloaded,
                listOf(
                    prefs.filterUnread,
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
     * Filters for unread, started, bookmarked, completed, and custom interval
     * are handled at the DB layer via [getLibraryFlow].
     */
    private suspend fun MangaLibraryMap.applyRemainingFilters(
        trackMap: Map<Long, List<MangaTrack>>,
        trackingFilter: Map<Long, TriState>,
    ): MangaLibraryMap {
        val prefs = getLibraryItemPreferencesFlow().first()
        val downloadedOnly = prefs.globalFilterDownloaded
        val filterDownloaded = if (downloadedOnly) TriState.ENABLED_IS else prefs.filterDownloaded

        val isNotLoggedInAnyTrack = trackingFilter.isEmpty()

        val excludedTracks = trackingFilter.mapNotNull { if (it.value == TriState.ENABLED_NOT) it.key else null }
        val includedTracks = trackingFilter.mapNotNull { if (it.value == TriState.ENABLED_IS) it.key else null }
        val trackFiltersIsIgnored = includedTracks.isEmpty() && excludedTracks.isEmpty()

        val filterFnDownloaded: (MangaLibraryItem) -> Boolean = {
            applyFilter(filterDownloaded) {
                it.libraryManga.manga.isLocal() ||
                    it.downloadCount > 0 ||
                    downloadManager.getDownloadCount(it.libraryManga.manga) > 0
            }
        }

        val trackerIdsByEntry = trackMap.mapValues { entry -> entry.value.map { it.trackerId } }
        val filterFnTracking: (MangaLibraryItem) -> Boolean = tracking@{ item ->
            if (isNotLoggedInAnyTrack || trackFiltersIsIgnored) return@tracking true

            val mangaTracks = trackerIdsByEntry[item.libraryManga.id].orEmpty()

            val isExcluded = excludedTracks.isNotEmpty() && mangaTracks.fastAny { it in excludedTracks }
            val isIncluded = includedTracks.isEmpty() || mangaTracks.fastAny { it in includedTracks }

            !isExcluded && isIncluded
        }

        val filterFn: (MangaLibraryItem) -> Boolean = {
            filterFnDownloaded(it) &&
                filterFnTracking(it)
        }

        return mapValues { (_, value) -> value.fastFilter(filterFn) }
    }

    /** The mean 10-point score of each tracked title. A title with no score has null or NaN. */
    private fun meanScores(trackMap: Map<Long, List<MangaTrack>>, loggedInTrackerIds: Set<Long>): Map<Long, Double?> {
        val trackerMap = trackerManager.getAll(loggedInTrackerIds).associateBy { e -> e.id }
        return trackMap.mapValues { entry ->
            when {
                entry.value.isEmpty() -> null
                else ->
                    entry.value
                        .mapNotNull { trackerMap[it.trackerId]?.mangaService?.get10PointScore(it) }
                        .average()
            }
        }
    }

    private fun MangaLibraryMap.applySort(
        trackMap: Map<Long, List<MangaTrack>>,
        loggedInTrackerIds: Set<Long>,
    ): MangaLibraryMap {
        val sortAlphabetically: (MangaLibraryItem, MangaLibraryItem) -> Int = { i1, i2 ->
            i1.sortTitle.compareToWithCollator(i2.sortTitle)
        }

        val defaultTrackerScoreSortValue = -1.0
        val trackerScores by lazy { meanScores(trackMap, loggedInTrackerIds) }

        fun MangaLibrarySort.comparator(): Comparator<MangaLibraryItem> = Comparator { i1, i2 ->
            when (this.type) {
                MangaLibrarySort.Type.Alphabetical -> {
                    sortAlphabetically(i1, i2)
                }
                MangaLibrarySort.Type.LastRead -> {
                    i1.libraryManga.lastRead.compareTo(i2.libraryManga.lastRead)
                }
                MangaLibrarySort.Type.LastUpdate -> {
                    i1.libraryManga.manga.lastUpdate.compareTo(i2.libraryManga.manga.lastUpdate)
                }
                MangaLibrarySort.Type.UnreadCount -> when {
                    // Ensure unread content comes first
                    i1.libraryManga.unreadCount == i2.libraryManga.unreadCount -> 0
                    i1.libraryManga.unreadCount == 0L -> if (this.isAscending) 1 else -1
                    i2.libraryManga.unreadCount == 0L -> if (this.isAscending) -1 else 1
                    else -> i1.libraryManga.unreadCount.compareTo(i2.libraryManga.unreadCount)
                }
                MangaLibrarySort.Type.TotalChapters -> {
                    i1.libraryManga.totalChapters.compareTo(i2.libraryManga.totalChapters)
                }
                MangaLibrarySort.Type.LatestChapter -> {
                    i1.libraryManga.latestUpload.compareTo(i2.libraryManga.latestUpload)
                }
                MangaLibrarySort.Type.ChapterFetchDate -> {
                    i1.libraryManga.chapterFetchedAt.compareTo(i2.libraryManga.chapterFetchedAt)
                }
                MangaLibrarySort.Type.DateAdded -> {
                    i1.libraryManga.manga.dateAdded.compareTo(i2.libraryManga.manga.dateAdded)
                }
                MangaLibrarySort.Type.TrackerMean -> {
                    val item1Score = trackerScores[i1.libraryManga.id] ?: defaultTrackerScoreSortValue
                    val item2Score = trackerScores[i2.libraryManga.id] ?: defaultTrackerScoreSortValue
                    item1Score.compareTo(item2Score)
                }
                MangaLibrarySort.Type.Random -> {
                    error("Why Are We Still Here? Just To Suffer?")
                }
            }
        }

        return mapValues { (key, value) ->
            if (key.sort.type == MangaLibrarySort.Type.Random) {
                return@mapValues value.shuffled(Random(libraryPreferences.randomMangaSortSeed().get()))
            }

            val comparator = key.sort.comparator()
                .let { if (key.sort.isAscending) it else it.reversed() }
                .thenComparator(sortAlphabetically)

            value.sortedWith(comparator)
        }
    }

    private fun getLibraryItemPreferencesFlow(): Flow<ItemPreferences> {
        return combine<Any, ItemPreferences>(
            preferences.downloadedOnly().changes(),
            libraryPreferences.filterDownloadedManga().changes(),
            libraryPreferences.filterUnread().changes(),
            libraryPreferences.filterStartedManga().changes(),
            libraryPreferences.filterBookmarkedManga().changes(),
            libraryPreferences.filterCompletedManga().changes(),
            libraryPreferences.filterIntervalCustom().changes(),
        ) {
            ItemPreferences(
                globalFilterDownloaded = it[0] as Boolean,
                filterDownloaded = it[1] as TriState,
                filterUnread = it[2] as TriState,
                filterStarted = it[3] as TriState,
                filterBookmarked = it[4] as TriState,
                filterCompleted = it[5] as TriState,
                filterIntervalCustom = it[6] as TriState,
            )
        }
    }

    /**
     * Get the categories and all its manga from the database with DB-layer filtering applied.
     *
     * @param dbFilter DB-level filters (unread, started, bookmarked, completed, custom interval).
     * @param downloadedOnly Whether the global "downloaded only" setting is enabled.
     */
    private fun getLibraryFlow(dbFilter: LibraryFilter, downloadedOnly: Boolean): Flow<MangaLibraryMap> {
        val libraryMangasFlow = combine(
            getLibraryManga.subscribe(dbFilter),
            downloadCache.changes,
        ) { libraryMangaList, _ ->
            libraryMangaList
                .map { libraryManga ->
                    // Display mode based on user preference: take it from global library setting or category
                    MangaLibraryItem(
                        libraryManga,
                        downloadCount = downloadManager.getDownloadCount(libraryManga.manga).toLong(),
                        unreadCount = libraryManga.unreadCount,
                        isLocal = libraryManga.manga.isLocal(),
                        sourceLanguage = sourceManager.getOrStub(libraryManga.manga.source).lang,
                    )
                }
                .groupBy { it.libraryManga.category }
        }

        return combine(getCategories.subscribe(), libraryMangasFlow) { categories, libraryManga ->
            val displayCategories = if (libraryManga.isNotEmpty() && !libraryManga.containsKey(0)) {
                categories.fastFilterNot { it.isSystemCategory }
            } else {
                categories
            }

            displayCategories
                .flattenForDisplay()
                .associateWith { libraryManga[it.id].orEmpty() }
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
                libraryPreferences.filterTrackedManga(tracker.id.toInt()).changes()
            }
            combine(prefFlows) {
                loggedInTrackers
                    .mapIndexed { index, tracker -> tracker.id to it[index] }
                    .toMap()
            }
        }
    }

    suspend fun getNextUnreadChapter(manga: Manga): Chapter? = actions.getNextUnreadChapter(manga)

    suspend fun heroNextChapter(): Chapter? {
        val id = state.value.hero?.id ?: return null
        val manga = unsearchedLibrary.value.values.firstNotNullOfOrNull { items ->
            items.firstOrNull { it.libraryManga.id == id }
        }?.libraryManga?.manga ?: return null
        return actions.getNextUnreadChapter(manga)
    }

    private suspend fun heroFor(library: MangaLibraryMap): LibraryHero? {
        val items = library.values.flatten().map(AllLibraryItem::Manga)
        val pick = firstContinueWithNext(items) { actions.getNextUnreadChapter(it.item.libraryManga.manga) }
            ?: return null
        return toLibraryHero(pick.item.item, pick.next)
    }

    fun runDownloadActionSelection(action: DownloadAction) {
        val selection = state.value.selection
        val mangas = selection.map { it.manga }.toList()
        when (action) {
            DownloadAction.NEXT_1_ITEM -> downloadUnreadChapters(mangas, 1)
            DownloadAction.NEXT_5_ITEMS -> downloadUnreadChapters(mangas, 5)
            DownloadAction.NEXT_10_ITEMS -> downloadUnreadChapters(mangas, 10)
            DownloadAction.NEXT_25_ITEMS -> downloadUnreadChapters(mangas, 25)
            DownloadAction.UNVIEWED_ITEMS -> downloadUnreadChapters(mangas, null)
        }
        clearSelection()
    }

    /**
     * Queues the amount specified of unread chapters from the list of mangas given.
     *
     * @param mangas the list of manga.
     * @param amount the amount to queue or null to queue all
     */
    private fun downloadUnreadChapters(mangas: List<Manga>, amount: Int?) {
        viewModelScope.launchNonCancellable {
            actions.downloadUnreadChapters(mangas, amount)
        }
    }

    /**
     * Marks mangas' chapters read status.
     */
    fun markReadSelection(read: Boolean) {
        val mangas = state.value.selection.map { it.manga }
        viewModelScope.launchNonCancellable {
            actions.markRead(mangas, read)
        }
        clearSelection()
    }

    /**
     * Remove the selected manga.
     *
     * @param mangaList the list of manga to delete.
     * @param deleteFromLibrary whether to delete manga from library.
     * @param deleteChapters whether to delete downloaded chapters.
     */
    fun removeMangas(mangaList: List<Manga>, deleteFromLibrary: Boolean, deleteChapters: Boolean) {
        viewModelScope.launchNonCancellable {
            actions.removeMangas(mangaList, deleteFromLibrary, deleteChapters)
        }
    }

    /**
     * Bulk update categories of manga using old and new common categories.
     *
     * @param mangaList the list of manga to move.
     * @param addCategories the categories to add for all mangas.
     * @param removeCategories the categories to remove in all mangas.
     */
    fun setMangaCategories(
        mangaList: List<Manga>,
        addCategories: List<Long>,
        removeCategories: List<Long>,
    ) {
        viewModelScope.launchNonCancellable {
            actions.setCategories(mangaList, addCategories, removeCategories)
        }
    }

    fun getColumnsPreferenceForCurrentOrientation(isLandscape: Boolean): PreferenceMutableState<Int> =
        if (isLandscape) landscapeColumns else portraitColumns

    suspend fun getRandomLibraryItemForCurrentCategory(): MangaLibraryItem? {
        if (state.value.categories.isEmpty()) return null

        return withIOContext {
            state.value
                .getLibraryItemsByCategoryId(state.value.categories[activeCategoryIndex].id)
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

    fun toggleSelection(manga: LibraryManga) {
        mutableState.update { state ->
            val newSelection = state.selection.mutate { list ->
                if (list.fastAny { it.id == manga.id }) {
                    list.removeAll { it.id == manga.id }
                } else {
                    list.add(manga)
                }
            }
            state.copy(selection = newSelection)
        }
    }

    /**
     * Selects all mangas between and including the given manga and the last pressed manga from the
     * same category as the given manga
     */
    fun toggleRangeSelection(manga: LibraryManga) {
        mutableState.update { state ->
            val newSelection = state.selection.mutate { list ->
                val lastSelected = list.lastOrNull()
                if (lastSelected?.category != manga.category) {
                    list.add(manga)
                    return@mutate
                }

                val items = state.getLibraryItemsByCategoryId(manga.category)
                    ?.fastMap { it.libraryManga }.orEmpty()
                val lastMangaIndex = items.indexOf(lastSelected)
                val curMangaIndex = items.indexOf(manga)

                val selectedIds = list.mapTo(HashSet()) { it.id }
                val selectionRange = when {
                    lastMangaIndex < curMangaIndex -> IntRange(lastMangaIndex, curMangaIndex)
                    curMangaIndex < lastMangaIndex -> IntRange(curMangaIndex, lastMangaIndex)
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
                state.getLibraryItemsByCategoryId(categoryId)
                    ?.fastMapNotNull { item ->
                        item.libraryManga.takeUnless { it.id in selectedIds }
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
                val items = state.getLibraryItemsByCategoryId(categoryId)?.fastMap { it.libraryManga }.orEmpty()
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
            // Create a copy of selected manga
            val mangaList = state.value.selection.map { it.manga }

            // Hide the default category because it has a different behavior than the ones from db.
            val categories = state.value.categories.filter { it.id != 0L }

            // Get indexes of the common categories to preselect.
            val common = actions.getCommonCategories(mangaList)
            // Get indexes of the mix categories to preselect.
            val mix = actions.getMixCategories(mangaList)
            val preselected = categories
                .map {
                    when (it) {
                        in common -> CheckboxState.State.Checked(it)
                        in mix -> CheckboxState.TriState.Exclude(it)
                        else -> CheckboxState.State.None(it)
                    }
                }
                .toImmutableList()
            mutableState.update { it.copy(dialog = Dialog.ChangeCategory(mangaList, preselected)) }
        }
    }

    fun openDeleteMangaDialog() {
        val mangaList = state.value.selection.map { it.manga }
        mutableState.update { it.copy(dialog = Dialog.DeleteManga(mangaList)) }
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
            val manga: List<Manga>,
            val initialSelection: ImmutableList<CheckboxState<Category>>,
        ) : Dialog
        data class DeleteManga(val manga: List<Manga>) : Dialog
    }

    @Immutable
    private data class ItemPreferences(
        val globalFilterDownloaded: Boolean,
        val filterDownloaded: TriState,
        val filterUnread: TriState,
        val filterStarted: TriState,
        val filterBookmarked: TriState,
        val filterCompleted: TriState,
        val filterIntervalCustom: TriState,
    )

    @Immutable
    data class State(
        val isLoading: Boolean = true,
        val library: MangaLibraryMap = emptyMap(),
        val searchQuery: String? = null,
        val selection: PersistentList<LibraryManga> = persistentListOf(),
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
        val showMangaCount: Boolean = false,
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
                .fastDistinctBy { it.libraryManga.manga.id }
                .size
        }

        val isLibraryEmpty by lazy { libraryCount == 0 }

        val selectionMode = selection.isNotEmpty()

        val categories = library.keys.toList()
        private val categoriesById = categories.associateBy { it.id }

        fun settingsCategory(dialog: Dialog.SettingsSheet): Category? =
            allCategories.firstOrNull { it.id == dialog.categoryId }
                ?: categories.firstOrNull { it.id == dialog.categoryId }

        fun getLibraryItemsByCategoryId(categoryId: Long): List<MangaLibraryItem>? {
            return library.firstNotNullOfOrNull { (k, v) -> v.takeIf { k.id == categoryId } }
        }

        fun getLibraryItemsByPage(page: Int): List<MangaLibraryItem> {
            return library.values.toTypedArray().getOrNull(page).orEmpty()
        }

        fun getMangaCountForCategory(category: Category): Int? {
            return if (showMangaCount || !searchQuery.isNullOrEmpty()) library[category]?.size else null
        }

        fun collectionHeader(page: Int, categoryName: String): String? = categoryNameLine(
            selectorVisible = showCategoryTabs && categories.size > 1,
            categoryCount = categories.size,
            name = categoryName,
            itemCount = getLibraryItemsByPage(page).size,
            showCount = showMangaCount,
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
                !showMangaCount -> null
                !showCategoryTabs -> getMangaCountForCategory(category)
                // Whole library count
                else -> libraryCount
            }

            return LibraryToolbarTitle(title, count)
        }
    }
}
