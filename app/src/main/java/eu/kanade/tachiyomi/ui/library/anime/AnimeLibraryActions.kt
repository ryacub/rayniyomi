package eu.kanade.tachiyomi.ui.library.anime

import dev.zacsweers.metro.Inject
import eu.kanade.core.util.fastFilterNot
import eu.kanade.domain.entries.anime.interactor.UpdateAnime
import eu.kanade.domain.items.episode.interactor.SetSeenStatus
import eu.kanade.tachiyomi.animesource.online.AnimeHttpSource
import eu.kanade.tachiyomi.data.cache.AnimeBackgroundCache
import eu.kanade.tachiyomi.data.cache.AnimeCoverCache
import eu.kanade.tachiyomi.data.download.anime.AnimeDownloadManager
import eu.kanade.tachiyomi.util.episode.getNextUnseen
import eu.kanade.tachiyomi.util.removeBackgrounds
import eu.kanade.tachiyomi.util.removeCovers
import tachiyomi.domain.category.anime.interactor.GetVisibleAnimeCategories
import tachiyomi.domain.category.anime.interactor.SetAnimeCategories
import tachiyomi.domain.category.model.Category
import tachiyomi.domain.entries.anime.model.Anime
import tachiyomi.domain.entries.anime.model.AnimeUpdate
import tachiyomi.domain.history.anime.interactor.GetNextEpisodes
import tachiyomi.domain.items.episode.interactor.GetEpisodesByAnimeId
import tachiyomi.domain.items.episode.model.Episode
import tachiyomi.domain.source.anime.service.AnimeSourceManager

@Inject
class AnimeLibraryActions(
    private val getCategories: GetVisibleAnimeCategories,
    private val getNextEpisodes: GetNextEpisodes,
    private val getEpisodesByAnimeId: GetEpisodesByAnimeId,
    private val setSeenStatus: SetSeenStatus,
    private val updateAnime: UpdateAnime,
    private val setAnimeCategories: SetAnimeCategories,
    private val coverCache: AnimeCoverCache,
    private val backgroundCache: AnimeBackgroundCache,
    private val sourceManager: AnimeSourceManager,
    private val downloadManager: AnimeDownloadManager,
) {

    suspend fun getNextUnseenEpisode(anime: Anime): Episode? {
        return getEpisodesByAnimeId.await(anime.id).getNextUnseen(anime, downloadManager)
    }

    suspend fun getCommonCategories(animes: List<Anime>): Collection<Category> {
        if (animes.isEmpty()) return emptyList()
        return animes
            .map { getCategories.await(it.id).toSet() }
            .reduce { set1, set2 -> set1.intersect(set2) }
    }

    suspend fun getMixCategories(animes: List<Anime>): Collection<Category> {
        if (animes.isEmpty()) return emptyList()
        val nimeCategories = animes.map { getCategories.await(it.id).toSet() }
        val common = nimeCategories.reduce { set1, set2 -> set1.intersect(set2) }
        return nimeCategories.flatten().distinct().subtract(common)
    }

    /**
     * Queues the amount specified of unseen episodes from the list of animes given.
     *
     * @param amount the amount to queue or null to queue all
     */
    suspend fun downloadUnseenEpisodes(animes: List<Anime>, amount: Int?) {
        animes.forEach { anime ->
            val episodes = getNextEpisodes.await(anime.id)
                .fastFilterNot { episode ->
                    downloadManager.getQueuedDownloadOrNull(episode.id) != null ||
                        downloadManager.isEpisodeDownloaded(
                            episode.name,
                            episode.scanlator,
                            anime.title,
                            anime.source,
                        )
                }
                .let { if (amount != null) it.take(amount) else it }

            downloadManager.downloadEpisodes(anime, episodes)
        }
    }

    suspend fun markSeen(animes: List<Anime>, seen: Boolean) {
        animes.forEach { anime ->
            setSeenStatus.await(
                anime = anime,
                seen = seen,
            )
        }
    }

    suspend fun removeAnimes(animeList: List<Anime>, deleteFromLibrary: Boolean, deleteEpisodes: Boolean) {
        val animeToDelete = animeList.distinctBy { it.id }

        if (deleteFromLibrary) {
            val toDelete = animeToDelete.map {
                it.removeCovers(coverCache)
                it.removeBackgrounds(backgroundCache)
                AnimeUpdate(
                    favorite = false,
                    id = it.id,
                )
            }
            updateAnime.awaitAll(toDelete)
        }

        if (deleteEpisodes) {
            animeToDelete.forEach { anime ->
                val source = sourceManager.get(anime.source) as? AnimeHttpSource
                if (source != null) {
                    downloadManager.deleteAnime(anime, source)
                }
            }
        }
    }

    suspend fun setCategories(
        animeList: List<Anime>,
        addCategories: List<Long>,
        removeCategories: List<Long>,
    ) {
        animeList.forEach { anime ->
            val categoryIds = getCategories.await(anime.id)
                .map { it.id }
                .subtract(removeCategories.toSet())
                .plus(addCategories)
                .toList()

            setAnimeCategories.await(anime.id, categoryIds)
        }
    }
}
