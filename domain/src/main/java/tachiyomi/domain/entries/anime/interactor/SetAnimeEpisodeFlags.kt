package tachiyomi.domain.entries.anime.interactor

import tachiyomi.domain.entries.anime.model.Anime
import tachiyomi.domain.entries.anime.model.AnimeUpdate
import tachiyomi.domain.entries.anime.repository.AnimeRepository

class SetAnimeEpisodeFlags(
    private val animeRepository: AnimeRepository,
) {

    suspend fun awaitSetDownloadedFilter(anime: Anime, flag: Long): Boolean {
        return updateFlags(anime, flag, Anime.EPISODE_DOWNLOADED_MASK)
    }

    suspend fun awaitSetUnseenFilter(anime: Anime, flag: Long): Boolean {
        return updateFlags(anime, flag, Anime.EPISODE_UNSEEN_MASK)
    }

    suspend fun awaitSetBookmarkFilter(anime: Anime, flag: Long): Boolean {
        return updateFlags(anime, flag, Anime.EPISODE_BOOKMARKED_MASK)
    }

    suspend fun awaitSetFillermarkFilter(anime: Anime, flag: Long): Boolean {
        return updateFlags(anime, flag, Anime.EPISODE_FILLERMARKED_MASK)
    }

    suspend fun awaitResetFilters(anime: Anime, keepDownloaded: Boolean): Boolean {
        val filters = Anime.EPISODE_UNSEEN_MASK or Anime.EPISODE_BOOKMARKED_MASK or
            Anime.EPISODE_FILLERMARKED_MASK
        val mask = if (keepDownloaded) filters else filters or Anime.EPISODE_DOWNLOADED_MASK
        return updateFlags(anime, Anime.SHOW_ALL, mask)
    }

    suspend fun awaitSetDisplayMode(anime: Anime, flag: Long): Boolean {
        return updateFlags(anime, flag, Anime.EPISODE_DISPLAY_MASK)
    }

    suspend fun awaitSetSortingModeOrFlipOrder(anime: Anime, flag: Long): Boolean {
        if (anime.sorting != flag) {
            return updateFlags(
                anime,
                flag or Anime.EPISODE_SORT_ASC,
                Anime.EPISODE_SORTING_MASK or Anime.EPISODE_SORT_DIR_MASK,
            )
        }
        // The title shows the order that the user tapped on.
        val order = if (anime.sortDescending()) Anime.EPISODE_SORT_ASC else Anime.EPISODE_SORT_DESC
        return updateFlags(anime, order, Anime.EPISODE_SORT_DIR_MASK)
    }

    suspend fun awaitSetSortingModeAndOrder(anime: Anime, sortingMode: Long, sortingDirection: Long): Boolean =
        updateFlags(
            anime,
            sortingMode or sortingDirection,
            Anime.EPISODE_SORTING_MASK or Anime.EPISODE_SORT_DIR_MASK,
        )

    suspend fun awaitShowEpisodePreviews(anime: Anime, flag: Long): Boolean {
        return updateFlags(anime, flag, Anime.EPISODE_PREVIEWS_MASK)
    }

    suspend fun awaitShowEpisodeSummaries(anime: Anime, flag: Long): Boolean {
        return updateFlags(anime, flag, Anime.EPISODE_SUMMARIES_MASK)
    }

    suspend fun awaitSetAllFlags(
        animeIds: List<Long>,
        unseenFilter: Long,
        downloadedFilter: Long,
        bookmarkedFilter: Long,
        fillermarkedFilter: Long,
        sortingMode: Long,
        sortingDirection: Long,
        displayMode: Long,
        showPreviews: Long,
        showSummaries: Long,
    ): Boolean {
        if (animeIds.isEmpty()) return true
        val episodeFlags = 0L.setFlag(unseenFilter, Anime.EPISODE_UNSEEN_MASK)
            .setFlag(downloadedFilter, Anime.EPISODE_DOWNLOADED_MASK)
            .setFlag(bookmarkedFilter, Anime.EPISODE_BOOKMARKED_MASK)
            .setFlag(fillermarkedFilter, Anime.EPISODE_FILLERMARKED_MASK)
            .setFlag(sortingMode, Anime.EPISODE_SORTING_MASK)
            .setFlag(sortingDirection, Anime.EPISODE_SORT_DIR_MASK)
            .setFlag(displayMode, Anime.EPISODE_DISPLAY_MASK)
            .setFlag(showPreviews, Anime.EPISODE_PREVIEWS_MASK)
            .setFlag(showSummaries, Anime.EPISODE_SUMMARIES_MASK)
        return animeRepository.updateAllAnime(animeIds.map { AnimeUpdate(id = it, episodeFlags = episodeFlags) })
    }

    private suspend fun updateFlags(anime: Anime, flag: Long, mask: Long): Boolean {
        val stored = animeRepository.getAnimeById(anime.id).episodeFlags
        return animeRepository.updateAnime(
            AnimeUpdate(id = anime.id, episodeFlags = stored.setFlag(flag, mask)),
        )
    }

    private fun Long.setFlag(flag: Long, mask: Long): Long {
        return this and mask.inv() or (flag and mask)
    }
}
