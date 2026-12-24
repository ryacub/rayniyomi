package eu.kanade.tachiyomi.ui.entries.manga

import android.content.Context
import android.content.res.Resources
import androidx.lifecycle.Lifecycle
import dev.icerock.moko.resources.StringResource
import eu.kanade.domain.base.BasePreferences
import eu.kanade.domain.entries.manga.interactor.UpdateManga
import eu.kanade.domain.track.manga.interactor.AddMangaTracks
import eu.kanade.domain.track.service.TrackPreferences
import eu.kanade.tachiyomi.data.download.manga.MangaDownloadManager
import eu.kanade.tachiyomi.data.track.TrackerManager
import eu.kanade.tachiyomi.data.translation.TranslationManager
import eu.kanade.tachiyomi.di.testAppGraph
import eu.kanade.tachiyomi.test.VirtualTime
import eu.kanade.tachiyomi.ui.reader.setting.ReaderPreferences
import io.kotest.matchers.shouldBe
import io.kotest.matchers.shouldNotBe
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import tachiyomi.core.common.i18n.stringResource
import tachiyomi.core.common.preference.InMemoryPreferenceStore
import tachiyomi.data.entries.manga.MangaRepositoryImpl
import tachiyomi.data.recovery.MangaRecoveryDb
import tachiyomi.data.recovery.exec
import tachiyomi.domain.category.manga.interactor.GetMangaCategories
import tachiyomi.domain.category.model.Category
import tachiyomi.domain.entries.manga.interactor.GetDuplicateLibraryManga
import tachiyomi.domain.entries.manga.interactor.GetMangaWithChapters
import tachiyomi.domain.entries.manga.interactor.SetMangaChapterFlags
import tachiyomi.domain.entries.manga.model.Manga
import tachiyomi.domain.entries.manga.model.MangaUpdate
import tachiyomi.domain.entries.manga.repository.MangaRepository
import tachiyomi.domain.entries.manga.repository.MangaSourceLinkRepository
import tachiyomi.domain.library.service.LibraryPreferences
import tachiyomi.domain.source.manga.service.MangaSourceManager
import tachiyomi.domain.track.manga.interactor.GetMangaTracks
import tachiyomi.i18n.MR

@OptIn(ExperimentalCoroutinesApi::class)
class MangaScreenModelLibraryToggleTest {

    private val vt = VirtualTime()
    private val mangaSourceLinkRepository = mockk<MangaSourceLinkRepository>(relaxed = true) {
        coEvery { getForManga(any()) } returns null
        every { getForMangaAsFlow(any()) } returns flowOf(null)
    }
    private val resources = mockk<Resources> {
        every { getString(any()) } answers { "string-${firstArg<Int>()}" }
    }
    private val context = mockk<Context>(relaxed = true) {
        every { resources } returns this@MangaScreenModelLibraryToggleTest.resources
    }
    private val findDuplicate = mockk<GetDuplicateLibraryManga>(relaxed = true)
    private val updateManga = mockk<UpdateManga>(relaxed = true)
    private val addTracks = mockk<AddMangaTracks>(relaxed = true)
    private val downloadManager = mockk<MangaDownloadManager>(relaxed = true) {
        every { queueState } returns MutableStateFlow(emptyList())
        every { statusFlow() } returns emptyFlow()
        every { progressFlow() } returns emptyFlow()
        every { getDownloadCount(any<Manga>()) } returns 0
    }

    @BeforeEach
    fun setUp() {
        vt.setUpMain()
        every { testAppGraph.mangaSourceManager } returns
            mockk<MangaSourceManager>(relaxed = true) { every { sources } returns flowOf(emptyList()) }
        every { testAppGraph.basePreferences } returns BasePreferences(mockk(relaxed = true), InMemoryPreferenceStore())
    }

    @AfterEach
    fun tearDown() {
        vt.tearDownMain()
    }

    @Test
    fun `the add warning matches the full title and preserves punctuation`() = runTest(vt.scheduler) {
        MangaRecoveryDb(queryDispatcher = vt.io).use { db ->
            val candidate = manga(favorite = false).copy(title = "Éclair")
            db.insertManga(2)
            db.driver.exec("UPDATE mangas SET title = 'Éclair!' WHERE _id = 2")
            val lookup = GetDuplicateLibraryManga(MangaRepositoryImpl(db.handler))
            val model = createModel(candidate, duplicateLookup = lookup)
            advanceUntilIdle()
            coEvery { updateManga.awaitUpdateFavorite(candidate.id, true) } returns false

            model.toggleFavorite()
            advanceUntilIdle()

            model.successState().dialog shouldBe null
            coVerify(exactly = 1) { updateManga.awaitUpdateFavorite(candidate.id, true) }
            db.driver.exec("UPDATE mangas SET title = 'Éclair' WHERE _id = 2")

            model.toggleFavorite()
            advanceUntilIdle()

            val dialog = model.successState().dialog as? MangaScreenModel.Dialog.DuplicateManga
            dialog?.duplicate?.id shouldBe 2L
            coVerify(exactly = 1) { updateManga.awaitUpdateFavorite(candidate.id, true) }
        }
    }

    @Test
    fun `a second tap while the first write runs does not write again`() = runTest(vt.scheduler) {
        val gate = CompletableDeferred<Unit>()
        coEvery { updateManga.awaitUpdateFavorite(any(), any()) } coAnswers {
            gate.await()
            true
        }
        val model = createModel(manga(favorite = false))
        advanceUntilIdle()

        model.toggleFavorite()
        advanceUntilIdle()
        model.toggleFavorite()
        advanceUntilIdle()
        gate.complete(Unit)
        advanceUntilIdle()

        coVerify(exactly = 1) { updateManga.awaitUpdateFavorite(1L, true) }
    }

    @Test
    fun `a tap after the add finishes removes the title`() = runTest(vt.scheduler) {
        coEvery { updateManga.awaitUpdateFavorite(any(), any()) } returns true
        val model = createModel(manga(favorite = false))
        advanceUntilIdle()

        model.toggleFavorite()
        advanceUntilIdle()
        model.toggleFavorite()
        advanceUntilIdle()

        coVerify(exactly = 1) { updateManga.awaitUpdateFavorite(1L, true) }
        coVerify(exactly = 1) { updateManga.awaitUpdateFavorite(1L, false) }
    }

    @Test
    fun `retry after a later successful add does not write again`() = runTest(vt.scheduler) {
        coEvery { updateManga.awaitUpdateFavorite(any(), any()) } returns false
        val model = createModel(manga(favorite = false))
        advanceUntilIdle()
        model.toggleFavorite()
        advanceUntilIdle()
        val snackbar = model.snackbarHostState.currentSnackbarData
        coEvery { updateManga.awaitUpdateFavorite(any(), any()) } returns true
        model.toggleFavorite()
        advanceUntilIdle()

        snackbar shouldNotBe null
        snackbar?.performAction()
        advanceUntilIdle()

        coVerify(exactly = 2) { updateManga.awaitUpdateFavorite(1L, true) }
        coVerify(exactly = 0) { updateManga.awaitUpdateFavorite(1L, false) }
    }

    @Test
    fun `a tap while a category picker write runs does not write again`() = runTest(vt.scheduler) {
        val gate = CompletableDeferred<Unit>()
        coEvery { updateManga.awaitUpdateFavorite(any(), any()) } coAnswers {
            gate.await()
            true
        }
        val title = manga(favorite = false)
        val model = createModel(title)
        advanceUntilIdle()

        model.moveMangaToCategoriesAndAddToLibrary(title, listOf(5L))
        advanceUntilIdle()
        model.toggleFavorite()
        advanceUntilIdle()
        gate.complete(Unit)
        advanceUntilIdle()

        coVerify(exactly = 1) { updateManga.awaitUpdateFavorite(1L, true) }
    }

    @Test
    fun `only a successful change confirms the library button`() = runTest(vt.scheduler) {
        coEvery { updateManga.awaitUpdateFavorite(any(), any()) } returns false
        val model = createModel(manga(favorite = false))
        advanceUntilIdle()
        model.toggleFavorite()
        advanceUntilIdle()
        val afterFailure = model.successState().libraryConfirmations

        coEvery { updateManga.awaitUpdateFavorite(any(), any()) } returns true
        model.toggleFavorite()
        advanceUntilIdle()

        afterFailure shouldBe 0
        model.successState().libraryConfirmations shouldBe 1
    }

    @Test
    fun `a picker confirm while trackers bind adds the title`() = runTest(vt.scheduler) {
        val gate = CompletableDeferred<Unit>()
        coEvery { addTracks.bindEnhancedTrackers(any(), any()) } coAnswers { gate.await() }
        coEvery { updateManga.awaitUpdateFavorite(any(), any()) } returns true
        val title = manga(favorite = false)
        val model = createModel(title, categories = listOf(category()))
        advanceUntilIdle()

        model.toggleFavorite()
        advanceUntilIdle()
        model.moveMangaToCategoriesAndAddToLibrary(title, listOf(5L))
        advanceUntilIdle()
        gate.complete(Unit)
        advanceUntilIdle()

        coVerify(exactly = 1) { updateManga.awaitUpdateFavorite(1L, true) }
    }

    @Test
    fun `a failed add offers a retry`() = runTest(vt.scheduler) {
        coEvery { updateManga.awaitUpdateFavorite(any(), any()) } returns false
        val model = createModel(manga(favorite = false))
        advanceUntilIdle()

        model.toggleFavorite()
        advanceUntilIdle()

        model.failureSnackbarAction(MR.strings.library_add_failed) shouldBe
            context.stringResource(MR.strings.action_retry)
        coVerify(exactly = 1) { updateManga.awaitUpdateFavorite(1L, true) }
    }

    @Test
    fun `a failed remove offers a retry`() = runTest(vt.scheduler) {
        coEvery { updateManga.awaitUpdateFavorite(any(), any()) } returns false
        val model = createModel(manga(favorite = true))
        advanceUntilIdle()

        model.toggleFavorite()
        advanceUntilIdle()

        model.failureSnackbarAction(MR.strings.library_remove_failed) shouldBe
            context.stringResource(MR.strings.action_retry)
        coVerify(exactly = 1) { updateManga.awaitUpdateFavorite(1L, false) }
    }

    @Test
    fun `retry on a failed add writes again`() = runTest(vt.scheduler) {
        coEvery { updateManga.awaitUpdateFavorite(any(), any()) } returns false
        val model = createModel(manga(favorite = false))
        advanceUntilIdle()
        model.toggleFavorite()
        advanceUntilIdle()

        val snackbar = model.snackbarHostState.currentSnackbarData
        snackbar shouldNotBe null
        snackbar?.performAction()
        advanceUntilIdle()

        coVerify(exactly = 2) { updateManga.awaitUpdateFavorite(1L, true) }
    }

    @Test
    fun `a failed add from the category picker offers a retry`() = runTest(vt.scheduler) {
        coEvery { updateManga.awaitUpdateFavorite(any(), any()) } returns false
        val title = manga(favorite = false)
        val model = createModel(title)
        advanceUntilIdle()

        model.moveMangaToCategoriesAndAddToLibrary(title, listOf(5L))
        advanceUntilIdle()

        model.failureSnackbarAction(MR.strings.library_add_failed) shouldBe
            context.stringResource(MR.strings.action_retry)
        coVerify(exactly = 1) { updateManga.awaitUpdateFavorite(1L, true) }
    }

    @Test
    fun `resetting the filters writes the flags once`() = runTest(vt.scheduler) {
        val updates = mutableListOf<MangaUpdate>()
        val title = manga(favorite = true).copy(
            chapterFlags = Manga.CHAPTER_SHOW_READ or
                Manga.CHAPTER_SHOW_NOT_DOWNLOADED or
                Manga.CHAPTER_SHOW_NOT_BOOKMARKED or
                Manga.CHAPTER_SORTING_NUMBER or
                Manga.CHAPTER_SORT_ASC or
                Manga.CHAPTER_DISPLAY_NUMBER,
        )
        val repository = mockk<MangaRepository>(relaxed = true) {
            coEvery { getMangaById(any()) } returns title
            coEvery { updateManga(capture(updates)) } returns true
        }
        val model = createModel(title, chapterFlags = SetMangaChapterFlags(repository))
        advanceUntilIdle()

        model.resetChapterFilters(keepDownloaded = false)
        advanceUntilIdle()

        updates.size shouldBe 1
        updates.single().id shouldBe title.id
        updates.single().chapterFlags shouldBe (
            Manga.CHAPTER_SORTING_NUMBER or
                Manga.CHAPTER_SORT_ASC or
                Manga.CHAPTER_DISPLAY_NUMBER
            )
    }

    @Test
    fun `resetting the filters with keepDownloaded leaves the downloaded filter`() = runTest(vt.scheduler) {
        val updates = mutableListOf<MangaUpdate>()
        val title = manga(favorite = true).copy(
            chapterFlags = Manga.CHAPTER_SHOW_READ or
                Manga.CHAPTER_SHOW_NOT_DOWNLOADED or
                Manga.CHAPTER_SHOW_NOT_BOOKMARKED or
                Manga.CHAPTER_SORTING_NUMBER or
                Manga.CHAPTER_SORT_ASC or
                Manga.CHAPTER_DISPLAY_NUMBER,
        )
        val repository = mockk<MangaRepository>(relaxed = true) {
            coEvery { getMangaById(any()) } returns title
            coEvery { updateManga(capture(updates)) } returns true
        }
        val model = createModel(title, chapterFlags = SetMangaChapterFlags(repository))
        advanceUntilIdle()

        model.resetChapterFilters(keepDownloaded = true)
        advanceUntilIdle()

        updates.size shouldBe 1
        updates.single().chapterFlags shouldBe (
            Manga.CHAPTER_SHOW_NOT_DOWNLOADED or
                Manga.CHAPTER_SORTING_NUMBER or
                Manga.CHAPTER_SORT_ASC or
                Manga.CHAPTER_DISPLAY_NUMBER
            )
    }

    private fun MangaScreenModel.successState() = state.value as MangaScreenModel.State.Success

    private fun MangaScreenModel.failureSnackbarAction(message: StringResource): String? {
        val visuals = snackbarHostState.currentSnackbarData?.visuals
        visuals?.message shouldBe context.stringResource(message)
        return visuals?.actionLabel
    }

    private fun createModel(
        manga: Manga,
        categories: List<Category> = emptyList(),
        duplicateLookup: GetDuplicateLibraryManga = findDuplicate,
        chapterFlags: SetMangaChapterFlags = mockk(relaxed = true),
    ): MangaScreenModel {
        val getMangaAndChapters = mockk<GetMangaWithChapters> {
            coEvery { subscribe(any(), any()) } returns emptyFlow()
            coEvery { awaitManga(manga.id) } returns manga
            coEvery { awaitChapters(manga.id, any()) } returns emptyList()
        }
        return MangaScreenModel(
            context = context,
            lifecycle = mockk<Lifecycle>(relaxed = true),
            mangaId = manga.id,
            isFromSource = false,
            trackChapter = testAppGraph.trackChapter,
            downloadCache = testAppGraph.mangaDownloadCache,
            getDuplicateLibraryManga = duplicateLookup,
            getAvailableScanlators = mockk(relaxed = true),
            getExcludedScanlators = mockk(relaxed = true),
            setExcludedScanlators = mockk(relaxed = true),
            setMangaChapterFlags = chapterFlags,
            setMangaDefaultChapterFlags = mockk(relaxed = true),
            setReadStatus = mockk(relaxed = true),
            updateChapter = testAppGraph.updateChapter,
            updateManga = updateManga,
            getCategories = mockk<GetMangaCategories>(relaxed = true) {
                coEvery { await() } returns categories
                coEvery { await(any<Long>()) } returns emptyList()
            },
            addTracks = addTracks,
            setMangaCategories = mockk(relaxed = true),
            mangaRepository = testAppGraph.mangaRepository,
            fetchInterval = testAppGraph.mangaFetchInterval,
            refreshTracksInteractor = mockk(relaxed = true),
            sourceManager = testAppGraph.mangaSourceManager,
            mangaSourceLinkRepository = mangaSourceLinkRepository,
            libraryPreferences = LibraryPreferences(InMemoryPreferenceStore()),
            trackPreferences = TrackPreferences(InMemoryPreferenceStore()),
            readerPreferences = ReaderPreferences(InMemoryPreferenceStore()),
            trackerManager = mockk<TrackerManager> { every { loggedInTrackersFlow() } returns emptyFlow() },
            downloadManager = downloadManager,
            getMangaAndChapters = getMangaAndChapters,
            getTracks = mockk<GetMangaTracks> { every { subscribe(any<Long>()) } returns emptyFlow() },
            updateMangaFromRemote = mockk(relaxed = true),
            entryRefresher = mockk<MangaEntryRefresher>(relaxed = true) { every { running(any()) } returns null },
            translationManager = mockk<TranslationManager> {
                every { translationStates } returns MutableStateFlow(emptyMap())
            },
            ioDispatcher = vt.io,
            sourcePreferences = testAppGraph.sourcePreferences,
            getMangaHistory = testAppGraph.getMangaHistory,
        )
    }

    private fun category() = Category(id = 5L, name = "Reading", order = 1L, flags = 0L, hidden = false)

    private fun manga(favorite: Boolean) =
        Manga.create().copy(id = 1L, source = 1L, initialized = true, favorite = favorite)
}
