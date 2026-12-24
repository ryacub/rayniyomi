package eu.kanade.tachiyomi.ui.entries.common

import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test

class EntryNumberRangeTest {

    private val numbers = listOf(0.0, 1.0, 10.5, 100.0, 100.5, 101.0, -1.0)

    private fun held(from: Int?, to: Int?, items: List<Double> = numbers) =
        EntryNumberRange.of(from, to)?.let { range -> items.filter { it in range } }

    @Test
    fun `one to one hundred holds its fractions`() {
        held(1, 100) shouldBe listOf(1.0, 10.5, 100.0, 100.5)
    }

    @Test
    fun `zero is a number and not an empty field`() {
        held(0, 100) shouldBe listOf(0.0, 1.0, 10.5, 100.0, 100.5)
    }

    @Test
    fun `reversed ends give the same range`() {
        EntryNumberRange.of(100, 1) shouldBe EntryNumberRange.of(1, 100)
    }

    @Test
    fun `an empty side sets no limit`() {
        held(100, null) shouldBe listOf(100.0, 100.5, 101.0)
        held(null, 10) shouldBe listOf(0.0, 1.0, 10.5)
    }

    @Test
    fun `two empty sides give no range`() {
        EntryNumberRange.of(null, null) shouldBe null
    }

    @Test
    fun `ends outside the title hold no item`() {
        val title = (1..1100).map { it.toDouble() }
        held(2000, null, title) shouldBe emptyList()
        held(null, 0, title) shouldBe emptyList()
    }

    @Test
    fun `the largest typed number does not overflow`() {
        val largest = 999_999_999
        held(largest, largest, listOf(largest.toDouble(), largest + 0.5, 1.0)) shouldBe
            listOf(largest.toDouble(), largest + 0.5)
    }
}
