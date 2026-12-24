package eu.kanade.presentation.components

import android.app.Application
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.FileDownload
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.input.InputMode
import androidx.compose.ui.input.InputModeManager
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalInputModeManager
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.requestFocus
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import eu.kanade.presentation.theme.TachiyomiPreviewTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import tachiyomi.core.common.preference.TriState

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [34], qualifiers = "w411dp-h891dp-mdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class FilterPairTest {

    @get:Rule
    val composeRule = createComposeRule()

    private var state by mutableStateOf(TriState.DISABLED)
    private var widthDp by mutableIntStateOf(411)
    private var fontScale by mutableStateOf(1f)
    private val changes = mutableListOf<TriState>()
    private var dividerColor = Color.Unspecified

    private fun half(name: String, count: String = "12") =
        FilterHalf(name = name, icon = Icons.Outlined.FileDownload, crossedOut = false, count = count)

    private fun setPairs(
        vararg pairs: Pair<String, String> = arrayOf("Unseen" to "Seen"),
        locked: Boolean = false,
        layoutDirection: LayoutDirection = LayoutDirection.Ltr,
    ) {
        composeRule.setContent {
            TachiyomiPreviewTheme {
                dividerColor = MaterialTheme.colorScheme.outlineVariant
                CompositionLocalProvider(
                    LocalDensity provides Density(LocalDensity.current.density, fontScale),
                    LocalLayoutDirection provides layoutDirection,
                ) {
                    Column(Modifier.width(widthDp.dp)) {
                        pairs.forEach { (first, second) ->
                            FilterPair(
                                first = half(first),
                                second = half(second),
                                state = state,
                                onChange = if (locked) null else { choice -> changes += choice },
                            )
                        }
                    }
                }
            }
        }
        composeRule.waitForIdle()
    }

    private fun halfNode(name: String) = composeRule.onNode(hasText(name) and isSelectable())

    private fun isSelectable() = SemanticsMatcher.keyIsDefined(SemanticsProperties.Selected)

    private fun bounds(name: String): Rect = halfNode(name).fetchSemanticsNode().boundsInRoot

    private fun assertSideBySide(first: String, second: String) {
        assertEquals("$first and $second share a line", bounds(first).top, bounds(second).top, 0f)
        assertTrue("$second is after $first", bounds(second).left > bounds(first).right)
    }

    private fun assertStacked(first: String, second: String) {
        assertTrue("$second is below $first", bounds(second).top >= bounds(first).bottom)
        assertEquals("$first and $second share a left edge", bounds(first).left, bounds(second).left, 0f)
    }

    /** The divider has no semantics, so look for a pixel column that holds its 20 dp. */
    private fun hasDivider(): Boolean {
        val pixels = composeRule.onNode(hasContentDescription("Unseen")).captureToImage().toPixelMap()
        return (0 until pixels.width).any { x ->
            (0 until pixels.height).count { y -> pixels[x, y].toArgb() == dividerColor.toArgb() } >= 20
        }
    }

    private fun assertNoTextIsCut(scale: Float) {
        val texts = composeRule
            .onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsActions.GetTextLayoutResult), useUnmergedTree = true)
            .fetchSemanticsNodes()
        assertEquals("two names and two counts at $scale", 4, texts.size)
        texts.forEach { node ->
            val results = mutableListOf<TextLayoutResult>()
            node.config[SemanticsActions.GetTextLayoutResult].action?.invoke(results)
            val layout = results.single()
            val text = layout.layoutInput.text
            assertEquals("$text is cut at the bottom at $scale", false, layout.didOverflowHeight)
            // The paragraph reports the offered width, so compare with the width of the text on one line.
            assertTrue(
                "$text is cut at the side at $scale",
                layout.multiParagraph.maxIntrinsicWidth <= layout.size.width,
            )
        }
    }

    @Test
    fun `aTapInTheCornerOfAHalfCounts`() {
        setPairs()

        halfNode("Unseen").performTouchInput { click(Offset(1f, 1f)) }
        halfNode("Seen").performTouchInput { click(Offset(width - 1f, height - 1f)) }

        assertEquals(listOf(TriState.ENABLED_IS, TriState.ENABLED_NOT), changes)
    }

    @Test
    fun `aPairIsANamedGroupAndTheChosenHalfCanBeReleased`() {
        state = TriState.ENABLED_IS
        setPairs()

        composeRule.onNode(hasText("Seen") and hasAnyAncestor(hasContentDescription("Unseen")))
            .assertIsNotSelected()
        halfNode("Unseen")
            .assertIsSelected()
            .assertIsEnabled()
            .assertHasClickAction()
            .assert(SemanticsMatcher.keyNotDefined(SemanticsProperties.Role))
            .performClick()

        assertEquals(listOf(TriState.DISABLED), changes)
    }

    @Test
    fun `lockedHalvesAreDisabledAndDownloadedIsSelected`() {
        state = TriState.ENABLED_IS
        setPairs("Downloaded" to "Not downloaded", locked = true)

        composeRule.onNode(hasText("Downloaded") and isSelectable()).assertIsSelected().assertIsNotEnabled()
        halfNode("Not downloaded").assertIsNotSelected().assertIsNotEnabled()
    }

    @Test
    fun `halvesAreSideBySideBelowLargeText`() {
        setPairs()

        listOf(1f, 1.2f).forEach { scale ->
            fontScale = scale
            composeRule.waitForIdle()

            assertSideBySide("Unseen", "Seen")
            assertTrue("height at $scale", bounds("Unseen").height >= 54f)
            assertEquals("equal heights at $scale", bounds("Unseen").height, bounds("Seen").height, 0f)
            assertTrue("divider at $scale", hasDivider())
            assertNoTextIsCut(scale)
        }
    }

    @Test
    fun `halvesStackFromLargeText`() {
        setPairs()

        listOf(1.3f, 2f).forEach { scale ->
            fontScale = scale
            composeRule.waitForIdle()

            assertStacked("Unseen", "Seen")
            listOf("Unseen", "Seen").forEach { name ->
                assertTrue("height of $name at $scale", bounds(name).height >= 54f)
            }
            assertEquals("divider at $scale", false, hasDivider())
            assertNoTextIsCut(scale)
        }
    }

    @Test
    fun `aPairStacksExactlyWhenItsWidestWordDoesNotFit`() {
        var neededWidth = 0
        val long = "Nicht heruntergeladen"
        var measured by mutableStateOf(false)
        composeRule.setContent {
            TachiyomiPreviewTheme {
                if (!measured) {
                    Layout(
                        content = {
                            listOf("Heruntergeladen", long).forEach {
                                PairHalf(half(it), TriState.ENABLED_NOT, TriState.DISABLED) {}
                            }
                        },
                    ) { measurables, constraints ->
                        neededWidth = measurables.maxOf { it.minIntrinsicWidth(Constraints.Infinity) }
                        layout(constraints.maxWidth, 0) {}
                    }
                } else {
                    Column(Modifier.width(widthDp.dp)) {
                        FilterPair(half("Heruntergeladen"), half(long), state, { changes += it })
                        FilterPair(half("Unseen"), half("Seen"), state, { changes += it })
                    }
                }
            }
        }
        composeRule.waitForIdle()

        widthDp = 2 * neededWidth + 9 + 24
        measured = true
        composeRule.waitForIdle()
        assertSideBySide("Heruntergeladen", long)
        assertSideBySide("Unseen", "Seen")

        widthDp -= 4
        composeRule.waitForIdle()
        assertStacked("Heruntergeladen", long)
        assertSideBySide("Unseen", "Seen")
    }

    @Test
    fun `noLineEndsInsideAWord`() {
        val names = listOf("Heruntergeladen", "Nicht heruntergeladen", "Ungelesen", "Gelesen")
        setPairs(names[0] to names[1], names[2] to names[3])

        listOf(320, 360).forEach { width ->
            widthDp = width
            composeRule.waitForIdle()

            names.forEach { name ->
                val results = mutableListOf<TextLayoutResult>()
                composeRule.onNode(hasText(name), useUnmergedTree = true)
                    .fetchSemanticsNode()
                    .config[SemanticsActions.GetTextLayoutResult]
                    .action
                    ?.invoke(results)
                val layout = results.single()
                (0 until layout.lineCount - 1).forEach { line ->
                    assertEquals("$name at $width dp, line $line", ' ', name[layout.getLineEnd(line) - 1])
                }
            }
        }
    }

    @Test
    fun `halvesMirrorInRightToLeftLayouts`() {
        setPairs(layoutDirection = LayoutDirection.Rtl)

        assertTrue(bounds("Unseen").left > bounds("Seen").right)
    }

    @Test
    fun `aFocusedHalfHasThePrimaryOutline`() {
        lateinit var inputModeManager: InputModeManager
        var primary = Color.Unspecified
        composeRule.setContent {
            TachiyomiPreviewTheme {
                inputModeManager = LocalInputModeManager.current
                primary = MaterialTheme.colorScheme.primary
                Box { FilterPair(half("Unseen"), half("Seen"), state, { changes += it }) }
            }
        }
        // A clickable control does not take focus in touch mode.
        composeRule.runOnIdle { inputModeManager.requestInputMode(InputMode.Keyboard) }

        listOf(TriState.DISABLED, TriState.ENABLED_IS).forEach { shown ->
            state = shown
            halfNode("Seen").requestFocus()
            composeRule.waitForIdle()
            assertNotEquals("inner edge without focus", primary.toArgb(), edgeColor("Unseen"))

            halfNode("Unseen").requestFocus()
            composeRule.waitForIdle()
            assertEquals("inner edge with focus", primary.toArgb(), edgeColor("Unseen"))
        }
    }

    /** The second pixel row, which only the 2 dp outline covers. */
    private fun edgeColor(name: String): Int {
        val pixels = halfNode(name).captureToImage().toPixelMap()
        return pixels[pixels.width / 2, 1].toArgb()
    }
}
