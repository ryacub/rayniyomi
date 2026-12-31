package eu.kanade.tachiyomi.ui.entries.manga

import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.testing.TestLifecycleOwner
import eu.kanade.domain.base.BasePreferences
import eu.kanade.domain.entries.manga.interactor.GetExcludedScanlators
import eu.kanade.domain.entries.manga.interactor.SetExcludedScanlators
import eu.kanade.domain.items.chapter.interactor.SetReadStatus
import eu.kanade.domain.source.service.SourcePreferences
import eu.kanade.domain.track.service.TrackPreferences
import eu.kanade.tachiyomi.data.download.manga.MangaDownloadManager
import eu.kanade.tachiyomi.data.track.TrackerManager
import eu.kanade.tachiyomi.di.testAppGraph
import eu.kanade.tachiyomi.source.MangaSource
import eu.kanade.tachiyomi.test.VirtualTime
import eu.kanade.tachiyomi.test.create
import eu.kanade.tachiyomi.ui.reader.setting.ReaderPreferences
import io.kotest.matchers.shouldBe
import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
import io.mockk.spyk
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import tachiyomi.core.common.preference.InMemoryPreferenceStore
import tachiyomi.core.common.preference.InMemoryPreferenceStore.InMemoryPreference
import tachiyomi.domain.entries.manga.interactor.GetMangaWithChapters
import tachiyomi.domain.entries.manga.interactor.MangaFetchInterval
import tachiyomi.domain.entries.manga.interactor.SetMangaChapterFlags
import tachiyomi.domain.entries.manga.model.Manga
import tachiyomi.domain.entries.manga.repository.MangaSourceLinkRepository
import tachiyomi.domain.history.manga.interactor.GetMangaHistory
import tachiyomi.domain.items.chapter.interactor.SetMangaDefaultChapterFlags
import tachiyomi.domain.items.chapter.model.Chapter
import tachiyomi.domain.library.service.LibraryPreferences
import tachiyomi.domain.source.manga.service.MangaSourceManager
import tachiyomi.domain.track.manga.interactor.GetMangaTracks

@OptIn(ExperimentalCoroutinesApi::class)
class MangaScreenModelScanlatorWriteTest {

    private val vt = VirtualTime()
    private val lifecycleOwner = TestLifecycleOwner(Lifecycle.State.RESUMED, vt.main)
    private val viewModelStore = ViewModelStore()
    private val setReadStatus = mockk<SetReadStatus>(relaxed = true)
    private val chapterFlags = mockk<SetMangaChapterFlags>(relaxed = true)
    private val defaultFlags = mockk<SetMangaDefaultChapterFlags>(relaxed = true)
    private val getMangaHistory = mockk<GetMangaHistory> { coEvery { await(any()) } returns emptyList() }
    private val libraryPreferences = spyk(LibraryPreferences(InMemoryPreferenceStore()))
    private val readerPreferences = ReaderPreferences(
        InMemoryPreferenceStore(sequenceOf(InMemoryPreference("skip_filtered", true, true))),
    )
    private val updates = MutableStateFlow(manga to emptyList<Chapter>())
    private val downloadManager = mockk<MangaDownloadManager>(relaxed = true) {
        every { queueState } returns MutableStateFlow(emptyList())
        every { statusFlow() } returns emptyFlow()
        every { progressFlow() } returns emptyFlow()
    }
    private val primarySource = source(manga.source, "Primary")
    private val sourceManager = mockk<MangaSourceManager>(relaxed = true) {
        every { sources } returns flowOf(listOf(primarySource))
        every { getAll() } returns listOf(primarySource)
        every { get(manga.source) } returns primarySource
        every { getOrStub(manga.source) } returns primarySource
    }
    private val saved = mutableSetOf("Gone")
    private val writes = mutableListOf<Set<String>>()
    private val getAvailableScanlators = mockk<eu.kanade.domain.items.chapter.interactor.GetAvailableScanlators> {
        coEvery { await(any()) } returns setOf("A", "B")
        every { subscribe(any()) } returns flowOf(setOf("A", "B"))
    }
    private val getExcludedScanlators = mockk<GetExcludedScanlators> {
        coEvery { await(any()) } answers { saved.toSet() }
        every { subscribe(any()) } answers { flowOf(saved.toSet()) }
    }
    private val setExcludedScanlators = mockk<SetExcludedScanlators> {
        coEvery { await(any(), any()) } answers {
            val next = secondArg<Set<String>>()
            writes += next
            saved.clear()
            saved += next
        }
    }

    @BeforeEach
    fun setUp() {
        vt.setUpMain()
        saved.clear()
        saved += "Gone"
        writes.clear()
        every { testAppGraph.mangaSourceManager } returns sourceManager
        every { testAppGraph.basePreferences } returns BasePreferences(mockk(relaxed = true), InMemoryPreferenceStore())
        every { testAppGraph.sourcePreferences } returns sourcePreferences()
    }

    @AfterEach
    fun tearDown() {
        viewModelStore.clear()
        vt.tearDownMain()
    }

    @Test
    fun `two quick taps keep both names and the unknown saved name`() = runTest(vt.scheduler) {
        val model = loadedModel()
        model.setScanlatorHidden("A", true)
        model.setScanlatorHidden("B", true)
        advanceUntilIdle()
        saved shouldBe setOf("Gone", "A", "B")
        writes.size shouldBe 2
    }

    @Test
    fun `showing one scanlator keeps the other names`() = runTest(vt.scheduler) {
        saved.clear()
        saved += setOf("Gone", "A")
        val model = loadedModel()
        model.setScanlatorHidden("A", false)
        advanceUntilIdle()
        saved shouldBe setOf("Gone")
    }

    @Test
    fun `show all clears each saved name`() = runTest(vt.scheduler) {
        val model = loadedModel()
        model.showAllScanlators()
        advanceUntilIdle()
        saved shouldBe emptySet()
        writes.size shouldBe 1
    }

    @Test
    fun `same state writes nothing`() = runTest(vt.scheduler) {
        saved.clear()
        saved += "A"
        val model = loadedModel()
        model.setScanlatorHidden("A", true)
        advanceUntilIdle()
        writes.size shouldBe 0
    }

    private fun TestScope.loadedModel(): MangaScreenModel {
        updates.value = manga to emptyList()
        val model = viewModelStore.create { createModel() }
        advanceUntilIdle()
        return model
    }

    private fun createModel(): MangaScreenModel {
        val linkRepository = mockk<MangaSourceLinkRepository>(relaxed = true) {
            coEvery { getForManga(manga.id) } returns null
            every { getForMangaAsFlow(manga.id) } returns flowOf(null)
        }
        val getMangaAndChapters = mockk<GetMangaWithChapters> {
            coEvery { subscribe(manga.id, any()) } returns updates
            coEvery { awaitManga(manga.id) } returns manga
            coEvery { awaitChapters(manga.id, any()) } returns emptyList()
        }
        return MangaScreenModel(
            context = mockk(relaxed = true),
            lifecycle = lifecycleOwner.lifecycle,
            mangaId = manga.id,
            isFromSource = false,
            trackChapter = testAppGraph.trackChapter,
            downloadCache = mockk(relaxed = true) { every { changes } returns MutableStateFlow(Unit) },
            getDuplicateLibraryManga = mockk(relaxed = true),
            getAvailableScanlators = getAvailableScanlators,
            getExcludedScanlators = getExcludedScanlators,
            setExcludedScanlators = setExcludedScanlators,
            setMangaChapterFlags = chapterFlags,
            setMangaDefaultChapterFlags = defaultFlags,
            setReadStatus = setReadStatus,
            updateChapter = testAppGraph.updateChapter,
            updateManga = testAppGraph.updateManga,
            getCategories = testAppGraph.getMangaCategories,
            addTracks = testAppGraph.addMangaTracks,
            setMangaCategories = mockk(relaxed = true),
            mangaRepository = testAppGraph.mangaRepository,
            fetchInterval = MangaFetchInterval(mockk()),
            refreshTracksInteractor = mockk(relaxed = true),
            sourceManager = sourceManager,
            mangaSourceLinkRepository = linkRepository,
            libraryPreferences = libraryPreferences,
            trackPreferences = TrackPreferences(InMemoryPreferenceStore()),
            readerPreferences = readerPreferences,
            trackerManager = mockk<TrackerManager> { every { loggedInTrackersFlow() } returns emptyFlow() },
            downloadManager = downloadManager,
            getMangaAndChapters = getMangaAndChapters,
            getTracks = mockk<GetMangaTracks> { every { subscribe(any<Long>()) } returns emptyFlow() },
            updateMangaFromRemote = mockk(relaxed = true),
            entryRefresher = mockk { every { running(any()) } returns null },
            translationManager = mockk { every { translationStates } returns MutableStateFlow(emptyMap()) },
            ioDispatcher = vt.io,
            sourcePreferences = sourcePreferences(),
            getMangaHistory = getMangaHistory,
        )
    }

    private fun sourcePreferences() = SourcePreferences(
        InMemoryPreferenceStore(
            sequenceOf(
                InMemoryPreference("hidden_catalogues", emptySet<String>(), emptySet<String>()),
                InMemoryPreference("source_languages", setOf("en"), emptySet<String>()),
            ),
        ),
    )

    private fun source(sourceId: Long, sourceName: String) = mockk<MangaSource>(relaxed = true) {
        every { id } returns sourceId
        every { lang } returns "en"
        every { name } returns sourceName
    }

    private companion object {
        val manga = Manga.create().copy(
            id = 1L,
            source = 1L,
            initialized = true,
            favorite = true,
            chapterFlags = Manga.CHAPTER_SORTING_NUMBER or Manga.CHAPTER_SORT_ASC,
        )
    }
}
