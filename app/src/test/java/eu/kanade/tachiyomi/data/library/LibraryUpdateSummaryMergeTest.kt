package eu.kanade.tachiyomi.data.library

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test

class LibraryUpdateSummaryMergeTest {

    private fun summary(
        id: String,
        outcome: LibraryUpdateSummaryOutcome = LibraryUpdateSummaryOutcome.COMPLETED,
        finishedAt: Long = 0,
        updated: List<LibraryUpdateSummaryEntry> = emptyList(),
        skipped: List<LibraryUpdateSkippedEntry> = emptyList(),
        failed: List<LibraryUpdateFailedEntry> = emptyList(),
        errorLogPath: String? = null,
    ) = LibraryUpdateSummary(
        executionId = id,
        outcome = outcome,
        finishedAt = finishedAt,
        updated = updated,
        skipped = skipped,
        failed = failed,
        skippedLogPath = null,
        errorLogPath = errorLogPath,
    )

    private fun entry(id: Long) = LibraryUpdateSummaryEntry(id, "title $id")

    @Test
    fun `nothing to merge gives nothing`() {
        assertNull(mergeUpdateSummaries(null, null))
    }

    @Test
    fun `one media alone keeps its counts and tags its entries`() {
        val merged = mergeUpdateSummaries(summary("a", updated = listOf(entry(1))), null)!!

        assertEquals("a", merged.executionId)
        assertEquals(listOf(LibraryUpdateSummaryEntry(1, "title 1", LibraryUpdateMedia.ANIME)), merged.updated)
    }

    @Test
    fun `both media add their counts and keep their own ids apart`() {
        val merged = mergeUpdateSummaries(
            summary(
                "a",
                updated = listOf(entry(1)),
                failed = listOf(LibraryUpdateFailedEntry(entry(7), "boom")),
            ),
            summary(
                "m",
                updated = listOf(entry(1), entry(2)),
                failed = listOf(LibraryUpdateFailedEntry(entry(7), null)),
            ),
        )!!

        assertEquals(3, merged.updatedCount)
        assertEquals(2, merged.failedCount)
        assertEquals(
            listOf(LibraryUpdateMedia.ANIME, LibraryUpdateMedia.MANGA),
            merged.failed.map { it.entry.media },
        )
        assertEquals("a+m", merged.executionId)
    }

    @Test
    fun `the worst outcome wins and the latest finish time is kept`() {
        val merged = mergeUpdateSummaries(
            summary("a", LibraryUpdateSummaryOutcome.CANCELLED, finishedAt = 10),
            summary("m", LibraryUpdateSummaryOutcome.INTERRUPTED, finishedAt = 5),
        )!!

        assertEquals(LibraryUpdateSummaryOutcome.INTERRUPTED, merged.outcome)
        assertEquals(10, merged.finishedAt)
        assertEquals(
            LibraryUpdateSummaryOutcome.CANCELLED,
            mergeUpdateSummaries(
                summary("a", LibraryUpdateSummaryOutcome.CANCELLED),
                summary("m", LibraryUpdateSummaryOutcome.COMPLETED),
            )!!.outcome,
        )
    }

    @Test
    fun `the error log of the first media that has one is kept`() {
        val merged = mergeUpdateSummaries(summary("a"), summary("m", errorLogPath = "manga.log"))!!

        assertEquals("manga.log", merged.errorLogPath)
    }
}
