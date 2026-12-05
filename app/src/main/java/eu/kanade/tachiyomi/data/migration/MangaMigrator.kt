package eu.kanade.tachiyomi.data.migration

import dev.zacsweers.metro.Inject
import eu.kanade.domain.entries.manga.interactor.UpdateManga
import eu.kanade.domain.entries.manga.model.hasCustomCover
import eu.kanade.domain.source.manga.interactor.UpdateMangaFromRemote
import eu.kanade.tachiyomi.data.cache.MangaCoverCache
import eu.kanade.tachiyomi.data.download.manga.MangaDownloadManager
import eu.kanade.tachiyomi.data.track.EnhancedMangaTracker
import eu.kanade.tachiyomi.data.track.TrackerManager
import eu.kanade.tachiyomi.source.MangaSource
import eu.kanade.tachiyomi.ui.browse.manga.migration.MangaMigrationFlags
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.first
import logcat.LogPriority
import tachiyomi.core.common.util.system.logcat
import tachiyomi.domain.category.manga.interactor.GetMangaCategories
import tachiyomi.domain.category.manga.interactor.SetMangaCategories
import tachiyomi.domain.entries.manga.interactor.GetManga
import tachiyomi.domain.entries.manga.model.LinkMangaSourcesResult
import tachiyomi.domain.entries.manga.model.Manga
import tachiyomi.domain.entries.manga.model.MangaUpdate
import tachiyomi.domain.entries.manga.repository.MangaSourceLinkRepository
import tachiyomi.domain.items.chapter.interactor.GetChaptersByMangaId
import tachiyomi.domain.items.chapter.interactor.UpdateChapter
import tachiyomi.domain.items.chapter.model.toChapterUpdate
import tachiyomi.domain.source.manga.service.MangaSourceManager
import tachiyomi.domain.track.manga.interactor.GetMangaTracks
import tachiyomi.domain.track.manga.interactor.InsertMangaTrack

data class MangaMigrationRequest(
    val oldId: Long,
    val newId: Long,
    val replace: Boolean,
    val flags: Int,
    val oldChapterFlags: Long,
    val oldViewerFlags: Long,
    val newDateAdded: Long,
    val link: LinkMove?,
)

@Inject
class MangaMigrator(
    private val sourceManager: MangaSourceManager,
    private val downloadManager: MangaDownloadManager,
    private val updateManga: UpdateManga,
    private val getManga: GetManga,
    private val getChaptersByMangaId: GetChaptersByMangaId,
    private val updateMangaFromRemote: UpdateMangaFromRemote,
    private val updateChapter: UpdateChapter,
    private val getCategories: GetMangaCategories,
    private val setMangaCategories: SetMangaCategories,
    private val getTracks: GetMangaTracks,
    private val insertTrack: InsertMangaTrack,
    private val coverCache: MangaCoverCache,
    private val trackerManager: TrackerManager,
    private val sourceLinkRepository: MangaSourceLinkRepository,
) {

    private val enhancedServices by lazy {
        trackerManager.trackers.filterIsInstance<EnhancedMangaTracker>()
    }

    suspend fun migrate(request: MangaMigrationRequest): MigrationResult {
        val oldManga = getManga.await(request.oldId) ?: return MigrationResult.Failure("The old entry is missing")
        val newManga = getManga.await(request.newId) ?: return MigrationResult.Failure("The new entry is missing")
        sourceManager.isInitialized.first { it }
        val source = sourceManager.get(newManga.source)
            ?: return MigrationResult.Failure("The source of the new entry is missing")
        val prevSource = sourceManager.get(oldManga.source)

        return try {
            updateMangaFromRemote(newManga, fetchChapters = true).getOrThrow()

            migrateMangaInternal(
                oldSource = prevSource,
                newSource = source,
                oldManga = oldManga,
                newManga = newManga,
                request = request,
            ).also { if (it == MigrationResult.Success) moveLink(request) }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            logcat(LogPriority.ERROR, e)
            MigrationResult.Failure(e.message ?: e::class.java.simpleName)
        }
    }

    private suspend fun migrateMangaInternal(
        oldSource: MangaSource?,
        newSource: MangaSource,
        oldManga: Manga,
        newManga: Manga,
        request: MangaMigrationRequest,
    ): MigrationResult {
        val replace = request.replace
        val flags = request.flags
        val migrateChapters = MangaMigrationFlags.hasChapters(flags)
        val migrateCategories = MangaMigrationFlags.hasCategories(flags)
        val migrateCustomCover = MangaMigrationFlags.hasCustomCover(flags)
        val deleteDownloaded = MangaMigrationFlags.hasDeleteDownloaded(flags)

        // Update chapters read, bookmark and dateFetch
        if (migrateChapters) {
            val prevMangaChapters = getChaptersByMangaId.await(oldManga.id)
            val mangaChapters = getChaptersByMangaId.await(newManga.id)

            val maxChapterRead = prevMangaChapters
                .filter { it.read }
                .maxOfOrNull { it.chapterNumber }

            val updatedMangaChapters = mangaChapters.map { mangaChapter ->
                var updatedChapter = mangaChapter
                if (updatedChapter.isRecognizedNumber) {
                    val prevChapter = prevMangaChapters
                        .find { it.isRecognizedNumber && it.chapterNumber == updatedChapter.chapterNumber }

                    if (prevChapter != null) {
                        updatedChapter = updatedChapter.copy(
                            dateFetch = prevChapter.dateFetch,
                            bookmark = prevChapter.bookmark,
                        )
                    }

                    if (maxChapterRead != null && updatedChapter.chapterNumber <= maxChapterRead) {
                        updatedChapter = updatedChapter.copy(read = true)
                    }
                }

                updatedChapter
            }

            val chapterUpdates = updatedMangaChapters.map { it.toChapterUpdate() }
            updateChapter.awaitAll(chapterUpdates)
        }

        // Update categories
        if (migrateCategories) {
            val categoryIds = getCategories.await(oldManga.id).map { it.id }
            setMangaCategories.await(newManga.id, categoryIds)
        }

        // Update track
        getTracks.await(oldManga.id).mapNotNull { track ->
            val updatedTrack = track.copy(mangaId = newManga.id)

            val service = enhancedServices
                .firstOrNull { it.isTrackFrom(updatedTrack, oldManga, oldSource) }

            if (service != null) {
                service.migrateTrack(updatedTrack, newManga, newSource)
            } else {
                updatedTrack
            }
        }
            .takeIf { it.isNotEmpty() }
            ?.let { insertTrack.awaitAll(it) }

        // Update custom cover (recheck if custom cover exists)
        if (migrateCustomCover && oldManga.hasCustomCover(coverCache)) {
            coverCache.getCustomCoverFile(oldManga.id).inputStream().use {
                coverCache.setCustomCoverToCache(newManga, it)
            }
        }

        val addedToLibrary = updateManga.await(
            MangaUpdate(
                id = newManga.id,
                favorite = true,
                chapterFlags = request.oldChapterFlags,
                viewerFlags = request.oldViewerFlags,
                dateAdded = request.newDateAdded,
            ),
        )
        if (!addedToLibrary) return MigrationResult.Failure("The library update was rejected")
        if (replace && !updateManga.awaitUpdateFavorite(oldManga.id, favorite = false)) {
            return MigrationResult.Failure("The old entry could not be removed from the library")
        }

        if (deleteDownloaded && oldSource != null) {
            downloadManager.deleteMangaAndAwait(oldManga, oldSource)
        }
        return MigrationResult.Success
    }

    private suspend fun moveLink(request: MangaMigrationRequest) {
        val link = request.link ?: return
        if (!request.replace) return
        val result = try {
            sourceLinkRepository.moveLink(request.oldId, request.newId, link.otherId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            logcat(LogPriority.ERROR, e) { "Moving the source link failed" }
            return
        }
        val movedOrDropped = result == LinkMangaSourcesResult.Linked ||
            result == LinkMangaSourcesResult.AlreadyLinked ||
            link.otherId == request.newId
        if (!movedOrDropped) {
            logcat(LogPriority.ERROR) { "Moving the source link gave $result" }
        }
    }
}
