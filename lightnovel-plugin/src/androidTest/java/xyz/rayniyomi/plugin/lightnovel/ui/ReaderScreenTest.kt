package xyz.rayniyomi.plugin.lightnovel.ui

import androidx.compose.foundation.ScrollState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeUp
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

    private var layoutEnabled by mutableStateOf(true)

    private fun showReader(
        chapterIndex: Int = 0,
        chapterCount: Int = 3,
        chapterText: String = longText,
        restoreOffset: Int = 0,
        scrollState: ScrollState = ScrollState(0),
        onScrollIdle: () -> Unit = {},
    ) {
        rule.setContent {
            Layout(
                content = {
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
                        onScrollIdle = onScrollIdle,
                    )
                },
            ) { measurables, constraints ->
                val placeables = if (layoutEnabled) measurables.map { it.measure(constraints) } else emptyList()
                layout(constraints.maxWidth, constraints.maxHeight) {
                    placeables.forEach { it.place(0, 0) }
                }
            }
        }
    }

    @Test
    fun restoresSavedOffsetAsRatioOfMeasuredScrollRange() {
        val scrollState = ScrollState(0)
        layoutEnabled = false
        showReader(restoreOffset = longText.length * 3 / 4, scrollState = scrollState)
        rule.waitForIdle()
        assertEquals(Int.MAX_VALUE, scrollState.maxValue)

        layoutEnabled = true
        rule.waitForIdle()

        val max = scrollState.maxValue
        assertTrue("scroll range was not measured: $max", max in 1 until Int.MAX_VALUE)
        assertTrue(
            "expected about ${max * 3 / 4} but was ${scrollState.value} of $max",
            abs(scrollState.value - max * 3 / 4) <= max / 100 + 1,
        )
    }

    @Test
    fun scrollIdleIsNotReportedOnFirstComposition() {
        var idleCalls = 0
        showReader(onScrollIdle = { idleCalls++ })

        rule.waitForIdle()
        rule.mainClock.advanceTimeBy(1_000)

        assertEquals(0, idleCalls)
    }

    @Test
    fun scrollIdleIsReportedOnceAfterTheDebounce() {
        var idleCalls = 0
        showReader(onScrollIdle = { idleCalls++ })
        rule.waitForIdle()

        rule.onNode(hasScrollAction()).performTouchInput { swipeUp() }
        rule.mainClock.advanceTimeBy(2_000)
        rule.waitForIdle()

        assertEquals(1, idleCalls)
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
