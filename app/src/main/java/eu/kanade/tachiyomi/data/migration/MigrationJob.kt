package eu.kanade.tachiyomi.data.migration

import android.content.Context
import android.content.pm.ServiceInfo
import android.os.Build
import androidx.work.CoroutineWorker
import androidx.work.Data
import androidx.work.ForegroundInfo
import androidx.work.WorkInfo
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import dev.zacsweers.metro.Inject
import eu.kanade.tachiyomi.data.notification.Notifications
import eu.kanade.tachiyomi.di.appGraph
import eu.kanade.tachiyomi.util.system.setForegroundSafely
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.first
import logcat.LogPriority
import tachiyomi.core.common.util.system.logcat

/**
 * Runs one migration. A migration that fails still returns [Result.success] with a failed outcome,
 * so the jobs queued behind it run.
 */
class MigrationJob(
    context: Context,
    workerParams: WorkerParameters,
    private val runner: MigrationJobRunner,
) : CoroutineWorker(context, workerParams) {

    constructor(context: Context, workerParams: WorkerParameters) :
        this(context, workerParams, appGraph.migrationJobRunner)

    override suspend fun getForegroundInfo(): ForegroundInfo {
        val request = MigrationJobData.fromData(inputData)
        val waiting = WorkManager.getInstance(applicationContext)
            .getWorkInfosByTagFlow(WorkManagerMigrationJobScheduler.UNIQUE_NAME)
            .first()
            .count { it.state == WorkInfo.State.ENQUEUED || it.state == WorkInfo.State.BLOCKED }
        return ForegroundInfo(
            Notifications.ID_MIGRATION_PROGRESS,
            runner.progressNotification(request.title, waiting),
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC
            } else {
                0
            },
        )
    }

    override suspend fun doWork(): Result {
        setForegroundSafely()
        return Result.success(runner.run(inputData))
    }
}

@Inject
class MigrationJobRunner(
    private val mangaMigrator: MangaMigrator,
    private val animeMigrator: AnimeMigrator,
    private val notifier: MigrationNotifier,
) {

    fun progressNotification(title: String, waiting: Int) = notifier.progress(title, waiting)

    suspend fun run(input: Data): Data {
        val request = MigrationJobData.fromData(input)
        val result = try {
            when (request.media) {
                MigrationMedia.Manga -> mangaMigrator.migrate(request.toMangaRequest())
                MigrationMedia.Anime -> animeMigrator.migrate(request.toAnimeRequest())
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            logcat(LogPriority.ERROR, e) { "Migration job failed" }
            MigrationResult.Failure(e.message ?: e::class.java.simpleName)
        }
        notifier.showResult(request, result)
        return MigrationJobData.outputOf(result)
    }

    private fun MigrationJobRequest.toMangaRequest() = MangaMigrationRequest(
        oldId = oldId,
        newId = newId,
        replace = replace,
        flags = flags,
        oldDateAdded = oldDateAdded,
        oldChapterFlags = oldItemFlags,
        oldViewerFlags = oldViewerFlags,
        newDateAdded = newDateAdded,
        link = linkOtherId?.let(::LinkMove),
    )

    private fun MigrationJobRequest.toAnimeRequest() = AnimeMigrationRequest(
        oldId = oldId,
        newId = newId,
        replace = replace,
        flags = flags,
        oldDateAdded = oldDateAdded,
        oldEpisodeFlags = oldItemFlags,
        oldViewerFlags = oldViewerFlags,
        newDateAdded = newDateAdded,
    )
}
