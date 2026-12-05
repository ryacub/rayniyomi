package eu.kanade.tachiyomi.data.migration

import dev.zacsweers.metro.Inject
import eu.kanade.domain.entries.anime.interactor.UpdateAnime
import eu.kanade.domain.entries.anime.model.hasCustomBackground
import eu.kanade.domain.entries.anime.model.hasCustomCover
import eu.kanade.domain.entries.anime.model.toSAnime
import eu.kanade.domain.items.episode.interactor.SyncEpisodesWithSource
import eu.kanade.domain.items.episode.model.toSourceEpisodes
import eu.kanade.tachiyomi.animesource.AnimeSource
import eu.kanade.tachiyomi.animesource.model.SEpisode
import eu.kanade.tachiyomi.data.cache.AnimeBackgroundCache
import eu.kanade.tachiyomi.data.cache.AnimeCoverCache
import eu.kanade.tachiyomi.data.download.anime.AnimeDownloadManager
import eu.kanade.tachiyomi.data.track.EnhancedAnimeTracker
import eu.kanade.tachiyomi.data.track.TrackerManager
import eu.kanade.tachiyomi.ui.browse.anime.migration.AnimeMigrationFlags
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.first
import logcat.LogPriority
import tachiyomi.core.common.util.system.logcat
import tachiyomi.data.source.anime.AnimeSourceGateway
import tachiyomi.domain.category.anime.interactor.GetAnimeCategories
import tachiyomi.domain.category.anime.interactor.SetAnimeCategories
import tachiyomi.domain.entries.anime.interactor.GetAnime
import tachiyomi.domain.entries.anime.model.Anime
import tachiyomi.domain.entries.anime.model.AnimeUpdate
import tachiyomi.domain.items.episode.interactor.GetEpisodesByAnimeId
import tachiyomi.domain.items.episode.interactor.UpdateEpisode
import tachiyomi.domain.items.episode.model.toEpisodeUpdate
import tachiyomi.domain.source.anime.service.AnimeSourceManager
import tachiyomi.domain.track.anime.interactor.GetAnimeTracks
import tachiyomi.domain.track.anime.interactor.InsertAnimeTrack

data class AnimeMigrationRequest(
    val oldId: Long,
    val newId: Long,
    val replace: Boolean,
    val flags: Int,
    val oldEpisodeFlags: Long,
    val oldViewerFlags: Long,
    val newDateAdded: Long,
)

@Inject
class AnimeMigrator(
    private val sourceManager: AnimeSourceManager,
    private val downloadManager: AnimeDownloadManager,
    private val updateAnime: UpdateAnime,
    private val getAnime: GetAnime,
    private val getEpisodesByAnimeId: GetEpisodesByAnimeId,
    private val syncEpisodesWithSource: SyncEpisodesWithSource,
    private val updateEpisode: UpdateEpisode,
    private val getCategories: GetAnimeCategories,
    private val setAnimeCategories: SetAnimeCategories,
    private val getTracks: GetAnimeTracks,
    private val insertTrack: InsertAnimeTrack,
    private val coverCache: AnimeCoverCache,
    private val backgroundCache: AnimeBackgroundCache,
    private val trackerManager: TrackerManager,
) {

    private val enhancedServices by lazy {
        trackerManager.trackers.filterIsInstance<EnhancedAnimeTracker>()
    }

    suspend fun migrate(request: AnimeMigrationRequest): MigrationResult {
        val oldAnime = getAnime.await(request.oldId) ?: return MigrationResult.Failure("The old entry is missing")
        val newAnime = getAnime.await(request.newId) ?: return MigrationResult.Failure("The new entry is missing")
        if (oldAnime.fetchType != newAnime.fetchType) {
            return MigrationResult.Failure("The entries have different fetch types")
        }
        sourceManager.isInitialized.first { it }
        val source = sourceManager.get(newAnime.source)
            ?: return MigrationResult.Failure("The source of the new entry is missing")
        val prevSource = sourceManager.get(oldAnime.source)

        return try {
            val update = AnimeSourceGateway.episodeSnapshot(source, newAnime.toSAnime()) {
                getEpisodesByAnimeId.await(newAnime.id).toSourceEpisodes()
            }

            migrateAnimeInternal(
                oldSource = prevSource,
                newSource = source,
                oldAnime = oldAnime,
                newAnime = newAnime.copy(memo = update.anime.memo),
                sourceEpisodes = update.episodes,
                request = request,
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            logcat(LogPriority.ERROR, e)
            MigrationResult.Failure(e.message ?: e::class.java.simpleName)
        }
    }

    private suspend fun migrateAnimeInternal(
        oldSource: AnimeSource?,
        newSource: AnimeSource,
        oldAnime: Anime,
        newAnime: Anime,
        sourceEpisodes: List<SEpisode>,
        request: AnimeMigrationRequest,
    ): MigrationResult {
        val replace = request.replace
        val flags = request.flags
        val migrateEpisodes = AnimeMigrationFlags.hasEpisodes(flags)
        val migrateCategories = AnimeMigrationFlags.hasCategories(flags)
        val migrateCustomCover = AnimeMigrationFlags.hasCustomCover(flags)
        val migrateCustomBackground = AnimeMigrationFlags.hasCustomBackground(flags)
        val deleteDownloaded = AnimeMigrationFlags.hasDeleteDownloaded(flags)

        syncEpisodesWithSource.await(sourceEpisodes, newAnime, newSource)

        // Update chapters read, bookmark and dateFetch
        if (migrateEpisodes) {
            val prevAnimeEpisodes = getEpisodesByAnimeId.await(oldAnime.id)
            val animeEpisodes = getEpisodesByAnimeId.await(newAnime.id)

            val maxEpisodeSeen = prevAnimeEpisodes
                .filter { it.seen }
                .maxOfOrNull { it.episodeNumber }

            val updatedAnimeEpisodes = animeEpisodes.map { animeEpisode ->
                var updatedEpisode = animeEpisode
                if (updatedEpisode.isRecognizedNumber) {
                    val prevEpisode = prevAnimeEpisodes
                        .find { it.isRecognizedNumber && it.episodeNumber == updatedEpisode.episodeNumber }

                    if (prevEpisode != null) {
                        updatedEpisode = updatedEpisode.copy(
                            dateFetch = prevEpisode.dateFetch,
                            bookmark = prevEpisode.bookmark,
                        )
                    }

                    if (maxEpisodeSeen != null && updatedEpisode.episodeNumber <= maxEpisodeSeen) {
                        updatedEpisode = updatedEpisode.copy(seen = true)
                    }
                }

                updatedEpisode
            }

            val episodeUpdates = updatedAnimeEpisodes.map { it.toEpisodeUpdate() }
            updateEpisode.awaitAll(episodeUpdates)
        }

        // Update categories
        if (migrateCategories) {
            val categoryIds = getCategories.await(oldAnime.id).map { it.id }
            setAnimeCategories.await(newAnime.id, categoryIds)
        }

        // Update track
        getTracks.await(oldAnime.id).mapNotNull { track ->
            val updatedTrack = track.copy(animeId = newAnime.id)

            val service = enhancedServices
                .firstOrNull { it.isTrackFrom(updatedTrack, oldAnime, oldSource) }

            if (service != null) {
                service.migrateTrack(updatedTrack, newAnime, newSource)
            } else {
                updatedTrack
            }
        }
            .takeIf { it.isNotEmpty() }
            ?.let { insertTrack.awaitAll(it) }

        // Update custom cover (recheck if custom cover exists)
        if (migrateCustomCover && oldAnime.hasCustomCover(coverCache)) {
            coverCache.getCustomCoverFile(oldAnime.id).inputStream().use {
                coverCache.setCustomCoverToCache(newAnime, it)
            }
        }

        // Update custom background (recheck if custom background exists)
        if (migrateCustomBackground && oldAnime.hasCustomBackground(backgroundCache)) {
            backgroundCache.getCustomBackgroundFile(oldAnime.id).inputStream().use {
                backgroundCache.setCustomBackgroundToCache(newAnime, it)
            }
        }

        val addedToLibrary = updateAnime.await(
            AnimeUpdate(
                id = newAnime.id,
                favorite = true,
                memo = newAnime.memo,
                episodeFlags = request.oldEpisodeFlags,
                viewerFlags = request.oldViewerFlags,
                dateAdded = request.newDateAdded,
            ),
        )
        if (!addedToLibrary) return MigrationResult.Failure("The library update was rejected")
        if (replace && !updateAnime.awaitUpdateFavorite(oldAnime.id, favorite = false)) {
            return MigrationResult.Failure("The old entry could not be removed from the library")
        }

        if (deleteDownloaded && oldSource != null) {
            downloadManager.deleteAnimeAndAwait(oldAnime, oldSource)
        }
        return MigrationResult.Success
    }
}
