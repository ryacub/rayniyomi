package eu.kanade.tachiyomi.ui.browse

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.CreationExtras
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Assisted
import dev.zacsweers.metro.AssistedFactory
import dev.zacsweers.metro.AssistedInject
import dev.zacsweers.metro.ContributesIntoMap
import dev.zacsweers.metrox.viewmodel.ViewModelAssistedFactory
import dev.zacsweers.metrox.viewmodel.ViewModelAssistedFactoryKey
import eu.kanade.domain.source.model.RecentSearch
import eu.kanade.domain.source.model.RecentSearches
import eu.kanade.domain.source.service.SourcePreferences
import eu.kanade.tachiyomi.feature.novel.LightNovelPluginStateManager
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class BrowseSection { SOURCES, EXTENSIONS, MIGRATE }

enum class BrowseMedia { ANIME, MANGA, NOVELS, ALL }

internal fun chipsFor(section: BrowseSection, novelsReady: Boolean): List<BrowseMedia> {
    return buildList {
        add(BrowseMedia.ALL)
        add(BrowseMedia.ANIME)
        add(BrowseMedia.MANGA)
        if (section == BrowseSection.SOURCES && novelsReady) add(BrowseMedia.NOVELS)
    }
}

@AssistedInject
class BrowseScreenModel(
    @Assisted private val savedState: SavedStateHandle,
    lightNovelPluginStateManager: LightNovelPluginStateManager,
    sourcePreferences: SourcePreferences,
) : ViewModel() {

    @AssistedFactory
    @ViewModelAssistedFactoryKey(BrowseScreenModel::class)
    @ContributesIntoMap(AppScope::class)
    interface Factory : ViewModelAssistedFactory {
        fun create(savedState: SavedStateHandle): BrowseScreenModel

        override fun create(extras: CreationExtras): BrowseScreenModel = create(extras.createSavedStateHandle())
    }

    private val mutableState = MutableStateFlow(restoreState())
    val state: StateFlow<State> = mutableState.asStateFlow()
    internal val sourceLoadErrors = BrowseLoadErrorTracker()
    private val recentSearches = sourcePreferences.recentGlobalSearches()
    internal val migrateLoadErrors = BrowseLoadErrorTracker()

    init {
        viewModelScope.launch {
            recentSearches.changes().collectLatest { stored ->
                mutableState.update { it.copy(recentSearches = RecentSearches.shown(stored)) }
            }
        }
        viewModelScope.launch {
            lightNovelPluginStateManager.uiState.collectLatest { uiState ->
                val ready = shouldShowNovelSourcesTab(uiState)
                mutableState.update { it.copy(novelsReady = ready) }
            }
        }
    }

    fun selectSection(section: BrowseSection) {
        if (section == mutableState.value.section) return
        mutableState.value.queries.keys.forEach { savedState.remove<String>(queryKey(it.first, it.second)) }
        mutableState.update { it.copy(section = section, queries = emptyMap()) }
        savedState[KEY_SECTION] = section.name
    }

    fun selectMedia(media: BrowseMedia) {
        mutableState.update { it.copy(selectedMedia = media) }
        savedState[KEY_MEDIA] = media.name
        if (media == BrowseMedia.ANIME || media == BrowseMedia.MANGA) {
            savedState[KEY_SEARCH_MEDIA] = media.name
        }
    }

    internal val lastSearchMedia: BrowseMedia?
        get() = when (savedState.get<String>(KEY_SEARCH_MEDIA)) {
            BrowseMedia.ANIME.name -> BrowseMedia.ANIME
            BrowseMedia.MANGA.name -> BrowseMedia.MANGA
            else -> null
        }

    internal fun rememberSearchTarget(target: BrowseSearchTarget) {
        when (target) {
            BrowseSearchTarget.ANIME -> savedState[KEY_SEARCH_MEDIA] = BrowseMedia.ANIME.name
            BrowseSearchTarget.MANGA -> savedState[KEY_SEARCH_MEDIA] = BrowseMedia.MANGA.name
            BrowseSearchTarget.UNKNOWN -> Unit
        }
    }

    fun search(query: String?) {
        val current = mutableState.value
        val key = current.section to current.shownMedia(current.section)
        val saveKey = queryKey(key.first, key.second)
        if (query.isNullOrEmpty()) {
            savedState.remove<String>(saveKey)
            mutableState.update { it.copy(queries = it.queries - key) }
        } else {
            savedState[saveKey] = query
            mutableState.update { it.copy(queries = it.queries + (key to query)) }
        }
    }

    fun removeRecentSearch(term: String) {
        recentSearches.set(RecentSearches.remove(recentSearches.get(), term))
    }

    fun clearRecentSearches() {
        recentSearches.set(emptyList())
    }

    fun showExtensions(media: BrowseMedia) {
        selectSection(BrowseSection.EXTENSIONS)
        selectMedia(media)
    }

    private fun restoreState(): State {
        val section = BrowseSection.entries.firstOrNull { it.name == savedState.get<String>(KEY_SECTION) }
            ?: BrowseSection.SOURCES
        val savedMedia = savedState.get<String>(KEY_MEDIA)
        val media = when (savedMedia) {
            null -> BrowseMedia.ALL
            else -> BrowseMedia.entries.firstOrNull { it.name == savedMedia } ?: BrowseMedia.ANIME
        }
        val queries = buildMap {
            BrowseSection.entries.forEach { sectionKey ->
                BrowseMedia.entries.forEach { mediaKey ->
                    savedState.get<String>(queryKey(sectionKey, mediaKey))?.let { put(sectionKey to mediaKey, it) }
                }
            }
        }
        return State(section = section, selectedMedia = media, queries = queries)
    }

    private fun queryKey(section: BrowseSection, media: BrowseMedia) = "$KEY_QUERY_PREFIX${section.name}.${media.name}"

    data class State(
        val section: BrowseSection = BrowseSection.SOURCES,
        val selectedMedia: BrowseMedia = BrowseMedia.ALL,
        val novelsReady: Boolean = false,
        val queries: Map<Pair<BrowseSection, BrowseMedia>, String> = emptyMap(),
        val recentSearches: List<RecentSearch> = emptyList(),
    ) {
        val chips: List<BrowseMedia>
            get() = chipsFor(section, novelsReady)

        fun shownMedia(section: BrowseSection): BrowseMedia {
            val fallback = if (section == BrowseSection.SOURCES) BrowseMedia.ANIME else BrowseMedia.ALL
            return selectedMedia.takeIf { it in chipsFor(section, novelsReady) } ?: fallback
        }

        fun queryFor(section: BrowseSection, media: BrowseMedia): String? = queries[section to media]

        val query: String?
            get() = queryFor(section, shownMedia(section))
    }

    private companion object {
        const val KEY_SECTION = "section"
        const val KEY_MEDIA = "media"
        const val KEY_SEARCH_MEDIA = "searchMedia"
        const val KEY_QUERY_PREFIX = "query."
    }
}
