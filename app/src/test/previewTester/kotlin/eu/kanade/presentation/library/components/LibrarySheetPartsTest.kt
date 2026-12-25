package eu.kanade.presentation.library.components

import android.app.Application
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalInputModeManager
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.requestFocus
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import eu.kanade.domain.base.BasePreferences
import eu.kanade.domain.ui.UiPreferences
import eu.kanade.presentation.components.CoverStrip
import eu.kanade.presentation.components.CoverStripItem
import eu.kanade.presentation.components.FilterRow3
import eu.kanade.presentation.components.SheetLineHeader
import eu.kanade.presentation.theme.TachiyomiPreviewTheme
import eu.kanade.tachiyomi.di.AppGraph
import eu.kanade.tachiyomi.di.AppGraphHolder
import eu.kanade.tachiyomi.ui.updates.InMemoryPreferenceStore
import io.mockk.every
import io.mockk.mockk
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import tachiyomi.core.common.preference.TriState

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [34], qualifiers = "w411dp-h891dp-mdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class LibrarySheetPartsTest {

    private companion object {
        const val TITLES_SHOWN = "9 of 48 titles shown"
    }

    @get:Rule
    val composeRule = createComposeRule()

    private var previousGraph: AppGraph? = null

    private var widthDp by mutableIntStateOf(411)
    private var fontScale by mutableStateOf(1f)
    private var layoutDirection by mutableStateOf(LayoutDirection.Ltr)
    private var primary = Color.Unspecified

    @Before
    fun setUp() {
        previousGraph = AppGraphHolder.graphOrNull
        val basePreferences = BasePreferences(RuntimeEnvironment.getApplication(), InMemoryPreferenceStore())
        AppGraphHolder.graph = mockk<AppGraph>(relaxed = true) {
            every { this@mockk.basePreferences } returns basePreferences
            every { uiPreferences } returns UiPreferences(InMemoryPreferenceStore())
        }
    }

    @After
    fun tearDown() {
        AppGraphHolder.graphOrNull = previousGraph
    }

    /** One pixel is one dp, because the screen is mdpi. */
    private fun setSheet(content: @Composable () -> Unit) {
        composeRule.setContent {
            TachiyomiPreviewTheme {
                primary = MaterialTheme.colorScheme.primary
                CompositionLocalProvider(
                    LocalDensity provides Density(LocalDensity.current.density, fontScale),
                    LocalLayoutDirection provides layoutDirection,
                ) {
                    Column(Modifier.width(widthDp.dp)) { content() }
                }
            }
        }
        composeRule.waitForIdle()
    }

    private var filter by mutableStateOf(TriState.DISABLED)
    private val changes = mutableListOf<TriState>()

    private fun setFilterRow(locked: Boolean = false) = setSheet {
        FilterRow3(
            icon = Icons.Outlined.Visibility,
            name = "Unread",
            state = filter,
            onStateChange = if (locked) {
                null
            } else {
                { choice ->
                    changes += choice
                    filter = choice
                }
            },
        )
    }

    private fun word(text: String) = composeRule.onNode(hasText(text))

    private fun wordBounds(text: String): Rect = word(text).fetchSemanticsNode().boundsInRoot

    private fun group(): Rect =
        composeRule.onNode(hasContentDescription("Unread")).fetchSemanticsNode().boundsInRoot

    @Test
    fun `eachWordCallsBackAlsoAtItsCorner`() {
        setFilterRow()

        word("Only").performTouchInput { click(Offset(1f, 1f)) }
        word("Hide").performTouchInput { click(Offset(width - 1f, height - 1f)) }
        word("Any").performTouchInput { click(Offset(1f, height - 1f)) }

        assertEquals(listOf(TriState.ENABLED_IS, TriState.ENABLED_NOT, TriState.DISABLED), changes)
    }

    @Test
    fun `nameAndIconTakeNoTap`() {
        setFilterRow()
        val middle = group().center.y

        // The icon starts at 24 dp and the name at 60 dp.
        composeRule.onRoot().performTouchInput {
            click(Offset(36f, middle))
            click(Offset(70f, middle))
        }
        composeRule.waitForIdle()

        assertEquals(emptyList<TriState>(), changes)
    }

    @Test
    fun `lockedRowIsDisabledWithOnlySelected`() {
        filter = TriState.ENABLED_IS
        setFilterRow(locked = true)

        word("Any").assertIsNotSelected().assertIsNotEnabled()
        word("Only").assertIsSelected().assertIsNotEnabled()
        word("Hide").assertIsNotSelected().assertIsNotEnabled()
    }

    @Test
    fun `wordsAreAtLeast48Dp`() {
        setFilterRow()

        listOf(1f, 2f).forEach { scale ->
            fontScale = scale
            composeRule.waitForIdle()

            listOf("Any", "Only", "Hide").forEach { name ->
                assertTrue("width of $name at $scale", wordBounds(name).width >= 48f)
                assertTrue("height of $name at $scale", wordBounds(name).height >= 48f)
            }
        }
    }

    @Test
    fun `wordsAreBesideAt10And12AndBelowFrom13`() {
        setFilterRow()

        listOf(1f, 1.2f).forEach { scale ->
            fontScale = scale
            composeRule.waitForIdle()

            assertEquals("the words share the line at $scale", 0f, group().top, 0f)
            assertEquals("the words end at the padding at $scale", 411f - 24f, group().right, 0f)
        }
        listOf(1.3f, 2f).forEach { scale ->
            fontScale = scale
            composeRule.waitForIdle()

            assertTrue("the words are below the name at $scale", group().top >= 32f)
            assertEquals("the words start under the name at $scale", 60f, group().left, 0f)
            assertEquals("the words fill the line at $scale", 411f - 24f, group().right, 0f)
        }
    }

    @Test
    fun `wordsGoBelowWhenTheNameHasLessThan96Dp`() {
        setFilterRow()
        // Two paddings, the gap, the icon, its gap and 96 dp of name stay beside the words.
        val needed = group().width.toInt() + 48 + 12 + 36 + 96

        widthDp = needed
        composeRule.waitForIdle()
        assertEquals("beside at $needed dp", 0f, group().top, 0f)

        widthDp = needed - 2
        composeRule.waitForIdle()
        assertTrue("below at ${needed - 2} dp", group().top >= 32f)
    }

    @Test
    fun `rowMirrorsInRtl`() {
        layoutDirection = LayoutDirection.Rtl
        setFilterRow()

        assertEquals("the words are at the left end", 24f, group().left, 0f)
        assertTrue("Any is the first word", wordBounds("Any").left > wordBounds("Hide").left)

        fontScale = 1.3f
        composeRule.waitForIdle()
        assertEquals("the words keep the indent at the right", 411f - 60f, group().right, 0f)
    }

    @Test
    fun `focusedWordHasAPrimaryOutline`() {
        lateinit var inputModeManager: InputModeManager
        setSheet {
            inputModeManager = LocalInputModeManager.current
            FilterRow3(icon = Icons.Outlined.Visibility, name = "Unread", state = filter, onStateChange = {})
        }
        // A clickable control does not take focus in touch mode.
        composeRule.runOnIdle { inputModeManager.requestInputMode(InputMode.Keyboard) }

        listOf(TriState.DISABLED, TriState.ENABLED_IS).forEach { shown ->
            filter = shown
            word("Any").requestFocus()
            composeRule.waitForIdle()
            assertNotEquals("outline without focus", primary.toArgb(), edgeColor("Only"))

            word("Only").requestFocus()
            composeRule.waitForIdle()
            assertEquals("outline with focus", primary.toArgb(), edgeColor("Only"))
        }
    }

    private var resets = 0

    private fun setHeader() = setSheet {
        SheetLineHeader(text = TITLES_SHOWN, onReset = { resets++ })
    }

    private fun textLayout(text: String): TextLayoutResult {
        val results = mutableListOf<TextLayoutResult>()
        word(text).fetchSemanticsNode().config[SemanticsActions.GetTextLayoutResult].action?.invoke(results)
        return results.single()
    }

    @Test
    fun `resetIsBesideAt10On411`() {
        setHeader()
        val line = wordBounds(TITLES_SHOWN)
        val reset = wordBounds("Reset")

        assertTrue("Reset is after the line", reset.left > line.right)
        assertTrue("Reset shares the line", reset.top < line.bottom && line.top < reset.bottom)
        word("Reset").performClick()
        assertEquals(1, resets)
    }

    @Test
    fun `resetIsBelowAt20On320WithoutEllipsisOrOverlap`() {
        widthDp = 320
        fontScale = 2f
        var onSurfaceVariant = Color.Unspecified
        var bodyMedium = TextStyle.Default
        setSheet {
            onSurfaceVariant = MaterialTheme.colorScheme.onSurfaceVariant
            bodyMedium = MaterialTheme.typography.bodyMedium
            SheetLineHeader(text = TITLES_SHOWN, onReset = {})
        }

        assertTrue("Reset is below the line", wordBounds("Reset").top >= wordBounds(TITLES_SHOWN).bottom)
        val layout = textLayout(TITLES_SHOWN)
        assertEquals(2f, layout.layoutInput.density.fontScale, 0f)
        assertEquals(onSurfaceVariant, layout.layoutInput.style.color)
        assertEquals(bodyMedium.fontSize, layout.layoutInput.style.fontSize)
        assertTrue("no ellipsis", (0 until layout.lineCount).none { layout.isLineEllipsized(it) })
        assertFalse("no cut", layout.didOverflowHeight)
    }

    private val longTitle = "A very long title of an entry that keeps going ".repeat(3).take(120)

    private fun strip(title: String, reason: String) = listOf(CoverStripItem(1, null, title, reason))

    private fun stripItem(title: String): Rect = wordBounds(title)

    @Test
    fun `longTitleStaysOnOneLine`() {
        setSheet { CoverStrip(strip(longTitle, "today")) }

        val layout = composeRule.onNode(hasText(longTitle), useUnmergedTree = true).fetchSemanticsNode()
        val results = mutableListOf<TextLayoutResult>()
        layout.config[SemanticsActions.GetTextLayoutResult].action?.invoke(results)
        assertEquals(1, results.single().lineCount)
        assertEquals("the item keeps its width", 72f, stripItem(longTitle).width, 0f)
    }

    @Test
    fun `emptyReasonKeepsTheHeight`() {
        var reason by mutableStateOf("today")
        setSheet { CoverStrip(strip("Salt", reason)) }
        val height = stripItem("Salt").height

        reason = ""
        composeRule.waitForIdle()

        assertEquals(height, stripItem("Salt").height, 0f)
    }

    /** The second pixel row of the key, which only the 2 dp outline covers. */
    private fun edgeColor(name: String): Int {
        val pixels = word(name).captureToImage().toPixelMap()
        return pixels[pixels.width / 2, 7].toArgb()
    }
}
