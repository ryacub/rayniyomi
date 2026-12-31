package eu.kanade.presentation.components

import android.app.Application
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.input.InputMode
import androidx.compose.ui.input.InputModeManager
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalInputModeManager
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.requestFocus
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import eu.kanade.presentation.theme.TachiyomiPreviewTheme
import eu.kanade.tachiyomi.ui.entries.common.EntryNumberRange
import kotlinx.collections.immutable.toImmutableList
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import tachiyomi.core.common.i18n.stringResource
import tachiyomi.i18n.MR
import tachiyomi.i18n.aniyomi.AYMR

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [34], qualifiers = "w411dp-h891dp-mdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class NumberRangeTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val context get() = ApplicationProvider.getApplicationContext<Application>()
    private val fromLabel get() = context.stringResource(AYMR.strings.entry_sheet_range_from_label)
    private val toLabel get() = context.stringResource(AYMR.strings.entry_sheet_range_to_label)
    private val clearText get() = context.stringResource(AYMR.strings.browse_recent_searches_clear)
    private val clearRangeText get() = context.stringResource(AYMR.strings.entry_sheet_range_clear)
    private val backText get() = context.stringResource(MR.strings.action_bar_up_description)

    private var draft by mutableStateOf(RangeDraft())
    private var fontScale by mutableStateOf(1f)
    private var pageHeight by mutableIntStateOf(489)
    private var applied = 0
    private lateinit var inputModeManager: InputModeManager
    private var primary = Color.Unspecified

    private fun blocks(count: Int) = List(count) {
        val from = it * 100 + 1
        val to = (it + 1) * 100
        RangeBlock(label = "$from–$to", range = checkNotNull(EntryNumberRange.of(from, to)))
    }.toImmutableList()

    private fun setPage(blockCount: Int = 6) {
        composeRule.setContent {
            TachiyomiPreviewTheme {
                inputModeManager = LocalInputModeManager.current
                primary = MaterialTheme.colorScheme.primary
                CompositionLocalProvider(
                    LocalDensity provides Density(LocalDensity.current.density, fontScale),
                ) {
                    Box(Modifier.width(411.dp).height(pageHeight.dp)) {
                        NumberRangePage(
                            title = "Episodes",
                            draft = draft,
                            onDraftChange = { draft = it },
                            blocks = blocks(blockCount),
                            partLabel = "Or tap a part",
                            buttonText = "Show 100 episodes",
                            buttonEnabled = true,
                            onBack = {},
                            onClear = { draft = RangeDraft() },
                            onApply = { applied++ },
                        )
                    }
                }
            }
        }
        composeRule.waitForIdle()
    }

    private fun bounds(node: SemanticsNodeInteraction): Rect = node.fetchSemanticsNode().boundsInRoot

    private fun block(label: String) = composeRule.onNodeWithText(label)

    @Test
    fun `digitsOnlyAndNoOverflow`() {
        assertEquals("123", rangeDigits("12a3"))
        assertEquals("123", rangeDigits("\u0661\u0662\u0663"))
        assertEquals("999999999", rangeDigits("9".repeat(30)))
        assertEquals(EntryNumberRange.of(999_999_999, null), RangeDraft(from = rangeDigits("9".repeat(30))).toRange())
    }

    @Test
    fun `aBlockFillsTheDraftAndOnlyTheButtonApplies`() {
        setPage()

        block("101–200").performClick()
        composeRule.waitForIdle()

        assertEquals(RangeDraft("101", "200"), draft)
        assertEquals(0, applied)

        composeRule.onNodeWithText("Show 100 episodes").performClick()
        assertEquals(1, applied)
    }

    @Test
    fun `theChosenBlockEqualsTheDraft`() {
        draft = RangeDraft("101", "200")
        setPage()

        block("101–200").assertIsSelected()
        block("1–100").assertIsNotSelected()

        draft = RangeDraft("101", "199")
        composeRule.waitForIdle()
        block("101–200").assertIsNotSelected()
    }

    @Test
    fun `theCrossClearsAndTheRowOpens`() {
        val calls = mutableListOf<String>()
        composeRule.setContent {
            TachiyomiPreviewTheme {
                NumberRangeRow(
                    name = "Episodes",
                    value = "101–200",
                    active = true,
                    onOpen = { calls += "open" },
                    onClear = { calls += "clear" },
                )
            }
        }

        composeRule.onNodeWithContentDescription(clearRangeText).performClick()
        composeRule.onNodeWithContentDescription("Episodes").performClick()

        assertEquals(listOf("clear", "open"), calls)
    }

    @Test
    fun `theButtonStaysInThePageWithManyBlocks`() {
        setPage(blockCount = 30)

        listOf(1f, 2f).forEach { scale ->
            listOf(489, 260).forEach { height ->
                fontScale = scale
                pageHeight = height
                composeRule.waitForIdle()

                val button = bounds(composeRule.onNodeWithText("Show 100 episodes"))
                assertTrue("button bottom at $scale in $height dp", button.bottom <= height)
                assertTrue("button height at $scale in $height dp", button.height >= 52f)
            }
        }
    }

    @Test
    fun `fieldsStackAndBlocksUseOneLineAtLargeText`() {
        setPage()
        fun from() = bounds(composeRule.onNodeWithContentDescription(fromLabel))
        fun to() = bounds(composeRule.onNodeWithContentDescription(toLabel))

        assertEquals(from().top, to().top, 0f)
        assertEquals(bounds(block("1–100")).top, bounds(block("201–300")).top, 0f)
        assertTrue(bounds(block("301–400")).top >= bounds(block("1–100")).bottom)

        fontScale = 1.5f
        pageHeight = 860
        composeRule.waitForIdle()

        assertTrue(to().top >= from().bottom)
        assertTrue(bounds(block("101–200")).top >= bounds(block("1–100")).bottom)
    }

    @Test
    fun `range row keeps its height when a range turns on`() {
        var active by mutableStateOf(false)
        composeRule.setContent {
            TachiyomiPreviewTheme {
                NumberRangeRow(
                    name = "Episodes",
                    value = if (active) "101–200" else "All",
                    active = active,
                    onOpen = {},
                    onClear = { active = false },
                )
            }
        }
        composeRule.waitForIdle()
        val off = bounds(composeRule.onNodeWithContentDescription("Episodes"))
        active = true
        composeRule.waitForIdle()
        val on = bounds(composeRule.onNodeWithContentDescription("Episodes"))
        assertEquals(off.height, on.height, 0.5f)
    }

    @Test
    fun `clear cross has a 48 dp target and does not open the page`() {
        var opened = 0
        var cleared = 0
        composeRule.setContent {
            TachiyomiPreviewTheme {
                NumberRangeRow(
                    name = "Episodes",
                    value = "101–200",
                    active = true,
                    onOpen = { opened++ },
                    onClear = { cleared++ },
                )
            }
        }
        val cross = composeRule.onNodeWithContentDescription(clearRangeText)
        val bounds = bounds(cross)
        assertTrue("cross is ${bounds.width} by ${bounds.height}", bounds.width >= 48f && bounds.height >= 48f)
        cross.performClick()
        assertEquals(0, opened)
        assertEquals(1, cleared)
    }

    @Test
    fun `focusedRangeControlsHaveThePrimaryOutline`() {
        var showRow by mutableStateOf(true)
        composeRule.setContent {
            TachiyomiPreviewTheme {
                inputModeManager = LocalInputModeManager.current
                primary = MaterialTheme.colorScheme.primary
                Column(Modifier.height(700.dp)) {
                    if (showRow) {
                        NumberRangeRow("Episodes", "1–100", active = true, onOpen = {}, onClear = {})
                    } else {
                        NumberRangePage(
                            title = "Range",
                            draft = RangeDraft("1", "100"),
                            onDraftChange = {},
                            blocks = blocks(3),
                            partLabel = "Or tap a part",
                            buttonText = "Show",
                            buttonEnabled = true,
                            onBack = {},
                            onClear = {},
                            onApply = {},
                        )
                    }
                }
            }
        }
        // A clickable control does not take focus in touch mode.
        composeRule.runOnIdle { inputModeManager.requestInputMode(InputMode.Keyboard) }

        // The Show button has its ring 4 dp outside its own bounds.
        assertFocusOutline(
            listOf(
                Triple("row", composeRule.onNodeWithContentDescription("Episodes"), 0),
                Triple("cross", composeRule.onNodeWithContentDescription(clearRangeText), 0),
            ),
        )
        showRow = false
        composeRule.waitForIdle()
        assertFocusOutline(
            listOf(
                Triple("back", composeRule.onNodeWithContentDescription(backText), 0),
                Triple("clear", composeRule.onNodeWithText(clearText), 0),
                Triple("chosen block", block("1–100"), 0),
                Triple("block", block("101–200"), 0),
                Triple("button", composeRule.onNodeWithText("Show"), 4),
            ),
        )
    }

    private fun assertFocusOutline(controls: List<Triple<String, SemanticsNodeInteraction, Int>>) {
        controls.forEachIndexed { index, (name, node, offset) ->
            controls[(index + 1) % controls.size].second.requestFocus()
            composeRule.waitForIdle()
            assertNotEquals("$name outline when not focused", primary.toArgb(), innerEdgeColor(node, offset))

            node.requestFocus()
            composeRule.waitForIdle()
            node.assertIsFocused()

            assertEquals("$name outline when focused", primary.toArgb(), innerEdgeColor(node, offset))
        }
    }

    /** The second pixel row of the outline, which a 1 dp border does not cover. */
    private fun innerEdgeColor(node: SemanticsNodeInteraction, offset: Int): Int {
        val bounds = bounds(node)
        val pixels = composeRule.onRoot().captureToImage().toPixelMap()
        return pixels[bounds.center.x.toInt(), bounds.top.toInt() - offset + 1].toArgb()
    }
}
