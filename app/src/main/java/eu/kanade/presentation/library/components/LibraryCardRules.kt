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
    return LibraryPillText(null, null)
}

fun isCompletedTitle(status: Long, unseenCount: Long): Boolean {
    return false
}

fun publishingStatusText(status: Long, isAnime: Boolean): StringResource? {
    return null
}

private const val MIN_COLUMN_WIDTH_DP = 200
private const val MIN_PORTRAIT_COLUMNS = 2
private const val MIN_LANDSCAPE_COLUMNS = 3

fun cardGridColumns(columnsPref: Int, widthDp: Int, isLandscape: Boolean): Int {
    return 1
}
