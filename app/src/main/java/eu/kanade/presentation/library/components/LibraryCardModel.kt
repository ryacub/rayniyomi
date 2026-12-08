package eu.kanade.presentation.library.components

import androidx.compose.runtime.Immutable
import tachiyomi.domain.entries.EntryCover

sealed interface CardProgress {
    data class Episodes(val seen: Long, val total: Long) : CardProgress
    data class Chapters(val read: Long) : CardProgress
    data object Complete : CardProgress
}

@Immutable
data class LibraryCardModel(
    val coverData: EntryCover,
    val title: String,
    val media: PillMedia,
    val pill: LibraryPillText,
    val startedCount: Long?,
    val author: String?,
    val source: String,
    val progress: CardProgress,
    val progressFraction: Float,
    val isDownloaded: Boolean,
    val isLocal: Boolean,
    val language: String,
    val showContinue: Boolean,
) {
    val isCompleted: Boolean get() = progress == CardProgress.Complete
}
