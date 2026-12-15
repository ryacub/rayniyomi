package eu.kanade.tachiyomi.data.download.manga

import android.content.Context
import android.os.PowerManager
import androidx.annotation.VisibleForTesting
import com.hippo.unifile.UniFile
import eu.kanade.tachiyomi.analytics.UsageAnalytics
import eu.kanade.tachiyomi.analytics.UsageFeature
import eu.kanade.tachiyomi.data.download.core.BatteryOptimizationChecker
import eu.kanade.tachiyomi.data.download.core.BatteryOptimizationPromptRequest
import eu.kanade.tachiyomi.data.download.core.DownloadQueueMutations
import eu.kanade.tachiyomi.data.download.manga.model.DownloadedChapterPage
import eu.kanade.tachiyomi.data.download.manga.model.MangaDownload
import eu.kanade.tachiyomi.data.download.model.DownloadDisplayStatus
import eu.kanade.tachiyomi.data.translation.TranslationStorageLayout
import eu.kanade.tachiyomi.di.appGraph
import eu.kanade.tachiyomi.source.MangaSource
import eu.kanade.tachiyomi.util.lang.compareToCaseInsensitiveNaturalOrder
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
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import logcat.LogPriority
import mihon.core.archive.archiveReader
import tachiyomi.core.common.i18n.stringResource
import tachiyomi.core.common.storage.extension
import tachiyomi.core.common.util.system.ImageUtil
import tachiyomi.core.common.util.system.logcat
import tachiyomi.domain.category.manga.interactor.GetMangaCategories
import tachiyomi.domain.download.service.DownloadPreferences
import tachiyomi.domain.entries.manga.model.Manga
import tachiyomi.domain.items.chapter.model.Chapter
import tachiyomi.domain.source.manga.service.MangaSourceManager
import tachiyomi.domain.storage.service.StorageManager
import tachiyomi.i18n.MR
import tachiyomi.source.local.entries.manga.LocalMangaSource
import tachiyomi.source.local.io.ArchiveManga
import tachiyomi.source.local.io.manga.LocalMangaSourceFileSystem

/**
 * This class is used to manage chapter downloads in the application. It must be instantiated once
 * and retrieved through dependency injection. You can use this class to queue new chapters or query
 * downloaded chapters.
 */
class MangaDownloadManager(
    private val context: Context,
    private val usageAnalytics: UsageAnalytics = appGraph.usageAnalytics,
    private val storageManager: StorageManager = appGraph.storageManager,
    private val provider: MangaDownloadProvider = appGraph.mangaDownloadProvider,
    private val cache: MangaDownloadCache = appGraph.mangaDownloadCache,
    private val getCategories: GetMangaCategories = appGraph.getMangaCategories,
    private val sourceManager: MangaSourceManager = appGraph.mangaSourceManager,
    private val downloadPreferences: DownloadPreferences = appGraph.downloadPreferences,
    private val batteryOptimizationChecker: BatteryOptimizationChecker = BatteryOptimizationChecker(
        context,
        context.getSystemService(Context.POWER_SERVICE) as? PowerManager,
    ),
    private val downloaderForTesting: MangaDownloader? = null,
    private val scopeForTesting: CoroutineScope? = null,
    private val chapterArchiveOpener: (UniFile) -> ChapterArchive =
        { file -> ChapterArchiveReaderAdapter(file.archiveReader(context)) },
) {
    private val downloader: MangaDownloader by lazy {
        downloaderForTesting ?: MangaDownloader(context, provider, cache)
    }
    private val pendingDeleter: MangaDownloadPendingDeleter by lazy { MangaDownloadPendingDeleter(context) }

    @VisibleForTesting
    internal var notifier: MangaDownloadNotifier = MangaDownloadNotifier(context)

    /**
     * Manager-owned coroutine scope for background operations.
     * Uses SupervisorJob to prevent child failures from cancelling other operations.
     */
    private val exceptionHandler = CoroutineExceptionHandler { _, throwable ->
        logcat(LogPriority.ERROR, throwable) { "Unhandled exception in MangaDownloadManager scope" }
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
     * Should be called when the manager is no longer needed.
     */
    fun close() {
        scope.cancel()
    }

    /**
     * Mutex to synchronize download queue manipulation operations.
     * Prevents race conditions when multiple coroutines modify the queue concurrently.
     */
    private val queueMutex = Mutex()

    private val queueStartLock = Any()
    private var stopGeneration = 0L

    private val queueMutations: DownloadQueueMutations<MangaDownload> by lazy {
        DownloadQueueMutations(
            queueState = downloader.queueState,
            itemId = { it.chapter.id },
            createFromId = { id -> MangaDownload.fromChapterId(id) },
            moveToFront = downloader::moveToFront,
            updateQueue = downloader::updateQueue,
            addToStart = downloader::addToStartOfQueue,
            removeFromQueueByIds = downloader::removeFromQueueByChapterIds,
            isRunning = { downloader.isRunning },
            pauseDownloader = downloader::pause,
            startDownloader = downloader::start,
            stopDownloader = { downloader.stop() },
            startDownloads = ::startDownloads,
            mutationScope = scope,
            awaitQueueRestore = downloader::awaitQueueRestore,
            retryDownload = { download ->
                if (downloader.retryFailed(download) && !downloader.isRunning) {
                    MangaDownloadJob.start(context, resetFailed = false)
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
        val started = if (resetFailed) downloader.start() else downloader.start(resetFailed = false)
        if (!started) return false

        // Reset stale crash state after successful downloader start.
        if (downloadPreferences.mangaDownloadJobCrashCount().get() > 0) {
            downloadPreferences.mangaDownloadJobCrashCount().set(0)
            notifier.cancelCrashNotification()
        }
        return true
    }
    fun markRetriesBlocked(status: DownloadDisplayStatus) = downloader.markRetriesBlocked(status)

    fun downloaderStop(
        reason: String? = null,
        blockedStatus: DownloadDisplayStatus? = null,
    ) = downloader.stop(reason, blockedStatus)

    val isDownloaderRunning
        get() = MangaDownloadJob.isRunningFlow(context)

    /**
     * Tells the downloader to begin downloads.
     */
    fun startDownloads() {
        if (downloader.isRunning) return

        if (MangaDownloadJob.isRunning(context)) {
            downloader.start()
        } else {
            MangaDownloadJob.start(context)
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
     * Returns the download from queue if the chapter is queued for download
     * else it will return null which means that the chapter is not queued for download
     *
     * @param chapterId the chapter to check.
     */
    fun getQueuedDownloadOrNull(chapterId: Long): MangaDownload? {
        return queueMutations.getQueuedDownloadOrNull(chapterId)
    }

    suspend fun startDownloadNow(chapterId: Long) {
        queueMutations.startDownloadNow(chapterId, guardedQueueStart())
    }

    private fun guardedQueueStart(): () -> Unit {
        val generation = synchronized(queueStartLock) { stopGeneration }
        return {
            synchronized(queueStartLock) {
                if (generation == stopGeneration) startDownloads()
            }
        }
    }

    suspend fun reorderQueueByChapterIds(chapterIds: List<Long>) {
        queueMutations.reorderQueueByIds(chapterIds)
    }

    /**
     * Tells the downloader to enqueue the given list of chapters.
     *
     * @param manga the manga of the chapters.
     * @param chapters the list of chapters to enqueue.
     * @param autoStart whether to start the downloader after enqueing the chapters.
     */
    fun downloadChapters(manga: Manga, chapters: List<Chapter>, autoStart: Boolean = true) {
        usageAnalytics.logDownloadsQueued(UsageFeature.MangaDownload, chapters.size)
        maybeCheckBatteryOptimizationPrompt(chapters)
        downloader.queueChapters(manga, chapters, autoStart)
    }

    internal suspend fun downloadChaptersAndAwait(manga: Manga, chapters: List<Chapter>): Int {
        usageAnalytics.logDownloadsQueued(UsageFeature.MangaDownload, chapters.size)
        maybeCheckBatteryOptimizationPrompt(chapters)
        return downloader.queueChaptersAndAwait(manga, chapters)
    }

    private fun maybeCheckBatteryOptimizationPrompt(chapters: List<Chapter>) {
        if (chapters.size < 10) return

        scope.launch {
            queueMutex.withLock {
                if (!downloadPreferences.batteryOptimizationPromptShown().get()) {
                    checkBatteryOptimization()
                }
            }
        }
    }

    suspend fun addDownloadsToStartByChapterIds(chapterIds: List<Long>) {
        queueMutations.addDownloadsToStartByIds(chapterIds, guardedQueueStart())
    }

    /**
     * Enqueues chapter IDs to the front of the queue using manager-owned structured scope.
     * Use this for call sites where no suspend scope is available.
     */
    fun addDownloadsToStartByChapterIdsAsync(chapterIds: List<Long>) {
        if (chapterIds.isEmpty()) return
        scope.launch {
            addDownloadsToStartByChapterIds(chapterIds)
        }
    }

    /**
     * Builds the page list of a downloaded chapter and hands it to [consumer].
     *
     * For an archived chapter the archive stays open only for the duration of
     * the [consumer] call, and page streams are valid only inside it.
     *
     * @param source the source of the chapter.
     * @param manga the manga of the chapter.
     * @param chapter the downloaded chapter.
     * @param consumer receives the pages while they are readable.
     * @return the value returned by [consumer].
     */
    suspend fun <T> buildPageList(
        source: MangaSource,
        manga: Manga,
        chapter: Chapter,
        consumer: suspend (List<DownloadedChapterPage>) -> T,
    ): T {
        val chapterDir = provider.findChapterDir(
            chapter.name,
            chapter.scanlator,
            manga.title,
            source,
        )

        if (chapterDir?.isFile == true) {
            return chapterArchiveOpener(chapterDir).use { archive ->
                val pages = archive.useEntries { entries ->
                    entries
                        .filter { entry ->
                            entry.isFile &&
                                ImageUtil.isImage(entry.name) { archive.getInputStream(entry.name)!! }
                        }
                        .sortedWith { f1, f2 -> f1.name.compareToCaseInsensitiveNaturalOrder(f2.name) }
                        .mapIndexed { i, entry -> DownloadedChapterPage(i) { archive.getInputStream(entry.name) } }
                        .toList()
                }
                consumer(pages)
            }
        }

        val files = chapterDir?.listFiles().orEmpty()
            .filter { it.isFile && ImageUtil.isImage(it.name) { it.openInputStream() } }

        if (files.isEmpty()) {
            throw Exception(context.stringResource(MR.strings.page_list_empty_error))
        }
        return consumer(
            files.sortedBy { it.name }.mapIndexed { i, file ->
                DownloadedChapterPage(i) { context.contentResolver.openInputStream(file.uri) }
            },
        )
    }

    /**
     * Returns true if the chapter is downloaded.
     *
     * @param chapterName the name of the chapter to query.
     * @param chapterScanlator scanlator of the chapter to query
     * @param mangaTitle the title of the manga to query.
     * @param sourceId the id of the source of the chapter.
     * @param skipCache whether to skip the directory cache and check in the filesystem.
     */
    fun isChapterDownloaded(
        chapterName: String,
        chapterScanlator: String?,
        mangaTitle: String,
        sourceId: Long,
        skipCache: Boolean = false,
    ): Boolean {
        return cache.isChapterDownloaded(
            chapterName,
            chapterScanlator,
            mangaTitle,
            sourceId,
            skipCache,
        )
    }

    /**
     * Returns the amount of downloaded chapters.
     */
    fun getDownloadCount(): Int {
        return cache.getTotalDownloadCount()
    }

    /**
     * Returns the amount of downloaded/local chapters for a manga.
     *
     * @param manga the manga to check.
     */
    fun getDownloadCount(manga: Manga): Int {
        return if (manga.source == LocalMangaSource.ID) {
            LocalMangaSourceFileSystem(storageManager).getFilesInMangaDirectory(manga.url)
                .count { it.isDirectory || ArchiveManga.isSupported(it) }
        } else {
            cache.getDownloadCount(manga)
        }
    }

    /**
     * Returns the size of downloaded/local episodes for an manga.
     *
     * @param manga the manga to check.
     */
    fun getDownloadSize(manga: Manga): Long {
        return if (manga.source == LocalMangaSource.ID) {
            LocalMangaSourceFileSystem(storageManager).getMangaDirectory(manga.url)
                ?.size() ?: 0L
        } else {
            cache.getDownloadSize(manga)
        }
    }

    fun clearDownloadSize(mangaTitle: String, source: MangaSource) {
        cache.clearDownloadSize(mangaTitle, source.id)
    }

    fun cancelQueuedDownloads(downloads: List<MangaDownload>) {
        scope.launch {
            removeFromDownloadQueue(downloads.map { it.chapter })
        }
    }

    /**
     * Deletes the directories of a list of downloaded chapters.
     *
     * @param chapters the list of chapters to delete.
     * @param manga the manga of the chapters.
     * @param source the source of the chapters.
     */
    fun deleteChapters(chapters: List<Chapter>, manga: Manga, source: MangaSource) {
        scope.launch {
            val filteredChapters = getChaptersToDelete(chapters, manga)
            if (filteredChapters.isEmpty()) {
                return@launch
            }

            removeFromDownloadQueue(filteredChapters)

            val (mangaDir, chapterDirs) = provider.findChapterDirs(filteredChapters, manga, source)
            val sidecarDirs = provider.findTranslationSidecarDirs(filteredChapters, manga, source)
            chapterDirs.forEach { it.delete() }
            // Delete sidecars first so the empty check below sees the truth.
            sidecarDirs.forEach { it.delete() }
            cache.removeChapters(filteredChapters, manga)

            // Delete manga directory if empty
            if (mangaDir?.listFiles()?.isEmpty() == true) {
                deleteManga(manga, source, removeQueued = false)
            }
        }
    }

    /**
     * Deletes the directory of a downloaded manga.
     *
     * @param manga the manga to delete.
     * @param source the source of the manga.
     * @param removeQueued whether to also remove queued downloads.
     */
    fun deleteManga(manga: Manga, source: MangaSource, removeQueued: Boolean = true) {
        scope.launch {
            deleteMangaFiles(manga, source, removeQueued)
        }
    }

    suspend fun deleteMangaAndAwait(manga: Manga, source: MangaSource, removeQueued: Boolean = true) {
        scope.async {
            deleteMangaFiles(manga, source, removeQueued)
        }.await()
    }

    private suspend fun deleteMangaFiles(manga: Manga, source: MangaSource, removeQueued: Boolean) {
        if (removeQueued) {
            removeQueuedMangaFromQueue(manga)
        }
        provider.findMangaDir(manga.title, source)?.delete()
        cache.removeManga(manga)

        val sourceDir = provider.findSourceDir(source)
        if (sourceDir?.listFiles()?.isEmpty() == true) {
            sourceDir.delete()
            cache.removeSource(source)
        }
    }

    private suspend fun removeQueuedMangaFromQueue(manga: Manga) {
        awaitQueueRestore()
        val chapterIds = queueState.value
            .filter { it.manga.id == manga.id }
            .map { it.chapter.id }
        queueMutations.removeFromQueueSafelyByItemIds(chapterIds)
    }

    private suspend fun removeFromDownloadQueue(chapters: List<Chapter>) {
        queueMutations.removeFromQueueSafelyByItemIds(chapters.map { it.id })
    }

    /**
     * Adds a list of chapters to be deleted later.
     *
     * @param chapters the list of chapters to delete.
     * @param manga the manga of the chapters.
     */
    suspend fun enqueueChaptersToDelete(chapters: List<Chapter>, manga: Manga) {
        pendingDeleter.addChapters(getChaptersToDelete(chapters, manga), manga)
    }

    /**
     * Triggers the execution of the deletion of pending chapters.
     * Note: This queues async deletion operations for each manga.
     * The method returns immediately; deletions execute in the background.
     */
    fun deletePendingChapters() {
        val pendingChapters = pendingDeleter.getPendingChapters()
        for ((manga, chapters) in pendingChapters) {
            val source = sourceManager.get(manga.source) ?: continue
            deleteChapters(chapters, manga, source)
        }
    }

    /**
     * Renames source download folder
     *
     * @param oldSource the old source.
     * @param newSource the new source.
     */
    fun renameSource(oldSource: MangaSource, newSource: MangaSource) {
        val oldFolder = provider.findSourceDir(oldSource) ?: return
        val newName = provider.getSourceDirName(newSource)

        if (oldFolder.name == newName) return

        val capitalizationChanged = oldFolder.name.equals(newName, ignoreCase = true)
        if (capitalizationChanged) {
            val tempName = newName + MangaDownloader.TMP_DIR_SUFFIX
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
     * Renames an already downloaded chapter
     *
     * @param source the source of the manga.
     * @param manga the manga of the chapter.
     * @param oldChapter the existing chapter with the old name.
     * @param newChapter the target chapter with the new name.
     */
    suspend fun renameChapter(
        source: MangaSource,
        manga: Manga,
        oldChapter: Chapter,
        newChapter: Chapter,
    ) {
        val oldNames = provider.getValidChapterDirNames(oldChapter.name, oldChapter.scanlator)
        val mangaDir = provider.getMangaDir(manga.title, source)

        // Assume there's only 1 version of the chapter name formats present
        val oldDownload = oldNames.asSequence()
            .mapNotNull { mangaDir.findFile(it) }
            .firstOrNull() ?: return

        // An archive keeps its translations in a sibling folder, so that folder has
        // to move too. A folder of images keeps them in a child, which the rename of
        // the parent carries along.
        val isArchive = oldDownload.isFile && oldDownload.extension == "cbz"
        val oldDownloadName = oldDownload.name

        var newName = provider.getChapterDirName(newChapter.name, newChapter.scanlator)
        if (isArchive) {
            newName += ".cbz"
        }

        if (oldDownloadName == newName) return

        if (oldDownload.renameTo(newName)) {
            if (isArchive && oldDownloadName != null) {
                renameTranslationSidecar(mangaDir, oldDownloadName, newName)
            }
            cache.removeChapter(oldChapter, manga)
            cache.addChapter(newName, mangaDir, manga)
        } else {
            logcat(LogPriority.ERROR) { "Could not rename downloaded chapter: ${oldNames.joinToString()}" }
        }
    }

    /**
     * Moves the translation folder that sits next to an archive chapter so it keeps
     * matching the chapter file name.
     *
     * A chapter with no translations has no such folder, which is a no-op. A rename
     * that the file system refuses is logged and swallowed: the chapter itself has
     * already been renamed, and failing the whole call would leave the caller with a
     * renamed chapter and an error.
     */
    private fun renameTranslationSidecar(
        mangaDir: UniFile,
        oldChapterFileName: String,
        newChapterFileName: String,
    ) {
        val oldSidecarName = TranslationStorageLayout.sidecarDirName(oldChapterFileName)
        val oldSidecar = mangaDir.findFile(oldSidecarName) ?: return
        val newSidecarName = TranslationStorageLayout.sidecarDirName(newChapterFileName)
        if (!oldSidecar.renameTo(newSidecarName)) {
            logcat(LogPriority.ERROR) { "Could not rename translation folder: $oldSidecarName" }
        }
    }

    private suspend fun getChaptersToDelete(chapters: List<Chapter>, manga: Manga): List<Chapter> {
        // Retrieve the categories that are set to exclude from being deleted on read
        val categoriesToExclude = downloadPreferences.removeExcludeCategories().get().map(
            String::toLong,
        )

        val categoriesForManga = getCategories.await(manga.id)
            .map { it.id }
            .ifEmpty { listOf(0) }
        val filteredCategoryManga = if (categoriesForManga.intersect(categoriesToExclude).isNotEmpty()) {
            chapters.filterNot { it.read }
        } else {
            chapters
        }

        return if (!downloadPreferences.removeBookmarkedChapters().get()) {
            filteredCategoryManga.filterNot { it.bookmark }
        } else {
            filteredCategoryManga
        }
    }

    fun statusFlow(): Flow<MangaDownload> = queueState
        .flatMapLatest { downloads ->
            downloads
                .map { download ->
                    kotlinx.coroutines.flow.merge(
                        download.statusFlow.drop(1).map { download },
                        download.displayStatusFlow.drop(1).map { download },
                    )
                }
                .merge()
        }
        .onStart {
            emitAll(
                queueState.value.filter { download -> download.status == MangaDownload.State.DOWNLOADING }.asFlow(),
            )
        }

    fun progressFlow(): Flow<MangaDownload> = queueState
        .flatMapLatest { downloads ->
            downloads
                .map { download ->
                    download.progressFlow.drop(1).map { download }
                }
                .merge()
        }
        .onStart {
            emitAll(
                queueState.value.filter { download -> download.status == MangaDownload.State.DOWNLOADING }
                    .asFlow(),
            )
        }

    /**
     * Increments the job crash counter and notifies user if threshold is reached.
     * Called when WorkManager job crashes with unhandled exception.
     */
    fun incrementJobCrashCount() {
        val currentCount = downloadPreferences.mangaDownloadJobCrashCount().get()
        val newCount = currentCount + 1
        downloadPreferences.mangaDownloadJobCrashCount().set(newCount)

        if (newCount >= 3) {
            logcat(LogPriority.ERROR) { "Manga download job crashed $newCount times consecutively" }
            notifier.onCrashThresholdExceeded()
        }
    }

    /**
     * Checks if battery optimization is disabled and logs a warning if not.
     * Called when user queues 10+ items for download.
     */
    private fun checkBatteryOptimization() {
        if (batteryOptimizationChecker.isOptimizationEnabled()) {
            logcat(LogPriority.WARN) {
                "Battery optimization is enabled - bulk downloads may be interrupted. " +
                    "Consider exempting app from battery optimization."
            }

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

        downloadPreferences.batteryOptimizationPromptShown().set(true)
    }
}
