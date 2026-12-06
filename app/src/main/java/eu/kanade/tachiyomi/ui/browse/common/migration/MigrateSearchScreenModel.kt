package eu.kanade.tachiyomi.ui.browse.common.migration

import androidx.lifecycle.viewModelScope
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Assisted
import dev.zacsweers.metro.AssistedFactory
import dev.zacsweers.metro.AssistedInject
import dev.zacsweers.metro.ContributesIntoMap
import dev.zacsweers.metrox.viewmodel.ManualViewModelAssistedFactory
import dev.zacsweers.metrox.viewmodel.ManualViewModelAssistedFactoryKey
import eu.kanade.domain.source.anime.interactor.GetAnimeIncognitoState
import eu.kanade.domain.source.service.SourcePreferences
import eu.kanade.tachiyomi.data.migration.MigrationMedia
import eu.kanade.tachiyomi.di.ViewModelSearchDispatcher
import eu.kanade.tachiyomi.extension.anime.AnimeExtensionManager
import eu.kanade.tachiyomi.extension.manga.MangaExtensionManager
import eu.kanade.tachiyomi.ui.browse.globalsearch.GlobalSearchMedia
import eu.kanade.tachiyomi.ui.browse.globalsearch.GlobalSearchScreenModel
import eu.kanade.tachiyomi.ui.browse.globalsearch.SearchResult
import eu.kanade.tachiyomi.ui.browse.globalsearch.SearchSource
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import tachiyomi.domain.entries.anime.interactor.GetAnime
import tachiyomi.domain.entries.anime.interactor.NetworkToLocalAnime
import tachiyomi.domain.entries.manga.interactor.GetManga
import tachiyomi.domain.entries.manga.interactor.NetworkToLocalManga
import tachiyomi.domain.source.anime.service.AnimeSourceManager
import tachiyomi.domain.source.manga.service.MangaSourceManager

@AssistedInject
class MigrateSearchScreenModel(
    @Assisted private val migrationMedia: MigrationMedia,
    @Assisted private val entryId: Long,
    sourcePreferences: SourcePreferences,
    animeSourceManager: AnimeSourceManager,
    mangaSourceManager: MangaSourceManager,
    animeExtensionManager: AnimeExtensionManager,
    mangaExtensionManager: MangaExtensionManager,
    networkToLocalAnime: NetworkToLocalAnime,
    networkToLocalManga: NetworkToLocalManga,
    private val getAnime: GetAnime,
    private val getManga: GetManga,
    getIncognitoState: GetAnimeIncognitoState,
    @ViewModelSearchDispatcher searchDispatcher: CoroutineDispatcher = Dispatchers.IO.limitedParallelism(5),
) : GlobalSearchScreenModel(
    initialQuery = "",
    initialExtensionFilter = null,
    startMedia = when (migrationMedia) {
        MigrationMedia.Anime -> GlobalSearchMedia.ANIME
        MigrationMedia.Manga -> GlobalSearchMedia.MANGA
    },
    sourcePreferences = sourcePreferences,
    animeSourceManager = animeSourceManager,
    mangaSourceManager = mangaSourceManager,
    animeExtensionManager = animeExtensionManager,
    mangaExtensionManager = mangaExtensionManager,
    networkToLocalAnime = networkToLocalAnime,
    networkToLocalManga = networkToLocalManga,
    getAnime = getAnime,
    getManga = getManga,
    getIncognitoState = getIncognitoState,
    searchDispatcher = searchDispatcher,
) {
    @AssistedFactory
    @ManualViewModelAssistedFactoryKey
    @ContributesIntoMap(AppScope::class)
    fun interface Factory : ManualViewModelAssistedFactory {
        fun create(
            @Assisted migrationMedia: MigrationMedia,
            @Assisted entryId: Long,
        ): MigrateSearchScreenModel
    }

    private val originMedia = when (migrationMedia) {
        MigrationMedia.Anime -> GlobalSearchMedia.ANIME
        MigrationMedia.Manga -> GlobalSearchMedia.MANGA
    }
    private val mutableOriginSource = MutableStateFlow<Long?>(null)
    val originSource: StateFlow<Long?> = mutableOriginSource

    init {
        viewModelScope.launch {
            val origin = when (migrationMedia) {
                MigrationMedia.Anime -> getAnime.await(entryId)?.let { it.source to it.title }
                MigrationMedia.Manga -> getManga.await(entryId)?.let { it.source to it.title }
            }
            val (sourceId, title) = origin ?: return@launch
            mutableOriginSource.value = sourceId
            updateSearchQuery(title)
            search()
        }
    }

    override fun savesRecentSearches(): Boolean = false

    override fun isPinned(source: SearchSource): Boolean = isOrigin(source) || super.isPinned(source)

    override fun sortComparator(items: Map<SearchSource, SearchResult>): Comparator<SearchSource> {
        return compareBy<SearchSource> { !isOrigin(it) }.then(super.sortComparator(items))
    }

    private fun isOrigin(source: SearchSource): Boolean =
        source.media == originMedia && source.id == mutableOriginSource.value
}
