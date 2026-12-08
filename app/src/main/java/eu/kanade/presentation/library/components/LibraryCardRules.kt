package eu.kanade.presentation.library.components

import dev.icerock.moko.resources.StringResource
import eu.kanade.tachiyomi.animesource.model.SAnime
import eu.kanade.tachiyomi.source.model.SManga
import tachiyomi.i18n.MR

enum class PillMedia { ANIME, MANGA }

sealed interface PillStatus {
    data class Unviewed(val count: Long) : PillStatus
    data object Completed : PillStatus
    data object UpToDate : PillStatus
}

data class LibraryPillText(val media: PillMedia?, val status: PillStatus?)

fun libraryPillText(
    media: PillMedia?,
    unseenCount: Long,
    isCompleted: Boolean,
    showUnread: Boolean,
): LibraryPillText {
    val status = when {
        !showUnread -> null
        isCompleted -> PillStatus.Completed
        unseenCount > 0 -> PillStatus.Unviewed(unseenCount)
        else -> PillStatus.UpToDate
    }
    return LibraryPillText(media, status)
}

fun isCompletedTitle(status: Long, unseenCount: Long): Boolean {
    return unseenCount == 0L && status == SManga.COMPLETED.toLong()
}

fun publishingStatusText(status: Long, isAnime: Boolean): StringResource? = when (status) {
    SManga.ONGOING.toLong() -> MR.strings.ongoing
    SManga.COMPLETED.toLong() -> MR.strings.completed
    SManga.LICENSED.toLong() -> MR.strings.licensed
    SManga.PUBLISHING_FINISHED.toLong() -> MR.strings.publishing_finished
    SManga.CANCELLED.toLong() -> MR.strings.cancelled
    SManga.ON_HIATUS.toLong() -> MR.strings.on_hiatus
    SAnime.UPCOMING.toLong() -> MR.strings.label_upcoming.takeIf { isAnime }
    else -> null
}

private const val MIN_COLUMN_WIDTH_DP = 200
private const val MIN_PORTRAIT_COLUMNS = 2
private const val MIN_LANDSCAPE_COLUMNS = 3

fun cardGridColumns(columnsPref: Int, widthDp: Int, isLandscape: Boolean): Int {
    if (columnsPref > 0) return columnsPref
    val minimum = if (isLandscape) MIN_LANDSCAPE_COLUMNS else MIN_PORTRAIT_COLUMNS
    return maxOf(minimum, widthDp / MIN_COLUMN_WIDTH_DP)
}
