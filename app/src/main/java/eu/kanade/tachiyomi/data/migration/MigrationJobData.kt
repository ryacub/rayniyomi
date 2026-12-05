package eu.kanade.tachiyomi.data.migration

import androidx.work.Data
import androidx.work.WorkInfo
import androidx.work.workDataOf
import kotlinx.coroutines.flow.Flow
import java.util.UUID

enum class MigrationMedia { Anime, Manga }

data class MigrationJobRequest(
    val media: MigrationMedia,
    val oldId: Long,
    val newId: Long,
    val title: String,
    val replace: Boolean,
    val flags: Int,
    val oldDateAdded: Long,
    val oldItemFlags: Long,
    val oldViewerFlags: Long,
    val newDateAdded: Long,
    val linkOtherId: Long?,
)

sealed interface MigrationJobState {
    data class Waiting(val position: Int) : MigrationJobState

    data object Running : MigrationJobState

    data class Succeeded(val newId: Long) : MigrationJobState

    data class Failed(val message: String) : MigrationJobState
}

sealed interface EnqueueResult {
    data class Enqueued(val jobId: UUID) : EnqueueResult

    data object Refused : EnqueueResult
}

object MigrationJobData {

    private const val MEDIA = "media"
    private const val OLD_ID = "old_id"
    private const val NEW_ID = "new_id"
    private const val TITLE = "title"
    private const val REPLACE = "replace"
    private const val FLAGS = "flags"
    private const val OLD_DATE_ADDED = "old_date_added"
    private const val OLD_ITEM_FLAGS = "old_item_flags"
    private const val OLD_VIEWER_FLAGS = "old_viewer_flags"
    private const val NEW_DATE_ADDED = "new_date_added"
    private const val LINK_OTHER_ID = "link_other_id"

    private const val OUT_OUTCOME = "out_outcome"
    private const val OUT_MESSAGE = "out_message"

    private const val OUTCOME_SUCCESS = "SUCCESS"
    private const val OUTCOME_FAILED = "FAILED"
    private const val NO_LINK = -1L

    const val DEFAULT_FAILURE_MESSAGE = "The migration did not finish"

    val inputKeys: Set<String> = setOf(
        MEDIA,
        OLD_ID,
        NEW_ID,
        TITLE,
        REPLACE,
        FLAGS,
        OLD_DATE_ADDED,
        OLD_ITEM_FLAGS,
        OLD_VIEWER_FLAGS,
        NEW_DATE_ADDED,
        LINK_OTHER_ID,
    )

    val outputKeys: Set<String> = setOf(OUT_OUTCOME, OUT_MESSAGE)

    fun toData(request: MigrationJobRequest): Data = workDataOf(
        MEDIA to request.media.name,
        OLD_ID to request.oldId,
        NEW_ID to request.newId,
        TITLE to request.title,
        REPLACE to request.replace,
        FLAGS to request.flags,
        OLD_DATE_ADDED to request.oldDateAdded,
        OLD_ITEM_FLAGS to request.oldItemFlags,
        OLD_VIEWER_FLAGS to request.oldViewerFlags,
        NEW_DATE_ADDED to request.newDateAdded,
        LINK_OTHER_ID to (request.linkOtherId ?: NO_LINK),
    )

    fun fromData(data: Data): MigrationJobRequest = MigrationJobRequest(
        media = MigrationMedia.valueOf(requireNotNull(data.getString(MEDIA))),
        oldId = data.getLong(OLD_ID, 0L),
        newId = data.getLong(NEW_ID, 0L),
        title = data.getString(TITLE).orEmpty(),
        replace = data.getBoolean(REPLACE, false),
        flags = data.getInt(FLAGS, 0),
        oldDateAdded = data.getLong(OLD_DATE_ADDED, 0L),
        oldItemFlags = data.getLong(OLD_ITEM_FLAGS, 0L),
        oldViewerFlags = data.getLong(OLD_VIEWER_FLAGS, 0L),
        newDateAdded = data.getLong(NEW_DATE_ADDED, 0L),
        linkOtherId = data.getLong(LINK_OTHER_ID, NO_LINK).takeIf { it != NO_LINK },
    )

    fun outputOf(result: MigrationResult): Data = when (result) {
        MigrationResult.Success -> workDataOf(OUT_OUTCOME to OUTCOME_SUCCESS)
        is MigrationResult.Failure -> workDataOf(OUT_OUTCOME to OUTCOME_FAILED, OUT_MESSAGE to result.message)
    }

    internal fun failureMessage(output: Data): String? =
        if (output.getString(OUT_OUTCOME) == OUTCOME_FAILED) {
            output.getString(OUT_MESSAGE) ?: DEFAULT_FAILURE_MESSAGE
        } else {
            null
        }
}

fun migrationJobState(state: WorkInfo.State, output: Data, newId: Long, position: Int): MigrationJobState {
    return when (state) {
        WorkInfo.State.ENQUEUED, WorkInfo.State.BLOCKED -> MigrationJobState.Waiting(position)
        WorkInfo.State.RUNNING -> MigrationJobState.Running
        WorkInfo.State.SUCCEEDED -> MigrationJobData.failureMessage(output)
            ?.let { MigrationJobState.Failed(it) }
            ?: MigrationJobState.Succeeded(newId)
        WorkInfo.State.FAILED, WorkInfo.State.CANCELLED -> MigrationJobState.Failed(
            MigrationJobData.DEFAULT_FAILURE_MESSAGE,
        )
    }
}

fun isEntryBusy(states: Collection<WorkInfo.State>): Boolean = states.any { !it.isFinished }

private const val QUEUE_TAG = "migration"
private const val SEQUENCE_TAG_PREFIX = "migration-seq-"
private const val MODE_MIGRATE_TAG = "migration-mode-migrate"
private const val MODE_COPY_TAG = "migration-mode-copy"

fun migrationEntryTag(media: MigrationMedia, id: Long): String = "$QUEUE_TAG-${media.name.lowercase()}-$id"

fun migrationPairTag(media: MigrationMedia, oldId: Long, newId: Long): String =
    "${migrationEntryTag(media, oldId)}-$newId"

fun migrationJobTags(
    media: MigrationMedia,
    oldId: Long,
    newId: Long,
    sequence: Long,
    replace: Boolean,
): Set<String> = setOf(
    QUEUE_TAG,
    migrationEntryTag(media, oldId),
    migrationEntryTag(media, newId),
    migrationPairTag(media, oldId, newId),
    "$SEQUENCE_TAG_PREFIX$sequence",
    if (replace) MODE_MIGRATE_TAG else MODE_COPY_TAG,
)

fun migrationJobSequence(tags: Set<String>): Long? =
    tags.firstNotNullOfOrNull {
        it.removePrefix(SEQUENCE_TAG_PREFIX).takeIf { _ -> it.startsWith(SEQUENCE_TAG_PREFIX) }
    }
        ?.toLongOrNull()

data class ActiveMigrationJob(val jobId: UUID, val replace: Boolean?)

fun migrationJobMode(tags: Set<String>): Boolean? = when {
    MODE_MIGRATE_TAG in tags -> true
    MODE_COPY_TAG in tags -> false
    else -> null
}

interface MigrationJobScheduler {
    suspend fun enqueue(request: MigrationJobRequest): EnqueueResult

    suspend fun findActive(media: MigrationMedia, oldId: Long, newId: Long): ActiveMigrationJob?

    fun observe(jobId: UUID, newId: Long): Flow<MigrationJobState>
}
