package eu.kanade.tachiyomi.ui.reader

import android.app.Application
import androidx.annotation.IntRange
import androidx.compose.runtime.Immutable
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
import eu.kanade.domain.base.BasePreferences
import eu.kanade.domain.entries.manga.interactor.SetMangaViewerFlags
import eu.kanade.domain.entries.manga.model.readerOrientation
import eu.kanade.domain.entries.manga.model.readingMode
import eu.kanade.domain.items.chapter.model.toSChapter
import eu.kanade.domain.source.manga.interactor.GetMangaIncognitoState
import eu.kanade.domain.source.service.SourcePreferences
import eu.kanade.domain.track.manga.interactor.TrackChapter
import eu.kanade.domain.track.service.TrackPreferences
import eu.kanade.presentation.util.ReaderFoldState
import eu.kanade.tachiyomi.data.download.manga.MangaDownloadManager
import eu.kanade.tachiyomi.data.download.manga.MangaDownloadProvider
import eu.kanade.tachiyomi.data.download.manga.model.MangaDownload
import eu.kanade.tachiyomi.data.saver.ImageSaver
import eu.kanade.tachiyomi.data.translation.TranslationManager
import eu.kanade.tachiyomi.data.translation.TranslationPreferences
import eu.kanade.tachiyomi.data.translation.TranslationStorageManager
import eu.kanade.tachiyomi.source.model.Page
import eu.kanade.tachiyomi.source.online.HttpSource
import eu.kanade.tachiyomi.ui.reader.loader.ChapterLoader
import eu.kanade.tachiyomi.ui.reader.loader.DownloadPageLoader
import eu.kanade.tachiyomi.ui.reader.model.InsertPage
import eu.kanade.tachiyomi.ui.reader.model.ReaderChapter
import eu.kanade.tachiyomi.ui.reader.model.ReaderPage
import eu.kanade.tachiyomi.ui.reader.model.ViewerChapters
import eu.kanade.tachiyomi.ui.reader.setting.ReaderOrientation
import eu.kanade.tachiyomi.ui.reader.setting.ReaderPreferences
import eu.kanade.tachiyomi.ui.reader.setting.ReadingMode
import eu.kanade.tachiyomi.ui.reader.viewer.Viewer
import eu.kanade.tachiyomi.util.chapter.removeDuplicates
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import logcat.LogPriority
import tachiyomi.core.common.preference.toggle
import tachiyomi.core.common.util.lang.launchIO
import tachiyomi.core.common.util.lang.launchNonCancellable
import tachiyomi.core.common.util.lang.withIOContext
import tachiyomi.core.common.util.lang.withUIContext
import tachiyomi.core.common.util.system.logcat
import tachiyomi.data.source.manga.MangaSourceGateway
import tachiyomi.domain.download.service.DownloadPreferences
import tachiyomi.domain.entries.manga.interactor.GetManga
import tachiyomi.domain.entries.manga.model.Manga
import tachiyomi.domain.entries.manga.repository.MangaSourceLinkRepository
import tachiyomi.domain.history.manga.interactor.GetNextChapters
import tachiyomi.domain.history.manga.interactor.UpsertMangaHistory
import tachiyomi.domain.history.manga.model.MangaHistoryUpdate
import tachiyomi.domain.items.chapter.interactor.GetChaptersByMangaId
import tachiyomi.domain.items.chapter.interactor.UpdateChapter
import tachiyomi.domain.items.chapter.model.Chapter
import tachiyomi.domain.items.chapter.model.ChapterUpdate
import tachiyomi.domain.library.service.LibraryPreferences
import tachiyomi.domain.source.manga.service.MangaSourceManager
import tachiyomi.source.local.entries.manga.isLocal
import java.time.Instant
import java.util.Date

/**
 * Presenter used by the activity to perform background operations.
 */
@AssistedInject
class ReaderViewModel(
    @Assisted private val savedState: SavedStateHandle,
    private val sourceManager: MangaSourceManager,
    private val downloadManager: MangaDownloadManager,
    private val downloadProvider: MangaDownloadProvider,
    private val imageSaver: ImageSaver,
    val readerPreferences: ReaderPreferences,
    private val basePreferences: BasePreferences,
    private val downloadPreferences: DownloadPreferences,
    private val trackPreferences: TrackPreferences,
    private val trackChapter: TrackChapter,
    private val getManga: GetManga,
    private val mangaSourceLinkRepository: MangaSourceLinkRepository,
    private val getChaptersByMangaId: GetChaptersByMangaId,
    private val getNextChapters: GetNextChapters,
    private val upsertHistory: UpsertMangaHistory,
    private val updateChapter: UpdateChapter,
    private val setMangaViewerFlags: SetMangaViewerFlags,
    private val getIncognitoState: GetMangaIncognitoState,
    private val sourcePreferences: SourcePreferences,
    private val libraryPreferences: LibraryPreferences,
    private val translationStorageManager: TranslationStorageManager,
    private val translationPreferences: TranslationPreferences,
    private val translationManager: TranslationManager,
    private val application: Application,
) : ViewModel() {

    @AssistedFactory
    @ViewModelAssistedFactoryKey(ReaderViewModel::class)
    @ContributesIntoMap(AppScope::class)
    interface Factory : ViewModelAssistedFactory {
        fun create(savedState: SavedStateHandle): ReaderViewModel

        override fun create(extras: CreationExtras): ReaderViewModel = create(extras.createSavedStateHandle())
    }

    private val mutableState = MutableStateFlow(State())
    val state = mutableState.asStateFlow()

    private val eventChannel = Channel<ReaderEvent>()
    val eventFlow = eventChannel.receiveAsFlow()

    /**
     * The manga loaded in the reader. It can be null when instantiated for a short time.
     */
    val manga: Manga?
        get() = state.value.manga

    val isLinkedSession: Boolean
        get() = chapterListManager.isLinked

    /**
     * The chapter id of the currently loaded chapter. Used to restore from process kill.
     */
    private val savedChapterCheckpoint = savedState.get<LongArray>("reader_checkpoint")
        ?.takeIf { it.size == 2 }

    private var chapterId = savedChapterCheckpoint?.get(0)
        ?: savedState.get<Long>("chapter_id")
        ?: -1L

    /**
     * The visible page index of the currently loaded chapter. Used to restore from process kill.
     */
    private var chapterPageIndex = savedChapterCheckpoint?.get(1)?.toInt()
        ?: if (savedState.get<Long>("chapter_id") != null) savedState.get<Int>("page_index") ?: -1 else -1

    private fun saveChapterCheckpoint(chapterId: Long, pageIndex: Int) {
        this.chapterId = chapterId
        chapterPageIndex = pageIndex
        savedState["reader_checkpoint"] = longArrayOf(chapterId, pageIndex.toLong())
    }

    /**
     * The chapter loader for the loaded manga. It'll be null until [manga] is set.
     */
    private val loaders = mutableMapOf<Long, ChapterLoader>()

    /**
     * The time the chapter was started reading
     */
    private var chapterReadStartTime: Long? = null

    private var chapterToDownload: MangaDownload? = null

    /**
     * Chapter list manager for the active manga.
     */
    private val chapterListManager = ReaderChapterListManager(
        getChaptersByMangaId = getChaptersByMangaId,
        getManga = getManga,
        mangaSourceLinkRepository = mangaSourceLinkRepository,
        downloadManager = downloadManager,
        readerPreferences = readerPreferences,
        basePreferences = basePreferences,
    )

    /**
     * Configuration manager for reader preferences and derived values.
     */
    private var _readerConfig: ReaderConfigManager? = null
    val readerConfig: ReaderConfigManager
        get() = _readerConfig ?: error("ReaderConfigManager not initialized. Call initReaderConfig() first.")

    private val downloadAheadAmount = downloadPreferences.autoDownloadWhileReading().get()

    /**
     * Handles saving, sharing, and cover actions for the page in the active [Dialog.PageActions].
     */
    private val pageExportController by lazy {
        ReaderPageExportController(
            imageSaver = imageSaver,
            readerPreferences = readerPreferences,
            scope = viewModelScope,
            currentManga = { getCurrentChapter()?.let(::getMangaForChapter) ?: manga },
            getPage = { (state.value.dialog as? Dialog.PageActions)?.page },
            onEvent = { event -> eventChannel.send(event) },
        )
    }

    /**
     * Owns the translated-pages reaction: language change watching, reload decision, and toggles.
     */
    private val translationCoordinator = ReaderTranslationCoordinator(
        translationManager = translationManager,
        readerPreferences = readerPreferences,
        scope = viewModelScope,
        getViewerChapters = { state.value.viewerChapters },
        hasTranslationFor = ::hasTranslationForChapter,
        chapterIdFlow = state.map { it.viewerChapters?.currChapter?.chapter?.id },
        updateTranslation = { reduce ->
            mutableState.update { it.copy(translation = reduce(it.translation)) }
        },
        onReload = { eventChannel.send(ReaderEvent.ReloadViewerChapters) },
        reloadChapter = { chapter -> checkNotNull(loaderFor(chapter)).reloadChapter(chapter) },
    )

    private fun hasTranslationForChapter(chapter: Chapter): Boolean = computeHasTranslation(
        manga = chapterListManager.mangas.firstOrNull { it.id == chapter.mangaId } ?: manga,
        chapter = chapter,
        sourceManager = sourceManager,
        translationStorageManager = translationStorageManager,
        targetLanguage = translationPreferences.targetLanguage().get(),
    )

    private fun getMangaForChapter(chapter: ReaderChapter): Manga =
        chapterListManager.mangas.firstOrNull { it.id == chapter.chapter.mangaId }
            ?: manga?.takeIf { it.id == chapter.chapter.mangaId }
            ?: manga?.takeUnless { chapterListManager.isLinked }
            ?: chapterListManager.getMangaForChapter(chapter)

    private fun loaderFor(chapter: ReaderChapter): ChapterLoader? {
        val owner = chapterListManager.mangas.firstOrNull { it.id == chapter.chapter.mangaId }
            ?: manga?.takeIf { it.id == chapter.chapter.mangaId }
        return owner?.let { loaders[it.id] } ?: loaders.values.singleOrNull()
    }

    private fun isChapterReadable(chapter: ReaderChapter): Boolean {
        val owner = getMangaForChapter(chapter)
        val source = sourceManager.get(owner.source)
        val sourceAvailable = source != null && (
            source.isLocal() || (
                source.id.toString() !in sourcePreferences.disabledMangaSources().get() &&
                    source.lang in sourcePreferences.enabledLanguages().get()
                )
            )
        if (sourceAvailable) return true
        return downloadManager.isChapterDownloaded(
            chapter.chapter.name,
            chapter.chapter.scanlator,
            owner.title,
            owner.source,
        )
    }

    init {
        // To save state
        state.map { it.viewerChapters?.currChapter }
            .distinctUntilChanged()
            .filterNotNull()
            .onEach { currentChapter ->
                if (chapterPageIndex >= 0 && chapterId == currentChapter.chapter.id) {
                    // Restore only when the page checkpoint belongs to this chapter.
                    currentChapter.requestedPage = chapterPageIndex
                } else if (!currentChapter.chapter.read) {
                    currentChapter.requestedPage = currentChapter.chapter.lastPageRead.toInt()
                }
                if (chapterId != currentChapter.chapter.id) {
                    saveChapterCheckpoint(currentChapter.chapter.id, currentChapter.requestedPage)
                }

                // Update assist URL for current chapter
                viewModelScope.launchIO {
                    val url = getChapterUrl()
                    mutableState.update { it.copy(assistUrl = url) }
                }
            }
            .launchIn(viewModelScope)

        translationCoordinator.start()
    }

    /**
     * Initializes the ReaderConfigManager. Must be called early in ReaderActivity lifecycle.
     * Safe to call multiple times (e.g., on configuration changes).
     */
    fun initReaderConfig(isNightMode: Boolean) {
        _readerConfig?.close()
        _readerConfig = ReaderConfigManager(
            readerPreferences = readerPreferences,
            basePreferences = basePreferences,
            scope = viewModelScope,
            isNightMode = isNightMode,
        )
    }

    override fun onCleared() {
        _readerConfig?.close()
        _readerConfig = null

        val currentChapters = state.value.viewerChapters
        if (currentChapters != null) {
            currentChapters.unref()
            chapterToDownload?.let {
                val chapterId = it.chapter.id
                if (chapterId != null) {
                    downloadManager.addDownloadsToStartByChapterIdsAsync(listOf(chapterId))
                }
            }
        }
    }

    fun setFoldState(foldState: ReaderFoldState?) {
        mutableState.update { it.copy(foldState = foldState) }
    }

    /**
     * Called when the user pressed the back button and is going to leave the reader. Used to
     * trigger deletion of the downloaded chapters.
     */
    fun onActivityFinish() {
        deletePendingChapters()
    }

    /**
     * Whether this presenter is initialized yet.
     */
    fun needsInit(): Boolean {
        return manga == null
    }

    /**
     * Initializes this presenter with the given [mangaId] and [initialChapterId]. This method will
     * fetch the manga from the database and initialize the initial chapter.
     */
    suspend fun init(mangaId: Long, initialChapterId: Long, filterMangaId: Long? = null): Result<Boolean> {
        if (!needsInit()) return Result.success(true)
        return withIOContext {
            try {
                val manga = getManga.await(mangaId)
                if (manga != null) {
                    sourceManager.isInitialized.first { it }
                    mutableState.update { it.copy(manga = manga) }
                    if (chapterId == -1L) saveChapterCheckpoint(initialChapterId, -1)

                    val context = application
                    chapterListManager.chapterId = chapterId
                    chapterListManager.initChapterList(manga, filterMangaId)
                    chapterListManager.mangas.forEach { owner ->
                        val source = sourceManager.getOrStub(owner.source)
                        loaders[owner.id] = ChapterLoader(
                            context,
                            downloadManager,
                            downloadProvider,
                            owner,
                            source,
                            viewModelScope,
                        )
                    }

                    loadChapter(
                        chapterListManager.getChapterById(chapterId),
                    )
                    Result.success(true)
                } else {
                    // Unlikely but okay
                    Result.success(false)
                }
            } catch (e: Throwable) {
                if (e is CancellationException) {
                    throw e
                }
                Result.failure(e)
            }
        }
    }

    /**
     * Loads the given [chapter] with this [loader] and updates the currently active chapters.
     * Callers must handle errors.
     */
    private suspend fun loadChapter(
        chapter: ReaderChapter,
        explicitPageIndex: Int? = null,
    ): ViewerChapters {
        val loader = checkNotNull(loaderFor(chapter)) {
            "ChapterLoader must be initialized for the chapter owner before loadChapter()"
        }
        val hasMatchingCheckpoint = chapterPageIndex >= 0 && chapterId == chapter.chapter.id
        val requestedPage = explicitPageIndex ?: if (hasMatchingCheckpoint) {
            chapterPageIndex
        } else if (
            !chapter.chapter.read || readerPreferences.preserveReadingPosition().get() || chapterListManager.isLinked
        ) {
            chapter.chapter.lastPageRead.toInt()
        } else {
            0
        }
        chapter.requestedPage = requestedPage
        loader.loadChapter(chapter)
        // The loader may prefer the database page; preserve this chapter's explicit checkpoint.
        chapter.requestedPage = requestedPage

        val adjacent = chapterListManager.getAdjacentChapters(chapter, ::isChapterReadable)
        val newChapters = ViewerChapters(
            adjacent.current,
            adjacent.previous,
            adjacent.next,
        )

        // Check translation status on IO thread before switching to UI context
        val currentChapter = newChapters.currChapter.chapter
        val hasTranslation = hasTranslationForChapter(currentChapter)

        withUIContext {
            saveChapterCheckpoint(currentChapter.id, newChapters.currChapter.requestedPage)
            mutableState.update {
                // Add new references first to avoid unnecessary recycling
                newChapters.ref()
                it.viewerChapters?.unref()

                chapterToDownload = cancelQueuedDownloads(newChapters.currChapter)
                it.copy(
                    viewerChapters = newChapters,
                    bookmarked = newChapters.currChapter.chapter.bookmark,
                    translation = it.translation.copy(
                        showTranslatedPages = readerPreferences.showTranslatedPages().get(),
                        hasTranslation = hasTranslation,
                    ),
                )
            }
        }
        return newChapters
    }

    /**
     * Called when the user changed to the given [chapter] when changing pages from the viewer.
     * It's used only to set this chapter as active.
     */
    private fun loadNewChapter(chapter: ReaderChapter, explicitPageIndex: Int) {
        val loader = loaderFor(chapter) ?: return

        viewModelScope.launchIO {
            logcat { "Loading ${chapter.chapter.url}" }

            flushReadTimer()
            restartReadTimer()

            try {
                loadChapter(chapter, explicitPageIndex)
            } catch (e: Throwable) {
                if (e is CancellationException) {
                    throw e
                }
                logcat(LogPriority.ERROR, e)
            }
        }
    }

    /**
     * Called when the user is going to load the prev/next chapter through the toolbar buttons.
     */
    private suspend fun loadAdjacent(chapter: ReaderChapter) {
        val loader = loaderFor(chapter) ?: return

        logcat { "Loading adjacent ${chapter.chapter.url}" }

        mutableState.update { it.copy(isLoadingAdjacentChapter = true) }
        try {
            withIOContext {
                loadChapter(chapter)
            }
        } catch (e: Throwable) {
            if (e is CancellationException) {
                throw e
            }
            logcat(LogPriority.ERROR, e)
        } finally {
            mutableState.update { it.copy(isLoadingAdjacentChapter = false) }
        }
    }

    /**
     * Called when the viewers decide it's a good time to preload a [chapter] and improve the UX so
     * that the user doesn't have to wait too long to continue reading.
     *
     * The viewer repeats the request on every page near the end, so a chapter that is already
     * loaded or loading is skipped.
     */
    fun preload(chapter: ReaderChapter) {
        if (chapter.state is ReaderChapter.State.Loaded || chapter.state == ReaderChapter.State.Loading) return
        val loader = loaderFor(chapter) ?: return
        viewModelScope.launchIO {
            try {
                logcat { "Preloading ${chapter.chapter.url}" }
                loader.loadChapter(chapter)
            } catch (e: Throwable) {
                if (e is CancellationException) {
                    throw e
                }
                return@launchIO
            }
            eventChannel.trySend(ReaderEvent.ReloadViewerChapters)
        }
    }

    fun onViewerLoaded(viewer: Viewer?) {
        mutableState.update {
            it.copy(viewer = viewer)
        }
    }

    /**
     * Called every time a page changes on the reader. Used to mark the flag of chapters being
     * read, update tracking services, enqueue downloaded chapter deletion, and updating the active chapter if this
     * [page]'s chapter is different from the currently active.
     */
    fun onPageSelected(page: ReaderPage) {
        // InsertPage doesn't change page progress
        if (page is InsertPage) {
            return
        }

        val selectedChapter = page.chapter
        val pages = selectedChapter.pages ?: return

        // Save last page read and mark as read if needed
        viewModelScope.launchNonCancellable {
            updateChapterProgress(selectedChapter, page)
        }

        if (selectedChapter != getCurrentChapter()) {
            logcat { "Setting ${selectedChapter.chapter.url} as active" }
            loadNewChapter(selectedChapter, page.index)
        }

        val inDownloadRange = page.number.toDouble() / pages.size > 0.25
        if (inDownloadRange) {
            downloadNextChapters()
        }

        eventChannel.trySend(ReaderEvent.PageChanged)
    }

    private fun downloadNextChapters() {
        if (downloadAheadAmount == 0) return
        val currentChapter = getCurrentChapter() ?: return

        // Only download ahead if current + next chapter is already downloaded too to avoid jank
        if (currentChapter.pageLoader !is DownloadPageLoader) return
        val nextReaderChapter =
            chapterListManager.getAdjacentChapters(currentChapter, ::isChapterReadable).next ?: return
        val nextChapter = nextReaderChapter.chapter
        val nextOwner = getMangaForChapter(nextReaderChapter)

        viewModelScope.launchIO {
            val isNextChapterDownloaded = downloadManager.isChapterDownloaded(
                nextChapter.name,
                nextChapter.scanlator,
                nextOwner.title,
                nextOwner.source,
            )
            if (!isNextChapterDownloaded) return@launchIO

            val chaptersToDownload = getNextChapters.await(nextOwner.id, nextChapter.id).run {
                if (readerPreferences.skipDupe().get()) {
                    removeDuplicates(nextChapter)
                } else {
                    this
                }
            }.take(downloadAheadAmount)
            downloadManager.downloadChapters(
                nextOwner,
                chaptersToDownload,
            )
        }
    }

    /**
     * Removes [currentChapter] from download queue
     * if setting is enabled and [currentChapter] is queued for download
     */
    private fun cancelQueuedDownloads(currentChapter: ReaderChapter): MangaDownload? {
        return downloadManager.getQueuedDownloadOrNull(currentChapter.chapter.id)?.also {
            downloadManager.cancelQueuedDownloads(listOf(it))
        }
    }

    /**
     * Determines if deleting option is enabled and nth to last chapter actually exists.
     * If both conditions are satisfied enqueues chapter for delete
     * @param currentChapter current chapter, which is going to be marked as read.
     */
    private fun deleteChapterIfNeeded(currentChapter: ReaderChapter) {
        val removeAfterReadSlots = downloadPreferences.removeAfterReadSlots().get()
        if (removeAfterReadSlots == -1) return

        // Determine which chapter should be deleted and enqueue
        val chapterToDelete = chapterListManager.getChapterForDeletion(currentChapter, removeAfterReadSlots)

        // If chapter is completely read, no need to download it
        chapterToDownload = null

        if (chapterToDelete != null) {
            enqueueDeleteReadChapters(chapterToDelete)
        }
    }

    /**
     * Saves the chapter progress (last read page and whether it's read)
     * if incognito mode isn't on.
     */
    private suspend fun updateChapterProgress(readerChapter: ReaderChapter, page: Page) {
        val pageIndex = page.index
        val isActiveChapter = readerChapter.chapter.id == chapterId

        if (isActiveChapter) {
            mutableState.update {
                it.copy(currentPage = pageIndex + 1)
            }
            readerChapter.requestedPage = pageIndex
            saveChapterCheckpoint(readerChapter.chapter.id, pageIndex)
        }

        val incognito = getIncognitoState.await(getMangaForChapter(readerChapter).source)
        if (!incognito && page.status != Page.State.ERROR) {
            val isLastPage = readerChapter.pages?.lastIndex == pageIndex
            readerChapter.update {
                it.copy(lastPageRead = pageIndex.toLong(), read = it.read || isLastPage)
            }

            if (isLastPage) {
                updateChapterProgressOnComplete(readerChapter)
            }

            val latest = readerChapter.chapter
            updateChapter.await(
                ChapterUpdate(
                    id = latest.id,
                    read = latest.read,
                    lastPageRead = latest.lastPageRead,
                    totalPages = readerChapter.pages?.size?.toLong(),
                ),
            )
        }
    }

    private suspend fun updateChapterProgressOnComplete(readerChapter: ReaderChapter) {
        updateTrackChapterRead(readerChapter)
        deleteChapterIfNeeded(readerChapter)

        val markDuplicateAsRead = libraryPreferences.markDuplicateReadChapterAsRead().get()
            .contains(LibraryPreferences.MARK_DUPLICATE_CHAPTER_READ_EXISTING)
        if (!markDuplicateAsRead) return

        val duplicateUnreadChapters = chapterListManager.getDuplicateUnreadChapterUpdates(readerChapter)
        updateChapter.awaitAll(duplicateUnreadChapters)
    }

    fun restartReadTimer() {
        chapterReadStartTime = Instant.now().toEpochMilli()
    }

    fun flushReadTimer() {
        getCurrentChapter()?.let {
            viewModelScope.launchNonCancellable {
                updateHistory(it)
            }
        }
    }

    /**
     * Saves the chapter last read history if incognito mode isn't on.
     */
    private suspend fun updateHistory(readerChapter: ReaderChapter) {
        if (getIncognitoState.await(getMangaForChapter(readerChapter).source)) return

        val chapterId = readerChapter.chapter.id
        val readAt = Date()
        val sessionReadDuration = chapterReadStartTime?.let { readAt.time - it } ?: 0

        upsertHistory.await(MangaHistoryUpdate(chapterId, readAt, sessionReadDuration))
        chapterReadStartTime = null
    }

    /**
     * Called from the activity to load and set the next chapter as active.
     */
    suspend fun loadNextChapter() {
        val currentChapter = getCurrentChapter() ?: return
        val nextChapter = chapterListManager.getAdjacentChapters(currentChapter, ::isChapterReadable).next ?: return
        loadAdjacent(nextChapter)
    }

    /**
     * Called from the activity to load and set the previous chapter as active.
     */
    suspend fun loadPreviousChapter() {
        val currentChapter = getCurrentChapter() ?: return
        val prevChapter = chapterListManager.getAdjacentChapters(currentChapter, ::isChapterReadable).previous ?: return
        loadAdjacent(prevChapter)
    }

    /**
     * Returns the currently active chapter.
     */
    private fun getCurrentChapter(): ReaderChapter? {
        return state.value.currentChapter
    }

    fun getSource() = getCurrentChapter()?.let(::getMangaForChapter)?.source
        ?.let { sourceManager.getOrStub(it) } as? HttpSource

    fun getChapterUrl(): String? {
        val chapter = getCurrentChapter()?.chapter ?: return null
        val owner = chapterListManager.mangas.firstOrNull { it.id == chapter.mangaId }
            ?: manga?.takeIf { it.id == chapter.mangaId }
            ?: return null
        val source = sourceManager.getOrStub(owner.source) as? HttpSource ?: return null

        return try {
            MangaSourceGateway.chapterUrl(source, chapter.toSChapter())
        } catch (e: Exception) {
            logcat(LogPriority.ERROR, e)
            null
        }
    }

    /**
     * Bookmarks the currently active chapter.
     */
    fun toggleChapterBookmark() {
        val readerChapter = getCurrentChapter() ?: return
        val updated = readerChapter.update { it.copy(bookmark = !it.bookmark) }
        val bookmarked = updated.bookmark

        viewModelScope.launchNonCancellable {
            updateChapter.await(
                ChapterUpdate(
                    id = updated.id,
                    bookmark = bookmarked,
                ),
            )
        }

        mutableState.update {
            it.copy(
                bookmarked = bookmarked,
            )
        }
    }

    /**
     * Returns the viewer position used by this manga or the default one.
     */
    fun getMangaReadingMode(resolveDefault: Boolean = true): Int {
        val default = readerPreferences.defaultReadingMode().get()
        val readingMode = ReadingMode.fromPreference(manga?.readingMode?.toInt())
        return when {
            resolveDefault && readingMode == ReadingMode.DEFAULT -> default
            else -> manga?.readingMode?.toInt() ?: default
        }
    }

    /**
     * Updates the viewer position for the open manga.
     */
    fun setMangaReadingMode(readingMode: ReadingMode) {
        val manga = manga ?: return
        viewModelScope.launchIO {
            setMangaViewerFlags.awaitSetReadingMode(
                manga.id,
                readingMode.flagValue.toLong(),
            )
            val currChapters = state.value.viewerChapters
            if (currChapters != null) {
                mutableState.update {
                    it.copy(
                        manga = getManga.await(manga.id),
                        viewerChapters = currChapters,
                    )
                }
                eventChannel.send(ReaderEvent.ReloadViewerChapters)
            }
        }
    }

    /**
     * Returns the orientation type used by this manga or the default one.
     */
    fun getMangaOrientation(resolveDefault: Boolean = true): Int {
        val default = readerPreferences.defaultOrientationType().get()
        val orientation = ReaderOrientation.fromPreference(manga?.readerOrientation?.toInt())
        return when {
            resolveDefault && orientation == ReaderOrientation.DEFAULT -> default
            else -> manga?.readerOrientation?.toInt() ?: default
        }
    }

    /**
     * Updates the orientation type for the open manga.
     */
    fun setMangaOrientationType(orientation: ReaderOrientation) {
        val manga = manga ?: return
        viewModelScope.launchIO {
            setMangaViewerFlags.awaitSetOrientation(manga.id, orientation.flagValue.toLong())
            val currChapters = state.value.viewerChapters
            if (currChapters != null) {
                mutableState.update {
                    it.copy(
                        manga = getManga.await(manga.id),
                        viewerChapters = currChapters,
                    )
                }
                eventChannel.send(ReaderEvent.SetOrientation(getMangaOrientation()))
                eventChannel.send(ReaderEvent.ReloadViewerChapters)
            }
        }
    }

    /**
     * Toggles between showing translated and original pages, then reloads the chapter.
     */
    fun toggleTranslatedPages() = translationCoordinator.toggleTranslatedPages()

    fun toggleCropBorders(): Boolean {
        val isPagerType = ReadingMode.isPagerType(getMangaReadingMode())
        return if (isPagerType) {
            readerPreferences.cropBorders().toggle()
        } else {
            readerPreferences.cropBordersWebtoon().toggle()
        }
    }

    fun showMenus(visible: Boolean) {
        mutableState.update { it.copy(menuVisible = visible) }
    }

    fun showLoadingDialog() {
        mutableState.update { it.copy(dialog = Dialog.Loading) }
    }

    fun openReadingModeSelectDialog() {
        mutableState.update { it.copy(dialog = Dialog.ReadingModeSelect) }
    }

    fun openOrientationModeSelectDialog() {
        mutableState.update { it.copy(dialog = Dialog.OrientationModeSelect) }
    }

    fun openPageDialog(page: ReaderPage) {
        mutableState.update { it.copy(dialog = Dialog.PageActions(page)) }
    }

    fun openSettingsDialog() {
        mutableState.update { it.copy(dialog = Dialog.Settings) }
    }

    fun closeDialog() {
        mutableState.update { it.copy(dialog = null) }
    }

    fun setBrightnessOverlayValue(value: Int) {
        mutableState.update { it.copy(brightnessOverlayValue = value) }
    }

    fun saveImage() = pageExportController.saveImage()

    fun shareImage(copyToClipboard: Boolean) = pageExportController.shareImage(copyToClipboard)

    fun setAsCover() = pageExportController.setAsCover()

    /**
     * Starts the service that updates the last chapter read in sync services. This operation
     * will run in a background thread and errors are ignored.
     */
    private fun updateTrackChapterRead(readerChapter: ReaderChapter) {
        val owner = getMangaForChapter(readerChapter)
        if (getIncognitoState.await(owner.source)) return
        if (!trackPreferences.autoUpdateTrack().get()) return

        val context = application

        viewModelScope.launchNonCancellable {
            trackChapter.await(context, owner.id, readerChapter.chapter.chapterNumber)
        }
    }

    /**
     * Enqueues this [chapter] to be deleted when [deletePendingChapters] is called. The download
     * manager handles persisting it across process deaths.
     */
    private fun enqueueDeleteReadChapters(chapter: ReaderChapter) {
        if (!chapter.chapter.read) return
        val owner = getMangaForChapter(chapter)

        viewModelScope.launchNonCancellable {
            downloadManager.enqueueChaptersToDelete(
                listOf(chapter.chapter),
                owner,
            )
        }
    }

    /**
     * Deletes all the pending chapters. This operation will run in a background thread and errors
     * are ignored.
     */
    private fun deletePendingChapters() {
        viewModelScope.launchNonCancellable {
            downloadManager.deletePendingChapters()
        }
    }

    @Immutable
    data class State(
        val manga: Manga? = null,
        val viewerChapters: ViewerChapters? = null,
        val bookmarked: Boolean = false,
        val isLoadingAdjacentChapter: Boolean = false,
        val currentPage: Int = -1,

        /**
         * Viewer used to display the pages (pager, webtoon, ...).
         */
        val viewer: Viewer? = null,
        val dialog: Dialog? = null,
        val menuVisible: Boolean = false,
        @IntRange(from = -100, to = 100) val brightnessOverlayValue: Int = 0,
        val assistUrl: String? = null,
        val translation: ReaderTranslationUiState = ReaderTranslationUiState(),
        val foldState: ReaderFoldState? = null,
    ) {
        val currentChapter: ReaderChapter?
            get() = viewerChapters?.currChapter

        val totalPages: Int
            get() = currentChapter?.pages?.size ?: -1
    }

    sealed interface Dialog {
        data object Loading : Dialog
        data object Settings : Dialog
        data object ReadingModeSelect : Dialog
        data object OrientationModeSelect : Dialog
        data class PageActions(val page: ReaderPage) : Dialog
    }
}
