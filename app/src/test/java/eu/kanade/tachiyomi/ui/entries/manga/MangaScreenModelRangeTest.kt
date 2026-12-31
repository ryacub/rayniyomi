package eu.kanade.tachiyomi.ui.entries.manga

import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.testing.TestLifecycleOwner
import eu.kanade.domain.base.BasePreferences
import eu.kanade.domain.entries.manga.interactor.SetExcludedScanlators
import eu.kanade.domain.items.chapter.interactor.SetReadStatus
import eu.kanade.domain.source.service.SourcePreferences
import eu.kanade.domain.track.service.TrackPreferences
import eu.kanade.presentation.entries.DownloadAction
import eu.kanade.tachiyomi.data.download.manga.MangaDownloadManager
import eu.kanade.tachiyomi.data.track.TrackerManager
import eu.kanade.tachiyomi.di.testAppGraph
import eu.kanade.tachiyomi.source.MangaSource
import eu.kanade.tachiyomi.test.VirtualTime
import eu.kanade.tachiyomi.test.create
import eu.kanade.tachiyomi.ui.entries.common.EntryNumberRange
import eu.kanade.tachiyomi.ui.reader.setting.ReaderPreferences
import eu.kanade.tachiyomi.util.chapter.StartAction
import io.kotest.matchers.collections.shouldContainExactlyInAnyOrder
import io.kotest.matchers.shouldBe
import io.kotest.matchers.types.shouldBeInstanceOf
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import io.mockk.spyk
import io.mockk.verify
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.yield
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import tachiyomi.core.common.preference.InMemoryPreferenceStore
import tachiyomi.core.common.preference.InMemoryPreferenceStore.InMemoryPreference
import tachiyomi.core.common.preference.TriState
import tachiyomi.domain.entries.manga.interactor.GetMangaWithChapters
import tachiyomi.domain.entries.manga.interactor.MangaFetchInterval
import tachiyomi.domain.entries.manga.interactor.SetMangaChapterFlags
import tachiyomi.domain.entries.manga.model.Manga
import tachiyomi.domain.entries.manga.model.MangaSourceLink
import tachiyomi.domain.entries.manga.model.MangaUpdate
import tachiyomi.domain.entries.manga.repository.MangaRepository
import tachiyomi.domain.entries.manga.repository.MangaSourceLinkRepository
import tachiyomi.domain.history.manga.interactor.GetMangaHistory
import tachiyomi.domain.history.manga.model.MangaHistory
import tachiyomi.domain.items.chapter.interactor.SetMangaDefaultChapterFlags
import tachiyomi.domain.items.chapter.model.Chapter
import tachiyomi.domain.library.service.LibraryPreferences
import tachiyomi.domain.source.manga.service.MangaSourceManager
import tachiyomi.domain.track.manga.interactor.GetMangaTracks
import tachiyomi.source.local.entries.manga.LocalMangaSource
import java.util.Date

@OptIn(ExperimentalCoroutinesApi::class)
class MangaScreenModelRangeTest {

    private val vt = VirtualTime()
    private val lifecycleOwner = TestLifecycleOwner(Lifecycle.State.RESUMED, vt.main)
    private val viewModelStore = ViewModelStore()

    private val setReadStatus = mockk<SetReadStatus>(relaxed = true)
    private val chapterFlags = mockk<SetMangaChapterFlags>(relaxed = true)
    private val defaultFlags = mockk<SetMangaDefaultChapterFlags>(relaxed = true)
    private val setExcludedScanlators = mockk<SetExcludedScanlators>(relaxed = true)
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
    private val partnerSource = source(partner.source, "Partner")
    private val sourceManager = mockk<MangaSourceManager>(relaxed = true) {
        every { sources } returns flowOf(listOf(primarySource, partnerSource))
        every { getAll() } returns listOf(primarySource, partnerSource)
        every { get(manga.source) } returns primarySource
        every { get(partner.source) } returns partnerSource
        every { getOrStub(manga.source) } returns primarySource
        every { getOrStub(partner.source) } returns partnerSource
    }

    private val oneToHundred = EntryNumberRange(1, 100)

    @BeforeEach
    fun setUp() {
        vt.setUpMain()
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
    fun `the range limits the list and marks the filter active`() = runTest(vt.scheduler) {
        val model = loadedModel(listOf(chapter(1), chapter(100), chapter(101)))
        model.success().filterActive shouldBe false

        model.setChapterRange(oneToHundred)

        model.success().processedChapters.map { it.id } shouldBe listOf(1L, 100L)
        model.success().chaptersBeforeRange.map { it.id } shouldBe listOf(1L, 100L, 101L)
        model.success().filterActive shouldBe true
    }

    @Test
    fun `opened manga unread filter applies to both linked sources`() = runTest(vt.scheduler) {
        val opened = manga.copy(chapterFlags = manga.chapterFlags or Manga.CHAPTER_SHOW_UNREAD)
        val model = loadedModel(
            chapters = listOf(chapter(1)),
            manga = opened,
            linkedChapters = listOf(linkedChapter(2).copy(read = true)),
        )

        model.success().processedChapters.map { it.id } shouldBe listOf(1L)
        model.success().filterActive shouldBe true
    }

    @Test
    fun `swapped opened manga unread filter applies to both linked sources`() = runTest(vt.scheduler) {
        val opened = partner.copy(chapterFlags = partner.chapterFlags or Manga.CHAPTER_SHOW_UNREAD)
        val model = loadedModel(
            chapters = listOf(chapter(2, mangaId = opened.id)),
            manga = opened,
            linkedChapters = listOf(chapter(1, mangaId = manga.id).copy(read = true)),
            linkedManga = manga,
        )

        model.success().processedChapters.map { it.id } shouldBe listOf(2L)
        model.success().filterActive shouldBe true
    }

    @Test
    fun `opened manga bookmark filter applies to both linked sources`() = runTest(vt.scheduler) {
        val opened = manga.copy(chapterFlags = manga.chapterFlags or Manga.CHAPTER_SHOW_BOOKMARKED)
        val model = loadedModel(
            chapters = listOf(chapter(1).copy(bookmark = true)),
            manga = opened,
            linkedChapters = listOf(linkedChapter(2).copy(bookmark = false)),
        )

        model.success().processedChapters.map { it.id } shouldBe listOf(1L)
    }

    @Test
    fun `opened manga downloaded filter applies to both linked sources`() = runTest(vt.scheduler) {
        val opened = manga.copy(chapterFlags = manga.chapterFlags or Manga.CHAPTER_SHOW_DOWNLOADED)
        val model = loadedModel(
            chapters = listOf(chapter(1)),
            manga = opened,
            linkedChapters = listOf(linkedChapter(2)),
        )

        model.success().processedChapters shouldBe emptyList()
    }

    @Test
    fun `linked local owner counts as downloaded for opened manga filter`() = runTest(vt.scheduler) {
        val opened = manga.copy(chapterFlags = manga.chapterFlags or Manga.CHAPTER_SHOW_DOWNLOADED)
        val localPartner = partner.copy(source = LocalMangaSource.ID)
        val model = loadedModel(
            chapters = listOf(chapter(81)),
            manga = opened,
            linkedChapters = listOf(linkedChapter(82), linkedChapter(83)),
            linkedManga = localPartner,
        )

        model.success().processedChapters.map { it.id } shouldContainExactlyInAnyOrder listOf(1082L, 1083L)
    }

    @Test
    fun `local opened manga downloaded filter hides unowned remote chapters`() = runTest(vt.scheduler) {
        val opened = manga.copy(source = LocalMangaSource.ID, chapterFlags = Manga.CHAPTER_SHOW_DOWNLOADED)
        val localChapter = chapter(91, mangaId = opened.id)
        val model = loadedModel(
            chapters = listOf(localChapter),
            manga = opened,
            linkedChapters = listOf(linkedChapter(92), linkedChapter(93)),
            linkedManga = partner,
        )

        model.success().processedChapters.map { it.id } shouldBe listOf(localChapter.id)
    }

    @Test
    fun `filter setters and resets write only the opened linked manga`() = runTest(vt.scheduler) {
        val opened = manga.copy(chapterFlags = manga.chapterFlags or Manga.CHAPTER_SHOW_UNREAD)
        val linked = partner.copy(chapterFlags = partner.chapterFlags or Manga.CHAPTER_SHOW_UNREAD)
        val model = loadedModel(
            chapters = listOf(chapter(1)),
            manga = opened,
            linkedChapters = listOf(linkedChapter(2)),
            linkedManga = linked,
        )

        model.setUnreadFilter(TriState.ENABLED_IS)
        model.setDownloadedFilter(TriState.ENABLED_IS)
        model.setBookmarkedFilter(TriState.ENABLED_IS)
        model.resetChapterFilters(keepDownloaded = false)
        model.resetToDefaultSettings()
        advanceUntilIdle()

        coVerify(exactly = 1) { chapterFlags.awaitSetUnreadFilter(opened, Manga.CHAPTER_SHOW_UNREAD) }
        coVerify(exactly = 1) { chapterFlags.awaitSetDownloadedFilter(opened, Manga.CHAPTER_SHOW_DOWNLOADED) }
        coVerify(exactly = 1) { chapterFlags.awaitSetBookmarkFilter(opened, Manga.CHAPTER_SHOW_BOOKMARKED) }
        coVerify(exactly = 1) { chapterFlags.awaitResetFilters(opened, false) }
        coVerify(exactly = 1) { defaultFlags.await(opened) }
        coVerify(exactly = 0) { chapterFlags.awaitSetUnreadFilter(match { it.id == linked.id }, any()) }
        coVerify(exactly = 0) { chapterFlags.awaitSetDownloadedFilter(match { it.id == linked.id }, any()) }
        coVerify(exactly = 0) { chapterFlags.awaitSetBookmarkFilter(match { it.id == linked.id }, any()) }
        coVerify(exactly = 0) { chapterFlags.awaitResetFilters(match { it.id == linked.id }, any()) }
        coVerify(exactly = 0) { defaultFlags.await(match { it.id == linked.id }) }
    }

    @Test
    fun `reset restores linked rows with only the opened manga filters cleared`() = runTest(vt.scheduler) {
        val opened = manga.copy(chapterFlags = manga.chapterFlags or Manga.CHAPTER_SHOW_UNREAD)
        val filteredPartner = partner.copy(chapterFlags = partner.chapterFlags or Manga.CHAPTER_SHOW_UNREAD)
        val openedChapter = chapter(71)
        val partnerChapter = linkedChapter(72).copy(read = true)
        val model = loadedModel(
            chapters = listOf(openedChapter),
            manga = opened,
            linkedChapters = listOf(partnerChapter),
            linkedManga = filteredPartner,
        )
        model.success().processedChapters.map { it.id } shouldBe listOf(openedChapter.id)

        model.resetChapterFilters(keepDownloaded = false)
        updates.value = opened.copy(chapterFlags = opened.chapterFlags and Manga.CHAPTER_UNREAD_MASK.inv()) to
            listOf(openedChapter)
        advanceUntilIdle()

        model.success().processedChapters.map { it.id } shouldContainExactlyInAnyOrder
            listOf(openedChapter.id, partnerChapter.id)
        model.success().filterActive shouldBe false
        coVerify(exactly = 1) { chapterFlags.awaitResetFilters(opened, false) }
    }

    @Test
    fun `an item without a number returns with the range off`() = runTest(vt.scheduler) {
        val model = loadedModel(listOf(chapter(1), chapter(2, number = -1.0)))

        model.setChapterRange(oneToHundred)
        model.success().processedChapters.map { it.id } shouldBe listOf(1L)

        model.setChapterRange(null)
        model.success().processedChapters.map { it.id } shouldContainExactlyInAnyOrder listOf(1L, 2L)
    }

    @Test
    fun `a list update keeps the range`() = runTest(vt.scheduler) {
        val first = listOf(chapter(1), chapter(101))
        val model = loadedModel(first)
        model.setChapterRange(oneToHundred)

        updates.value = manga to first + listOf(chapter(2), chapter(102))
        advanceUntilIdle()

        model.success().chapterRange shouldBe oneToHundred
        model.success().processedChapters.map { it.id } shouldBe listOf(1L, 2L)
    }

    @Test
    fun `reset clears the range and writes once`() = runTest(vt.scheduler) {
        val writes = mutableListOf<MangaUpdate>()
        val kept = Manga.CHAPTER_SORTING_NUMBER or Manga.CHAPTER_SORT_ASC or Manga.CHAPTER_DISPLAY_NUMBER
        val title = manga.copy(chapterFlags = kept or Manga.CHAPTER_SHOW_UNREAD)
        val repository = mockk<MangaRepository>(relaxed = true) {
            coEvery { getMangaById(any()) } returns title
            coEvery { updateManga(capture(writes)) } returns true
        }
        val model = loadedModel(
            chapters = listOf(chapter(1), chapter(101)),
            manga = title,
            chapterFlags = SetMangaChapterFlags(repository),
        )
        model.setChapterRange(oneToHundred)

        model.resetChapterFilters(keepDownloaded = false)
        advanceUntilIdle()

        model.success().chapterRange shouldBe null
        writes.map { it.chapterFlags } shouldBe listOf(kept)
    }

    @Test
    fun `reset sort writes the saved sort and direction once and keeps the range`() = runTest(vt.scheduler) {
        val writes = mutableListOf<MangaUpdate>()
        val start = Manga.CHAPTER_SORTING_ALPHABET or Manga.CHAPTER_SORT_DESC or
            Manga.CHAPTER_SHOW_UNREAD or Manga.CHAPTER_DISPLAY_NUMBER
        val title = manga.copy(chapterFlags = start)
        val repository = mockk<MangaRepository>(relaxed = true) {
            coEvery { getMangaById(any()) } returns title
            coEvery { updateManga(capture(writes)) } returns true
        }
        every { libraryPreferences.sortChapterBySourceOrNumber() } returns InMemoryPreference(
            "default_chapter_sort_by_source_or_number",
            Manga.CHAPTER_SORTING_NUMBER,
            Manga.CHAPTER_SORTING_SOURCE,
        )
        every { libraryPreferences.sortChapterByAscendingOrDescending() } returns InMemoryPreference(
            "default_chapter_sort_by_ascending_or_descending",
            Manga.CHAPTER_SORT_ASC,
            Manga.CHAPTER_SORT_DESC,
        )
        val model = loadedModel(
            chapters = listOf(chapter(1), chapter(101)),
            manga = title,
            chapterFlags = SetMangaChapterFlags(repository),
            hiddenScanlators = setOf(HIDDEN_SCANLATOR),
        )
        model.setChapterRange(oneToHundred)

        model.resetChapterSort()
        advanceUntilIdle()

        writes.map { it.chapterFlags } shouldBe listOf(
            (start and (Manga.CHAPTER_SORTING_MASK or Manga.CHAPTER_SORT_DIR_MASK).inv()) or
                Manga.CHAPTER_SORTING_NUMBER or Manga.CHAPTER_SORT_ASC,
        )
        model.success().chapterRange shouldBe oneToHundred
        model.success().excludedScanlators shouldBe setOf(HIDDEN_SCANLATOR)
        coVerify(exactly = 0) { setExcludedScanlators.await(any(), any()) }
    }

    @Test
    fun `set as default writes nothing about the range`() = runTest(vt.scheduler) {
        val model = loadedModel(listOf(chapter(1), chapter(101)))
        val loaded = model.success().manga

        model.setCurrentSettingsAsDefault(applyToExisting = true)
        advanceUntilIdle()
        coVerify(exactly = 1) { defaultFlags.awaitAll() }
        model.setChapterRange(oneToHundred)
        model.setCurrentSettingsAsDefault(applyToExisting = true)
        advanceUntilIdle()
        coVerify(exactly = 2) { defaultFlags.awaitAll() }

        verify(exactly = 2) { libraryPreferences.setChapterSettingsDefault(loaded) }
        verify(exactly = 2) { libraryPreferences.setChapterSettingsDefault(any()) }
        coVerify(exactly = 0) {
            chapterFlags.awaitSetAllFlags(any(), any(), any(), any(), any(), any(), any())
        }
        model.success().chapterRange shouldBe oneToHundred
    }

    @Test
    fun `each unread state saves its own flag`() = runTest(vt.scheduler) {
        val model = loadedModel(listOf(chapter(1)))

        model.setUnreadFilter(TriState.ENABLED_IS)
        model.setUnreadFilter(TriState.ENABLED_NOT)
        model.setUnreadFilter(TriState.DISABLED)
        advanceUntilIdle()

        coVerify(exactly = 1) { chapterFlags.awaitSetUnreadFilter(any(), Manga.CHAPTER_SHOW_UNREAD) }
        coVerify(exactly = 1) { chapterFlags.awaitSetUnreadFilter(any(), Manga.CHAPTER_SHOW_READ) }
        coVerify(exactly = 1) { chapterFlags.awaitSetUnreadFilter(any(), Manga.SHOW_ALL) }
    }

    @Test
    fun `unlinked continue ignores the range`() = runTest(vt.scheduler) {
        val model = loadedModel(listOf(chapter(1), chapter(2), chapter(3)))

        model.setChapterRange(EntryNumberRange(2, 3))

        model.continueReadingDecision() shouldBe
            MangaScreenModel.ContinueReadingDecision.Launch(
                StartAction.FirstStart(model.success().chapters.first().chapter),
            )
    }

    @Test
    fun `mark previous touches only items in the range`() = runTest(vt.scheduler) {
        val chapters = (1L..5L).map { chapter(it) }
        val model = loadedModel(chapters)
        model.setChapterRange(EntryNumberRange(2, 5))

        model.markPreviousChapterRead(chapters[3])
        advanceUntilIdle()

        coVerify(exactly = 1) { setReadStatus.await(true, chapters[1], chapters[2]) }
    }

    @Test
    fun `bulk download takes only items in the range`() = runTest(vt.scheduler) {
        val chapters = listOf(chapter(1), chapter(2), chapter(101))
        val model = loadedModel(chapters)
        model.setChapterRange(oneToHundred)

        model.runDownloadAction(DownloadAction.UNVIEWED_ITEMS)
        advanceUntilIdle()

        verify(exactly = 1) {
            downloadManager.downloadChapters(any(), chapters.take(2))
        }
    }

    @Test
    fun `contiguous selection stays in the range`() = runTest(vt.scheduler) {
        val model = loadedModel(
            chapters = listOf(chapter(1), chapter(500), chapter(2), chapter(3)),
            manga = manga.copy(chapterFlags = Manga.CHAPTER_SORTING_SOURCE),
        )
        model.setChapterRange(oneToHundred)
        val rows = model.success().processedChapters

        for (row in listOf(rows.first(), rows.last())) {
            model.toggleSelection(row, selected = true, userSelected = true, fromLongPress = true)
        }

        model.selectedIds() shouldContainExactlyInAnyOrder listOf(1L, 2L, 3L)
    }

    @Test
    fun `select all and invert use the full list`() = runTest(vt.scheduler) {
        val model = loadedModel(listOf(chapter(1), chapter(2), chapter(101)))
        model.setChapterRange(oneToHundred)

        model.toggleAllSelection(true)
        model.selectedIds() shouldContainExactlyInAnyOrder listOf(1L, 2L, 101L)

        model.toggleAllSelection(false)
        model.toggleSelection(model.success().processedChapters.first(), selected = true)
        model.invertSelection()
        model.selectedIds() shouldContainExactlyInAnyOrder listOf(2L, 101L)
    }

    @Test
    fun `reset keeps the hidden scanlators`() = runTest(vt.scheduler) {
        val model = loadedModel(listOf(chapter(1)), hiddenScanlators = setOf(HIDDEN_SCANLATOR))
        model.setChapterRange(oneToHundred)

        model.resetChapterFilters(keepDownloaded = false)
        advanceUntilIdle()

        model.success().chapterRange shouldBe null
        model.success().excludedScanlators shouldBe setOf(HIDDEN_SCANLATOR)
        coVerify(exactly = 0) { setExcludedScanlators.await(any(), any()) }
    }

    @Test
    fun `reset to defaults keeps the range`() = runTest(vt.scheduler) {
        val model = loadedModel(listOf(chapter(1)))
        model.setChapterRange(oneToHundred)

        model.resetToDefaultSettings()
        advanceUntilIdle()

        coVerify(exactly = 1) { defaultFlags.await(any()) }
        model.success().chapterRange shouldBe oneToHundred
    }

    @Test
    fun `linked continue without history ignores the range`() = runTest(vt.scheduler) {
        val chapters = listOf(chapter(1), chapter(2))
        val model = loadedModel(chapters, linkedChapters = listOf(linkedChapter(3)))

        model.setChapterRange(EntryNumberRange(2, 3))

        model.continueReadingDecision() shouldBe
            MangaScreenModel.ContinueReadingDecision.Launch(StartAction.FirstStart(chapters.first()))
    }

    @Test
    fun `linked continue with an unavailable source offers rows outside the range`() = runTest(vt.scheduler) {
        val lastRead = linkedChapter(3)
        coEvery { getMangaHistory.await(partner.id) } returns
            listOf(MangaHistory(id = 1L, chapterId = lastRead.id, readAt = Date(1L), readDuration = 1L))
        val model = loadedModel(
            chapters = listOf(chapter(1), chapter(2)),
            linkedChapters = listOf(lastRead),
            hiddenSources = setOf(partner.source.toString()),
        )

        model.setChapterRange(EntryNumberRange(2, 3))
        val decision = model.continueReadingDecision()

        decision.shouldBeInstanceOf<MangaScreenModel.ContinueReadingDecision.ChooseChapter>()
        decision.unavailableSourceName shouldBe "Partner"
        decision.versions.map { it.chapter.id } shouldBe listOf(1L, 2L)
    }

    @Test
    fun `linked select all stays in the range`() = runTest(vt.scheduler) {
        val inRange = linkedChapter(2)
        val model = loadedModel(
            chapters = listOf(chapter(1), chapter(101)),
            linkedChapters = listOf(inRange, linkedChapter(102)),
        )
        model.setChapterRange(oneToHundred)

        model.toggleAllSelection(true)

        val state = model.success()
        (state.chapters + state.linkedChapters).filter { it.selected }.map { it.id } shouldContainExactlyInAnyOrder
            listOf(1L, inRange.id)
    }

    @Test
    fun `a merged row is in or out as a whole`() = runTest(vt.scheduler) {
        val model = loadedModel(
            chapters = listOf(chapter(1), chapter(101)),
            linkedChapters = listOf(linkedChapter(1), linkedChapter(101)),
        )
        model.success().processedChapters.map { it.versions.size } shouldBe listOf(2, 2)

        model.setChapterRange(oneToHundred)

        val row = model.success().processedChapters.single()
        row.chapter.chapterNumber shouldBe 1.0
        row.versions.map { it.chapter.id } shouldBe listOf(1L, linkedChapter(1).id)
    }

    @Test
    fun `a flag write runs on the injected dispatcher`() = runTest(vt.scheduler) {
        val written = CompletableDeferred<Thread>()
        coEvery { chapterFlags.awaitSetUnreadFilter(any(), any()) } coAnswers {
            written.complete(Thread.currentThread())
            true
        }
        val model = loadedModel(listOf(chapter(1)))

        model.setUnreadFilter(TriState.ENABLED_IS)

        written.await() shouldBe Thread.currentThread()
    }

    @Test
    fun `invert is right when the list changes at the same moment`() = runTest(vt.scheduler) {
        val first = listOf(chapter(1), chapter(2), chapter(101))
        val model = loadedModel(first)
        model.toggleSelection(model.success().processedChapters.first(), selected = true)
        whenTheStateIsNextBuilt {
            updates.value = manga to (first + chapter(3))
            testScheduler.runCurrent()
        }

        model.invertSelection()

        model.selectedIds() shouldContainExactlyInAnyOrder listOf(2L, 3L, 101L)
    }

    @Test
    fun `linked invert stays in the range`() = runTest(vt.scheduler) {
        val model = loadedModel(
            chapters = listOf(chapter(1), chapter(101)),
            linkedChapters = listOf(linkedChapter(2), linkedChapter(102)),
        )
        model.setChapterRange(oneToHundred)
        model.toggleSelection(model.success().processedChapters.first(), selected = true)

        model.invertSelection()

        val state = model.success()
        (state.chapters + state.linkedChapters).filter { it.selected }.map { it.id } shouldContainExactlyInAnyOrder
            listOf(1002L)
    }

    @Test
    fun `linked invert drops a selection that the range hides`() = runTest(vt.scheduler) {
        val model = loadedModel(
            chapters = listOf(chapter(1), chapter(101)),
            linkedChapters = listOf(linkedChapter(2), linkedChapter(102)),
        )
        model.toggleAllSelection(true)
        model.setChapterRange(oneToHundred)

        model.invertSelection()

        val state = model.success()
        (state.chapters + state.linkedChapters).filter { it.selected }.map { it.id } shouldBe emptyList()
    }

    @Test
    fun `a long press range is right when the list changes at the same moment`() = runTest(vt.scheduler) {
        val first = listOf(chapter(1), chapter(2), chapter(3))
        val model = loadedModel(first)
        model.toggleSelection(
            model.success().processedChapters.first(),
            selected = true,
            userSelected = true,
            fromLongPress = true,
        )
        whenTheStateIsNextBuilt {
            updates.value = manga to (first + chapter(101))
            testScheduler.runCurrent()
        }

        model.toggleSelection(
            model.success().processedChapters[2],
            selected = true,
            userSelected = true,
            fromLongPress = true,
        )

        model.selectedIds() shouldContainExactlyInAnyOrder listOf(1L, 2L, 3L)
    }

    @Test
    fun `a refresh keeps the linked selection`() = runTest(vt.scheduler) {
        val first = listOf(chapter(1))
        val linked = linkedChapter(2)
        val model = loadedModel(chapters = first, linkedChapters = listOf(linked))
        model.toggleAllSelection(true)

        updates.value = manga to (first + chapter(3))
        advanceUntilIdle()

        val state = model.success()
        state.chapters.size shouldBe 2
        (state.chapters + state.linkedChapters).filter { it.selected }.map { it.id } shouldContainExactlyInAnyOrder
            listOf(1L, linked.id)
    }

    private fun whenTheStateIsNextBuilt(action: () -> Unit) {
        val preferences = testAppGraph.basePreferences
        var armed = true
        every { testAppGraph.basePreferences } answers {
            if (armed) {
                armed = false
                action()
            }
            preferences
        }
    }

    @Test
    fun `a display tap and a reset both stay`() = runTest(vt.scheduler) {
        val kept = Manga.CHAPTER_SORTING_NUMBER or Manga.CHAPTER_SORT_ASC
        val title = manga.copy(chapterFlags = kept or Manga.CHAPTER_SHOW_UNREAD)
        val store = StoredTitle(title)
        val model = loadedModel(listOf(chapter(1)), title, SetMangaChapterFlags(store.repository))

        model.setDisplayMode(Manga.CHAPTER_DISPLAY_NAME)
        model.resetChapterFilters(keepDownloaded = false)
        advanceUntilIdle()

        store.title.chapterFlags shouldBe (kept or Manga.CHAPTER_DISPLAY_NAME)
    }

    @Test
    fun `a filter tap after a reset stays alone`() = runTest(vt.scheduler) {
        val kept = Manga.CHAPTER_SORTING_NUMBER or Manga.CHAPTER_SORT_ASC
        val title = manga.copy(chapterFlags = kept or Manga.CHAPTER_SHOW_UNREAD)
        val store = StoredTitle(title)
        val model = loadedModel(listOf(chapter(1)), title, SetMangaChapterFlags(store.repository))

        model.resetChapterFilters(keepDownloaded = false)
        model.setBookmarkedFilter(TriState.ENABLED_IS)
        advanceUntilIdle()

        store.title.chapterFlags shouldBe (kept or Manga.CHAPTER_SHOW_BOOKMARKED)
    }

    @Test
    fun `invert selects only items outside the range`() = runTest(vt.scheduler) {
        val model = loadedModel(listOf(chapter(1), chapter(2), chapter(101)))
        model.setChapterRange(oneToHundred)
        model.success().processedChapters.forEach { row ->
            model.toggleSelection(row, selected = true)
        }

        model.invertSelection()

        model.selectedIds() shouldContainExactlyInAnyOrder listOf(101L)
        model.success().processedChapters.none { it.selected } shouldBe true
        model.success().isAnySelected shouldBe true
    }

    @Test
    fun `a long press after invert selects only that row`() = runTest(vt.scheduler) {
        val model = loadedModel(listOf(chapter(1), chapter(2), chapter(3), chapter(101)))
        model.setChapterRange(oneToHundred)
        model.success().processedChapters.forEach { row ->
            model.toggleSelection(row, selected = true)
        }
        model.invertSelection()

        model.toggleSelection(
            model.success().processedChapters[2],
            selected = true,
            userSelected = true,
            fromLongPress = true,
        )

        model.selectedIds() shouldContainExactlyInAnyOrder listOf(3L, 101L)
    }

    private fun MangaScreenModel.success() = state.value as MangaScreenModel.State.Success

    private fun MangaScreenModel.selectedIds() = success().chapters.filter { it.selected }.map { it.id }

    private fun TestScope.loadedModel(
        chapters: List<Chapter>,
        manga: Manga = Companion.manga,
        chapterFlags: SetMangaChapterFlags = this@MangaScreenModelRangeTest.chapterFlags,
        linkedChapters: List<Chapter>? = null,
        linkedManga: Manga = partner,
        hiddenScanlators: Set<String> = emptySet(),
        hiddenSources: Set<String> = emptySet(),
    ): MangaScreenModel {
        updates.value = manga to chapters
        val model = viewModelStore.create {
            createModel(
                manga,
                chapters,
                chapterFlags,
                linkedChapters,
                linkedManga,
                hiddenScanlators,
                sourcePreferences(hiddenSources),
            )
        }
        advanceUntilIdle()
        return model
    }

    private fun createModel(
        manga: Manga,
        chapters: List<Chapter>,
        chapterFlags: SetMangaChapterFlags,
        linkedChapters: List<Chapter>?,
        linkedManga: Manga,
        hiddenScanlators: Set<String>,
        sourcePreferences: SourcePreferences,
    ): MangaScreenModel {
        val link = linkedChapters?.let { MangaSourceLink(manga.id, linkedManga.id) }
        val linkRepository = mockk<MangaSourceLinkRepository>(relaxed = true) {
            coEvery { getForManga(manga.id) } returns link
            every { getForMangaAsFlow(manga.id) } returns flowOf(link)
        }
        val getMangaAndChapters = mockk<GetMangaWithChapters> {
            coEvery { subscribe(manga.id, any()) } returns updates
            coEvery { awaitManga(manga.id) } returns manga
            coEvery { awaitChapters(manga.id, any()) } returns chapters
            coEvery { subscribe(linkedManga.id, any()) } returns flowOf(linkedManga to linkedChapters.orEmpty())
            coEvery { awaitManga(linkedManga.id) } returns linkedManga
            coEvery { awaitChapters(linkedManga.id, any()) } returns linkedChapters.orEmpty()
        }
        return MangaScreenModel(
            context = mockk(relaxed = true),
            lifecycle = lifecycleOwner.lifecycle,
            mangaId = manga.id,
            isFromSource = false,
            trackChapter = testAppGraph.trackChapter,
            downloadCache = mockk(relaxed = true) { every { changes } returns MutableStateFlow(Unit) },
            getDuplicateLibraryManga = mockk(relaxed = true),
            getAvailableScanlators = mockk {
                coEvery { await(any()) } returns setOf(HIDDEN_SCANLATOR)
                every { subscribe(any()) } returns flowOf(setOf(HIDDEN_SCANLATOR))
            },
            getExcludedScanlators = mockk {
                coEvery { await(any()) } returns hiddenScanlators
                every { subscribe(any()) } returns flowOf(hiddenScanlators)
            },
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
            sourcePreferences = sourcePreferences,
            getMangaHistory = getMangaHistory,
        )
    }

    private fun sourcePreferences(hiddenSources: Set<String> = emptySet()) = SourcePreferences(
        InMemoryPreferenceStore(
            sequenceOf(
                InMemoryPreference("hidden_catalogues", hiddenSources, emptySet<String>()),
                InMemoryPreference("source_languages", setOf("en"), emptySet<String>()),
            ),
        ),
    )

    private fun source(sourceId: Long, sourceName: String) = mockk<MangaSource>(relaxed = true) {
        every { id } returns sourceId
        every { lang } returns "en"
        every { name } returns sourceName
    }

    private var nextSourceOrder = 0L

    private fun chapter(id: Long, number: Double = id.toDouble(), mangaId: Long = manga.id) = Chapter.create().copy(
        id = id,
        mangaId = mangaId,
        name = "Chapter $id",
        chapterNumber = number,
        sourceOrder = nextSourceOrder++,
    )

    private fun linkedChapter(number: Int) =
        chapter(id = 1_000L + number, number = number.toDouble(), mangaId = partner.id)

    /** Suspends between the read and the write, as a database does. */
    private class StoredTitle(var title: Manga) {
        val repository = mockk<MangaRepository>(relaxed = true) {
            coEvery { getMangaById(any()) } answers { title }
            coEvery { updateManga(any()) } coAnswers {
                yield()
                title = title.copy(chapterFlags = firstArg<MangaUpdate>().chapterFlags!!)
                true
            }
        }
    }

    private companion object {
        const val HIDDEN_SCANLATOR = "Hidden group"

        val manga = Manga.create().copy(
            id = 1L,
            source = 1L,
            initialized = true,
            favorite = true,
            chapterFlags = Manga.CHAPTER_SORTING_NUMBER or Manga.CHAPTER_SORT_ASC,
        )
        val partner = manga.copy(id = 2L, source = 2L, title = "Partner")
    }
}
