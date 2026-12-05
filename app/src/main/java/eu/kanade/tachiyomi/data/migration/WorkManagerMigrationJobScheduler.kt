package eu.kanade.tachiyomi.data.migration

import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequest
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.OutOfQuotaPolicy
import androidx.work.WorkInfo
import androidx.work.WorkManager
import androidx.work.await
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.mapNotNull
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.util.UUID

class WorkManagerMigrationJobScheduler(
    private val workManager: WorkManager,
    private val nextSequence: () -> Long,
) : MigrationJobScheduler {

    private val enqueueLock = Mutex()

    override suspend fun enqueue(request: MigrationJobRequest): EnqueueResult = enqueueLock.withLock {
        val states = listOf(request.oldId, request.newId)
            .flatMap { workManager.getWorkInfosByTagFlow(migrationEntryTag(request.media, it)).first() }
            .map { it.state }
        if (isEntryBusy(states)) return@withLock EnqueueResult.Refused

        val work = buildWorkRequest(request, nextSequence())
        workManager.enqueueUniqueWork(UNIQUE_NAME, POLICY, work).await()
        EnqueueResult.Enqueued(work.id)
    }

    override suspend fun findActive(media: MigrationMedia, oldId: Long, newId: Long): ActiveMigrationJob? {
        return workManager.getWorkInfosByTagFlow(migrationPairTag(media, oldId, newId)).first()
            .firstOrNull { !it.state.isFinished }
            ?.let { ActiveMigrationJob(it.id, migrationJobMode(it.tags)) }
    }

    override fun observe(jobId: UUID, newId: Long): Flow<MigrationJobState> {
        return workManager.getWorkInfosByTagFlow(UNIQUE_NAME).map { infos ->
            val info = infos.firstOrNull { it.id == jobId } ?: return@map null
            val mine = migrationJobSequence(info.tags) ?: Long.MAX_VALUE
            val position = infos.count { other ->
                !other.state.isFinished && (migrationJobSequence(other.tags) ?: Long.MAX_VALUE) < mine
            }
            migrationJobState(info.state, info.outputData, newId, position)
        }.mapNotNull { it }
    }

    companion object {
        const val UNIQUE_NAME = "migration"
        val POLICY = ExistingWorkPolicy.APPEND_OR_REPLACE

        fun buildWorkRequest(request: MigrationJobRequest, sequence: Long): OneTimeWorkRequest {
            return OneTimeWorkRequestBuilder<MigrationJob>()
                .setInputData(MigrationJobData.toData(request))
                .apply {
                    migrationJobTags(
                        request.media,
                        request.oldId,
                        request.newId,
                        sequence,
                        request.replace,
                    ).forEach(::addTag)
                }
                .setExpedited(OutOfQuotaPolicy.RUN_AS_NON_EXPEDITED_WORK_REQUEST)
                .build()
        }
    }
}
