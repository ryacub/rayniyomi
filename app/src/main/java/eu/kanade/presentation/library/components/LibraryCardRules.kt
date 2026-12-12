package eu.kanade.presentation.library.components

import eu.kanade.tachiyomi.source.model.SManga

enum class PillMedia { ANIME, MANGA }

sealed interface PillStatus {
    data class Unviewed(val count: Long) : PillStatus
    data object Completed : PillStatus
    data class SeasonsLeft(val count: Long) : PillStatus
    data object UpToDate : PillStatus
}

data class LibraryPillText(val media: PillMedia?, val status: PillStatus?)

fun libraryPillText(
    media: PillMedia?,
    unseenCount: Long,
    isCompleted: Boolean,
    showUnread: Boolean,
    isSeasonParent: Boolean = false,
): LibraryPillText {
    val status = when {
        !showUnread -> null
        isCompleted -> PillStatus.Completed
        isSeasonParent && unseenCount > 0 -> PillStatus.SeasonsLeft(unseenCount)
        unseenCount > 0 -> PillStatus.Unviewed(unseenCount)
        else -> PillStatus.UpToDate
    }
    return LibraryPillText(media, status)
}

fun isCompletedTitle(status: Long, unseenCount: Long): Boolean {
    return unseenCount == 0L && status == SManga.COMPLETED.toLong()
}

private const val MIN_COLUMN_WIDTH_DP = 200
private const val MIN_PORTRAIT_COLUMNS = 2
private const val MIN_LANDSCAPE_COLUMNS = 3

fun cardGridColumns(columnsPref: Int, widthDp: Int, isLandscape: Boolean): Int {
    if (columnsPref > 0) return columnsPref
    val minimum = if (isLandscape) MIN_LANDSCAPE_COLUMNS else MIN_PORTRAIT_COLUMNS
    return maxOf(minimum, widthDp / MIN_COLUMN_WIDTH_DP)
}

private const val AUTO_COLUMN_WIDTH_DP = 128
private const val AUTO_GRID_SIDE_PADDING_DP = 16
private const val AUTO_GRID_SPACING_DP = 4

fun libraryGridAutoColumns(widthDp: Int): Int {
    val available = widthDp - AUTO_GRID_SIDE_PADDING_DP
    return maxOf(1, (available + AUTO_GRID_SPACING_DP) / (AUTO_COLUMN_WIDTH_DP + AUTO_GRID_SPACING_DP))
}

fun cardSubLine(started: String?, author: String?, source: String): String {
    val tail = author?.takeIf { it.isNotBlank() } ?: source
    return if (started != null) "$started • $tail" else tail
}
