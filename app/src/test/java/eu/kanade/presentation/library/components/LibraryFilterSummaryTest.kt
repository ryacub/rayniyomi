package eu.kanade.presentation.library.components

import eu.kanade.presentation.entries.components.EntryFilterSummary
import eu.kanade.presentation.entries.components.FilterHeaderLine
import eu.kanade.presentation.entries.components.ShownCount
import eu.kanade.presentation.entries.components.entryFilterSummary
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test
import tachiyomi.i18n.MR

class LibraryFilterSummaryTest {

    private val threeWords = listOf(MR.strings.all, MR.strings.label_downloaded, MR.strings.action_reset)

    private fun summary(
        words: Int,
        shown: Int = 0,
        total: Int = 10,
        downloadedOnly: Boolean = false,
        searchActive: Boolean = false,
        activeTrackers: Int = 0,
    ): EntryFilterSummary = entryFilterSummary(
        count = ShownCount(shown, total),
        chosenWords = threeWords.take(words),
        downloadedOnly = downloadedOnly,
        range = null,
        searchActive = searchActive,
        activeTrackers = activeTrackers,
    )

    @Test
    fun `zero results with two words give the reason`() {
        val reason = FilterHeaderLine.NoneMatches(threeWords[0], threeWords[1])

        summary(words = 2).line shouldBe reason
        summary(words = 2, downloadedOnly = true).line shouldBe reason
    }

    @Test
    fun `zero results for another cause give the total`() {
        listOf(
            summary(words = 1),
            summary(words = 3),
            summary(words = 1, activeTrackers = 1),
            summary(words = 2, activeTrackers = 1),
            summary(words = 2, searchActive = true),
        ).map { it.line } shouldBe List(5) { FilterHeaderLine.OfTotal }
    }

    @Test
    fun `the lock alone says Downloaded only and keeps Reset off`() {
        val lock = summary(words = 1, shown = 3, downloadedOnly = true)

        lock.line shouldBe FilterHeaderLine.DownloadedOnly
        lock.resetEnabled shouldBe false
    }

    @Test
    fun `the lock and a tracker filter turn Reset on`() {
        val both = summary(words = 1, shown = 3, downloadedOnly = true, activeTrackers = 1)

        both.line shouldBe FilterHeaderLine.OfTotal
        both.resetEnabled shouldBe true
    }

    @Test
    fun `all shown only when the category has titles`() {
        summary(words = 0, shown = 10).line shouldBe FilterHeaderLine.AllShown
        summary(words = 0, shown = 0, total = 0).line shouldBe FilterHeaderLine.OfTotal
    }

    @Test
    fun `Reset follows the chosen filters and trackers`() {
        summary(words = 0, shown = 3).resetEnabled shouldBe false
        summary(words = 1, shown = 3).resetEnabled shouldBe true
        summary(words = 0, shown = 3, activeTrackers = 1).resetEnabled shouldBe true
    }
}
