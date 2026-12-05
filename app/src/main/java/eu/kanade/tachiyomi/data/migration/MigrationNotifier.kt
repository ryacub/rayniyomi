package eu.kanade.tachiyomi.data.migration

import android.app.Application
import android.app.Notification
import android.app.PendingIntent
import android.content.Intent
import dev.zacsweers.metro.Inject
import eu.kanade.tachiyomi.core.common.Constants
import eu.kanade.tachiyomi.data.notification.Notifications
import eu.kanade.tachiyomi.ui.main.MainActivity
import eu.kanade.tachiyomi.util.system.cancelNotification
import eu.kanade.tachiyomi.util.system.notificationBuilder
import eu.kanade.tachiyomi.util.system.notify
import tachiyomi.core.common.i18n.stringResource
import tachiyomi.i18n.aniyomi.AYMR

@Inject
class MigrationNotifier(private val context: Application) {

    fun progress(title: String, waiting: Int): Notification {
        return context.notificationBuilder(Notifications.CHANNEL_MIGRATION_PROGRESS) {
            setContentTitle(context.stringResource(AYMR.strings.migration_notification_title, title))
            if (waiting > 0) {
                setContentText(context.stringResource(AYMR.strings.migration_notification_waiting, waiting))
            }
            setSmallIcon(android.R.drawable.stat_notify_sync)
            setOngoing(true)
            setOnlyAlertOnce(true)
        }.build()
    }

    fun showResult(request: MigrationJobRequest, result: MigrationResult) {
        val id = resultId(request.media, request.newId)
        val notification = context.notificationBuilder(Notifications.CHANNEL_MIGRATION_RESULT) {
            when (result) {
                MigrationResult.Success -> {
                    setContentTitle(context.stringResource(AYMR.strings.migration_notification_success, request.title))
                    setContentIntent(openEntry(request))
                }
                is MigrationResult.Failure -> {
                    setContentTitle(context.stringResource(AYMR.strings.migration_notification_failure, request.title))
                    setContentText(result.message)
                }
            }
            setSmallIcon(android.R.drawable.stat_notify_sync)
            setAutoCancel(true)
        }.build()
        context.notify(id, notification)
    }

    fun cancelResult(media: MigrationMedia, newId: Long) {
        context.cancelNotification(resultId(media, newId))
    }

    private fun resultId(media: MigrationMedia, newId: Long): Int =
        Notifications.migrationResultId(media == MigrationMedia.Manga, newId)

    private fun openEntry(request: MigrationJobRequest): PendingIntent {
        val intent = Intent(context, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP)
        when (request.media) {
            MigrationMedia.Manga -> intent.setAction(Constants.SHORTCUT_MANGA)
                .putExtra(Constants.MANGA_EXTRA, request.newId)
            MigrationMedia.Anime -> intent.setAction(Constants.SHORTCUT_ANIME)
                .putExtra(Constants.ANIME_EXTRA, request.newId)
        }
        return PendingIntent.getActivity(
            context,
            resultId(request.media, request.newId),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }
}
