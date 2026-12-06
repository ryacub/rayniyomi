package eu.kanade.tachiyomi.ui.browse.manga.migration.search

import eu.kanade.tachiyomi.data.migration.ActiveMigrationJob
import eu.kanade.tachiyomi.data.migration.EnqueueResult
import eu.kanade.tachiyomi.data.migration.FakeMigrationJobScheduler
import eu.kanade.tachiyomi.data.migration.MigrationJobRequest
import eu.kanade.tachiyomi.data.migration.MigrationJobState
import eu.kanade.tachiyomi.data.migration.MigrationMedia
import eu.kanade.tachiyomi.data.migration.MigrationNotifier
import eu.kanade.tachiyomi.test.VirtualTime
import eu.kanade.tachiyomi.ui.browse.common.migration.MigrationDialogEvent
import io.kotest.matchers.shouldBe
import io.mockk.coEvery
import io.mockk.mockk
import io.mockk.verify
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import tachiyomi.core.common.preference.PreferenceStore
import tachiyomi.domain.entries.manga.model.Manga
import tachiyomi.domain.entries.manga.model.MangaSourceLink
import tachiyomi.domain.entries.manga.repository.MangaSourceLinkRepository
import java.util.UUID

@OptIn(ExperimentalCoroutinesApi::class)
class MigrateMangaDialogJobTest {

    private val vt = VirtualTime()
    private val oldManga = Manga.create().copy(
        id = 1L,
        source = 10L,
        title = "Old",
        dateAdded = 7_000L,
        chapterFlags = 3L,
        viewerFlags = 5L,
    )
    private val newManga = Manga.create().copy(id = 2L, source = 20L, title = "New")
    private val otherOld = Manga.create().copy(id = 3L, source = 10L, title = "Other old")
    private val otherNew = Manga.create().copy(id = 4L, source = 20L, title = "Other new")

    private val scheduler = FakeMigrationJobScheduler()
    private val notifier = mockk<MigrationNotifier>(relaxed = true)
    private val links = mockk<MangaSourceLinkRepository> {
        coEvery { getForManga(any()) } returns null
    }

    @BeforeEach
    fun setUp() {
        vt.setUpMain()
    }

    @AfterEach
    fun tearDown() {
        vt.tearDownMain()
    }

    private fun model() = MigrateMangaDialogScreenModel(
        scheduler = scheduler,
        notifier = notifier,
        sourceLinkRepository = links,
        preferenceStore = mockk<PreferenceStore>(relaxed = true),
    )

    @Test
    fun `a Migrate enqueues one request with the old values and the link of the old entry`() = runTest {
        coEvery { links.getForManga(1L) } returns MangaSourceLink(1L, 9L)
        val model = model()
        model.open(oldManga, newManga)

        model.migrateManga(oldManga, newManga, replace = true, flags = 3, savedFlags = 3)

        scheduler.requests shouldBe listOf(
            MigrationJobRequest(
                media = MigrationMedia.Manga,
                oldId = 1L,
                newId = 2L,
                title = "Old",
                replace = true,
                flags = 3,
                oldItemFlags = 3L,
                oldViewerFlags = 5L,
                newDateAdded = 7_000L,
                linkOtherId = 9L,
            ),
        )
    }

    @Test
    fun `the link partner is the other endpoint when the old entry is second`() = runTest {
        coEvery { links.getForManga(1L) } returns MangaSourceLink(9L, 1L)
        val model = model()
        model.open(oldManga, newManga)

        model.migrateManga(oldManga, newManga, replace = true, flags = 3, savedFlags = 3)

        scheduler.requests.map { it.linkOtherId } shouldBe listOf(9L)
    }

    @Test
    fun `a Copy enqueues no link move and a new date added`() = runTest {
        coEvery { links.getForManga(1L) } returns MangaSourceLink(1L, 9L)
        val model = model()
        model.open(oldManga, newManga)

        model.migrateManga(oldManga, newManga, replace = false, flags = 3, savedFlags = 3)

        scheduler.requests.map { it.linkOtherId } shouldBe listOf(null)
        scheduler.requests.map { it.newDateAdded > 7_000L } shouldBe listOf(true)
    }

    @Test
    fun `Waiting and Running are busy`() = runTest {
        val model = model()
        model.open(oldManga, newManga)
        model.migrateManga(oldManga, newManga, replace = true, flags = 3, savedFlags = 3)

        scheduler.states.tryEmit(MigrationJobState.Waiting(2))
        model.state.value.isMigrating shouldBe true
        scheduler.states.tryEmit(MigrationJobState.Running)
        model.state.value.isMigrating shouldBe true
    }

    @Test
    fun `a failed job sets failed and is no longer busy`() = runTest {
        val model = model()
        model.open(oldManga, newManga)
        model.migrateManga(oldManga, newManga, replace = true, flags = 3, savedFlags = 3)

        scheduler.states.tryEmit(MigrationJobState.Failed("boom"))

        model.state.value.failed shouldBe true
        model.state.value.isMigrating shouldBe false
    }

    @Test
    fun `a succeeded job emits one success event, clears the notification and resets to idle`() = runTest {
        val model = model()
        val events = mutableListOf<MigrationDialogEvent>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { model.events.collect { events += it } }
        model.open(oldManga, newManga)
        model.migrateManga(oldManga, newManga, replace = true, flags = 3, savedFlags = 3)

        scheduler.states.tryEmit(MigrationJobState.Succeeded(2L))

        events shouldBe listOf(MigrationDialogEvent.Succeeded)
        model.state.value.job shouldBe null
        model.state.value.isMigrating shouldBe false
        verify(exactly = 1) { notifier.cancelResult(MigrationMedia.Manga, 2L) }
    }

    @Test
    fun `a busy entry gives refused and no job`() = runTest {
        scheduler.enqueueResult = EnqueueResult.Refused
        val model = model()
        model.open(oldManga, newManga)

        model.migrateManga(oldManga, newManga, replace = true, flags = 3, savedFlags = 3)

        scheduler.requests.size shouldBe 1
        model.state.value.refused shouldBe true
        model.state.value.job shouldBe null
    }

    @Test
    fun `opening a dialog for another pair resets failed and refused and shows no other job`() = runTest {
        val model = model()
        model.open(oldManga, newManga)
        model.migrateManga(oldManga, newManga, replace = true, flags = 3, savedFlags = 3)
        scheduler.states.tryEmit(MigrationJobState.Failed("boom"))
        model.state.value.failed shouldBe true

        model.open(otherOld, otherNew)

        model.state.value.failed shouldBe false
        model.state.value.refused shouldBe false
        model.state.value.job shouldBe null
    }

    @Test
    fun `opening a dialog shows the job that already runs for the pair`() = runTest {
        scheduler.active = ActiveMigrationJob(UUID.randomUUID(), replace = null)
        scheduler.states.tryEmit(MigrationJobState.Running)
        val model = model()

        model.open(oldManga, newManga)

        model.state.value.job shouldBe MigrationJobState.Running
        model.state.value.isMigrating shouldBe true
    }

    @Test
    fun `closing the dialog stops watching the job`() = runTest {
        val model = model()
        model.open(oldManga, newManga)
        model.migrateManga(oldManga, newManga, replace = true, flags = 3, savedFlags = 3)

        scheduler.states.tryEmit(MigrationJobState.Running)
        model.state.value.isMigrating shouldBe true

        model.close()
        scheduler.states.tryEmit(MigrationJobState.Failed("boom"))

        model.state.value.failed shouldBe false
    }

    @Test
    fun `the linked source row shows only when the old manga has a link`() = runTest {
        coEvery { links.getForManga(1L) } returns MangaSourceLink(1L, 9L)
        val model = model()

        model.open(oldManga, newManga)
        model.state.value.hasLink shouldBe true

        model.open(otherOld, otherNew)
        model.state.value.hasLink shouldBe false
    }

    @Test
    fun `a caller that is cancelled during the enqueue does not stop the job from starting`() = runTest {
        val gate = CompletableDeferred<Unit>()
        scheduler.enqueueGate = gate
        val model = model()
        model.open(oldManga, newManga)
        val caller = launch { model.migrateManga(oldManga, newManga, replace = true, flags = 3, savedFlags = 3) }
        runCurrent()

        caller.cancel()
        gate.complete(Unit)
        runCurrent()
        scheduler.states.tryEmit(MigrationJobState.Failed("boom"))

        model.state.value.failed shouldBe true
    }

    @Test
    fun `closing the dialog during the enqueue still enqueues and then does not watch`() = runTest {
        val gate = CompletableDeferred<Unit>()
        scheduler.enqueueGate = gate
        val model = model()
        model.open(oldManga, newManga)
        launch { model.migrateManga(oldManga, newManga, replace = true, flags = 3, savedFlags = 3) }
        runCurrent()

        model.close()
        gate.complete(Unit)
        runCurrent()
        scheduler.states.tryEmit(MigrationJobState.Failed("boom"))

        scheduler.requests.size shouldBe 1
        model.state.value.failed shouldBe false
    }

    @Test
    fun `a re-attached Copy job shows that it copies`() = runTest {
        scheduler.active = ActiveMigrationJob(UUID.randomUUID(), replace = false)
        scheduler.states.tryEmit(MigrationJobState.Running)
        val model = model()

        model.open(oldManga, newManga)

        model.state.value.runningReplace shouldBe false
    }

    @Test
    fun `a re-attached Migrate job shows that it migrates`() = runTest {
        scheduler.active = ActiveMigrationJob(UUID.randomUUID(), replace = true)
        scheduler.states.tryEmit(MigrationJobState.Running)
        val model = model()

        model.open(oldManga, newManga)

        model.state.value.runningReplace shouldBe true
    }

    @Test
    fun `a tapped Copy and a tapped Migrate set the running mode`() = runTest {
        val model = model()
        model.open(oldManga, newManga)

        model.migrateManga(oldManga, newManga, replace = false, flags = 3, savedFlags = 3)
        model.state.value.runningReplace shouldBe false

        model.open(oldManga, newManga)
        model.migrateManga(oldManga, newManga, replace = true, flags = 3, savedFlags = 3)
        model.state.value.runningReplace shouldBe true
    }

    @Test
    fun `an enqueue that returns after another pair opened does not watch or succeed on it`() = runTest {
        val gate = CompletableDeferred<Unit>()
        scheduler.enqueueGate = gate
        val model = model()
        val events = mutableListOf<MigrationDialogEvent>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { model.events.collect { events += it } }
        model.open(oldManga, newManga)
        launch { model.migrateManga(oldManga, newManga, replace = true, flags = 3, savedFlags = 3) }
        runCurrent()

        model.close()
        model.open(otherOld, otherNew)
        scheduler.states.tryEmit(MigrationJobState.Succeeded(2L))
        gate.complete(Unit)
        runCurrent()

        scheduler.requests.size shouldBe 1
        model.state.value.job shouldBe null
        events shouldBe emptyList()
    }

    @Test
    fun `a failed job clears the result notification`() = runTest {
        val model = model()
        model.open(oldManga, newManga)
        model.migrateManga(oldManga, newManga, replace = true, flags = 3, savedFlags = 3)

        scheduler.states.tryEmit(MigrationJobState.Failed("boom"))

        verify(exactly = 1) { notifier.cancelResult(MigrationMedia.Manga, 2L) }
    }

    @Test
    fun `a refused enqueue that returns after another pair opened leaves that dialog untouched`() = runTest {
        val gate = CompletableDeferred<Unit>()
        scheduler.enqueueGate = gate
        scheduler.enqueueResult = EnqueueResult.Refused
        val model = model()
        model.open(oldManga, newManga)
        launch { model.migrateManga(oldManga, newManga, replace = true, flags = 3, savedFlags = 3) }
        runCurrent()

        model.close()
        model.open(otherOld, otherNew)
        gate.complete(Unit)
        runCurrent()

        model.state.value.refused shouldBe false
        model.state.value.job shouldBe null
    }

    @Test
    fun `a failing enqueue that returns after another pair opened leaves that dialog untouched`() = runTest {
        val gate = CompletableDeferred<Unit>()
        scheduler.enqueueGate = gate
        scheduler.enqueueError = IllegalStateException("boom")
        val model = model()
        model.open(oldManga, newManga)
        launch { model.migrateManga(oldManga, newManga, replace = true, flags = 3, savedFlags = 3) }
        runCurrent()

        model.close()
        model.open(otherOld, otherNew)
        gate.complete(Unit)
        runCurrent()

        model.state.value.failed shouldBe false
        model.state.value.job shouldBe null
    }

    private fun failedModel() = model().apply {
        open(oldManga, newManga)
        migrateManga(oldManga, newManga, replace = true, flags = 3, savedFlags = 3)
        scheduler.states.tryEmit(MigrationJobState.Failed("boom"))
    }

    @Test
    fun `a failure stays when the dialog is recreated for the same pair`() = runTest {
        val model = failedModel()

        model.close(keepFailure = true)
        model.open(oldManga, newManga)

        model.state.value.failed shouldBe true
    }

    @Test
    fun `a failure clears when the dialog is closed and opened again for the same pair`() = runTest {
        val model = failedModel()

        model.close()
        model.open(oldManga, newManga)

        model.state.value.failed shouldBe false
    }

    @Test
    fun `a kept failure clears when another pair opens before the same pair opens again`() = runTest {
        val model = failedModel()

        model.close(keepFailure = true)
        model.open(otherOld, otherNew)
        model.close(keepFailure = true)
        model.open(oldManga, newManga)

        model.state.value.failed shouldBe false
    }
}
