package eu.kanade.tachiyomi.ui.browse.anime.source.browse

import android.content.res.Configuration
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ProcessLifecycleOwner
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.viewModelScope
import androidx.paging.Pager
import androidx.paging.PagingConfig
import androidx.paging.cachedIn
import androidx.paging.filter
import androidx.paging.map
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Assisted
import dev.zacsweers.metro.AssistedFactory
import dev.zacsweers.metro.AssistedInject
import dev.zacsweers.metro.ContributesIntoMap
import dev.zacsweers.metrox.viewmodel.ManualViewModelAssistedFactory
import dev.zacsweers.metrox.viewmodel.ManualViewModelAssistedFactoryKey
import eu.kanade.core.preference.asState
import eu.kanade.domain.entries.anime.interactor.UpdateAnime
import eu.kanade.domain.entries.anime.model.toDomainAnime
import eu.kanade.domain.source.anime.interactor.GetAnimeIncognitoState
import eu.kanade.domain.source.service.SourcePreferences
import eu.kanade.domain.track.anime.interactor.AddAnimeTracks
import eu.kanade.domain.ui.UiPreferences
import eu.kanade.presentation.util.StateViewModel
import eu.kanade.presentation.util.ioCoroutineScope
import eu.kanade.tachiyomi.animesource.AnimeSource
import eu.kanade.tachiyomi.animesource.model.AnimeFilterList
import eu.kanade.tachiyomi.data.cache.AnimeBackgroundCache
import eu.kanade.tachiyomi.data.cache.AnimeCoverCache
import eu.kanade.tachiyomi.ui.browse.BrowseLibraryChanges
import eu.kanade.tachiyomi.ui.browse.filter.SourceFilterDraft
import eu.kanade.tachiyomi.ui.browse.filter.SourceFilterEdit
import eu.kanade.tachiyomi.ui.browse.filter.edited
import eu.kanade.tachiyomi.ui.browse.filter.hasSameShape
import eu.kanade.tachiyomi.ui.browse.filter.reloaded
import eu.kanade.tachiyomi.ui.browse.filter.reset
import eu.kanade.tachiyomi.ui.browse.filter.toSourceFilterValues
import eu.kanade.tachiyomi.ui.browse.filter.writeSourceFilterValues
import eu.kanade.tachiyomi.util.getFilterListOrNull
import eu.kanade.tachiyomi.util.removeBackgrounds
import eu.kanade.tachiyomi.util.removeCovers
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import tachiyomi.core.common.preference.CheckboxState
import tachiyomi.core.common.preference.mapAsCheckboxState
import tachiyomi.core.common.util.lang.launchIO
import tachiyomi.domain.category.anime.interactor.GetAnimeCategories
import tachiyomi.domain.category.model.Category
import tachiyomi.domain.entries.anime.interactor.GetAnime
import tachiyomi.domain.entries.anime.interactor.GetAnimeFavorites
import tachiyomi.domain.entries.anime.interactor.GetDuplicateLibraryAnime
import tachiyomi.domain.entries.anime.interactor.NetworkToLocalAnime
import tachiyomi.domain.entries.anime.model.Anime
import tachiyomi.domain.entries.anime.model.AnimeUpdate
import tachiyomi.domain.items.episode.interactor.SetAnimeDefaultEpisodeFlags
import tachiyomi.domain.library.service.LibraryPreferences
import tachiyomi.domain.source.anime.interactor.GetRemoteAnime
import tachiyomi.domain.source.anime.model.StubAnimeSource
import tachiyomi.domain.source.anime.service.AnimeSourceManager
import java.time.Instant
import eu.kanade.tachiyomi.animesource.model.AnimeFilter as AnimeSourceModelFilter

@AssistedInject
class BrowseAnimeSourceScreenModel(
    @Assisted private val sourceId: Long,
    @Assisted listingQuery: String?,
    sourceManager: AnimeSourceManager,
    sourcePreferences: SourcePreferences,
    private val libraryPreferences: LibraryPreferences,
    private val uiPreferences: UiPreferences,
    private val coverCache: AnimeCoverCache,
    private val backgroundCache: AnimeBackgroundCache,
    private val getRemoteAnime: GetRemoteAnime,
    private val getDuplicateAnimelibAnime: GetDuplicateLibraryAnime,
    private val getCategories: GetAnimeCategories,
    private val setAnimeDefaultEpisodeFlags: SetAnimeDefaultEpisodeFlags,
    private val getAnime: GetAnime,
    private val networkToLocalAnime: NetworkToLocalAnime,
    private val updateAnime: UpdateAnime,
    private val addTracks: AddAnimeTracks,
    private val getIncognitoState: GetAnimeIncognitoState,
    getFavorites: GetAnimeFavorites,
) : StateViewModel<BrowseAnimeSourceScreenModel.State>(State(Listing.valueOf(listingQuery))) {

    @AssistedFactory
    @ManualViewModelAssistedFactoryKey
    @ContributesIntoMap(AppScope::class)
    fun interface Factory : ManualViewModelAssistedFactory {
        fun create(
            @Assisted sourceId: Long,
            @Assisted listingQuery: String?,
        ): BrowseAnimeSourceScreenModel
    }

    var displayMode by sourcePreferences.sourceDisplayMode().asState(viewModelScope)

    private val libraryChanges = BrowseLibraryChanges.anime
    private var screenVisible = true
    private var screenVisit = 0L
    internal var artworkCleanupScopeOverride: CoroutineScope? = null
    internal var artworkCleanupDispatcherOverride: CoroutineDispatcher? = null

    val source = sourceManager.getOrStub(sourceId)

    init {
        if (source !is StubAnimeSource) {
            var filtersFailed = false

            val initialListing = state.value.listing
            val listing = if (initialListing is Listing.Search) {
                val searchFilters = source.getFilterListOrNull()
                filtersFailed = searchFilters == null
                Listing.Search(initialListing.query, searchFilters ?: AnimeFilterList())
            } else {
                initialListing
            }

            val filters = source.getFilterListOrNull()
            filtersFailed = filtersFailed || filters == null

            mutableState.update {
                it.copy(
                    listing = listing,
                    filters = filters ?: AnimeFilterList(),
                    filtersFailed = filtersFailed,
                    toolbarQuery = (listing as? Listing.Search)?.query,
                    filterSheet = filters?.toSourceFilterValues()?.let { SourceFilterDraft(it, it) },
                )
            }
        }

        if (!getIncognitoState.await(source.id)) {
            sourcePreferences.lastUsedAnimeSource().set(source.id)
            sourcePreferences.lastUsedAnimeSourceTime().set(System.currentTimeMillis())
        }
    }

    val hasLibraryEntries = getFavorites.subscribe(sourceId)
        .map { it.isNotEmpty() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), false)

    /**
     * Flow of Pager flow tied to [State.listing]
     */
    private val hideInLibraryItems = sourcePreferences.hideInAnimeLibraryItems().get()
    val animePagerFlowFlow = state.map { it.listing }
        .distinctUntilChanged()
        .map { listing ->
            Pager(PagingConfig(pageSize = 25)) {
                getRemoteAnime.subscribe(sourceId, listing.query ?: "", listing.filters)
            }.flow.map { pagingData ->
                pagingData.map {
                    networkToLocalAnime.await(it.toDomainAnime(sourceId))
                        .let { localAnime -> getAnime.subscribe(localAnime.url, localAnime.source) }
                        .filterNotNull()
                        .let { changes ->
                            changes.stateIn(ioCoroutineScope, SharingStarted.WhileSubscribed(), changes.first())
                        }
                }
                    .filter { !hideInLibraryItems || !it.value.favorite }
            }
                .cachedIn(ioCoroutineScope)
        }
        .stateIn(ioCoroutineScope, SharingStarted.Lazily, emptyFlow())

    fun getColumnsPreference(orientation: Int): GridCells {
        val isLandscape = orientation == Configuration.ORIENTATION_LANDSCAPE
        val columns = if (isLandscape) {
            libraryPreferences.animeLandscapeColumns()
        } else {
            libraryPreferences.animePortraitColumns()
        }.get()
        return if (columns == 0) GridCells.Adaptive(128.dp) else GridCells.Fixed(columns)
    }

    // returns the number from the size slider
    fun getColumnsPreferenceForCurrentOrientation(orientation: Int): Int {
        val isLandscape = orientation == Configuration.ORIENTATION_LANDSCAPE
        return if (isLandscape) {
            libraryPreferences.animeLandscapeColumns()
        } else {
            libraryPreferences.animePortraitColumns()
        }.get()
    }

    /**
     * Returns the extension filters, and records a defective extension so the screen can report it.
     */
    private fun AnimeSource.loadFilterListOrNull(): AnimeFilterList? {
        val filters = getFilterListOrNull()
        if (filters == null) mutableState.update { it.copy(filtersFailed = true) }
        return filters
    }

    private fun AnimeSource.filterListOrEmpty(): AnimeFilterList = loadFilterListOrNull() ?: AnimeFilterList()

    fun onFiltersFailureShown() {
        mutableState.update { it.copy(filtersFailed = false) }
    }

    fun resetFilters() {
        if (source is StubAnimeSource) return

        val filters = source.loadFilterListOrNull()
        val values = filters?.toSourceFilterValues()
        mutableState.update {
            it.copy(
                filters = filters ?: AnimeFilterList(),
                filterSheet = values?.let { fresh -> it.filterSheet.reloaded(fresh) },
            )
        }
    }

    fun setListing(listing: Listing) {
        mutableState.update { it.copy(listing = listing, toolbarQuery = null) }
    }

    fun setFilters(filters: AnimeFilterList) {
        if (source is StubAnimeSource) return

        mutableState.update {
            it.copy(
                filters = filters,
            )
        }
    }

    fun search(query: String? = null, filters: AnimeFilterList? = null) {
        if (source is StubAnimeSource) return

        val input = state.value.listing as? Listing.Search
            ?: Listing.Search(query = null, filters = filters ?: source.filterListOrEmpty())

        mutableState.update {
            it.copy(
                listing = input.copy(
                    query = query ?: input.query,
                    filters = filters ?: input.filters,
                ),
                toolbarQuery = query ?: input.query,
            )
        }
    }

    fun searchGenre(genreName: String) {
        if (source is StubAnimeSource) return

        val loaded = source.loadFilterListOrNull()
        val defaultFilters = loaded ?: AnimeFilterList()
        var genreExists = false

        val before = loaded?.toSourceFilterValues()
        filter@ for (sourceFilter in defaultFilters) {
            if (sourceFilter is AnimeSourceModelFilter.Group<*>) {
                for (filter in sourceFilter.state) {
                    if (filter is AnimeSourceModelFilter<*> && filter.name.equals(genreName, true)) {
                        when (filter) {
                            is AnimeSourceModelFilter.TriState -> filter.state = 1
                            is AnimeSourceModelFilter.CheckBox -> filter.state = true
                            else -> {}
                        }
                        genreExists = true
                        break@filter
                    }
                }
            } else if (sourceFilter is AnimeSourceModelFilter.Select<*>) {
                val index = sourceFilter.values.filterIsInstance<String>()
                    .indexOfFirst { it.equals(genreName, true) }

                if (index != -1) {
                    sourceFilter.state = index
                    genreExists = true
                    break
                }
            }
        }
        val after = loaded?.toSourceFilterValues()
        mutableState.update {
            val listing = if (genreExists) {
                Listing.Search(query = null, filters = defaultFilters)
            } else {
                Listing.Search(query = genreName, filters = defaultFilters)
            }
            it.copy(
                filters = defaultFilters,
                listing = listing,
                toolbarQuery = listing.query,
                filterSheet = before?.let { first ->
                    it.filterSheet.reloaded(first).copy(values = checkNotNull(after))
                },
            )
        }
    }

    fun addAnimeToLibrary(anime: Anime, categoryIds: List<Long> = emptyList()) {
        val visit = screenVisit
        viewModelScope.launch {
            val added = libraryChanges.writes.withLock {
                val current = getAnime.await(anime.id) ?: return@launch
                if (current.favorite) return@launch
                val previousCategories = getCategories.await(current.id).map { it.id }
                withContext(NonCancellable) {
                    val updated = updateAnime.awaitWithCategories(
                        AnimeUpdate(id = current.id, favorite = true, dateAdded = Instant.now().toEpochMilli()),
                        categoryIds,
                    )
                    if (!updated) return@withContext null
                    setAnimeDefaultEpisodeFlags.await(current)
                    if (canOfferUndo(visit)) {
                        recordUndo(
                            UndoAction.Added(libraryChanges.token(), current.id, current.title, previousCategories),
                        )
                    }
                    current
                } ?: return@launch
            }
            addTracks.bindEnhancedTrackers(added, source)
        }
    }

    fun removeAnimeFromLibrary(anime: Anime) {
        val visit = screenVisit
        viewModelScope.launch {
            libraryChanges.writes.withLock {
                val current = getAnime.await(anime.id) ?: return@withLock
                if (!current.favorite) return@withLock
                withContext(NonCancellable) {
                    val updated = updateAnime.await(AnimeUpdate(id = current.id, favorite = false, dateAdded = 0))
                    if (!updated) return@withContext
                    if (canOfferUndo(visit)) {
                        recordUndo(
                            UndoAction.Removed(libraryChanges.token(), current.id, current.title, current.dateAdded),
                        )
                    } else {
                        finalizeAnimeRemoval(current.id)
                    }
                }
            }
        }
    }

    fun undoAnimeLibraryChange(token: Long) {
        viewModelScope.launch {
            libraryChanges.writes.withLock {
                val action = takeUndo(token) ?: return@withLock
                withContext(NonCancellable) {
                    val current = getAnime.await(action.animeId) ?: return@withContext
                    when (action) {
                        is UndoAction.Added -> {
                            if (!current.favorite) return@withContext
                            updateAnime.awaitWithCategories(
                                AnimeUpdate(id = current.id, favorite = false, dateAdded = 0),
                                action.categoryIds,
                            )
                        }
                        is UndoAction.Removed -> {
                            if (current.favorite) return@withContext
                            val restored = updateAnime.await(
                                AnimeUpdate(id = current.id, favorite = true, dateAdded = action.dateAdded),
                            )
                            if (!restored) finalizeAnimeRemoval(current.id)
                        }
                    }
                }
            }
        }
    }

    fun dismissAnimeUndo(token: Long) {
        val action = takeUndo(token)
        if (action is UndoAction.Removed) finalizeAnimeRemoval(action.animeId)
    }

    fun onBrowseScreenEntered() {
        screenVisible = true
    }

    fun onBrowseScreenExited() {
        screenVisible = false
        screenVisit++
        state.value.undoAction?.let { dismissAnimeUndo(it.token) }
    }

    private fun canOfferUndo(visit: Long): Boolean =
        screenVisible && screenVisit == visit && uiPreferences.newUi().get()

    private fun recordUndo(action: UndoAction) {
        state.value.undoAction?.let { dismissAnimeUndo(it.token) }
        if (action is UndoAction.Removed) libraryChanges.registerRemoval(action.animeId, action.token)
        mutableState.update { it.copy(undoAction = action) }
    }

    private fun takeUndo(token: Long): UndoAction? {
        val action = state.value.undoAction?.takeIf { it.token == token } ?: return null
        mutableState.update { current ->
            if (current.undoAction?.token == token) current.copy(undoAction = null) else current
        }
        if (action is UndoAction.Removed) libraryChanges.closeRemoval(action.animeId, action.token)
        return action
    }

    private fun finalizeAnimeRemoval(animeId: Long) {
        val cleanupScope = artworkCleanupScopeOverride ?: ProcessLifecycleOwner.get().lifecycleScope
        val cleanupDispatcher = artworkCleanupDispatcherOverride ?: Dispatchers.IO
        cleanupScope.launch(cleanupDispatcher) {
            libraryChanges.writes.withLock {
                if (libraryChanges.hasPendingRemoval(animeId)) return@withLock
                val currentAnime = getAnime.await(animeId) ?: return@withLock
                if (currentAnime.favorite) return@withLock
                deleteAnimeArtwork(currentAnime)
            }
        }
    }

    private suspend fun deleteAnimeArtwork(anime: Anime) {
        val updatedAnime = anime.removeCovers(coverCache).removeBackgrounds(backgroundCache)
        val update = AnimeUpdate(
            id = anime.id,
            coverLastModified = updatedAnime.coverLastModified.takeIf { it != anime.coverLastModified },
            backgroundLastModified = updatedAnime.backgroundLastModified.takeIf { it != anime.backgroundLastModified },
        )
        if (update.coverLastModified != null || update.backgroundLastModified != null) {
            updateAnime.await(update)
        }
    }

    override fun onCleared() {
        onBrowseScreenExited()
        super.onCleared()
    }

    sealed interface UndoAction {
        val token: Long
        val animeId: Long
        val title: String
        data class Added(
            override val token: Long,
            override val animeId: Long,
            override val title: String,
            val categoryIds: List<Long>,
        ) : UndoAction
        data class Removed(
            override val token: Long,
            override val animeId: Long,
            override val title: String,
            val dateAdded: Long,
        ) : UndoAction
    }

    fun addFavorite(anime: Anime) {
        viewModelScope.launch {
            val categories = getCategories()
            val defaultCategoryId = libraryPreferences.defaultAnimeCategory().get()
            val defaultCategory = categories.find { it.id == defaultCategoryId.toLong() }

            when {
                // Default category set
                defaultCategory != null -> {
                    addAnimeToLibrary(anime, listOf(defaultCategory.id))
                }
                // Automatic 'Default' or no categories
                defaultCategoryId == 0 || categories.isEmpty() -> {
                    addAnimeToLibrary(anime)
                }

                // Choose a category
                else -> {
                    val preselectedIds = getCategories.await(anime.id).map { it.id }
                    setDialog(
                        Dialog.ChangeAnimeCategory(
                            anime,
                            categories.mapAsCheckboxState { it.id in preselectedIds }.toImmutableList(),
                        ),
                    )
                }
            }
        }
    }

    /**
     * Get user categories.
     *
     * @return List of categories, not including the default category
     */
    suspend fun getCategories(): List<Category> {
        return getCategories.subscribe()
            .firstOrNull()
            ?.filterNot { it.isSystemCategory }
            .orEmpty()
    }

    suspend fun getDuplicateAnimelibAnime(anime: Anime): Anime? {
        return getDuplicateAnimelibAnime.await(anime).getOrNull(0)
    }

    fun openFilterSheet() {
        setDialog(Dialog.Filter)
    }

    fun openSourceFilterSheet() {
        if (source is StubAnimeSource) return
        val draft = state.value.filterSheet ?: return
        val fresh = if (draft.count == 0) source.getFilterListOrNull()?.toSourceFilterValues() else null
        val shown = if (fresh != null) draft.reloaded(fresh) else draft.copy(filtersChanged = false)
        mutableState.update { it.copy(filterSheet = shown, dialog = Dialog.Filter) }
    }

    fun editSheetFilter(path: List<Int>, edit: SourceFilterEdit) {
        if (source is StubAnimeSource) return
        mutableState.update { it.copy(filterSheet = it.filterSheet?.edited(path, edit)) }
    }

    fun resetSheetFilters() {
        if (source is StubAnimeSource) return
        val draft = state.value.filterSheet ?: return
        val fresh = source.loadFilterListOrNull()?.toSourceFilterValues()
        mutableState.update {
            it.copy(filterSheet = if (fresh == null) draft.reset() else draft.reloaded(fresh))
        }
    }

    fun applySheetFilters() {
        if (source is StubAnimeSource) return
        val current = state.value
        if (current.dialog != Dialog.Filter) return
        val draft = current.filterSheet ?: return
        val fresh = source.loadFilterListOrNull()
        if (fresh == null) {
            setDialog(null)
            return
        }
        val freshValues = fresh.toSourceFilterValues()
        if (!draft.values.hasSameShape(freshValues)) {
            mutableState.update {
                it.copy(
                    filters = fresh,
                    filterSheet = SourceFilterDraft(freshValues, freshValues, filtersChanged = true),
                )
            }
            return
        }
        fresh.writeSourceFilterValues(draft.values)
        mutableState.update { it.copy(filters = fresh, dialog = null) }
        search(filters = fresh)
    }

    fun setDialog(dialog: Dialog?) {
        mutableState.update { it.copy(dialog = dialog) }
    }

    fun setToolbarQuery(query: String?) {
        mutableState.update { it.copy(toolbarQuery = query) }
    }

    sealed class Listing(open val query: String?, open val filters: AnimeFilterList) {
        data object Popular : Listing(
            query = GetRemoteAnime.QUERY_POPULAR,
            filters = AnimeFilterList(),
        )
        data object Latest : Listing(
            query = GetRemoteAnime.QUERY_LATEST,
            filters = AnimeFilterList(),
        )
        data class Search(override val query: String?, override val filters: AnimeFilterList) : Listing(
            query = query,
            filters = filters,
        )

        companion object {
            fun valueOf(query: String?): Listing {
                return when (query) {
                    GetRemoteAnime.QUERY_POPULAR -> Popular
                    GetRemoteAnime.QUERY_LATEST -> Latest
                    else -> Search(query = query, filters = AnimeFilterList()) // filters are filled in later
                }
            }
        }
    }

    sealed interface Dialog {
        data object Filter : Dialog
        data class RemoveAnime(val anime: Anime) : Dialog
        data class AddDuplicateAnime(val anime: Anime, val duplicate: Anime) : Dialog
        data class ChangeAnimeCategory(
            val anime: Anime,
            val initialSelection: ImmutableList<CheckboxState.State<Category>>,
        ) : Dialog
        data class Migrate(val newAnime: Anime, val oldAnime: Anime) : Dialog
    }

    @Immutable
    data class State(
        val listing: Listing,
        val filters: AnimeFilterList = AnimeFilterList(),
        val filtersFailed: Boolean = false,
        val toolbarQuery: String? = null,
        val dialog: Dialog? = null,
        val undoAction: UndoAction? = null,
        val filterSheet: SourceFilterDraft? = null,
    ) {
        val isUserQuery get() = listing is Listing.Search && !listing.query.isNullOrEmpty()
    }
}
