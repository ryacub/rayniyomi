package xyz.rayniyomi.plugin.lightnovel.ui

import androidx.compose.foundation.ScrollState
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import xyz.rayniyomi.plugin.lightnovel.R
import kotlin.math.abs

@RunWith(AndroidJUnit4::class)
class ReaderScreenTest {
    @get:Rule
    val rule = createComposeRule()

    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val longText = List(400) { "Line $it of a chapter that is long enough to scroll." }.joinToString("\n")

    private fun showReader(
        chapterIndex: Int = 0,
        chapterCount: Int = 3,
        chapterText: String = longText,
        restoreOffset: Int = 0,
        scrollState: ScrollState = ScrollState(0),
    ) {
        rule.setContent {
            ReaderScreen(
                title = "Book",
                chapterIndex = chapterIndex,
                chapterCount = chapterCount,
                chapterText = chapterText,
                restoreOffset = restoreOffset,
                scrollState = scrollState,
                accent = null,
                onPrevious = {},
                onNext = {},
                onScrollIdle = {},
            )
        }
    }

    @Test
    fun restoresSavedOffsetAsRatioOfMeasuredScrollRange() {
        val scrollState = ScrollState(0)
        showReader(restoreOffset = longText.length / 2, scrollState = scrollState)

        rule.waitForIdle()

        val max = scrollState.maxValue
        assertTrue("scroll range was not measured: $max", max in 1 until Int.MAX_VALUE)
        assertTrue(
            "expected about ${max / 2} but was ${scrollState.value} of $max",
            abs(scrollState.value - max / 2) <= max / 100 + 1,
        )
    }

    @Test
    fun staysAtTopWhenChapterDoesNotScroll() {
        val scrollState = ScrollState(0)
        showReader(chapterText = "Short.", restoreOffset = 3, scrollState = scrollState)

        rule.waitForIdle()

        assertEquals(0, scrollState.value)
    }

    @Test
    fun previousIsDisabledOnFirstChapter() {
        showReader(chapterIndex = 0, chapterCount = 3)

        rule.onNodeWithText(context.getString(R.string.previous_chapter)).assertIsNotEnabled()
        rule.onNodeWithText(context.getString(R.string.next_chapter)).assertIsEnabled()
    }

    @Test
    fun nextIsDisabledOnLastChapter() {
        showReader(chapterIndex = 2, chapterCount = 3)

        rule.onNodeWithText(context.getString(R.string.next_chapter)).assertIsNotEnabled()
        rule.onNodeWithText(context.getString(R.string.previous_chapter)).assertIsEnabled()
    }
}
