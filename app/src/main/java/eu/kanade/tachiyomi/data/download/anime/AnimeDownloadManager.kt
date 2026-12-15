package eu.kanade.tachiyomi.data.download.anime

import android.content.Context
import android.os.PowerManager
import androidx.annotation.VisibleForTesting
import eu.kanade.tachiyomi.analytics.UsageAnalytics
import eu.kanade.tachiyomi.analytics.UsageFeature
import eu.kanade.tachiyomi.animesource.AnimeSource
import eu.kanade.tachiyomi.animesource.model.Video
import eu.kanade.tachiyomi.data.download.anime.model.AnimeDownload
import eu.kanade.tachiyomi.data.download.core.BatteryOptimizationChecker
import eu.kanade.tachiyomi.data.download.core.BatteryOptimizationPromptRequest
import eu.kanade.tachiyomi.data.download.core.DownloadQueueMutations
import eu.kanade.tachiyomi.data.download.model.DownloadDisplayStatus
import eu.kanade.tachiyomi.di.appGraph
import eu.kanade.tachiyomi.util.size
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asFlow
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.launch
import logcat.LogPriority
import tachiyomi.core.common.i18n.stringResource
import tachiyomi.core.common.util.system.logcat
import tachiyomi.domain.category.anime.interactor.GetAnimeCategories
import tachiyomi.domain.download.service.DownloadPreferences
import tachiyomi.domain.entries.anime.model.Anime
import tachiyomi.domain.items.episode.model.Episode
import tachiyomi.domain.source.anime.service.AnimeSourceManager
import tachiyomi.domain.storage.service.StorageManager
import tachiyomi.i18n.aniyomi.AYMR
import tachiyomi.source.local.entries.anime.LocalAnimeSource
import tachiyomi.source.local.io.ArchiveAnime
import tachiyomi.source.local.io.anime.LocalAnimeSourceFileSystem

/**
 * This class is used to manage episode downloads in the application. It must be instantiated once
 * and retrieved through dependency injection. You can use this class to queue new episodes or query
 * downloaded episodes.
 */
class AnimeDownloadManager(
    private val context: Context,
    private val usageAnalytics: UsageAnalytics = appGraph.usageAnalytics,
    private val storageManager: StorageManager = appGraph.storageManager,
    private val provider: AnimeDownloadProvider = appGraph.animeDownloadProvider,
    private val cache: AnimeDownloadCache = appGraph.animeDownloadCache,
    private val getCategories: GetAnimeCategories = appGraph.getAnimeCategories,
    private val sourceManager: AnimeSourceManager = appGraph.animeSourceManager,
    private val downloadPreferences: DownloadPreferences = appGraph.downloadPreferences,
    private val batteryOptimizationChecker: BatteryOptimizationChecker = BatteryOptimizationChecker(
        context,
        context.getSystemService(Context.POWER_SERVICE) as? PowerManager,
    ),
    private val downloaderForTesting: AnimeDownloader? = null,
    private val scopeForTesting: CoroutineScope? = null,
) {

    private val downloader: AnimeDownloader by lazy {
        downloaderForTesting
            ?: AnimeDownloader(context, provider, cache, sourceManager)
    }
    private val pendingDeleter: AnimeDownloadPendingDeleter by lazy { AnimeDownloadPendingDeleter(context) }

    @VisibleForTesting
    internal var notifier: AnimeDownloadNotifier = AnimeDownloadNotifier(context)

    /**
     * Manager-owned coroutine scope for background operations.
     * Uses SupervisorJob to prevent child failures from cancelling other operations.
     */
    private val exceptionHandler = CoroutineExceptionHandler { _, throwable ->
        logcat(LogPriority.ERROR, throwable) { "Unhandled exception in AnimeDownloadManager scope" }
    }

    private val scope = scopeForTesting ?: CoroutineScope(SupervisorJob() + Dispatchers.IO + exceptionHandler)

    /**
     * SharedFlow that emits battery optimization prompt requests when 10+ items
     * are queued and battery optimization is enabled.
     */
    private val _batteryOptimizationPromptFlow =
        MutableSharedFlow<BatteryOptimizationPromptRequest>(extraBufferCapacity = 1)

    /**
     * Public flow for battery optimization prompt requests.
     */
    val batteryOptimizationPromptFlow: SharedFlow<BatteryOptimizationPromptRequest> =
        _batteryOptimizationPromptFlow

    /**
     * Cancels the manager-owned coroutine scope, stopping all background operations.
     * Should be called when this manager is no longer needed.
     */
    fun close() {
        scope.cancel()
    }

    private val queueStartLock = Any()
    private var stopGeneration = 0L

    private val queueMutations: DownloadQueueMutations<AnimeDownload> by lazy {
        DownloadQueueMutations(
            queueState = downloader.queueState,
            itemId = { it.episode.id },
            createFromId = { id -> AnimeDownload.fromEpisodeId(id) },
            moveToFront = downloader::moveToFront,
            updateQueue = downloader::updateQueue,
            addToStart = downloader::addToStartOfQueue,
            removeFromQueueByIds = downloader::removeFromQueueByEpisodeIds,
            isRunning = { downloader.isRunning },
            pauseDownloader = downloader::pause,
            startDownloader = downloader::start,
            stopDownloader = { downloader.stop() },
            startDownloads = ::startDownloads,
            mutationScope = scope,
            awaitQueueRestore = downloader::awaitQueueRestore,
            retryDownload = { download ->
                if (downloader.retryFailed(download) && !downloader.isRunning) {
                    AnimeDownloadJob.start(context, resetFailed = false)
                }
            },
        )
    }

    val isRunning: Boolean
        get() = downloader.isRunning

    val queueState
        get() = downloader.queueState

    internal suspend fun awaitQueueRestore() = downloader.awaitQueueRestore()

    // For use by DownloadService only
    fun downloaderStart(resetFailed: Boolean = true): Boolean {
        // Reset crash count on successful start
        if (downloadPreferences.animeDownloadJobCrashCount().get() > 0) {
            downloadPreferences.animeDownloadJobCrashCount().set(0)
        }
        return if (resetFailed) downloader.start() else downloader.start(resetFailed = false)
    }
    fun markRetriesBlocked(status: DownloadDisplayStatus) = downloader.markRetriesBlocked(status)

    fun downloaderStop(
        reason: String? = null,
        blockedStatus: DownloadDisplayStatus? = null,
    ) = downloader.stop(reason, blockedStatus)

    val isDownloaderRunning
        get() = AnimeDownloadJob.isRunningFlow(context)

    /**
     * Tells the downloader to begin downloads.
     */
    fun startDownloads() {
        if (downloader.isRunning) return

        if (AnimeDownloadJob.isRunning(context)) {
            downloader.start()
        } else {
            AnimeDownloadJob.start(context)
        }
    }

    /**
     * Tells the downloader to pause downloads.
     */
    suspend fun retryDownload(id: Long) = queueMutations.retry(id)

    fun pauseDownloads() = synchronized(queueStartLock) {
        stopGeneration++
        downloader.pause()
        downloader.stop()
    }

    /**
     * Empties the download queue.
     */
    fun clearQueue() = synchronized(queueStartLock) {
        stopGeneration++
        downloader.clearQueue()
        downloader.stop()
    }

    /**
     * Returns the download from queue if the episode is queued for download
     * else it will return null which means that the episode is not queued for download
     *
     * @param episodeId the episode to check.
     */
    fun getQueuedDownloadOrNull(episodeId: Long): AnimeDownload? {
        return queueMutations.getQueuedDownloadOrNull(episodeId)
    }

    suspend fun startDownloadNow(episodeId: Long) {
        queueMutations.startDownloadNow(episodeId, guardedQueueStart())
    }

    private fun guardedQueueStart(): () -> Unit {
        val generation = synchronized(queueStartLock) { stopGeneration }
        return {
            synchronized(queueStartLock) {
                if (generation == stopGeneration) startDownloads()
            }
        }
    }

    suspend fun reorderQueueByEpisodeIds(episodeIds: List<Long>) {
        queueMutations.reorderQueueByIds(episodeIds)
    }

    /**
     * Tells the downloader to enqueue the given list of episodes.
     *
     * @param anime the anime of the episodes.
     * @param episodes the list of episodes to enqueue.
     * @param autoStart whether to start the downloader after enqueuing the episodes.
     * @param alt whether to use the alternative downloader
     */
    fun downloadEpisodes(
        anime: Anime,
        episodes: List<Episode>,
        autoStart: Boolean = true,
        alt: Boolean = false,
        video: Video? = null,
    ) {
        usageAnalytics.logDownloadsQueued(UsageFeature.AnimeDownload, episodes.size)
        downloader.queueEpisodes(anime, prepareEpisodes(episodes), autoStart, alt, video)
    }

    internal suspend fun downloadEpisodesAndAwait(anime: Anime, episodes: List<Episode>): Int {
        usageAnalytics.logDownloadsQueued(UsageFeature.AnimeDownload, episodes.size)
        return downloader.queueEpisodesAndAwait(anime, prepareEpisodes(episodes))
    }

    private fun prepareEpisodes(episodes: List<Episode>): List<Episode> {
        val filteredEpisodes = getEpisodesToDownload(episodes)
        if (filteredEpisodes.size >= 10 && !downloadPreferences.batteryOptimizationPromptShown().get()) {
            checkBatteryOptimization()
        }
        return filteredEpisodes
    }

    suspend fun addDownloadsToStartByEpisodeIds(episodeIds: List<Long>) {
        queueMutations.addDownloadsToStartByIds(episodeIds, guardedQueueStart())
    }

    /**
     * Enqueues episode IDs to the front of the queue using manager-owned structured scope.
     * Use this for call sites where no suspend scope is available.
     */
    fun addDownloadsToStartByEpisodeIdsAsync(episodeIds: List<Long>) {
        if (episodeIds.isEmpty()) return
        scope.launch {
            addDownloadsToStartByEpisodeIds(episodeIds)
        }
    }

    /**
     * Builds the page list of a downloaded episode.
     *
     * @param source the source of the episode.
     * @param anime the anime of the episode.
     * @param episode the downloaded episode.
     * @return an observable containing the list of pages from the episode.
     */
    fun buildVideo(source: AnimeSource, anime: Anime, episode: Episode): Video {
        val episodeDir =
            provider.findEpisodeDir(episode.name, episode.scanlator, anime.title, source)
        val files = episodeDir?.listFiles().orEmpty()
            .filter { "video" in it.type.orEmpty() }

        if (files.isEmpty()) {
            throw Exception(context.stringResource(AYMR.strings.video_list_empty_error))
        }

        val file = files[0]

        return Video(
            videoUrl = file.uri.toString(),
            videoTitle = "download: " + file.uri.toString(),
            initialized = true,
        ).apply { status = Video.State.READY }
    }

    /**
     * Returns true if the episode is downloaded.
     *
     * @param episodeName the name of the episode to query.
     * @param episodeScanlator scanlator of the episode to query
     * @param animeTitle the title of the anime to query.
     * @param sourceId the id of the source of the episode.
     * @param skipCache whether to skip the directory cache and check in the filesystem.
     */
    fun isEpisodeDownloaded(
        episodeName: String,
        episodeScanlator: String?,
        animeTitle: String,
        sourceId: Long,
        skipCache: Boolean = false,
    ): Boolean {
        return cache.isEpisodeDownloaded(
            episodeName,
            episodeScanlator,
            animeTitle,
            sourceId,
            skipCache,
        )
    }

    /**
     * Returns the amount of downloaded episodes.
     */
    fun getDownloadCount(): Int {
        return cache.getTotalDownloadCount()
    }

    /**
     * Returns the amount of downloaded/local episodes for an anime.
     *
     * @param anime the anime to check.
     */
    fun getDownloadCount(anime: Anime): Int {
        return if (anime.source == LocalAnimeSource.ID) {
            LocalAnimeSourceFileSystem(storageManager).getFilesInAnimeDirectory(anime.url)
                .count { ArchiveAnime.isSupported(it) }
        } else {
            cache.getDownloadCount(anime)
        }
    }

    /**
     * Returns the size of downloaded/local episodes for an anime.
     *
     * @param anime the anime to check.
     */
    fun getDownloadSize(anime: Anime): Long {
        return if (anime.source == LocalAnimeSource.ID) {
            LocalAnimeSourceFileSystem(storageManager).getAnimeDirectory(anime.url)
                ?.size() ?: 0L
        } else {
            cache.getDownloadSize(anime)
        }
    }

    fun cancelQueuedDownloads(downloads: List<AnimeDownload>) {
        scope.launch {
            removeFromDownloadQueue(downloads.map { it.episode })
        }
    }

    /**
     * Deletes the directories of a list of downloaded episodes.
     *
     * @param episodes the list of episodes to delete.
     * @param anime the anime of the episodes.
     * @param source the source of the episodes.
     */
    fun deleteEpisodes(episodes: List<Episode>, anime: Anime, source: AnimeSource) {
        scope.launch {
            val filteredEpisodes = getEpisodesToDelete(episodes, anime)
            if (filteredEpisodes.isEmpty()) return@launch

            removeFromDownloadQueue(filteredEpisodes)
            val (animeDir, episodeDirs) = provider.findEpisodeDirs(filteredEpisodes, anime, source)
            episodeDirs.forEach { it.delete() }
            cache.removeEpisodes(filteredEpisodes, anime)

            // Delete anime directory if empty
            if (animeDir?.listFiles()?.isEmpty() == true) {
                deleteAnime(anime, source, removeQueued = false)
            }
        }
    }

    /**
     * Deletes the directory of a downloaded anime.
     *
     * @param anime the anime to delete.
     * @param source the source of the anime.
     * @param removeQueued whether to also remove queued downloads.
     */
    fun deleteAnime(anime: Anime, source: AnimeSource, removeQueued: Boolean = true) {
        scope.launch {
            deleteAnimeFiles(anime, source, removeQueued)
        }
    }

    suspend fun deleteAnimeAndAwait(anime: Anime, source: AnimeSource, removeQueued: Boolean = true) {
        scope.async {
            deleteAnimeFiles(anime, source, removeQueued)
        }.await()
    }

    private suspend fun deleteAnimeFiles(anime: Anime, source: AnimeSource, removeQueued: Boolean) {
        if (removeQueued) {
            removeQueuedAnimeFromQueue(anime)
        }
        provider.findAnimeDir(anime.title, source)?.delete()
        cache.removeAnime(anime)
        val sourceDir = provider.findSourceDir(source)
        if (sourceDir?.listFiles()?.isEmpty() == true) {
            sourceDir.delete()
            cache.removeSource(source)
        }
    }

    private suspend fun removeQueuedAnimeFromQueue(anime: Anime) {
        awaitQueueRestore()
        val episodeIds = queueState.value
            .filter { it.anime.id == anime.id }
            .map { it.episode.id }
        queueMutations.removeFromQueueSafelyByItemIds(episodeIds)
    }

    private suspend fun removeFromDownloadQueue(episodes: List<Episode>) {
        queueMutations.removeFromQueueSafelyByItemIds(episodes.map { it.id })
    }

    /**
     * Adds a list of episodes to be deleted later.
     *
     * @param episodes the list of episodes to delete.
     * @param anime the anime of the episodes.
     */
    suspend fun enqueueEpisodesToDelete(episodes: List<Episode>, anime: Anime) {
        pendingDeleter.addEpisodes(getEpisodesToDelete(episodes, anime), anime)
    }

    /**
     * Triggers the execution of the deletion of pending episodes.
     * Note: This queues async deletion operations for each anime.
     * The method returns immediately; deletions execute in the background.
     */
    fun deletePendingEpisodes() {
        val pendingEpisodes = pendingDeleter.getPendingEpisodes()
        for ((anime, episodes) in pendingEpisodes) {
            val source = sourceManager.get(anime.source) ?: continue
            deleteEpisodes(episodes, anime, source)
        }
    }

    /**
     * Renames source download folder
     *
     * @param oldSource the old source.
     * @param newSource the new source.
     */
    fun renameSource(oldSource: AnimeSource, newSource: AnimeSource) {
        val oldFolder = provider.findSourceDir(oldSource) ?: return
        val newName = provider.getSourceDirName(newSource)

        if (oldFolder.name == newName) return

        val capitalizationChanged = oldFolder.name.equals(newName, ignoreCase = true)
        if (capitalizationChanged) {
            val tempName = newName + AnimeDownloader.TMP_DIR_SUFFIX
            if (!oldFolder.renameTo(tempName)) {
                logcat(LogPriority.ERROR) { "Failed to rename source download folder: ${oldFolder.name}" }
                return
            }
        }

        if (!oldFolder.renameTo(newName)) {
            logcat(LogPriority.ERROR) { "Failed to rename source download folder: ${oldFolder.name}" }
        }
    }

    /**
     * Renames an already downloaded episode
     *
     * @param source the source of the anime.
     * @param anime the anime of the episode.
     * @param oldEpisode the existing episode with the old name.
     * @param newEpisode the target episode with the new name.
     */
    suspend fun renameEpisode(source: AnimeSource, anime: Anime, oldEpisode: Episode, newEpisode: Episode) {
        val oldNames = provider.getValidEpisodeDirNames(oldEpisode.name, oldEpisode.scanlator)
        val animeDir = provider.getAnimeDir(anime.title, source)

        // Assume there's only 1 version of the episode name formats present
        val oldFolder = oldNames.asSequence()
            .mapNotNull { animeDir.findFile(it) }
            .firstOrNull()

        val newName = provider.getEpisodeDirName(newEpisode.name, newEpisode.scanlator)

        if (oldFolder?.name == newName) return

        if (oldFolder?.renameTo(newName) == true) {
            cache.removeEpisode(oldEpisode, anime)
            cache.addEpisode(newName, animeDir, anime)
        } else {
            logcat(LogPriority.ERROR) { "Could not rename downloaded episode: ${oldNames.joinToString()}" }
        }
    }

    private suspend fun getEpisodesToDelete(episodes: List<Episode>, anime: Anime): List<Episode> {
        // Retrieve the categories that are set to exclude from being deleted on read
        val categoriesToExclude =
            downloadPreferences.removeExcludeAnimeCategories().get().map(String::toLong)

        val categoriesForAnime = getCategories.await(anime.id)
            .map { it.id }
            .ifEmpty { listOf(0) }
        val filteredCategoryAnime = if (categoriesForAnime.intersect(categoriesToExclude).isNotEmpty()) {
            episodes.filterNot { it.seen }
        } else {
            episodes
        }

        return if (!downloadPreferences.removeBookmarkedChapters().get()) {
            filteredCategoryAnime.filterNot { it.bookmark }
        } else {
            filteredCategoryAnime
        }
    }

    private fun getEpisodesToDownload(episodes: List<Episode>): List<Episode> {
        return if (!downloadPreferences.downloadFillermarkedItems().get()) {
            episodes.filterNot { it.fillermark }
        } else {
            episodes
        }
    }

    fun statusFlow(): Flow<AnimeDownload> = queueState
        .flatMapLatest { downloads ->
            downloads
                .map { download ->
                    merge(
                        download.statusFlow.drop(1).map { download },
                        download.displayStatusFlow.drop(1).map { download },
                    )
                }
                .merge()
        }
        .onStart {
            emitAll(
                queueState.value.filter { download -> download.status == AnimeDownload.State.DOWNLOADING }
                    .asFlow(),
            )
        }

    fun progressFlow(): Flow<AnimeDownload> = queueState
        .flatMapLatest { downloads ->
            downloads
                .map { download ->
                    download.progressFlow.drop(1).map { download }
                }
                .merge()
        }
        .onStart {
            emitAll(
                queueState.value.filter { download -> download.status == AnimeDownload.State.DOWNLOADING }
                    .asFlow(),
            )
        }

    /**
     * Increments the job crash counter and notifies user if threshold is reached.
     * Called when WorkManager job crashes with unhandled exception.
     */
    fun incrementJobCrashCount() {
        val currentCount = downloadPreferences.animeDownloadJobCrashCount().get()
        val newCount = currentCount + 1
        downloadPreferences.animeDownloadJobCrashCount().set(newCount)

        if (newCount >= 3) {
            logcat(LogPriority.ERROR) { "Anime download job crashed $newCount times consecutively" }
            notifier.onCrashThresholdExceeded()
        }
    }

    /**
     * Checks if battery optimization is disabled and logs a warning if not.
     * Called when user queues 10+ items for download.
     * Emits a BatteryOptimizationPromptRequest if optimization is enabled.
     */
    private fun checkBatteryOptimization() {
        if (batteryOptimizationChecker.isOptimizationEnabled()) {
            logcat(LogPriority.WARN) {
                "Battery optimization is enabled - bulk downloads may be interrupted. " +
                    "Consider exempting app from battery optimization."
            }

            // Emit the battery optimization prompt signal
            // Launch on the scope's context (Dispatchers.IO in production, test dispatcher in tests)
            scope.launch {
                try {
                    _batteryOptimizationPromptFlow.emit(BatteryOptimizationPromptRequest())
                } catch (e: Exception) {
                    logcat(LogPriority.ERROR, e) {
                        "Failed to emit battery optimization prompt"
                    }
                }
            }
        }

        // Mark as shown so we don't prompt again
        downloadPreferences.batteryOptimizationPromptShown().set(true)
    }
}
