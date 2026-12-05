package eu.kanade.tachiyomi.ui.browse.globalsearch

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.produceState
import androidx.lifecycle.viewModelScope
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Assisted
import dev.zacsweers.metro.AssistedFactory
import dev.zacsweers.metro.AssistedInject
import dev.zacsweers.metro.ContributesIntoMap
import dev.zacsweers.metrox.viewmodel.ManualViewModelAssistedFactory
import dev.zacsweers.metrox.viewmodel.ManualViewModelAssistedFactoryKey
import eu.kanade.domain.entries.anime.model.toDomainAnime
import eu.kanade.domain.entries.manga.model.toDomainManga
import eu.kanade.domain.source.anime.interactor.GetAnimeIncognitoState
import eu.kanade.domain.source.model.RecentSearches
import eu.kanade.domain.source.service.SourcePreferences
import eu.kanade.presentation.util.StateViewModel
import eu.kanade.tachiyomi.animesource.AnimeSource
import eu.kanade.tachiyomi.di.ViewModelSearchDispatcher
import eu.kanade.tachiyomi.extension.anime.AnimeExtensionManager
import eu.kanade.tachiyomi.extension.manga.MangaExtensionManager
import eu.kanade.tachiyomi.source.MangaSource
import eu.kanade.tachiyomi.ui.browse.common.search.SearchRequestCoordinator
import kotlinx.collections.immutable.PersistentMap
import kotlinx.collections.immutable.persistentMapOf
import kotlinx.collections.immutable.toPersistentMap
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import tachiyomi.core.common.preference.toggle
import tachiyomi.data.source.anime.AnimeSourceGateway
import tachiyomi.data.source.manga.MangaSourceGateway
import tachiyomi.domain.entries.anime.interactor.GetAnime
import tachiyomi.domain.entries.anime.interactor.NetworkToLocalAnime
import tachiyomi.domain.entries.anime.model.Anime
import tachiyomi.domain.entries.manga.interactor.GetManga
import tachiyomi.domain.entries.manga.interactor.NetworkToLocalManga
import tachiyomi.domain.entries.manga.model.Manga
import tachiyomi.domain.source.anime.service.AnimeSourceManager
import tachiyomi.domain.source.manga.service.MangaSourceManager

@AssistedInject
open class GlobalSearchScreenModel(
    @Assisted private val initialQuery: String,
    @Assisted private val initialExtensionFilter: String?,
    @Assisted startMedia: GlobalSearchMedia,
    private val sourcePreferences: SourcePreferences,
    private val animeSourceManager: AnimeSourceManager,
    private val mangaSourceManager: MangaSourceManager,
    private val animeExtensionManager: AnimeExtensionManager,
    private val mangaExtensionManager: MangaExtensionManager,
    private val networkToLocalAnime: NetworkToLocalAnime,
    private val networkToLocalManga: NetworkToLocalManga,
    private val getAnime: GetAnime,
    private val getManga: GetManga,
    private val getIncognitoState: GetAnimeIncognitoState,
    @ViewModelSearchDispatcher private val searchDispatcher: CoroutineDispatcher = Dispatchers.IO.limitedParallelism(5),
) : StateViewModel<GlobalSearchScreenModel.State>(State(searchQuery = initialQuery, media = startMedia)) {

    @AssistedFactory
    @ManualViewModelAssistedFactoryKey
    @ContributesIntoMap(AppScope::class)
    fun interface Factory : ManualViewModelAssistedFactory {
        fun create(
            @Assisted initialQuery: String,
            @Assisted initialExtensionFilter: String?,
            @Assisted startMedia: GlobalSearchMedia,
        ): GlobalSearchScreenModel
    }

    private val requestCoordinator = SearchRequestCoordinator()
    private var searchJob: Job? = null

    private val enabledLanguages = sourcePreferences.enabledLanguages().get()
    private val disabledAnimeSources = sourcePreferences.disabledAnimeSources().get()
    private val disabledMangaSources = sourcePreferences.disabledMangaSources().get()
    private val pinnedAnimeSources = sourcePreferences.pinnedAnimeSources().get()
    private val pinnedMangaSources = sourcePreferences.pinnedMangaSources().get()

    private val recentSearches = sourcePreferences.recentGlobalSearches()
    private val countedThisOpening = mutableSetOf<String>()

    private val extensionFilter = initialExtensionFilter
    private var started = false

    private var lastQuery: String? = null
    private var lastSourceFilter: GlobalSearchSourceFilter? = null
    private var lastMedia: GlobalSearchMedia? = null

    init {
        viewModelScope.launch {
            sourcePreferences.globalSearchFilterState().changes().collectLatest { onlyShowHasResults ->
                mutableState.update { it.copy(onlyShowHasResults = onlyShowHasResults) }
            }
        }
    }

    fun start() {
        if (started) return
        started = true

        if (initialQuery.isNotBlank() || !initialExtensionFilter.isNullOrBlank()) {
            if (initialExtensionFilter != null) {
                setSourceFilter(GlobalSearchSourceFilter.All)
            }
            search()
        }
    }

    @Composable
    fun animeState(initialAnime: Anime): androidx.compose.runtime.State<Anime> {
        return produceState(initialValue = initialAnime) {
            getAnime.subscribe(initialAnime.url, initialAnime.source)
                .filterNotNull()
                .collectLatest { anime ->
                    value = anime
                }
        }
    }

    @Composable
    fun mangaState(initialManga: Manga): androidx.compose.runtime.State<Manga> {
        return produceState(initialValue = initialManga) {
            getManga.subscribe(initialManga.url, initialManga.source)
                .filterNotNull()
                .collectLatest { manga ->
                    value = manga
                }
        }
    }

    protected open fun savesRecentSearches(): Boolean = true

    protected open fun now(): Long = System.currentTimeMillis()

    protected open fun sortComparator(items: Map<SearchSource, SearchResult>): Comparator<SearchSource> {
        return compareBy<SearchSource>(
            { items[it]?.hasResults != true },
            { !isPinned(it) },
            { "${it.name.lowercase()} (${it.lang})" },
            { it.media },
            { it.id },
        )
    }

    protected open fun isPinned(source: SearchSource): Boolean {
        return when (source) {
            is SearchSource.Anime -> "${source.id}" in pinnedAnimeSources
            is SearchSource.Manga -> "${source.id}" in pinnedMangaSources
        }
    }

    open fun getEnabledSources(media: GlobalSearchMedia): List<SearchSource> {
        val onlyPinned = state.value.sourceFilter == GlobalSearchSourceFilter.PinnedOnly
        val sources = buildList {
            if (media != GlobalSearchMedia.MANGA) {
                animeSourceManager.getCatalogueSources()
                    .filter { it.lang in enabledLanguages && "${it.id}" !in disabledAnimeSources }
                    .mapTo(this) { SearchSource.Anime(it) }
            }
            if (media != GlobalSearchMedia.ANIME) {
                mangaSourceManager.getAll()
                    .filter { it.lang in enabledLanguages && "${it.id}" !in disabledMangaSources }
                    .mapTo(this) { SearchSource.Manga(it) }
            }
        }
        return sources
            .filter { !onlyPinned || isPinned(it) }
            .sortedWith(sortComparator(emptyMap()))
    }

    private fun getSelectedSources(): List<SearchSource> {
        val media = state.value.media
        val enabledSources = getEnabledSources(media)

        val filter = extensionFilter
        if (filter.isNullOrEmpty()) {
            return enabledSources
        }

        val extensionSources = buildList {
            if (media != GlobalSearchMedia.MANGA) {
                animeExtensionManager.installedExtensionsFlow.value
                    .filter { it.pkgName == filter }
                    .flatMap { it.sources }
                    .mapTo(this) { SearchSource.Anime(it) }
            }
            if (media != GlobalSearchMedia.ANIME) {
                mangaExtensionManager.installedExtensionsFlow.value
                    .filter { it.pkgName == filter }
                    .flatMap { it.sources }
                    .filterIsInstance<MangaSource>()
                    .mapTo(this) { SearchSource.Manga(it) }
            }
        }
        return enabledSources.filter { it in extensionSources }
    }

    fun updateSearchQuery(query: String?) {
        mutableState.update { it.copy(searchQuery = query) }
    }

    fun setSourceFilter(filter: GlobalSearchSourceFilter) {
        mutableState.update { it.copy(sourceFilter = filter) }
        search()
    }

    fun setMedia(media: GlobalSearchMedia) {
        mutableState.update { it.copy(media = media) }
        search()
    }

    fun toggleFilterResults() {
        sourcePreferences.globalSearchFilterState().toggle()
    }

    fun search() {
        val query = state.value.searchQuery
        val sourceFilter = state.value.sourceFilter
        val media = state.value.media

        if (query.isNullOrBlank()) return
        val sameQuery = this.lastQuery == query
        if (sameQuery && this.lastSourceFilter == sourceFilter && this.lastMedia == media) return

        this.lastQuery = query
        this.lastSourceFilter = sourceFilter
        this.lastMedia = media

        saveRecentSearch(query)
        mutableState.update { it.copy(hasSearched = true) }

        searchJob?.cancel()
        val requestId = requestCoordinator.nextRequestId()
        val sources = getSelectedSources()

        updateItems { current ->
            sources
                .associateWith { source ->
                    if (sameQuery) current[source] ?: SearchResult.Loading else SearchResult.Loading
                }
                .toPersistentMap()
        }

        searchJob = viewModelScope.launch(searchDispatcher) {
            sources.map { source ->
                async {
                    if (state.value.items[source] !is SearchResult.Loading) {
                        return@async
                    }
                    searchSource(source, query, requestId)
                }
            }
                .awaitAll()
        }
    }

    fun retrySource(source: SearchSource) {
        val query = lastQuery ?: return
        if (state.value.items[source] !is SearchResult.Error) return

        val requestId = requestCoordinator.latestRequestId()
        updateItem(source, SearchResult.Loading)
        viewModelScope.launch(searchDispatcher) {
            searchSource(source, query, requestId)
        }
    }

    private fun saveRecentSearch(query: String) {
        if (!savesRecentSearches() || getIncognitoState.await(null)) return

        val addCount = countedThisOpening.add(RecentSearches.normalize(query))
        recentSearches.set(RecentSearches.record(recentSearches.get(), query, addCount, now()))
    }

    private suspend fun searchSource(source: SearchSource, query: String, requestId: Long) {
        val result = try {
            withContext(searchDispatcher) {
                when (source) {
                    is SearchSource.Anime -> searchAnime(source.source, query)
                    is SearchSource.Manga -> searchManga(source.source, query)
                }
            }
        } catch (e: LinkageError) {
            // A defective extension fails to link against the app's shared libraries.
            SearchResult.Error(e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            SearchResult.Error(e)
        }

        if (currentCoroutineContext().isActive && requestCoordinator.isLatest(requestId)) {
            updateItem(source, result)
        }
    }

    private suspend fun searchAnime(source: AnimeSource, query: String): SearchResult {
        val page = AnimeSourceGateway.search(source, 1, query, AnimeSourceGateway.filters(source))
        return SearchResult.AnimeSuccess(
            page.animes.map { networkToLocalAnime.await(it.toDomainAnime(source.id)) },
        )
    }

    private suspend fun searchManga(source: MangaSource, query: String): SearchResult {
        val page = MangaSourceGateway.search(source, 1, query, MangaSourceGateway.filters(source))
        return SearchResult.MangaSuccess(
            page.mangas.map { networkToLocalManga.await(it.toDomainManga(source.id)) },
        )
    }

    private fun updateItems(
        transform: (PersistentMap<SearchSource, SearchResult>) -> PersistentMap<SearchSource, SearchResult>,
    ) {
        mutableState.update { state ->
            val items = transform(state.items)
            state.copy(
                items = items
                    .toSortedMap(sortComparator(items))
                    .toPersistentMap(),
            )
        }
    }

    private fun updateItem(source: SearchSource, result: SearchResult) {
        updateItems { it.put(source, result) }
    }

    @Immutable
    data class State(
        val searchQuery: String? = null,
        val media: GlobalSearchMedia = GlobalSearchMedia.ALL,
        val sourceFilter: GlobalSearchSourceFilter = GlobalSearchSourceFilter.PinnedOnly,
        val onlyShowHasResults: Boolean = false,
        val hasSearched: Boolean = false,
        val items: PersistentMap<SearchSource, SearchResult> = persistentMapOf(),
    ) {
        val progress: Int = items.count { it.value !is SearchResult.Loading }
        val total: Int = items.size
        val filteredItems = items.filter { (_, result) -> result.isVisible(onlyShowHasResults) }
    }
}

enum class GlobalSearchMedia { ALL, ANIME, MANGA }

enum class GlobalSearchSourceFilter { All, PinnedOnly }

sealed interface SearchSource {
    val id: Long
    val name: String
    val lang: String
    val media: GlobalSearchMedia

    data class Anime(val source: AnimeSource) : SearchSource {
        override val id: Long get() = source.id
        override val name: String get() = source.name
        override val lang: String get() = source.lang
        override val media: GlobalSearchMedia get() = GlobalSearchMedia.ANIME
    }

    data class Manga(val source: MangaSource) : SearchSource {
        override val id: Long get() = source.id
        override val name: String get() = source.name
        override val lang: String get() = source.lang
        override val media: GlobalSearchMedia get() = GlobalSearchMedia.MANGA
    }
}

sealed interface SearchResult {
    data object Loading : SearchResult

    data class Error(val throwable: Throwable) : SearchResult

    data class AnimeSuccess(val result: List<Anime>) : SearchResult

    data class MangaSuccess(val result: List<Manga>) : SearchResult

    val hasResults: Boolean
        get() = when (this) {
            is AnimeSuccess -> result.isNotEmpty()
            is MangaSuccess -> result.isNotEmpty()
            Loading, is Error -> false
        }

    fun isVisible(onlyShowHasResults: Boolean): Boolean {
        return !onlyShowHasResults || hasResults
    }
}
