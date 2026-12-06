package eu.kanade.tachiyomi.data.migration

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import java.util.UUID

class FakeMigrationJobScheduler : MigrationJobScheduler {
    val requests = mutableListOf<MigrationJobRequest>()
    var enqueueResult: EnqueueResult = EnqueueResult.Enqueued(UUID.randomUUID())
    var active: ActiveMigrationJob? = null
    var enqueueError: Exception? = null
    var enqueueGate: CompletableDeferred<Unit>? = null
    val states = MutableSharedFlow<MigrationJobState>(replay = 1, extraBufferCapacity = 8)

    override suspend fun enqueue(request: MigrationJobRequest): EnqueueResult {
        requests += request
        enqueueGate?.await()
        enqueueError?.let { throw it }
        return enqueueResult
    }

    override suspend fun findActive(media: MigrationMedia, oldId: Long, newId: Long): ActiveMigrationJob? = active

    override fun observe(jobId: UUID, newId: Long): Flow<MigrationJobState> = states
}
