package eu.kanade.presentation.components

import tachiyomi.core.common.preference.TriState

import android.app.Application
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PixelMap
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.input.InputMode
import androidx.compose.ui.input.InputModeManager
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalInputModeManager
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.requestFocus
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import eu.kanade.domain.base.BasePreferences
import eu.kanade.domain.ui.UiPreferences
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

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [34], qualifiers = "w411dp-h891dp-mdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class SheetMarkRowTest {

    @get:Rule
    val composeRule = createComposeRule()

    private var previousGraph: AppGraph? = null

    private var widthDp by mutableIntStateOf(411)
    private var fontScale by mutableStateOf(1f)
    private var layoutDirection by mutableStateOf(LayoutDirection.Ltr)
    private var primary = Color.Unspecified
    private var surface = Color.Unspecified
    private var secondaryContainer = Color.Unspecified
    private var onSecondaryContainer = Color.Unspecified

    private val squareIcon = ImageVector.Builder(
        name = "Square",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f,
    ).apply {
        path(fill = SolidColor(Color.Black)) {
            moveTo(0f, 0f)
            lineTo(24f, 0f)
            lineTo(24f, 24f)
            lineTo(0f, 24f)
            close()
        }
    }.build()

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
                surface = MaterialTheme.colorScheme.surfaceContainer
                secondaryContainer = MaterialTheme.colorScheme.secondaryContainer
                onSecondaryContainer = MaterialTheme.colorScheme.onSecondaryContainer
                CompositionLocalProvider(
                    LocalDensity provides Density(LocalDensity.current.density, fontScale),
                    LocalLayoutDirection provides layoutDirection,
                ) {
                    Surface(color = MaterialTheme.colorScheme.surfaceContainer) {
                        Column(Modifier.requiredWidth(widthDp.dp)) { content() }
                    }
                }
            }
        }
        composeRule.waitForIdle()
    }

    private fun rowNode(text: String) = composeRule.onNode(hasText(text) and (isToggleable() or isSelectable()))

    private fun bounds(text: String) = rowNode(text).fetchSemanticsNode().boundsInRoot

    private fun height(text: String) = bounds(text).let { it.bottom - it.top }

    private fun chosenPillSides(text: String): Pair<Int, Int> {
        val pixels = rowNode(text).captureToImage().toPixelMap()
        val y = pixels.height / 2
        var first = -1
        var last = -1
        for (x in 0 until pixels.width) {
            if (isPrimary(pixels[x, y])) {
                if (first < 0) first = x
                last = x
            }
        }
        return first to last
    }

    /** A 1 dp outline on the pill curve is antialiased over the pill fill. */
    private fun isPrimary(color: Color): Boolean =
        kotlin.math.abs(color.red - primary.red) +
            kotlin.math.abs(color.green - primary.green) +
            kotlin.math.abs(color.blue - primary.blue) < 0.25f

    private fun iconLeftInRow(text: String, background: Color): Int {
        val pixels = rowNode(text).captureToImage().toPixelMap()
        val y = pixels.height / 2
        return (16 until 60).first { x -> pixels[x, y].toArgb() != background.toArgb() }
    }

    @Test
    fun `chosenPillIs12DpFromBothSides`() {
        setSheet {
            SheetCheckRow(
                icon = SheetRowIcon(squareIcon),
                text = SheetRowText("Unread"),
                state = ToggleableState.On,
                otherTexts = emptyList(),
                onClick = {},
            )
        }

        listOf(320, 411).forEach { width ->
            widthDp = width
            composeRule.waitForIdle()
            val (first, last) = chosenPillSides("Unread")
            assertEquals("left edge at $width dp", 12, first)
            assertEquals("right edge at $width dp", width - 13, last)
        }
    }

    @Test
    fun `textStartsAtTheSamePlaceOnAndOff`() {
        var chosen by mutableStateOf(true)
        setSheet {
            if (chosen) {
                SheetChoiceRow(
                    icon = SheetRowIcon(squareIcon),
                    text = SheetRowText("Name"),
                    chosen = true,
                    otherTexts = emptyList(),
                    actionLabel = "reverse",
                    onClick = {},
                )
            } else {
                SheetChoiceRow(
                    icon = SheetRowIcon(squareIcon),
                    text = SheetRowText("Name"),
                    chosen = false,
                    otherTexts = emptyList(),
                    actionLabel = "reverse",
                    onClick = {},
                )
            }
        }

        fun assertPlaces(case: String, background: Color) {
            composeRule.waitForIdle()
            val name = composeRule.onNode(hasText("Name"), useUnmergedTree = true)
                .fetchSemanticsNode().boundsInRoot
            val row = bounds("Name")
            assertEquals("name left at $case", 60f, name.left - row.left, 1f)
            assertEquals("icon left at $case", 24, iconLeftInRow("Name", background))
        }
        assertPlaces("chosen", secondaryContainer)
        chosen = false
        assertPlaces("off", surface)
    }

    @Test
    fun `chosenRowsHaveThreeDpBetween`() {
        setSheet {
            Column(verticalArrangement = Arrangement.spacedBy(SheetRowGap)) {
                SheetCheckRow(
                    icon = null,
                    text = SheetRowText("Unread"),
                    state = ToggleableState.On,
                    otherTexts = emptyList(),
                    onClick = {},
                )
                SheetCheckRow(
                    icon = null,
                    text = SheetRowText("Started"),
                    state = ToggleableState.On,
                    otherTexts = emptyList(),
                    onClick = {},
                )
            }
        }

        val rows = composeRule.onAllNodes(isToggleable()).fetchSemanticsNodes()
            .map { it.boundsInRoot }
            .sortedBy { it.top }
        assertEquals(2, rows.size)
        assertEquals(3f, rows[1].top - rows[0].bottom, 0f)
    }

    @Test
    fun `switchAndLockedRowsHaveNoPill`() {
        setSheet {
            Column {
                SheetToggleRow(icon = null, name = "Downloaded", checked = true, onToggle = {})
                SheetCheckRow(
                    icon = null,
                    text = SheetRowText("Started"),
                    state = ToggleableState.On,
                    otherTexts = emptyList(),
                    onClick = null,
                )
            }
        }

        listOf(320, 411).forEach { width ->
            widthDp = width
            composeRule.waitForIdle()
            listOf("Downloaded", "Started").forEach { name ->
                val pixels = rowNode(name).captureToImage().toPixelMap()
                assertNotEquals(
                    "$name fill at $width dp",
                    secondaryContainer.toArgb(),
                    pixels[pixels.width / 2, 3].toArgb(),
                )
                assertFalse("$name outline at $width dp", isPrimary(pixels[12, pixels.height / 2]))
            }
        }
    }

    @Test
    fun `rowTakesATapAtEachPlace`() {
        var taps = 0
        setSheet {
            SheetCheckRow(
                icon = SheetRowIcon(squareIcon),
                text = SheetRowText("Unread"),
                state = ToggleableState.On,
                otherTexts = emptyList(),
                onClick = { taps++ },
            )
        }

        val row = rowNode("Unread")
        val rowBounds = row.fetchSemanticsNode().boundsInRoot
        val nameBounds = composeRule.onNode(hasText("Unread"), useUnmergedTree = true)
            .fetchSemanticsNode().boundsInRoot
        row.performTouchInput { click(Offset(34f, height / 2f)) }
        row.performTouchInput { click(Offset(nameBounds.left - rowBounds.left + 4f, height / 2f)) }
        row.performTouchInput { click(Offset(rowBounds.width - 36f, height / 2f)) }
        row.performTouchInput { click(Offset(1f, 1f)) }
        row.performTouchInput { click(Offset(rowBounds.width - 1f, rowBounds.height - 1f)) }
        composeRule.runOnIdle { assertEquals(5, taps) }
    }

    @Test
    fun `rowIsAtLeast48DpHigh`() {
        setSheet {
            SheetCheckRow(
                icon = null,
                text = SheetRowText("Unread", "Tap again: Read"),
                state = ToggleableState.On,
                otherTexts = emptyList(),
                onClick = {},
            )
        }

        listOf(1f, 1.3f, 2f).forEach { scale ->
            fontScale = scale
            composeRule.waitForIdle()
            assertTrue("height at $scale: ${height("Unread")}", height("Unread") >= 48f)
        }
        fontScale = 1f
        composeRule.waitForIdle()
        assertEquals(48f, height("Unread"), 0.5f)
    }

    @Test
    fun `rowKeepsItsHeightForEachText`() {
        val texts = listOf(
            SheetRowText("Unread"),
            SheetRowText("Unread", "Tap again: Read"),
            SheetRowText("Read", "Tap again: off"),
        )
        var text by mutableStateOf(texts[0])
        var state by mutableStateOf(ToggleableState.Off)
        var others by mutableStateOf(emptyList<SheetRowText>())
        setSheet {
            SheetCheckRow(
                icon = null,
                text = text,
                state = state,
                otherTexts = others,
                onClick = {},
            )
        }

        listOf(320 to 1f, 390 to 1f, 390 to 1.3f, 390 to 2f).forEach { (width, scale) ->
            widthDp = width
            fontScale = scale
            val heights = texts.mapIndexed { index, shown ->
                text = shown
                state = if (index == 0) ToggleableState.Off else ToggleableState.On
                others = texts - shown
                composeRule.waitForIdle()
                height(shown.name)
            }
            assertEquals("heights at $width dp and $scale: $heights", 1, heights.distinct().size)
        }
    }

    private var checkText by mutableStateOf(SheetRowText("Unread"))
    private var checkOtherTexts by mutableStateOf(emptyList<SheetRowText>())
    private var checkState by mutableStateOf(ToggleableState.Off)
    private var checkLocked by mutableStateOf(false)
    private var checkTaps = 0

    private fun setCheckRow(
        text: SheetRowText = SheetRowText("Unread"),
        state: ToggleableState = ToggleableState.Off,
        otherTexts: List<SheetRowText> = emptyList(),
        locked: Boolean = false,
    ) {
        checkText = text
        checkState = state
        checkOtherTexts = otherTexts
        checkLocked = locked
        setSheet {
            SheetCheckRow(
                icon = SheetRowIcon(squareIcon),
                text = checkText,
                state = checkState,
                otherTexts = checkOtherTexts,
                onClick = if (checkLocked) {
                    null
                } else {
                    { checkTaps++ }
                },
            )
        }
    }

    private fun checkRow() = composeRule.onNode(isToggleable())

    @Test
    fun `checkRowIsOneCheckbox`() {
        setCheckRow(
            text = SheetRowText("Unread", "Tap again: Read"),
            state = ToggleableState.On,
            otherTexts = listOf(SheetRowText("Read", "Tap again: off")),
        )

        composeRule.onAllNodes(isToggleable()).assertCountEquals(1)
        checkRow()
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Checkbox))
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "On"))
            .assert(hasText("Unread"))
            .assert(hasText("Tap again: Read"))
        composeRule.onAllNodes(hasText("Read"), useUnmergedTree = true).assertCountEquals(0)
        composeRule.onAllNodes(hasText("Tap again: off"), useUnmergedTree = true).assertCountEquals(0)
    }

    @Test
    fun `dashRowIsPartlyChecked`() {
        setCheckRow(text = SheetRowText("Anime and manga differ"), state = ToggleableState.Indeterminate)

        checkRow().assert(
            SemanticsMatcher.expectValue(SemanticsProperties.ToggleableState, ToggleableState.Indeterminate),
        )
        checkRow().assert(SemanticsMatcher.keyNotDefined(SemanticsProperties.StateDescription))
        val pixels = checkRow().captureToImage().toPixelMap()
        assertTrue("pill outline", isPrimary(pixels[12, pixels.height / 2]))
    }

    @Test
    fun `lockedRowIsDisabledAndTakesNoTap`() {
        setCheckRow(state = ToggleableState.On, locked = true)

        checkRow().assertIsNotEnabled().assertIsOn()
        checkRow().performClick()
        composeRule.runOnIdle { assertEquals(0, checkTaps) }
    }

    @Test
    fun `toggleRowIsOneSwitch`() {
        var toggles = 0
        setSheet {
            SheetToggleRow(
                icon = SheetRowIcon(squareIcon),
                name = "Downloaded",
                checked = false,
                onToggle = { toggles++ },
            )
        }

        composeRule.onAllNodes(isToggleable()).assertCountEquals(1)
        val row = rowNode("Downloaded")
        row.assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Switch))
            .assert(hasText("Downloaded"))
        val rowBounds = row.fetchSemanticsNode().boundsInRoot
        val nameBounds = composeRule.onNode(hasText("Downloaded"), useUnmergedTree = true)
            .fetchSemanticsNode().boundsInRoot
        row.performTouchInput {
            click(Offset(nameBounds.left - rowBounds.left + 4f, rowBounds.height / 2f))
        }
        row.performTouchInput { click(Offset(rowBounds.width - 40f, rowBounds.height / 2f)) }
        composeRule.runOnIdle { assertEquals(2, toggles) }
    }

    @Test
    fun `opposite icon replaces the crossed-out icon`() {
        var state by mutableStateOf(TriState.ENABLED_NOT)
        var taps = 0
        setSheet {
            SheetFilterRow(
                icon = SheetRowIcon(squareIcon, crossedOut = true),
                offName = "Unseen",
                onName = "Unseen",
                oppositeName = "Seen",
                state = state,
                onClick = { taps++ },
                oppositeIcon = SheetRowIcon(squareIcon, crossedOut = false),
            )
        }
        rowNode("Seen").performClick()
        assertEquals(1, taps)
        state = TriState.ENABLED_IS
        composeRule.waitForIdle()
        rowNode("Unseen").performClick()
        assertEquals(2, taps)
    }

    @Test
    fun `rowMirrorsInRtl`() {
        layoutDirection = LayoutDirection.Rtl
        widthDp = 411
        setSheet {
            Column(verticalArrangement = Arrangement.spacedBy(SheetRowGap)) {
                SheetCheckRow(
                    icon = SheetRowIcon(squareIcon),
                    text = SheetRowText("Unread"),
                    state = ToggleableState.On,
                    otherTexts = emptyList(),
                    onClick = {},
                )
                SheetToggleRow(
                    icon = null,
                    name = "Downloaded",
                    checked = true,
                    onToggle = {},
                )
            }
        }

        val name = composeRule.onNode(hasText("Unread"), useUnmergedTree = true)
            .fetchSemanticsNode().boundsInRoot
        assertEquals(411f - 60f, name.right, 1f)
        val checkPixels = rowNode("Unread").captureToImage().toPixelMap()
        fun hasColor(pixels: PixelMap, color: Int, range: IntRange) = range.any { x ->
            (0 until pixels.height).any { y -> pixels[x, y].toArgb() == color }
        }
        assertTrue("check mark is not at the left", hasColor(checkPixels, onSecondaryContainer.toArgb(), 24..48))
        val togglePixels = rowNode("Downloaded").captureToImage().toPixelMap()
        val mid = togglePixels.width / 2
        assertTrue("switch is not in the left half", hasColor(togglePixels, primary.toArgb(), 0 until mid))
        assertTrue(
            "switch is in the right half",
            !hasColor(togglePixels, primary.toArgb(), mid until togglePixels.width),
        )
    }

    @Test
    fun `focusedRowHasATwoDpOutline`() {
        lateinit var inputModeManager: InputModeManager
        setSheet {
            inputModeManager = LocalInputModeManager.current
            Column(verticalArrangement = Arrangement.spacedBy(SheetRowGap)) {
                SheetCheckRow(
                    icon = null,
                    text = SheetRowText("Unread"),
                    state = ToggleableState.Off,
                    otherTexts = emptyList(),
                    onClick = {},
                )
                SheetChoiceRow(
                    icon = null,
                    text = SheetRowText("Name"),
                    chosen = true,
                    otherTexts = emptyList(),
                    actionLabel = "reverse",
                    onClick = {},
                )
                SheetToggleRow(icon = null, name = "Local", checked = false, onToggle = {})
            }
        }
        composeRule.runOnIdle { inputModeManager.requestInputMode(InputMode.Keyboard) }
        fun topRow(text: String): Int {
            val pixels = rowNode(text).captureToImage().toPixelMap()
            return pixels[pixels.width / 2, 1].toArgb()
        }

        listOf("Unread", "Name", "Local").forEachIndexed { index, text ->
            rowNode(text).requestFocus()
            composeRule.waitForIdle()
            assertEquals("$text focused outline", primary.toArgb(), topRow(text))
            if (index > 0) {
                val previous = listOf("Unread", "Name", "Local")[index - 1]
                assertNotEquals("$previous unfocused outline", primary.toArgb(), topRow(previous))
            }
        }

        rowNode("Unread").requestFocus()
        composeRule.waitForIdle()
        assertNotEquals("Local unfocused outline", primary.toArgb(), topRow("Local"))
    }
}
