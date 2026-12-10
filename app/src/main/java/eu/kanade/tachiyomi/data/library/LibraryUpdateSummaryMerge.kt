package eu.kanade.tachiyomi.data.library

internal fun mergeUpdateSummaries(
    anime: LibraryUpdateSummary?,
    manga: LibraryUpdateSummary?,
): LibraryUpdateSummary? {
    val tagged = listOfNotNull(
        anime?.tagged(LibraryUpdateMedia.ANIME),
        manga?.tagged(LibraryUpdateMedia.MANGA),
    )
    if (tagged.isEmpty()) return null
    return LibraryUpdateSummary(
        executionId = tagged.joinToString("+") { it.executionId },
        outcome = tagged.map { it.outcome }.maxBy { it.severity() },
        finishedAt = tagged.maxOf { it.finishedAt },
        updated = tagged.flatMap { it.updated },
        skipped = tagged.flatMap { it.skipped },
        failed = tagged.flatMap { it.failed },
        skippedLogPath = tagged.firstNotNullOfOrNull { it.skippedLogPath },
        errorLogPath = tagged.firstNotNullOfOrNull { it.errorLogPath },
    )
}

private fun LibraryUpdateSummary.tagged(media: LibraryUpdateMedia): LibraryUpdateSummary = copy(
    updated = updated.map { it.copy(media = media) },
    skipped = skipped.map { it.copy(entry = it.entry.copy(media = media)) },
    failed = failed.map { it.copy(entry = it.entry.copy(media = media)) },
)

private fun LibraryUpdateSummaryOutcome.severity(): Int = when (this) {
    LibraryUpdateSummaryOutcome.COMPLETED -> 0
    LibraryUpdateSummaryOutcome.CANCELLED -> 1
    LibraryUpdateSummaryOutcome.INTERRUPTED -> 2
}
