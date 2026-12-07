package xyz.rayniyomi.plugin.lightnovel.ui

import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test

class ReaderProgressTest {
    @Test
    fun `restore target maps the saved ratio onto the scroll range`() {
        restoreScrollTarget(savedOffset = 75, textLength = 100, maxScroll = 1000) shouldBe 750
        restoreScrollTarget(savedOffset = 20, textLength = 100, maxScroll = 1000) shouldBe 200
    }

    @Test
    fun `restore target is clamped to the scroll range`() {
        restoreScrollTarget(savedOffset = 500, textLength = 100, maxScroll = 1000) shouldBe 1000
        restoreScrollTarget(savedOffset = -5, textLength = 100, maxScroll = 1000) shouldBe 0
    }

    @Test
    fun `restore target is zero when the chapter does not scroll`() {
        restoreScrollTarget(savedOffset = 75, textLength = 100, maxScroll = 0) shouldBe 0
    }

    @Test
    fun `restore target handles empty text`() {
        restoreScrollTarget(savedOffset = 0, textLength = 0, maxScroll = 1000) shouldBe 0
    }

    @Test
    fun `saved offset maps the scroll ratio onto the text`() {
        savedCharOffset(scrollValue = 750, maxScroll = 1000, textLength = 100) shouldBe 75
        savedCharOffset(scrollValue = 200, maxScroll = 1000, textLength = 100) shouldBe 20
    }

    @Test
    fun `saved offset is clamped to the text`() {
        savedCharOffset(scrollValue = 5000, maxScroll = 1000, textLength = 100) shouldBe 100
        savedCharOffset(scrollValue = -5, maxScroll = 1000, textLength = 100) shouldBe 0
    }

    @Test
    fun `saved offset is zero for empty text or an empty scroll range`() {
        savedCharOffset(scrollValue = 0, maxScroll = 0, textLength = 100) shouldBe 0
        savedCharOffset(scrollValue = 10, maxScroll = 1000, textLength = 0) shouldBe 0
    }

    @Test
    fun `saved offset is null before the scroll range is measured`() {
        savedCharOffset(scrollValue = 0, maxScroll = Int.MAX_VALUE, textLength = 100) shouldBe null
    }
}
