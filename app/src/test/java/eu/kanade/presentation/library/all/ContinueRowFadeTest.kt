package eu.kanade.presentation.library.all

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class ContinueRowFadeTest {

    @Test
    fun `two cards at 390 dp fade 45 dp at the end side only when not scrolled`() {
        assertFade(start = 0f, end = 45f, fade(scroll = 0, rowWidth = 390, cardCount = 2))
    }

    @Test
    fun `a row scrolled to the middle fades at both sides`() {
        assertFade(start = 45f, end = 45f, fade(scroll = 91, rowWidth = 390, cardCount = 2))
    }

    @Test
    fun `a row scrolled to its end has no fade at the end side`() {
        assertFade(start = 45f, end = 0f, fade(scroll = 182, rowWidth = 390, cardCount = 2))
    }

    @Test
    fun `a row that cannot scroll has no fade`() {
        assertFalse(fade(scroll = 0, rowWidth = 390, cardCount = 1).isVisible)
        assertFalse(fade(scroll = 0, rowWidth = 840, cardCount = 2).isVisible)
    }

    @Test
    fun `one card that fills its row to the edge fades at its end`() {
        assertFade(start = 0f, end = 16f, fade(scroll = 0, rowWidth = 280, cardCount = 1))
    }

    @Test
    fun `one card that fits fades only over the end padding`() {
        assertFade(start = 0f, end = 6f, fade(scroll = 0, rowWidth = 290, cardCount = 1))
    }

    @Test
    fun `the fade is at most 12 percent of a narrow row`() {
        assertFade(start = 0f, end = 38.4f, fade(scroll = 0, rowWidth = 320, cardCount = 2))
        assertFade(start = 38.4f, end = 0f, fade(scroll = 252, rowWidth = 320, cardCount = 2))
    }

    @Test
    fun `the fade never covers a lined-up card`() = forEachPosition { scroll, rowWidth, cardCount ->
        val fade = fade(scroll, rowWidth, cardCount)
        repeat(cardCount) { index ->
            val cardStart = 16 + 276 * index - scroll
            val cardEnd = cardStart + 264
            val position = "scroll=$scroll rowWidth=$rowWidth cardCount=$cardCount card=$index"
            if (cardStart >= 16) assertTrue(fade.start.value <= cardStart + TOLERANCE, position)
            if (cardEnd <= rowWidth - 16) assertTrue(rowWidth - fade.end.value >= cardEnd - TOLERANCE, position)
        }
    }

    @Test
    fun `the fade is never wider than the distance left to scroll`() = forEachPosition { scroll, rowWidth, cardCount ->
        val fade = fade(scroll, rowWidth, cardCount)
        val left = maxScroll(rowWidth, cardCount) - scroll
        assertTrue(fade.start.value <= scroll + TOLERANCE, "start at scroll=$scroll")
        assertTrue(fade.end.value <= left + TOLERANCE, "end with $left dp left")
    }

    private fun forEachPosition(check: (scroll: Int, rowWidth: Int, cardCount: Int) -> Unit) {
        for (rowWidth in listOf(320, 390, 600, 840)) {
            for (cardCount in 2..6) {
                for (scroll in 0..maxScroll(rowWidth, cardCount)) check(scroll, rowWidth, cardCount)
            }
        }
    }

    private fun maxScroll(rowWidth: Int, cardCount: Int) = (276 * cardCount + 20 - rowWidth).coerceAtLeast(0)

    private fun fade(scroll: Int, rowWidth: Int, cardCount: Int) = continueRowFade(
        scroll = scroll.dp,
        maxScroll = maxScroll(rowWidth, cardCount).dp,
        rowWidth = rowWidth.dp,
        cardCount = cardCount,
    )

    private fun assertFade(start: Float, end: Float, actual: ContinueRowFade) {
        assertDp(start, actual.start, "start")
        assertDp(end, actual.end, "end")
    }

    private fun assertDp(expected: Float, actual: Dp, side: String) = assertEquals(
        expected,
        actual.value,
        TOLERANCE,
        side,
    )

    private companion object {
        const val TOLERANCE = 0.01f
    }
}
