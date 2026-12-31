package eu.kanade.tachiyomi.ui.library.all

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesIntoMap
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.binding
import dev.zacsweers.metrox.viewmodel.ViewModelKey
import eu.kanade.core.preference.asState
import eu.kanade.domain.base.BasePreferences
import eu.kanade.domain.ui.AllTrackedFilterPair
import eu.kanade.domain.ui.UiPreferences
import eu.kanade.presentation.components.SEARCH_DEBOUNCE_MILLIS
import eu.kanade.presentation.entries.DownloadAction
import eu.kanade.presentation.library.components.SHEET_COVERS
import eu.kanade.presentation.util.StateViewModel
import eu.kanade.tachiyomi.data.download.anime.AnimeDownloadCache
import eu.kanade.tachiyomi.data.download.anime.AnimeDownloadManager
import eu.kanade.tachiyomi.data.download.manga.MangaDownloadCache
import eu.kanade.tachiyomi.data.download.manga.MangaDownloadManager
import eu.kanade.tachiyomi.data.track.TrackerManager
import eu.kanade.tachiyomi.di.ViewModelIoDispatcher
import eu.kanade.tachiyomi.ui.library.LibraryMedia
import eu.kanade.tachiyomi.ui.library.anime.AnimeLibraryActions
import eu.kanade.tachiyomi.ui.library.anime.AnimeLibraryItem
import eu.kanade.tachiyomi.ui.library.libraryFilterCount
import eu.kanade.tachiyomi.ui.library.manga.MangaLibraryActions
import eu.kanade.tachiyomi.ui.library.manga.MangaLibraryItem
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.distinctUntilChangedBy
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.shareIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import tachiyomi.core.common.preference.CheckboxState
import tachiyomi.core.common.preference.TriState
import tachiyomi.domain.category.anime.interactor.GetVisibleAnimeCategories
import tachiyomi.domain.category.manga.interactor.GetVisibleMangaCategories
import tachiyomi.domain.category.model.Category
import tachiyomi.domain.entries.anime.interactor.GetLibraryAnime
import tachiyomi.domain.entries.anime.model.asAnimeCover
import tachiyomi.domain.entries.manga.interactor.GetLibraryManga
import tachiyomi.domain.entries.manga.model.asMangaCover
import tachiyomi.domain.library.anime.LibraryAnime
import tachiyomi.domain.library.manga.LibraryManga
import tachiyomi.domain.library.model.LibraryDisplayMode
import tachiyomi.domain.library.model.LibraryFilter
import tachiyomi.domain.library.model.newUiDisplayMode
import tachiyomi.domain.library.service.LibraryPreferences
import tachiyomi.domain.source.anime.service.AnimeSourceManager
import tachiyomi.domain.source.manga.service.MangaSourceManager
import tachiyomi.domain.track.anime.interactor.GetTracksPerAnime
import tachiyomi.domain.track.anime.model.AnimeTrack
import tachiyomi.domain.track.manga.interactor.GetTracksPerManga
import tachiyomi.domain.track.manga.model.MangaTrack
import tachiyomi.source.local.entries.anime.isLocal
import tachiyomi.source.local.entries.manga.isLocal
import kotlin.random.Random
import tachiyomi.domain.entries.anime.model.Anime as AnimeEntry
import tachiyomi.domain.entries.manga.model.Manga as MangaEntry

@Inject
@ViewModelKey
@ContributesIntoMap(AppScope::class, binding<ViewModel>())
class AllLibraryScreenModel(
    private val getLibraryAnime: GetLibraryAnime,
    private val getLibraryManga: GetLibraryManga,
    private val getAnimeCategories: GetVisibleAnimeCategories,
    private val getMangaCategories: GetVisibleMangaCategories,
    private val getTracksPerAnime: GetTracksPerAnime,
    private val getTracksPerManga: GetTracksPerManga,
    private val animeActions: AnimeLibraryActions,
    private val mangaActions: MangaLibraryActions,
    private val preferences: BasePreferences,
    private val libraryPreferences: LibraryPreferences,
    private val uiPreferences: UiPreferences,
    private val animeSourceManager: AnimeSourceManager,
    private val mangaSourceManager: MangaSourceManager,
    private val animeDownloadManager: AnimeDownloadManager,
    private val mangaDownloadManager: MangaDownloadManager,
    private val animeDownloadCache: AnimeDownloadCache,
    private val mangaDownloadCache: MangaDownloadCache,
    private val trackerManager: TrackerManager,
    @ViewModelIoDispatcher private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) : StateViewModel<AllLibraryScreenModel.State>(State()) {

    private val lastUsedCategory = uiPreferences.lastUsedAllCategory().asState(viewModelScope)

    val portraitColumns = uiPreferences.allPortraitColumns().asState(viewModelScope)
    val landscapeColumns = uiPreferences.allLandscapeColumns().asState(viewModelScope)

    var activeCategoryIndex: Int
        get() = allCategoryIndexFor(lastUsedCategory.value, state.value.categories)
        set(value) {
            state.value.categories.getOrNull(value)?.let { lastUsedCategory.value = it.key }
        }

    init {
        viewModelScope.launch(ioDispatcher) {
            val sources = combine(
                getAnimeCategories.subscribe(),
                getMangaCategories.subscribe(),
                uiPreferences.allSorting().changes(),
                uiPreferences.allRandomSortSeed().changes(),
            ) { anime, manga, sort, seed -> LibrarySources(anime, manga, sort, seed) }
                .shareIn(this, SharingStarted.Eagerly, replay = 1)

            val tracks = combine(
                getTracksPerAnime.subscribe(),
                getTracksPerManga.subscribe(),
                trackingFilterPairFlow(),
            ) { anime, manga, filters ->
                TrackData(
                    anime = anime,
                    manga = manga,
                    animeFilter = filters.mapValues { it.value.anime },
                    mangaFilter = filters.mapValues { it.value.manga },
                )
            }
                .shareIn(this, SharingStarted.Eagerly, replay = 1)
            launch {
                combine(
                    getLibraryAnime.subscribe(),
                    getLibraryManga.subscribe(),
                    sources,
                    tracks.distinctUntilChangedBy { it.anime to it.manga },
                ) { anime, manga, source, trackData ->
                    unfilteredLibrary(anime, manga, source, trackData)
                }
                    .distinctUntilChanged()
                    .collectLatest { unfiltered ->
                        mutableState.update {
                            it.copy(
                                counts = unfiltered.chipCounts,
                                unfilteredAnimeCategoryCounts = unfiltered.countsAnime,
                                unfilteredMangaCategoryCounts = unfiltered.countsManga,
                                unfilteredCoversByCategory = unfiltered.coversByCategory,
                            )
                        }
                    }
            }

            combine(
                state.map { it.searchQuery }.distinctUntilChanged().debounce(SEARCH_DEBOUNCE_MILLIS),
                itemPreferencesFlow().flatMapLatest { prefs -> itemsFlow(prefs).map { prefs to it } },
                sources,
                tracks,
            ) { searchQuery, (prefs, items), source, trackData ->
                buildLibrary(searchQuery, prefs, items, source, trackData) to source
            }.collectLatest { (library, source) ->
                mutableState.update {
                    it.copy(
                        isLoading = false,
                        library = library,
                        animeCategories = source.animeCategories,
                        mangaCategories = source.mangaCategories,
                    )
                }
                val continueItems = continueItemsWithNext(library.itemsByCategory.values.flatten(), ::hasNextItem)
                mutableState.update { it.copy(continueItems = continueItems) }
            }
        }

        combine(
            libraryPreferences.categoryTabs().changes(),
            libraryPreferences.categoryNumberOfItems().changes(),
            libraryPreferences.showContinueViewingButton().changes(),
            libraryPreferences.libraryListSize().changes(),
        ) { tabs, count, continueButton, listRows -> HeaderPreferences(tabs, count, continueButton, listRows) }
            .onEach { header ->
                mutableState.update {
                    it.copy(
                        showCategoryTabs = header.showCategoryTabs,
                        showItemCount = header.showItemCount,
                        showContinueButton = header.showContinueButton,
                        listRows = header.listRows,
                    )
                }
            }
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

        libraryPreferences.displayMode().changes()
            .map { newUiDisplayMode(libraryPreferences.displayMode()) }
            .distinctUntilChanged()
            .onEach { mode -> mutableState.update { it.copy(displayMode = mode) } }
            .launchIn(viewModelScope)

        uiPreferences.allSorting().changes()
            .onEach { sort -> mutableState.update { it.copy(sort = sort) } }
            .launchIn(viewModelScope)

        combine(
            itemPreferencesFlow(),
            trackingFilterPairFlow(),
        ) { prefs, trackerFilters ->
            val nonDownloadedFilters = listOf(
                prefs.unviewed,
                prefs.started,
                prefs.bookmarked,
                prefs.completed,
                prefs.intervalCustom,
            )
            val trackedFilters = combinedTrackerFilterValues(
                trackerFilters.mapValues { it.value.anime },
                trackerFilters.mapValues { it.value.manga },
            )
            val activeFilters = listOf(prefs.downloaded) + nonDownloadedFilters + trackedFilters
            activeFilters.any { it != TriState.DISABLED } to libraryFilterCount(
                downloadedOnly = prefs.downloadedOnly,
                downloaded = prefs.downloaded,
                filters = nonDownloadedFilters,
                trackedFilters = trackedFilters,
            )
        }
            .distinctUntilChanged()
            .onEach { (active, count) ->
                mutableState.update { it.copy(hasActiveFilters = active, activeFilterCount = count) }
            }
            .launchIn(viewModelScope)
    }

    private fun unfilteredLibrary(
        anime: List<LibraryAnime>,
        manga: List<LibraryManga>,
        source: LibrarySources,
        trackData: TrackData,
    ): UnfilteredLibrary {
        val items = anime.map {
            AllLibraryItem.Anime(AnimeLibraryItem(it, unseenCount = it.unseenCount, sourceManager = animeSourceManager))
        } + manga.map {
            AllLibraryItem.Manga(MangaLibraryItem(it, unreadCount = it.unreadCount, sourceManager = mangaSourceManager))
        }
        val library = buildAllLibrary(
            items = items,
            animeCategories = source.animeCategories,
            mangaCategories = source.mangaCategories,
            filter = { true },
            sort = source.sort,
            trackerScores = if (source.sort.type ==
                AllLibrarySortType.TRACKER
            ) {
                trackerScores(trackData)
            } else {
                emptyMap()
            },
            randomSeed = source.randomSeed,
            matches = null,
        )
        return UnfilteredLibrary(
            countsAnime = anime.groupingBy { it.category }.eachCount(),
            countsManga = manga.groupingBy { it.category }.eachCount(),
            coversByCategory = library.itemsByCategory.mapValues { (_, itemsForCategory) ->
                itemsForCategory.asSequence()
                    .distinctBy { it.key }
                    .take(SHEET_COVERS)
                    .map { item ->
                        when (item) {
                            is AllLibraryItem.Anime -> item.item.libraryAnime.anime.asAnimeCover()
                            is AllLibraryItem.Manga -> item.item.libraryManga.manga.asMangaCover()
                        }
                    }
                    .toImmutableList()
            },
            chipCounts = chipCounts(anime.map { it.id }, manga.map { it.id }),
        )
    }

    private fun itemsFlow(prefs: ItemPreferences): Flow<List<AllLibraryItem>> {
        val dbFilter = LibraryFilter(
            filterUnread = prefs.unviewed,
            filterStarted = prefs.started,
            filterBookmarked = prefs.bookmarked,
            filterCompleted = prefs.completed,
            filterIntervalCustom = prefs.intervalCustom,
        )
        return combine(
            getLibraryAnime.subscribe(dbFilter),
            getLibraryManga.subscribe(dbFilter),
            animeDownloadCache.changes,
            mangaDownloadCache.changes,
        ) { anime, manga, _, _ ->
            anime.map { library ->
                AllLibraryItem.Anime(
                    AnimeLibraryItem(
                        library,
                        downloadCount = if (prefs.downloadBadge) {
                            animeDownloadManager.getDownloadCount(library.anime).toLong()
                        } else {
                            0
                        },
                        unseenCount = if (prefs.unviewedBadge) library.unseenCount else 0,
                        isLocal = if (prefs.localBadge) library.anime.isLocal() else false,
                        sourceLanguage = if (prefs.languageBadge) {
                            animeSourceManager.getOrStub(library.anime.source).lang
                        } else {
                            ""
                        },
                        sourceManager = animeSourceManager,
                    ),
                )
            } + manga.map { library ->
                AllLibraryItem.Manga(
                    MangaLibraryItem(
                        library,
                        downloadCount = if (prefs.downloadBadge) {
                            mangaDownloadManager.getDownloadCount(library.manga).toLong()
                        } else {
                            0
                        },
                        unreadCount = if (prefs.unviewedBadge) library.unreadCount else 0,
                        isLocal = if (prefs.localBadge) library.manga.isLocal() else false,
                        sourceLanguage = if (prefs.languageBadge) {
                            mangaSourceManager.getOrStub(library.manga.source).lang
                        } else {
                            ""
                        },
                        sourceManager = mangaSourceManager,
                    ),
                )
            }
        }
    }

    private fun buildLibrary(
        searchQuery: String?,
        prefs: ItemPreferences,
        items: List<AllLibraryItem>,
        source: LibrarySources,
        trackData: TrackData,
    ): AllLibrary {
        val trackerIdsByKey = buildMap {
            trackData.anime.forEach { (id, tracks) ->
                put(allLibraryKey(LibraryMedia.ANIME, id), tracks.map { it.trackerId })
            }
            trackData.manga.forEach { (id, tracks) ->
                put(allLibraryKey(LibraryMedia.MANGA, id), tracks.map { it.trackerId })
            }
        }
        val kept = filterAllItems(
            items = items,
            downloadFilter = effectiveDownloadFilter(prefs.downloaded, prefs.downloadedOnly),
            animeTrackerFilter = trackData.animeFilter,
            mangaTrackerFilter = trackData.mangaFilter,
            trackerIdsByKey = trackerIdsByKey,
            isDownloaded = ::isDownloaded,
        ).mapTo(HashSet()) { it.key }

        return buildAllLibrary(
            items = items,
            animeCategories = source.animeCategories,
            mangaCategories = source.mangaCategories,
            filter = { it.key in kept },
            sort = source.sort,
            trackerScores = if (source.sort.type == AllLibrarySortType.TRACKER) {
                trackerScores(trackData)
            } else {
                emptyMap()
            },
            randomSeed = source.randomSeed,
            matches = searchQuery?.let(::allSearchMatcher),
        )
    }

    private fun isDownloaded(item: AllLibraryItem): Boolean = when (item) {
        is AllLibraryItem.Anime -> {
            val anime = item.item.libraryAnime.anime
            anime.isLocal() || item.item.downloadCount > 0 || animeDownloadManager.getDownloadCount(anime) > 0
        }
        is AllLibraryItem.Manga -> {
            val manga = item.item.libraryManga.manga
            manga.isLocal() || item.item.downloadCount > 0 || mangaDownloadManager.getDownloadCount(manga) > 0
        }
    }

    private fun trackerScores(trackData: TrackData): Map<String, Double> {
        val trackers = trackerManager.getAll(
            (
                trackData.anime.values.flatten().map { it.trackerId } +
                    trackData.manga.values.flatten().map { it.trackerId }
                )
                .toSet(),
        ).associateBy { it.id }
        return buildMap {
            trackData.anime.forEach { (id, tracks) ->
                val scores = tracks.mapNotNull { trackers[it.trackerId]?.animeService?.get10PointScore(it) }
                if (scores.isNotEmpty()) put(allLibraryKey(LibraryMedia.ANIME, id), scores.average())
            }
            trackData.manga.forEach { (id, tracks) ->
                val scores = tracks.mapNotNull { trackers[it.trackerId]?.mangaService?.get10PointScore(it) }
                if (scores.isNotEmpty()) put(allLibraryKey(LibraryMedia.MANGA, id), scores.average())
            }
        }
    }

    private suspend fun hasNextItem(item: AllLibraryItem): Boolean = when (item) {
        is AllLibraryItem.Anime -> animeActions.getNextUnseenEpisode(item.item.libraryAnime.anime) != null
        is AllLibraryItem.Manga -> mangaActions.getNextUnreadChapter(item.item.libraryManga.manga) != null
    }

    private fun trackingFilterPairFlow(): Flow<Map<Long, AllTrackedFilterPair>> {
        return trackerManager.loggedInTrackersFlow().flatMapLatest { loggedInTrackers ->
            if (loggedInTrackers.isEmpty()) return@flatMapLatest flowOf(emptyMap())

            val prefFlows = loggedInTrackers.map { uiPreferences.allTrackedFilterPairChanges(it.id.toInt()) }
            combine(prefFlows) {
                loggedInTrackers.mapIndexed { index, tracker -> tracker.id to it[index] }.toMap()
            }
        }
    }

    private fun itemPreferencesFlow(): Flow<ItemPreferences> {
        return combine<Any, ItemPreferences>(
            libraryPreferences.downloadBadge().changes(),
            libraryPreferences.unreadBadge().changes(),
            libraryPreferences.localBadge().changes(),
            libraryPreferences.languageBadge().changes(),
            preferences.downloadedOnly().changes(),
            uiPreferences.allFilterDownloaded().changes(),
            uiPreferences.allFilterUnviewed().changes(),
            uiPreferences.allFilterStarted().changes(),
            uiPreferences.allFilterBookmarked().changes(),
            uiPreferences.allFilterCompleted().changes(),
            uiPreferences.allFilterIntervalCustom().changes(),
            transform = {
                ItemPreferences(
                    downloadBadge = it[0] as Boolean,
                    unviewedBadge = it[1] as Boolean,
                    localBadge = it[2] as Boolean,
                    languageBadge = it[3] as Boolean,
                    downloadedOnly = it[4] as Boolean,
                    downloaded = it[5] as TriState,
                    unviewed = it[6] as TriState,
                    started = it[7] as TriState,
                    bookmarked = it[8] as TriState,
                    completed = it[9] as TriState,
                    intervalCustom = it[10] as TriState,
                )
            },
        )
    }

    private fun launchProtected(block: suspend CoroutineScope.() -> Unit) =
        viewModelScope.launch(ioDispatcher) { withContext(NonCancellable, block) }

    fun setDisplayMode(mode: LibraryDisplayMode) {
        libraryPreferences.displayMode().set(mode)
    }

    suspend fun getNextUnseenEpisode(anime: AnimeEntry) = animeActions.getNextUnseenEpisode(anime)

    suspend fun getNextUnreadChapter(manga: MangaEntry) = mangaActions.getNextUnreadChapter(manga)

    fun showSettingsDialog(page: AllSettingsPage = AllSettingsPage.FILTER) {
        mutableState.update { it.copy(dialog = Dialog.SettingsSheet(page)) }
    }

    fun showSearchHelp() {
        mutableState.update { it.copy(dialog = Dialog.SearchHelp) }
    }

    fun closeDialog() {
        mutableState.update { it.copy(dialog = null) }
    }

    fun search(query: String?) {
        mutableState.update { it.copy(searchQuery = query) }
    }

    fun clearSelection() {
        mutableState.update { it.copy(selection = emptyList()) }
    }

    fun toggleSelection(item: AllLibraryItem) {
        mutableState.update { it.copy(selection = toggleSelection(it.selection, item)) }
    }

    fun toggleRangeSelection(item: AllLibraryItem) {
        mutableState.update {
            it.copy(selection = rangeSelection(it.selection, item, it.itemsForPage(activeCategoryIndex)))
        }
    }

    fun selectAll(index: Int) {
        mutableState.update { it.copy(selection = selectAllItems(it.selection, it.itemsForPage(index))) }
    }

    fun invertSelection(index: Int) {
        mutableState.update { it.copy(selection = invertSelection(it.selection, it.itemsForPage(index))) }
    }

    fun markViewedSelection(viewed: Boolean) {
        val split = splitByMedia(state.value.selection)
        launchProtected {
            animeActions.markSeen(split.anime, viewed)
            mangaActions.markRead(split.manga, viewed)
        }
        clearSelection()
    }

    fun runDownloadActionSelection(action: DownloadAction) {
        val split = splitByMedia(state.value.selection)
        val amount = downloadAmount(action)
        launchProtected {
            animeActions.downloadUnseenEpisodes(split.anime, amount)
            mangaActions.downloadUnreadChapters(split.manga, amount)
        }
        clearSelection()
    }

    fun openDeleteDialog() {
        val split = splitByMedia(state.value.selection)
        mutableState.update { it.copy(dialog = Dialog.Delete(split.anime, split.manga)) }
    }

    fun removeSelection(deleteFromLibrary: Boolean, deleteItems: Boolean) {
        val split = splitByMedia(state.value.selection)
        launchProtected {
            animeActions.removeAnimes(split.anime, deleteFromLibrary, deleteItems)
            mangaActions.removeMangas(split.manga, deleteFromLibrary, deleteItems)
        }
        clearSelection()
        closeDialog()
    }

    fun openChangeCategoryDialog() {
        val split = splitByMedia(state.value.selection)
        when (selectionKind(state.value.selection)) {
            SelectionKind.ANIME_ONLY -> viewModelScope.launch(ioDispatcher) {
                val categories = preselectedCategories(
                    state.value.animeCategories,
                    animeActions.getCommonCategories(split.anime),
                    animeActions.getMixCategories(split.anime),
                )
                mutableState.update {
                    it.copy(dialog = Dialog.ChangeCategory(CategoryTarget.Anime(split.anime), categories))
                }
            }
            SelectionKind.MANGA_ONLY -> viewModelScope.launch(ioDispatcher) {
                val categories = preselectedCategories(
                    state.value.mangaCategories,
                    mangaActions.getCommonCategories(split.manga),
                    mangaActions.getMixCategories(split.manga),
                )
                mutableState.update {
                    it.copy(dialog = Dialog.ChangeCategory(CategoryTarget.Manga(split.manga), categories))
                }
            }
            SelectionKind.MIXED -> Unit
        }
    }

    fun setCategories(target: CategoryTarget, include: List<Long>, exclude: List<Long>) {
        clearSelection()
        launchProtected {
            when (target) {
                is CategoryTarget.Anime -> animeActions.setCategories(target.anime, include, exclude)
                is CategoryTarget.Manga -> mangaActions.setCategories(target.manga, include, exclude)
            }
        }
    }

    suspend fun getRandomEntryForCurrentCategory(): AllLibraryItem? {
        return withContext(ioDispatcher) {
            randomEntry(state.value.itemsForPage(activeCategoryIndex), Random)
        }
    }

    sealed interface CategoryTarget {
        data class Anime(val anime: List<AnimeEntry>) : CategoryTarget
        data class Manga(val manga: List<MangaEntry>) : CategoryTarget
    }

    sealed interface Dialog {
        data class SettingsSheet(val page: AllSettingsPage) : Dialog
        data object SearchHelp : Dialog
        data class Delete(
            val anime: List<AnimeEntry>,
            val manga: List<MangaEntry>,
        ) : Dialog {
            val containsLocalEntry get() = anime.any { it.isLocal() } || manga.any { it.isLocal() }
        }
        data class ChangeCategory(
            val target: CategoryTarget,
            val initialSelection: ImmutableList<CheckboxState<Category>>,
        ) : Dialog
    }

    private data class HeaderPreferences(
        val showCategoryTabs: Boolean,
        val showItemCount: Boolean,
        val showContinueButton: Boolean,
        val listRows: Int,
    )

    @Immutable
    private data class LibrarySources(
        val animeCategories: List<Category>,
        val mangaCategories: List<Category>,
        val sort: AllLibrarySort,
        val randomSeed: Int,
    )

    @Immutable
    private data class TrackData(
        val anime: Map<Long, List<AnimeTrack>>,
        val manga: Map<Long, List<MangaTrack>>,
        val animeFilter: Map<Long, TriState>,
        val mangaFilter: Map<Long, TriState>,
    )

    private data class UnfilteredLibrary(
        val countsAnime: Map<Long, Int>,
        val countsManga: Map<Long, Int>,
        val coversByCategory: Map<String, ImmutableList<Any>>,
        val chipCounts: Map<LibraryMedia, Int>,
    )

    @Immutable
    private data class ItemPreferences(
        val downloadBadge: Boolean,
        val unviewedBadge: Boolean,
        val localBadge: Boolean,
        val languageBadge: Boolean,
        val downloadedOnly: Boolean,
        val downloaded: TriState,
        val unviewed: TriState,
        val started: TriState,
        val bookmarked: TriState,
        val completed: TriState,
        val intervalCustom: TriState,
    )

    @Immutable
    data class State(
        val isLoading: Boolean = true,
        val library: AllLibrary = AllLibrary(),
        val searchQuery: String? = null,
        val selection: List<AllLibraryItem> = emptyList(),
        val hasActiveFilters: Boolean = false,
        val activeFilterCount: Int = 0,
        val showCategoryTabs: Boolean = false,
        val showItemCount: Boolean = false,
        val showContinueButton: Boolean = false,
        val listRows: Int = 0,
        val cardOptions: CardOptions = CardOptions(
            showUnread = false,
            showDownloads = false,
            showLocal = false,
            showLanguage = false,
            showContinue = false,
        ),
        val displayMode: LibraryDisplayMode = LibraryDisplayMode.CardGrid,
        val sort: AllLibrarySort = AllLibrarySort.default,
        val continueItems: List<AllLibraryItem> = emptyList(),
        val counts: Map<LibraryMedia, Int> = emptyMap(),
        val unfilteredAnimeCategoryCounts: Map<Long, Int> = emptyMap(),
        val unfilteredMangaCategoryCounts: Map<Long, Int> = emptyMap(),
        val unfilteredCoversByCategory: Map<String, ImmutableList<Any>> = emptyMap(),
        val animeCategories: List<Category> = emptyList(),
        val mangaCategories: List<Category> = emptyList(),
        val dialog: Dialog? = null,
    ) {
        val categories: List<AllCategory> get() = library.categories

        val selectionMode = selection.isNotEmpty()

        val selectionContainsLocal: Boolean
            get() = selection.any {
                when (it) {
                    is AllLibraryItem.Anime -> it.item.libraryAnime.anime.isLocal()
                    is AllLibraryItem.Manga -> it.item.libraryManga.manga.isLocal()
                }
            }

        val continueRow: List<AllLibraryItem>
            get() = continueRow(continueItems, searchQuery, selectionMode)

        val libraryCount by lazy {
            library.itemsByCategory.values.flatten().distinctBy { it.key }.size
        }

        val isLibraryEmpty get() = libraryCount == 0

        fun itemsForPage(page: Int): List<AllLibraryItem> {
            val category = categories.getOrNull(page) ?: return emptyList()
            return library.itemsByCategory[category.key].orEmpty()
        }
    }
}
