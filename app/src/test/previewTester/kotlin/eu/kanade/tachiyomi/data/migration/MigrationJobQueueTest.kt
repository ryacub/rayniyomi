package eu.kanade.tachiyomi.data.migration

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.work.Configuration
import androidx.work.ListenableWorker
import androidx.work.WorkManager
import androidx.work.WorkerFactory
import androidx.work.WorkerParameters
import androidx.work.testing.SynchronousExecutor
import androidx.work.testing.WorkManagerTestInitHelper
import io.mockk.coEvery
import io.mockk.mockk
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(application = android.app.Application::class, sdk = [28])
class MigrationJobQueueTest {

    private val migrated = mutableListOf<Pair<Long, Long>>()

    @Test
    fun aFailedJobDoesNotStopTheJobQueuedBehindIt() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val mangaMigrator = mockk<MangaMigrator> {
            coEvery { migrate(any()) } answers {
                val request = firstArg<MangaMigrationRequest>()
                migrated += request.oldId to request.newId
                if (request.oldId == 1L) MigrationResult.Failure("boom") else MigrationResult.Success
            }
        }
        val runner = MigrationJobRunner(mangaMigrator, mockk(), mockk<MigrationNotifier>(relaxed = true))
        val factory = object : WorkerFactory() {
            override fun createWorker(
                appContext: Context,
                workerClassName: String,
                workerParameters: WorkerParameters,
            ): ListenableWorker? {
                return if (workerClassName == MigrationJob::class.java.name) {
                    MigrationJob(appContext, workerParameters, runner)
                } else {
                    null
                }
            }
        }
        WorkManagerTestInitHelper.initializeTestWorkManager(
            context,
            Configuration.Builder().setExecutor(SynchronousExecutor()).setWorkerFactory(factory).build(),
        )
        var sequence = 0L
        val scheduler = WorkManagerMigrationJobScheduler(WorkManager.getInstance(context)) { sequence++ }

        val first = scheduler.enqueue(request(oldId = 1L, newId = 2L)) as EnqueueResult.Enqueued
        val second = scheduler.enqueue(request(oldId = 3L, newId = 4L)) as EnqueueResult.Enqueued

        val firstState = withTimeout(10_000) {
            scheduler.observe(first.jobId, newId = 2L).first { it is MigrationJobState.Failed }
        }
        val secondState = withTimeout(10_000) {
            scheduler.observe(second.jobId, newId = 4L).first { it is MigrationJobState.Succeeded }
        }

        assertEquals(listOf(1L to 2L, 3L to 4L), migrated)
        assertEquals(MigrationJobState.Failed("boom"), firstState)
        assertEquals(MigrationJobState.Succeeded(4L), secondState)
    }

    @Test
    fun theRequestOfAJobCarriesTheChainSettings() {
        val work = WorkManagerMigrationJobScheduler.buildWorkRequest(request(oldId = 1L, newId = 2L), sequence = 5L)

        assertTrue(work.tags.containsAll(setOf("migration", "migration-manga-1", "migration-manga-2")))
        assertTrue(work.workSpec.expedited)
    }

    @Test
    fun findActiveGivesTheModeOfARunningJob() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val gate = CompletableDeferred<Unit>()
        val mangaMigrator = mockk<MangaMigrator> {
            coEvery { migrate(any()) } coAnswers {
                gate.await()
                MigrationResult.Success
            }
        }
        val runner = MigrationJobRunner(mangaMigrator, mockk(), mockk<MigrationNotifier>(relaxed = true))
        val factory = object : WorkerFactory() {
            override fun createWorker(
                appContext: Context,
                workerClassName: String,
                workerParameters: WorkerParameters,
            ): ListenableWorker? {
                return if (workerClassName == MigrationJob::class.java.name) {
                    MigrationJob(appContext, workerParameters, runner)
                } else {
                    null
                }
            }
        }
        WorkManagerTestInitHelper.initializeTestWorkManager(
            context,
            Configuration.Builder().setExecutor(SynchronousExecutor()).setWorkerFactory(factory).build(),
        )
        var sequence = 0L
        val scheduler = WorkManagerMigrationJobScheduler(WorkManager.getInstance(context)) { sequence++ }

        val enqueued = scheduler.enqueue(
            request(oldId = 1L, newId = 2L).copy(replace = false),
        ) as EnqueueResult.Enqueued
        val active = scheduler.findActive(MigrationMedia.Manga, 1L, 2L)
        gate.complete(Unit)

        assertEquals(ActiveMigrationJob(enqueued.jobId, replace = false), active)
    }

    @Test
    fun theSamePairEnqueuedTwiceIsRefused() = runBlocking {
        val gate = CompletableDeferred<Unit>()
        val scheduler = newScheduler(gate)

        val first = scheduler.enqueue(request(oldId = 1L, newId = 2L))
        val second = scheduler.enqueue(request(oldId = 1L, newId = 2L))
        gate.complete(Unit)

        assertTrue(first is EnqueueResult.Enqueued)
        assertEquals(EnqueueResult.Refused, second)
    }

    @Test
    fun aDifferentPairThatSharesTheNewEntryIsRefused() = runBlocking {
        val gate = CompletableDeferred<Unit>()
        val scheduler = newScheduler(gate)

        val first = scheduler.enqueue(request(oldId = 1L, newId = 2L))
        val second = scheduler.enqueue(request(oldId = 3L, newId = 2L))
        gate.complete(Unit)

        assertTrue(first is EnqueueResult.Enqueued)
        assertEquals(EnqueueResult.Refused, second)
    }

    @Test
    fun aFinishedJobForThePairDoesNotRefuseTheNextEnqueue() = runBlocking {
        val scheduler = newScheduler(gate = null)

        val first = scheduler.enqueue(request(oldId = 1L, newId = 2L)) as EnqueueResult.Enqueued
        withTimeout(10_000) {
            scheduler.observe(first.jobId, newId = 2L).first { it is MigrationJobState.Succeeded }
        }
        val second = scheduler.enqueue(request(oldId = 1L, newId = 2L))

        assertTrue(second is EnqueueResult.Enqueued)
    }

    @Test
    fun jobsOfDifferentPairsJoinOneUniqueChain() = runBlocking {
        val gate = CompletableDeferred<Unit>()
        val scheduler = newScheduler(gate)

        val first = scheduler.enqueue(request(oldId = 1L, newId = 2L)) as EnqueueResult.Enqueued
        val second = scheduler.enqueue(request(oldId = 3L, newId = 4L)) as EnqueueResult.Enqueued
        val chain = WorkManager.getInstance(ApplicationProvider.getApplicationContext<Context>())
            .getWorkInfosForUniqueWork(WorkManagerMigrationJobScheduler.UNIQUE_NAME)
            .get()
            .map { it.id }
        gate.complete(Unit)

        assertTrue(chain.containsAll(listOf(first.jobId, second.jobId)))
    }

    private fun newScheduler(gate: CompletableDeferred<Unit>?): WorkManagerMigrationJobScheduler {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val mangaMigrator = mockk<MangaMigrator> {
            coEvery { migrate(any()) } coAnswers {
                gate?.await()
                MigrationResult.Success
            }
        }
        val runner = MigrationJobRunner(mangaMigrator, mockk(), mockk<MigrationNotifier>(relaxed = true))
        val factory = object : WorkerFactory() {
            override fun createWorker(
                appContext: Context,
                workerClassName: String,
                workerParameters: WorkerParameters,
            ): ListenableWorker? {
                return if (workerClassName == MigrationJob::class.java.name) {
                    MigrationJob(appContext, workerParameters, runner)
                } else {
                    null
                }
            }
        }
        WorkManagerTestInitHelper.initializeTestWorkManager(
            context,
            Configuration.Builder().setExecutor(SynchronousExecutor()).setWorkerFactory(factory).build(),
        )
        var sequence = 0L
        return WorkManagerMigrationJobScheduler(WorkManager.getInstance(context)) { sequence++ }
    }

    private fun request(oldId: Long, newId: Long) = MigrationJobRequest(
        media = MigrationMedia.Manga,
        oldId = oldId,
        newId = newId,
        title = "T",
        replace = true,
        flags = 0,
        oldItemFlags = 0L,
        oldViewerFlags = 0L,
        newDateAdded = 1L,
        linkOtherId = null,
    )
}
