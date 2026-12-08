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
import eu.kanade.domain.ui.UiPreferences
import eu.kanade.presentation.components.SEARCH_DEBOUNCE_MILLIS
import eu.kanade.presentation.util.StateViewModel
import eu.kanade.tachiyomi.data.download.anime.AnimeDownloadCache
import eu.kanade.tachiyomi.data.download.anime.AnimeDownloadManager
import eu.kanade.tachiyomi.data.download.manga.MangaDownloadCache
import eu.kanade.tachiyomi.data.download.manga.MangaDownloadManager
import eu.kanade.tachiyomi.data.track.TrackerManager
import eu.kanade.tachiyomi.di.ViewModelIoDispatcher
import eu.kanade.tachiyomi.ui.library.LibraryMedia
import eu.kanade.tachiyomi.ui.library.anime.AnimeLibraryItem
import eu.kanade.tachiyomi.ui.library.manga.MangaLibraryItem
import eu.kanade.tachiyomi.util.chapter.getNextUnread
import eu.kanade.tachiyomi.util.episode.getNextUnseen
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import tachiyomi.core.common.preference.Preference
import tachiyomi.core.common.preference.TriState
import tachiyomi.domain.category.anime.interactor.GetVisibleAnimeCategories
import tachiyomi.domain.category.manga.interactor.GetVisibleMangaCategories
import tachiyomi.domain.category.model.Category
import tachiyomi.domain.entries.anime.interactor.GetLibraryAnime
import tachiyomi.domain.entries.manga.interactor.GetLibraryManga
import tachiyomi.domain.items.chapter.interactor.GetChaptersByMangaId
import tachiyomi.domain.items.episode.interactor.GetEpisodesByAnimeId
import tachiyomi.domain.library.model.LibraryFilter
import tachiyomi.domain.library.service.LibraryPreferences
import tachiyomi.domain.source.anime.service.AnimeSourceManager
import tachiyomi.domain.source.manga.service.MangaSourceManager
import tachiyomi.domain.track.anime.interactor.GetTracksPerAnime
import tachiyomi.domain.track.manga.interactor.GetTracksPerManga
import tachiyomi.source.local.entries.anime.isLocal
import tachiyomi.source.local.entries.manga.isLocal

private const val CONTINUE_LOOKUP_LIMIT = 15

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
    private val getEpisodesByAnimeId: GetEpisodesByAnimeId,
    private val getChaptersByMangaId: GetChaptersByMangaId,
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

            val tracks = combine(
                getTracksPerAnime.subscribe(),
                getTracksPerManga.subscribe(),
                trackingFilterFlow(uiPreferences::allFilterTrackedAnime),
                trackingFilterFlow(uiPreferences::allFilterTrackedManga),
            ) { anime, manga, animeFilter, mangaFilter -> TrackData(anime, manga, animeFilter, mangaFilter) }

            combine(
                state.map { it.searchQuery }.distinctUntilChanged().debounce(SEARCH_DEBOUNCE_MILLIS),
                itemPreferencesFlow().flatMapLatest { prefs -> itemsFlow(prefs).map { prefs to it } },
                sources,
                tracks,
            ) { searchQuery, (prefs, items), source, trackData ->
                buildLibrary(searchQuery, prefs, items, source, trackData)
            }.collectLatest { library ->
                mutableState.update { it.copy(isLoading = false, library = library) }
                val continueItems = verifyContinueRow(library.itemsByCategory.values.flatten())
                mutableState.update { it.copy(continueItems = continueItems) }
            }
        }

        combine(
            libraryPreferences.categoryTabs().changes(),
            libraryPreferences.categoryNumberOfItems().changes(),
        ) { tabs, count -> tabs to count }
            .onEach { (showCategoryTabs, showItemCount) ->
                mutableState.update {
                    it.copy(showCategoryTabs = showCategoryTabs, showItemCount = showItemCount)
                }
            }
            .launchIn(viewModelScope)

        combine(
            itemPreferencesFlow(),
            trackingFilterFlow(uiPreferences::allFilterTrackedAnime),
            trackingFilterFlow(uiPreferences::allFilterTrackedManga),
        ) { prefs, animeFilter, mangaFilter ->
            (prefs.activeFilters + animeFilter.values + mangaFilter.values).any { it != TriState.DISABLED }
        }
            .distinctUntilChanged()
            .onEach { active -> mutableState.update { it.copy(hasActiveFilters = active) } }
            .launchIn(viewModelScope)

        combine(getLibraryAnime.subscribe(), getLibraryManga.subscribe()) { anime, manga ->
            chipCounts(anime.map { it.id }, manga.map { it.id })
        }
            .distinctUntilChanged()
            .onEach { counts -> mutableState.update { it.copy(counts = counts) } }
            .launchIn(viewModelScope)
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

    private suspend fun verifyContinueRow(items: List<AllLibraryItem>): List<AllLibraryItem> {
        val result = mutableListOf<AllLibraryItem>()
        var lookups = 0
        for (candidate in continueCandidates(items)) {
            if (result.size >= CONTINUE_ROW_LIMIT || lookups >= CONTINUE_LOOKUP_LIMIT) break
            lookups++
            if (hasNextItem(candidate)) result += candidate
        }
        return result
    }

    private suspend fun hasNextItem(item: AllLibraryItem): Boolean = when (item) {
        is AllLibraryItem.Anime -> {
            val anime = item.item.libraryAnime.anime
            getEpisodesByAnimeId.await(anime.id).getNextUnseen(anime, animeDownloadManager) != null
        }
        is AllLibraryItem.Manga -> {
            val manga = item.item.libraryManga.manga
            getChaptersByMangaId.await(manga.id, applyScanlatorFilter = true)
                .getNextUnread(manga, mangaDownloadManager) != null
        }
    }

    private fun trackingFilterFlow(filterFor: (Int) -> Preference<TriState>): Flow<Map<Long, TriState>> {
        return trackerManager.loggedInTrackersFlow().flatMapLatest { loggedInTrackers ->
            if (loggedInTrackers.isEmpty()) return@flatMapLatest flowOf(emptyMap())

            val prefFlows = loggedInTrackers.map { filterFor(it.id.toInt()).changes() }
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

    fun showSettingsDialog() {
        mutableState.update { it.copy(dialog = Dialog.SettingsSheet) }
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

    sealed interface Dialog {
        data object SettingsSheet : Dialog
        data object SearchHelp : Dialog
    }

    @Immutable
    private data class LibrarySources(
        val animeCategories: List<Category>,
        val mangaCategories: List<Category>,
        val sort: AllLibrarySort,
        val randomSeed: Int,
    )

    @Immutable
    private data class TrackData(
        val anime: Map<Long, List<tachiyomi.domain.track.anime.model.AnimeTrack>>,
        val manga: Map<Long, List<tachiyomi.domain.track.manga.model.MangaTrack>>,
        val animeFilter: Map<Long, TriState>,
        val mangaFilter: Map<Long, TriState>,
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
    ) {
        val activeFilters get() = listOf(downloaded, unviewed, started, bookmarked, completed, intervalCustom)
    }

    @Immutable
    data class State(
        val isLoading: Boolean = true,
        val library: AllLibrary = AllLibrary(),
        val searchQuery: String? = null,
        val selection: List<AllLibraryItem> = emptyList(),
        val hasActiveFilters: Boolean = false,
        val showCategoryTabs: Boolean = false,
        val showItemCount: Boolean = false,
        val continueItems: List<AllLibraryItem> = emptyList(),
        val counts: Map<LibraryMedia, Int> = emptyMap(),
        val dialog: Dialog? = null,
    ) {
        val categories: List<AllCategory> get() = library.categories

        val selectionMode = selection.isNotEmpty()

        val continueRow: List<AllLibraryItem>
            get() = continueRow(continueItems, searchQuery, selectionMode) { true }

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
