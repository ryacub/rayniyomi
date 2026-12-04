package eu.kanade.tachiyomi.ui.browse.manga.source.browse

import android.content.res.Configuration
import androidx.lifecycle.ProcessLifecycleOwner
import androidx.lifecycle.lifecycleScope
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.unit.dp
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
import eu.kanade.domain.entries.manga.interactor.UpdateManga
import eu.kanade.domain.entries.manga.model.toDomainManga
import eu.kanade.domain.source.manga.interactor.GetMangaIncognitoState
import eu.kanade.domain.source.service.SourcePreferences
import eu.kanade.domain.ui.UiPreferences
import eu.kanade.domain.track.manga.interactor.AddMangaTracks
import eu.kanade.presentation.util.StateViewModel
import eu.kanade.presentation.util.ioCoroutineScope
import eu.kanade.tachiyomi.data.cache.MangaCoverCache
import eu.kanade.tachiyomi.source.MangaSource
import eu.kanade.tachiyomi.source.model.FilterList
import eu.kanade.tachiyomi.util.getFilterListOrNull
import eu.kanade.tachiyomi.util.removeCovers
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.launch
import tachiyomi.core.common.preference.CheckboxState
import tachiyomi.core.common.preference.mapAsCheckboxState
import tachiyomi.core.common.util.lang.launchIO
import tachiyomi.domain.category.manga.interactor.GetMangaCategories
import tachiyomi.domain.category.manga.interactor.SetMangaCategories
import tachiyomi.domain.category.model.Category
import tachiyomi.domain.entries.manga.interactor.GetDuplicateLibraryManga
import tachiyomi.domain.entries.manga.interactor.GetManga
import tachiyomi.domain.entries.manga.interactor.GetMangaFavorites
import tachiyomi.domain.entries.manga.interactor.NetworkToLocalManga
import tachiyomi.domain.entries.manga.model.Manga
import tachiyomi.domain.entries.manga.model.MangaUpdate
import tachiyomi.domain.items.chapter.interactor.SetMangaDefaultChapterFlags
import tachiyomi.domain.library.service.LibraryPreferences
import tachiyomi.domain.source.manga.interactor.GetRemoteManga
import tachiyomi.domain.source.manga.service.MangaSourceManager
import java.time.Instant
import eu.kanade.tachiyomi.source.model.Filter as SourceModelFilter

@AssistedInject
class BrowseMangaSourceScreenModel(
    @Assisted private val sourceId: Long,
    @Assisted listingQuery: String?,
    sourceManager: MangaSourceManager,
    sourcePreferences: SourcePreferences,
    private val libraryPreferences: LibraryPreferences,
    private val uiPreferences: UiPreferences,
    private val coverCache: MangaCoverCache,
    private val getRemoteManga: GetRemoteManga,
    private val getDuplicateLibraryManga: GetDuplicateLibraryManga,
    private val getCategories: GetMangaCategories,
    private val setMangaCategories: SetMangaCategories,
    private val setMangaDefaultChapterFlags: SetMangaDefaultChapterFlags,
    private val getManga: GetManga,
    private val networkToLocalManga: NetworkToLocalManga,
    private val updateManga: UpdateManga,
    private val addTracks: AddMangaTracks,
    private val getIncognitoState: GetMangaIncognitoState,
    getFavorites: GetMangaFavorites,
) : StateViewModel<BrowseMangaSourceScreenModel.State>(State(Listing.valueOf(listingQuery))) {

    @AssistedFactory
    @ManualViewModelAssistedFactoryKey
    @ContributesIntoMap(AppScope::class)
    fun interface Factory : ManualViewModelAssistedFactory {
        fun create(
            @Assisted sourceId: Long,
            @Assisted listingQuery: String?,
        ): BrowseMangaSourceScreenModel
    }

    var displayMode by sourcePreferences.sourceDisplayMode().asState(viewModelScope)

    private var nextUndoToken = 0L
    private var pendingRemoval: UndoAction.Removed? = null
    private val favoriteActionMutex = Mutex()
    @Volatile private var screenVisible = true
    internal var artworkCleanupScopeOverride: CoroutineScope? = null
    internal var artworkCleanupDispatcherOverride: CoroutineDispatcher? = null

    val source = sourceManager.getOrStub(sourceId)

    init {
        var filtersFailed = false

        val initialListing = state.value.listing
        val listing = if (initialListing is Listing.Search) {
            val searchFilters = source.getFilterListOrNull()
            filtersFailed = searchFilters == null
            Listing.Search(initialListing.query, searchFilters ?: FilterList())
        } else {
            initialListing
        }

        val filters = source.getFilterListOrNull()
        filtersFailed = filtersFailed || filters == null

        mutableState.update {
            it.copy(
                listing = listing,
                filters = filters ?: FilterList(),
                filtersFailed = filtersFailed,
                toolbarQuery = (listing as? Listing.Search)?.query,
            )
        }

        if (!getIncognitoState.await(source.id)) {
            sourcePreferences.lastUsedMangaSource().set(source.id)
            sourcePreferences.lastUsedMangaSourceTime().set(System.currentTimeMillis())
        }
    }

    val hasLibraryEntries = getFavorites.subscribe(sourceId)
        .map { it.isNotEmpty() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), false)

    /**
     * Flow of Pager flow tied to [State.listing]
     */
    private val hideInLibraryItems = sourcePreferences.hideInMangaLibraryItems().get()
    val mangaPagerFlowFlow = state.map { it.listing }
        .distinctUntilChanged()
        .map { listing ->
            Pager(PagingConfig(pageSize = 25)) {
                getRemoteManga.subscribe(sourceId, listing.query ?: "", listing.filters)
            }.flow.map { pagingData ->
                pagingData.map {
                    networkToLocalManga.await(it.toDomainManga(sourceId))
                        .let { localManga -> getManga.subscribe(localManga.url, localManga.source) }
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
            libraryPreferences.mangaLandscapeColumns()
        } else {
            libraryPreferences.mangaPortraitColumns()
        }.get()
        return if (columns == 0) GridCells.Adaptive(128.dp) else GridCells.Fixed(columns)
    }

    // returns the number from the size slider
    fun getColumnsPreferenceForCurrentOrientation(orientation: Int): Int {
        val isLandscape = orientation == Configuration.ORIENTATION_LANDSCAPE
        return if (isLandscape) {
            libraryPreferences.mangaLandscapeColumns()
        } else {
            libraryPreferences.mangaPortraitColumns()
        }.get()
    }

    /**
     * Returns the extension filters, and records a defective extension so the screen can report it.
     */
    private fun MangaSource.filterListOrEmpty(): FilterList {
        val filters = getFilterListOrNull()
        if (filters == null) {
            mutableState.update { it.copy(filtersFailed = true) }
        }
        return filters ?: FilterList()
    }

    fun onFiltersFailureShown() {
        mutableState.update { it.copy(filtersFailed = false) }
    }

    fun resetFilters() {
        val filters = source.filterListOrEmpty()
        mutableState.update { it.copy(filters = filters) }
    }

    fun setListing(listing: Listing) {
        mutableState.update { it.copy(listing = listing, toolbarQuery = null) }
    }

    fun setFilters(filters: FilterList) {
        mutableState.update {
            it.copy(
                filters = filters,
            )
        }
    }

    fun search(query: String? = null, filters: FilterList? = null) {
        val input = state.value.listing as? Listing.Search
            ?: Listing.Search(query = null, filters = source.filterListOrEmpty())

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
        val defaultFilters = source.filterListOrEmpty()
        var genreExists = false

        filter@ for (sourceFilter in defaultFilters) {
            if (sourceFilter is SourceModelFilter.Group<*>) {
                for (filter in sourceFilter.state) {
                    if (filter is SourceModelFilter<*> && filter.name.equals(genreName, true)) {
                        when (filter) {
                            is SourceModelFilter.TriState -> filter.state = 1
                            is SourceModelFilter.CheckBox -> filter.state = true
                            else -> {}
                        }
                        genreExists = true
                        break@filter
                    }
                }
            } else if (sourceFilter is SourceModelFilter.Select<*>) {
                val index = sourceFilter.values.filterIsInstance<String>()
                    .indexOfFirst { it.equals(genreName, true) }

                if (index != -1) {
                    sourceFilter.state = index
                    genreExists = true
                    break
                }
            }
        }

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
            )
        }
    }

    fun addMangaToLibrary(manga: Manga, categoryIds: List<Long> = emptyList()) {
        viewModelScope.launch {
            favoriteActionMutex.withLock {
            val currentManga = getManga.await(manga.id) ?: return@launch
            if (currentManga.favorite) return@launch
            val previousCategoryIds = getCategories.await(manga.id).map { it.id }
            val updated = updateManga.await(
                MangaUpdate(
                    id = currentManga.id,
                    favorite = true,
                    dateAdded = Instant.now().toEpochMilli(),
                ),
            )
            if (!updated) return@launch
            setMangaCategories.await(currentManga.id, categoryIds)
            setMangaDefaultChapterFlags.await(currentManga)
            addTracks.bindEnhancedTrackers(currentManga, source)
            if (uiPreferences.newUi().get() && screenVisible) {
                recordUndo(UndoAction.Added(nextToken(), currentManga.id, currentManga.title, previousCategoryIds))
            }
            }
        }
    }

    fun removeMangaFromLibrary(manga: Manga) {
        viewModelScope.launch {
            favoriteActionMutex.withLock {
            val currentManga = getManga.await(manga.id) ?: return@launch
            if (!currentManga.favorite) return@launch
            val undoAction = UndoAction.Removed(nextToken(), currentManga.id, currentManga.title, currentManga.dateAdded)
            pendingRemoval = undoAction
            val updated = updateManga.await(
                MangaUpdate(id = currentManga.id, favorite = false, dateAdded = 0),
            )
            if (!updated) {
                clearPendingRemoval(undoAction.token)
                return@launch
            }
            if (uiPreferences.newUi().get() && screenVisible) {
                recordUndo(undoAction)
            } else {
                if (clearPendingRemoval(undoAction.token)) finalizeMangaRemoval(undoAction.mangaId)
            }
            }
        }
    }

    fun undoMangaLibraryChange(token: Long) {
        viewModelScope.launch {
            favoriteActionMutex.withLock {
            val action = state.value.undoAction?.takeIf { it.token == token } ?: return@launch
            val currentManga = getManga.await(action.mangaId) ?: return@launch
            when (action) {
                is UndoAction.Added -> {
                    if (!currentManga.favorite) {
                        clearUndo(token)
                        return@launch
                    }
                    val updated = updateManga.await(
                        MangaUpdate(id = action.mangaId, favorite = false, dateAdded = 0),
                    )
                    if (!updated) return@launch
                    setMangaCategories.await(action.mangaId, action.categoryIds)
                }
                is UndoAction.Removed -> {
                    if (currentManga.favorite) {
                        clearPendingRemoval(token)
                        clearUndo(token)
                        return@launch
                    }
                    val updated = updateManga.await(
                        MangaUpdate(id = action.mangaId, favorite = true, dateAdded = action.dateAdded),
                    )
                    if (!updated) return@launch
                }
            }
            clearUndo(token)
            if (action is UndoAction.Removed) clearPendingRemoval(token)
            }
        }
    }

    fun dismissMangaUndo(token: Long) {
        val action = state.value.undoAction?.takeIf { it.token == token } ?: return
        clearUndo(token)
        if (action is UndoAction.Removed) {
            if (clearPendingRemoval(token)) finalizeMangaRemoval(action.mangaId)
        }
    }

    private fun nextToken() = ++nextUndoToken

    private fun recordUndo(action: UndoAction) {
        val previous = state.value.undoAction
        if (previous is UndoAction.Removed && previous.token != action.token) {
            if (clearPendingRemoval(previous.token)) finalizeMangaRemoval(previous.mangaId)
        }
        mutableState.update { it.copy(undoAction = action) }
    }

    private fun clearUndo(token: Long) {
        mutableState.update { current ->
            if (current.undoAction?.token == token) current.copy(undoAction = null) else current
        }
    }

    private fun clearPendingRemoval(token: Long): Boolean {
        if (pendingRemoval?.token != token) return false
        pendingRemoval = null
        return true
    }

    fun onBrowseScreenExited() {
        screenVisible = false
        val action = state.value.undoAction as? UndoAction.Removed ?: return
        clearUndo(action.token)
        if (clearPendingRemoval(action.token)) finalizeMangaRemoval(action.mangaId)
    }

    fun finalizeMangaRemoval(mangaId: Long) {
        val cleanupScope = artworkCleanupScopeOverride ?: ProcessLifecycleOwner.get().lifecycleScope
        val cleanupDispatcher = artworkCleanupDispatcherOverride ?: Dispatchers.IO
        cleanupScope.launch(cleanupDispatcher) {
            favoriteActionMutex.withLock {
                val currentManga = getManga.await(mangaId) ?: return@withLock
                if (currentManga.favorite) return@withLock
                deleteMangaArtwork(currentManga)
            }
        }
    }

    private suspend fun deleteMangaArtwork(manga: Manga) {
        val updatedManga = manga.removeCovers(coverCache)
        val coverLastModified = updatedManga.coverLastModified.takeIf {
            it != manga.coverLastModified
        }
        if (coverLastModified != null) {
            updateManga.await(MangaUpdate(id = manga.id, coverLastModified = coverLastModified))
        }
    }

    override fun onCleared() {
        onBrowseScreenExited()
        super.onCleared()
    }

    sealed interface UndoAction {
        val token: Long
        val mangaId: Long
        val title: String
        data class Added(
            override val token: Long,
            override val mangaId: Long,
            override val title: String,
            val categoryIds: List<Long>,
        ) : UndoAction
        data class Removed(
            override val token: Long,
            override val mangaId: Long,
            override val title: String,
            val dateAdded: Long,
        ) : UndoAction
    }

    fun addFavorite(manga: Manga) {
        viewModelScope.launch {
            val categories = getCategories()
            val defaultCategoryId = libraryPreferences.defaultMangaCategory().get()
            val defaultCategory = categories.find { it.id == defaultCategoryId.toLong() }

            when {
                // Default category set
                defaultCategory != null -> {
                    addMangaToLibrary(manga, listOf(defaultCategory.id))
                }

                // Automatic 'Default' or no categories
                defaultCategoryId == 0 || categories.isEmpty() -> {
                    addMangaToLibrary(manga)
                }

                // Choose a category
                else -> {
                    val preselectedIds = getCategories.await(manga.id).map { it.id }
                    setDialog(
                        Dialog.ChangeMangaCategory(
                            manga,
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

    suspend fun getDuplicateLibraryManga(manga: Manga): Manga? {
        return getDuplicateLibraryManga.await(manga).getOrNull(0)
    }

    fun openFilterSheet() {
        setDialog(Dialog.Filter)
    }

    fun setDialog(dialog: Dialog?) {
        mutableState.update { it.copy(dialog = dialog) }
    }

    fun setToolbarQuery(query: String?) {
        mutableState.update { it.copy(toolbarQuery = query) }
    }

    sealed class Listing(open val query: String?, open val filters: FilterList) {
        data object Popular : Listing(query = GetRemoteManga.QUERY_POPULAR, filters = FilterList())
        data object Latest : Listing(query = GetRemoteManga.QUERY_LATEST, filters = FilterList())
        data class Search(override val query: String?, override val filters: FilterList) : Listing(
            query = query,
            filters = filters,
        )

        companion object {
            fun valueOf(query: String?): Listing {
                return when (query) {
                    GetRemoteManga.QUERY_POPULAR -> Popular
                    GetRemoteManga.QUERY_LATEST -> Latest
                    else -> Search(query = query, filters = FilterList()) // filters are filled in later
                }
            }
        }
    }

    sealed interface Dialog {
        data object Filter : Dialog
        data class RemoveManga(val manga: Manga) : Dialog
        data class AddDuplicateManga(val manga: Manga, val duplicate: Manga) : Dialog
        data class ChangeMangaCategory(
            val manga: Manga,
            val initialSelection: ImmutableList<CheckboxState.State<Category>>,
        ) : Dialog
        data class Migrate(val newManga: Manga, val oldManga: Manga) : Dialog
    }

    @Immutable
    data class State(
        val listing: Listing,
        val filters: FilterList = FilterList(),
        val filtersFailed: Boolean = false,
        val toolbarQuery: String? = null,
        val dialog: Dialog? = null,
        val undoAction: UndoAction? = null,
    ) {
        val isUserQuery get() = listing is Listing.Search && !listing.query.isNullOrEmpty()
    }
}
