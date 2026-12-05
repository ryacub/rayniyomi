package eu.kanade.tachiyomi.data.migration

import io.kotest.matchers.shouldBe
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import io.mockk.slot
import io.mockk.verify
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Test

class MigrationJobRunnerTest {

    private val mangaMigrator = mockk<MangaMigrator>()
    private val animeMigrator = mockk<AnimeMigrator>()
    private val notifier = mockk<MigrationNotifier>(relaxed = true)
    private val runner = MigrationJobRunner(mangaMigrator, animeMigrator, notifier)

    private val request = MigrationJobRequest(
        media = MigrationMedia.Manga,
        oldId = 1L,
        newId = 2L,
        title = "New",
        replace = true,
        flags = 3,
        oldDateAdded = 7_000L,
        oldItemFlags = 3L,
        oldViewerFlags = 5L,
        newDateAdded = 7_000L,
        linkOtherId = 9L,
    )

    @Test
    fun `a manga job hands its request values to the manga migrator`() = runTest {
        val seen = slot<MangaMigrationRequest>()
        coEvery { mangaMigrator.migrate(capture(seen)) } returns MigrationResult.Success

        val output = runner.run(MigrationJobData.toData(request))

        seen.captured shouldBe MangaMigrationRequest(
            oldId = 1L,
            newId = 2L,
            replace = true,
            flags = 3,
            oldDateAdded = 7_000L,
            oldChapterFlags = 3L,
            oldViewerFlags = 5L,
            newDateAdded = 7_000L,
            link = LinkMove(9L),
        )
        output shouldBe MigrationJobData.outputOf(MigrationResult.Success)
        verify(exactly = 1) { notifier.showResult(request, MigrationResult.Success) }
    }

    @Test
    fun `an anime job goes to the anime migrator`() = runTest {
        coEvery { animeMigrator.migrate(any()) } returns MigrationResult.Success

        runner.run(MigrationJobData.toData(request.copy(media = MigrationMedia.Anime, linkOtherId = null)))

        coVerify(exactly = 1) { animeMigrator.migrate(match { it.oldId == 1L && it.newId == 2L }) }
        coVerify(exactly = 0) { mangaMigrator.migrate(any()) }
    }

    @Test
    fun `an exception becomes a failed outcome and a result notification`() = runTest {
        coEvery { mangaMigrator.migrate(any()) } throws IllegalStateException("boom")

        val output = runner.run(MigrationJobData.toData(request))

        output shouldBe MigrationJobData.outputOf(MigrationResult.Failure("boom"))
        verify(exactly = 1) { notifier.showResult(request, MigrationResult.Failure("boom")) }
    }

    @Test
    fun `cancellation is not turned into a failure`() = runTest {
        coEvery { mangaMigrator.migrate(any()) } throws CancellationException("stopped")

        val error = runCatching { runner.run(MigrationJobData.toData(request)) }.exceptionOrNull()

        (error is CancellationException) shouldBe true
        verify(exactly = 0) { notifier.showResult(any(), any()) }
    }
}
