package eu.kanade.presentation.library.components

import android.app.Application
import android.view.accessibility.AccessibilityManager
import android.view.accessibility.AccessibilityNodeInfo
import android.view.accessibility.AccessibilityNodeProvider
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.foundation.pager.rememberPagerState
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
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.click
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasAnyDescendant
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.requestFocus
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.toSize
import eu.kanade.domain.base.BasePreferences
import eu.kanade.domain.ui.UiPreferences
import eu.kanade.presentation.components.CoverStrip
import eu.kanade.presentation.components.CoverStripItem
import eu.kanade.presentation.components.FilterCheckRow
import eu.kanade.presentation.components.FilterCheckText
import eu.kanade.presentation.components.FilterRow3
import eu.kanade.presentation.components.SheetLineHeader
import eu.kanade.presentation.components.SortChoice
import eu.kanade.presentation.components.SortChoiceList
import eu.kanade.presentation.components.TabbedSettingsSheetContent
import eu.kanade.presentation.theme.TachiyomiPreviewTheme
import eu.kanade.tachiyomi.di.AppGraph
import eu.kanade.tachiyomi.di.AppGraphHolder
import eu.kanade.tachiyomi.ui.updates.InMemoryPreferenceStore
import io.mockk.every
import io.mockk.mockk
import kotlinx.collections.immutable.persistentListOf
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
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import tachiyomi.core.common.preference.TriState
import tachiyomi.domain.library.model.LibraryDisplayMode
import tachiyomi.domain.library.service.LibraryPreferences
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [34], qualifiers = "w411dp-h891dp-mdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class LibrarySheetPartsTest {

    private companion object {
        const val TITLES_SHOWN = "9 of 48 titles shown"
        const val REVERSE = "reverse the order"
        const val SHUFFLE = "Shuffle again"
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
                    Column(Modifier.requiredWidth(widthDp.dp)) { content() }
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
    fun `wordsFitOnOneLineAt320DpAndScale20`() {
        widthDp = 320
        fontScale = 2f
        setFilterRow()

        listOf("Any", "Only", "Hide").forEach { name ->
            assertEquals("$name on one line at 320 dp and scale 2.0", 1, textLayout(name).lineCount)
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

    private var selected by mutableIntStateOf(5)
    private var descending by mutableStateOf(false)
    private var choices by mutableStateOf(sortChoices())
    private val picked = mutableListOf<Int>()

    private fun sortChoices(): List<SortChoice<Int>> {
        fun choice(value: Int, name: String, ascending: String, descending: String) =
            SortChoice(value, name, Icons.Outlined.Visibility, ascending, descending, REVERSE)
        fun date(value: Int, name: String) = choice(value, name, "Oldest first", "Newest first")
        fun count(value: Int, name: String) = choice(value, name, "Fewest first", "Most first")
        return listOf(
            date(0, "Last read"),
            count(1, "Unread count"),
            date(2, "Latest chapter"),
            date(3, "Chapter fetch date"),
            date(4, "Last manga update"),
            choice(5, "Name", "A to Z", "Z to A"),
            count(6, "Total chapters"),
            date(7, "Date added"),
            choice(8, "Tracker score", "Lowest first", "Highest first"),
            choice(9, "Random", SHUFFLE, SHUFFLE)
                .copy(actionLabel = "shuffle again", readSecondLine = false),
        )
    }

    private fun setSortList() = setSheet {
        SortChoiceList(
            label = "Sort by",
            choices = choices,
            selected = selected,
            descending = descending,
            onSelect = { picked += it },
        )
    }

    private fun choiceNode(name: String) =
        composeRule.onNode(hasText(name) and SemanticsMatcher.keyIsDefined(SemanticsProperties.Selected))

    /** The place and size of each choice, also outside the screen. */
    private fun choiceBounds(): List<Rect> = choices.map { choice ->
        val node = choiceNode(choice.name).fetchSemanticsNode()
        Rect(node.positionInRoot, node.size.toSize())
    }

    private fun columns(): Int = choiceBounds().map { it.left }.distinct().size

    private fun assertNoTextIsCut(case: String) {
        val texts = composeRule
            .onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsActions.GetTextLayoutResult), useUnmergedTree = true)
            .fetchSemanticsNodes()
        assertTrue("texts at $case", texts.size >= choices.size)
        texts.forEach { node ->
            val results = mutableListOf<TextLayoutResult>()
            node.config[SemanticsActions.GetTextLayoutResult].action?.invoke(results)
            val layout = results.single()
            val text = layout.layoutInput.text
            assertFalse("$text is cut at the bottom at $case", layout.didOverflowHeight)
            assertTrue(
                "$text is cut at the side at $case",
                layout.multiParagraph.minIntrinsicWidth <= layout.size.width + 1f,
            )
            (0 until layout.lineCount - 1).forEach { line ->
                assertEquals("$text breaks inside a word at $case", ' ', text[layout.getLineEnd(line) - 1])
            }
        }
    }

    @Test
    fun `choosingEachSortMovesNoRow`() {
        setSortList()

        listOf(320, 390, 411).forEach { width ->
            widthDp = width
            selected = 5
            composeRule.waitForIdle()
            val expected = choiceBounds()

            choices.indices.forEach { index ->
                listOf(false, true).forEach { down ->
                    selected = index
                    descending = down
                    composeRule.waitForIdle()

                    assertEquals("choice $index at $width dp, descending $down", expected, choiceBounds())
                }
            }
        }
    }

    @Test
    fun `first sort row keeps its place when the sort reason changes`() {
        var reason by mutableStateOf<SortReason>(SortReason.Date(0))
        setSheet {
            LibrarySortPage(
                strip = listOf(LibraryStripItem(1L, "cover", "Salt", reason)),
                choices = choices,
                selected = selected,
                descending = descending,
                resetEnabled = true,
                onReset = {},
                onSelect = {},
            )
        }
        val expectedTop = choiceBounds().first().top

        val cases = listOf(SortReason.Date(0) to 0, SortReason.None to 5, SortReason.Score(7.5) to 8)
        cases.forEach { (newReason, choice) ->
            reason = newReason
            selected = choice
            composeRule.waitForIdle()

            assertEquals("first row top for $newReason", expectedTop, choiceBounds().first().top, 0f)
        }
    }

    @Test
    fun `columnsFollowScaleAndWidth`() {
        setSortList()
        val cases = listOf(
            Triple(390, 1f, 2),
            Triple(390, 1.3f, 2),
            Triple(320, 1f, 2),
            Triple(320, 1.8f, 1),
            Triple(390, 1.8f, 1),
            Triple(411, 1.8f, 1),
            Triple(800, 1.8f, 1),
        )

        cases.forEach { (width, scale, expected) ->
            widthDp = width
            fontScale = scale
            listOf(false, true).forEach { down ->
                descending = down
                choices.indices.forEach { index ->
                    selected = index
                    composeRule.waitForIdle()

                    val case = "$width dp, scale $scale, descending $down, choice $index"
                    assertEquals("columns at $case", expected, columns())
                    assertNoTextIsCut(case)
                }
            }
        }
    }

    @Test
    fun `oneWordThatDoesNotFitGivesOneColumnToTheWholeList`() {
        widthDp = 390
        choices = sortChoices().map { if (it.value == 7) it.copy(name = "Abcdefghijklmnopqrstuvwxyzabcd") else it }
        setSortList()

        assertEquals(1, columns())
        assertNoTextIsCut("a 30-letter word")
    }

    @Test
    fun `aLastSingleChoiceKeepsHalfTheWidth`() {
        choices = sortChoices().dropLast(1)
        setSortList()

        val bounds = choiceBounds()

        assertEquals(bounds.first().width, bounds.last().width, 1f)
        assertEquals(bounds.first().left, bounds.last().left, 0f)
        assertEquals("12 dp at the side", 12f, bounds.first().left, 0f)
        assertEquals("9 dp between the columns", 9f, bounds[1].left - bounds[0].right, 1f)
        assertEquals("4 dp between the rows", 4f, bounds[2].top - bounds[0].bottom, 0f)
        assertTrue("at least 54 dp high", bounds.all { it.height >= 54f })
    }

    @Test
    fun `theCornerOfAChoiceTakesTouch`() {
        setSortList()

        choiceNode("Last read").performTouchInput { click(Offset(1f, 1f)) }
        choiceNode("Unread count").performTouchInput { click(Offset(width - 1f, height - 1f)) }
        choiceNode("Name").performTouchInput { click(Offset(1f, height - 1f)) }

        assertEquals(listOf(0, 1, 5), picked)
    }

    @Test
    fun `germanWordsAreNotCutOn320`() {
        widthDp = 320
        choices = listOf(
            SortChoice(0, "Hochladedatum", Icons.Outlined.Visibility, "Älteste zuerst", "Neueste zuerst", REVERSE),
            SortChoice(1, "Titel", Icons.Outlined.Visibility, "A bis Z", "Z bis A", REVERSE),
        )
        selected = 0
        descending = true
        setSortList()

        assertEquals("columns at German, 320 dp", 1, columns())
        assertNoTextIsCut("German, 320 dp")
    }

    @Test
    fun `chosenChoiceSaysItsActionToAccessibility`() {
        val manager = RuntimeEnvironment.getApplication().getSystemService(AccessibilityManager::class.java)
        shadowOf(manager).setEnabled(true)
        var provider: AccessibilityNodeProvider? = null
        setSheet {
            provider = LocalView.current.accessibilityNodeProvider
            SortChoiceList(
                label = "Sort by",
                choices = choices,
                selected = selected,
                descending = descending,
                onSelect = { picked += it },
            )
        }

        choiceNode("Name").assertIsSelected().assert(hasText("A to Z"))
        choiceNode("Last read").assertIsNotSelected()
        composeRule.onNode(hasContentDescription("Sort by"))
            .assert(SemanticsMatcher.keyIsDefined(SemanticsProperties.SelectableGroup))
        composeRule.onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsProperties.Role)).assertCountEquals(0)

        val node = choiceNode("Name").fetchSemanticsNode()
        val info = provider?.createAccessibilityNodeInfo(node.id)
        assertTrue("no accessibility node", info != null)
        val click = info!!.actionList.singleOrNull { it.id == AccessibilityNodeInfo.ACTION_CLICK }
        assertEquals(REVERSE, click?.label)
        provider?.performAction(node.id, AccessibilityNodeInfo.ACTION_CLICK, null)
        composeRule.waitForIdle()
        assertEquals(listOf(5), picked)
    }

    @Test
    fun `secondShuffleLineIsNotReadTwice`() {
        selected = 9
        setSortList()

        composeRule.onNode(hasText(SHUFFLE), useUnmergedTree = true).assertDoesNotExist()
        val node = choiceNode("Random").assertIsSelected().fetchSemanticsNode()
        assertEquals("shuffle again", node.config[SemanticsActions.OnClick].label)
    }

    @Test
    fun `checkMarkIsAtTheStartInRtl`() {
        setSortList()
        fun name() = composeRule.onNode(hasText("Name"), useUnmergedTree = true).fetchSemanticsNode().boundsInRoot

        // 9 dp of padding, the 20 dp icon and 8 dp come before the name.
        assertEquals(37f, name().left - choiceNode("Name").fetchSemanticsNode().boundsInRoot.left, 1f)
        layoutDirection = LayoutDirection.Rtl
        composeRule.waitForIdle()
        assertEquals(37f, choiceNode("Name").fetchSemanticsNode().boundsInRoot.right - name().right, 1f)
    }

    @Test
    fun `first choice of each row is at the right in RTL`() {
        layoutDirection = LayoutDirection.Rtl
        setSortList()

        choiceBounds().chunked(2).filter { it.size == 2 }
            .forEach { (first, second) ->
                assertTrue("first choice $first is right of $second", first.left > second.right)
            }
    }

    @Test
    fun `display switches are at the left in RTL`() {
        layoutDirection = LayoutDirection.Rtl
        val preferences = LibraryPreferences(InMemoryPreferenceStore())
        preferences.downloadBadge().set(true)
        setDisplayPage(preferences)

        val row = composeRule.onNode(isToggleable() and hasText("Downloaded")).fetchSemanticsNode().boundsInRoot
        assertTrue("switch row $row is left of the card", row.right <= cardBounds().left + 1f)
    }

    @Test
    fun `focusedChoiceHasAPrimaryOutline`() {
        lateinit var inputModeManager: InputModeManager
        setSheet {
            inputModeManager = LocalInputModeManager.current
            SortChoiceList(label = "Sort by", choices = choices, selected = 5, descending = false, onSelect = {})
        }
        // A clickable control does not take focus in touch mode.
        composeRule.runOnIdle { inputModeManager.requestInputMode(InputMode.Keyboard) }
        fun secondRow(name: String): Int {
            val pixels = choiceNode(name).captureToImage().toPixelMap()
            return pixels[pixels.width / 2, 1].toArgb()
        }

        // "Name" is the chosen one and has a 1 dp outline. Only the focus gives it the second pixel row.
        listOf("Name", "Total chapters").forEach { name ->
            choiceNode("Last read").requestFocus()
            composeRule.waitForIdle()
            assertNotEquals("$name without focus", primary.toArgb(), secondRow(name))

            choiceNode(name).requestFocus()
            composeRule.waitForIdle()
            assertEquals("$name with focus", primary.toArgb(), secondRow(name))
        }
    }

    @Test
    fun `switchNamesBreakOnlyAtSpacesAt14And15`() {
        setDisplayPage(LibraryPreferences(InMemoryPreferenceStore()))
        val names = listOf(
            "Downloaded",
            "Unread",
            "Local",
            "Language",
            "Continue button",
            "Category chips",
            "Item counts",
        )

        listOf(1.4f, 1.5f).forEach { scale ->
            fontScale = scale
            composeRule.waitForIdle()
            names.forEach { name ->
                val layout = textLayout(name)
                val text = layout.layoutInput.text.text
                (0 until layout.lineCount).forEach { line ->
                    val end = layout.getLineEnd(line)
                    assertTrue(
                        "$name at $scale line $line",
                        end == text.length || text[end - 1] == ' ' || text[end] == ' ',
                    )
                }
            }
        }
    }

    @Test
    fun `tabbedSheetKeepsTheTallestPageHeightOnEveryTab`() {
        val heights = listOf(100, 300, 200)
        setSheet {
            TabbedSettingsSheetContent(
                tabTitles = persistentListOf("Filter", "Sort", "Display"),
                pagerState = rememberPagerState { 3 },
                hasFooter = false,
                fixedHeight = true,
                largeTextLayout = true,
            ) { page ->
                Box(Modifier.fillMaxWidth().height(heights[page].dp).testTag("page$page"))
            }
        }
        fun pagerHeight(): Float {
            val pager = composeRule.onAllNodes(hasScrollAction()).fetchSemanticsNodes()
                .map { it.boundsInRoot }
                .filter { it.right - it.left > 300f }
                .minByOrNull { it.top }!!
            return pager.bottom - pager.top
        }

        listOf("Filter", "Sort", "Display").forEachIndexed { index, title ->
            if (index > 0) {
                composeRule.onNodeWithText(title).performClick()
                composeRule.waitForIdle()
            }
            assertEquals("page area on $title", 300f, pagerHeight(), 1f)
            assertEquals(
                "page $index box height",
                heights[index].toFloat(),
                (composeRule.onNodeWithTag("page$index").getUnclippedBoundsInRoot().let { it.bottom - it.top }).value,
                1f,
            )
        }
    }

    private fun setDisplayPage(preferences: LibraryPreferences) = setSheet {
        LibraryDisplayPage(
            libraryPreferences = preferences,
            displayMode = LibraryDisplayMode.CardGrid,
            portraitColumns = preferences.mangaPortraitColumns(),
            landscapeColumns = preferences.mangaLandscapeColumns(),
            unviewedName = "Unread",
            covers = listOf("cover"),
            onSelectDisplayMode = {},
            onReset = {},
        )
    }

    private fun cardBounds(): Rect = composeRule.onAllNodes(
        hasAnyDescendant(hasContentDescription("Downloaded")) and
            hasAnyDescendant(hasContentDescription("Local")),
        useUnmergedTree = true,
    ).fetchSemanticsNodes().map { it.boundsInRoot }
        .minByOrNull { (it.right - it.left) * (it.bottom - it.top) }!!

    private fun badgeBounds(name: String): Rect {
        val card = cardBounds()
        return composeRule.onAllNodes(hasContentDescription(name), useUnmergedTree = true).fetchSemanticsNodes()
            .map { it.boundsInRoot }
            .first { it.left >= card.left - 1f && it.right <= card.right + 1f && it.top >= card.top - 1f }
    }

    @Test
    fun `rowsAreBesideAt14AndBelowAt15On411`() {
        widthDp = 411
        val preferences = LibraryPreferences(InMemoryPreferenceStore())
        preferences.downloadBadge().set(true)
        setDisplayPage(preferences)
        val downloaded = composeRule.onNode(isToggleable() and hasText("Downloaded"))

        fontScale = 1.4f
        composeRule.waitForIdle()
        val card = cardBounds()
        val beside = downloaded.fetchSemanticsNode().boundsInRoot
        assertTrue(
            "beside at 1.4: row $beside card $card",
            beside.left >= card.right - 1f && beside.top < card.bottom,
        )

        fontScale = 1.5f
        composeRule.waitForIdle()
        val belowCard = cardBounds()
        val below = downloaded.fetchSemanticsNode().boundsInRoot
        assertTrue("below at 1.5: row $below card $belowCard", below.top >= belowCard.bottom + 11f)
    }

    @Test
    fun `badgesAreAtTheirCorners`() {
        val preferences = LibraryPreferences(InMemoryPreferenceStore())
        preferences.downloadBadge().set(true)
        setDisplayPage(preferences)

        val card = cardBounds()
        val downloaded = badgeBounds("Downloaded")
        val unviewed = badgeBounds("Unread")
        val local = badgeBounds("Local")
        assertEquals("downloaded and unviewed share the top", downloaded.top, unviewed.top, 1f)
        assertEquals("local shares the top", downloaded.top, local.top, 1f)
        assertTrue("downloaded before unviewed", downloaded.left < unviewed.left)
        assertTrue("local at the end", local.right > unviewed.right)
        assertTrue(
            "marks inside the card",
            downloaded.left >= card.left && local.right <= card.right + 1f,
        )
    }

    @Test
    fun `focusedSwitchHasAPrimaryOutline`() {
        lateinit var inputModeManager: InputModeManager
        val preferences = LibraryPreferences(InMemoryPreferenceStore())
        setSheet {
            inputModeManager = LocalInputModeManager.current
            LibraryDisplayPage(
                libraryPreferences = preferences,
                displayMode = LibraryDisplayMode.CardGrid,
                portraitColumns = preferences.mangaPortraitColumns(),
                landscapeColumns = preferences.mangaLandscapeColumns(),
                unviewedName = "Unread",
                covers = listOf("cover"),
                onSelectDisplayMode = {},
                onReset = {},
            )
        }
        // A toggleable control does not take focus in touch mode.
        composeRule.runOnIdle { inputModeManager.requestInputMode(InputMode.Keyboard) }
        val downloaded = composeRule.onNode(isToggleable() and hasText("Downloaded"))
        fun switchTopRow(): Int {
            val pixels = downloaded.captureToImage().toPixelMap()
            return pixels[pixels.width / 2, 1].toArgb()
        }

        downloaded.requestFocus()
        composeRule.waitForIdle()
        assertEquals("focused switch outline", primary.toArgb(), switchTopRow())

        composeRule.onNode(isToggleable() and hasText("Unread")).requestFocus()
        composeRule.waitForIdle()
        assertNotEquals("unfocused switch outline", primary.toArgb(), switchTopRow())
    }

    @Test
    fun `sortReasonTextSaysTheReason`() {
        val today = LocalDate.now()
        fun daysAgo(days: Long) = SortReason.Date(
            today.minusDays(days).atTime(12, 0).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli(),
        )
        val reasons = listOf(
            SortReason.Date(0),
            daysAgo(0),
            daysAgo(1),
            daysAgo(3),
            daysAgo(10),
            SortReason.Unread(1),
            SortReason.Unread(12),
            SortReason.Unseen(1),
            SortReason.Unseen(12),
            SortReason.Chapters(1),
            SortReason.Chapters(12),
            SortReason.Episodes(1),
            SortReason.Episodes(12),
            SortReason.Score(7.5),
            SortReason.None,
        )
        var texts = emptyList<String>()

        setSheet { texts = reasons.map { sortReasonText(it) } }

        val date = DateTimeFormatter.ofLocalizedDate(FormatStyle.SHORT).format(today.minusDays(10))
        assertEquals(
            listOf(
                "N/A", "Today", "Yesterday", "3 days ago", date, "1 unread", "12 unread",
                "1 unseen", "12 unseen",
                "1 chapter", "12 chapters", "1 episode", "12 episodes", "7.5", "",
            ),
            texts,
        )
    }

    /** The second pixel row of the key, which only the 2 dp outline covers. */
    private fun edgeColor(name: String): Int {
        val pixels = word(name).captureToImage().toPixelMap()
        return pixels[pixels.width / 2, 7].toArgb()
    }

    private var checkText by mutableStateOf(FilterCheckText("Unread"))
    private var checkOtherTexts by mutableStateOf(emptyList<FilterCheckText>())
    private var checkTaps = 0

    private fun setCheckRow(
        text: FilterCheckText = FilterCheckText("Unread"),
        box: ToggleableState = ToggleableState.Off,
        otherTexts: List<FilterCheckText> = emptyList(),
        locked: Boolean = false,
    ) {
        checkText = text
        checkOtherTexts = otherTexts
        setSheet {
            FilterCheckRow(
                icon = Icons.Outlined.Visibility,
                text = checkText,
                box = box,
                otherTexts = checkOtherTexts,
                onClick = if (locked) {
                    null
                } else {
                    { checkTaps++ }
                },
            )
        }
    }

    private fun checkRow() = composeRule.onNode(isToggleable())

    private fun checkRowHeight(): Float = checkRow().getUnclippedBoundsInRoot().let { (it.bottom - it.top).value }

    private fun unmergedText(text: String) = composeRule.onNode(hasText(text), useUnmergedTree = true)

    @Test
    fun `checkRowCallsBackFromIconNameBoxAndCorner`() {
        setCheckRow()

        checkRow().performTouchInput { click(Offset(34f, height / 2f)) }
        unmergedText("Unread").performClick()
        checkRow().performTouchInput { click(Offset(width - 24f, height / 2f)) }
        checkRow().performTouchInput { click(Offset(1f, 1f)) }

        composeRule.runOnIdle { assertEquals(4, checkTaps) }
    }

    @Test
    fun `checkRowIsAtLeast50DpHigh`() {
        setCheckRow()

        listOf(1f, 1.3f, 2f).forEach { scale ->
            fontScale = scale
            composeRule.waitForIdle()
            assertTrue("height at $scale: ${checkRowHeight()}", checkRowHeight() >= 50f)
        }
    }

    @Test
    fun `checkRowKeepsItsHeightForEachText`() {
        val texts = listOf(
            FilterCheckText("Unread"),
            FilterCheckText("Unread", "Tap again: Read"),
            FilterCheckText("Read", "Tap again: off"),
        )
        setCheckRow()

        listOf(320 to 1f, 390 to 1f, 390 to 1.3f, 390 to 2f).forEach { (width, scale) ->
            widthDp = width
            fontScale = scale
            val heights = texts.map { text ->
                checkText = text
                checkOtherTexts = texts - text
                composeRule.waitForIdle()
                checkRowHeight()
            }
            assertEquals("heights at $width dp and $scale: $heights", 1, heights.distinct().size)
        }
    }

    @Test
    fun `checkRowDoesNotCutALongWord`() {
        val longWord = "Donaudampfschifffahrtsgesellsc"
        widthDp = 320
        fontScale = 2f
        setCheckRow(text = FilterCheckText(longWord, "Not on $longWord"))

        listOf(longWord, "Not on $longWord").forEach { text ->
            val results = mutableListOf<TextLayoutResult>()
            unmergedText(text).fetchSemanticsNode().config[SemanticsActions.GetTextLayoutResult].action?.invoke(results)
            assertFalse("$text is cut at the side", results.single().didOverflowWidth)
            assertFalse("$text is cut at the bottom", results.single().didOverflowHeight)
        }
    }

    @Test
    fun `checkRowIsOneCheckboxForAccessibility`() {
        setCheckRow(
            text = FilterCheckText("Unread", "Tap again: Read"),
            box = ToggleableState.On,
            otherTexts = listOf(FilterCheckText("Read", "Tap again: off")),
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
    fun `checkRowPartlyCheckedIsIndeterminate`() {
        setCheckRow(box = ToggleableState.Indeterminate)

        checkRow().assert(
            SemanticsMatcher.expectValue(SemanticsProperties.ToggleableState, ToggleableState.Indeterminate),
        )
    }

    @Test
    fun `lockedCheckRowIsDisabledAndTakesNoTap`() {
        setCheckRow(box = ToggleableState.On, locked = true)

        checkRow().assertIsNotEnabled().assertIsOn()
        checkRow().performClick()
        composeRule.runOnIdle { assertEquals(0, checkTaps) }
    }

    @Test
    fun `checkRowMirrorsInRtl`() {
        layoutDirection = LayoutDirection.Rtl
        setCheckRow()

        assertEquals(411f - 60f, unmergedText("Unread").fetchSemanticsNode().boundsInRoot.right, 1f)
    }

    @Test
    fun `focusedCheckRowHasAPrimaryOutline`() {
        lateinit var inputModeManager: InputModeManager
        setSheet {
            inputModeManager = LocalInputModeManager.current
            listOf("Unread", "Started").forEach { name ->
                FilterCheckRow(
                    icon = Icons.Outlined.Visibility,
                    text = FilterCheckText(name),
                    box = ToggleableState.Off,
                    otherTexts = emptyList(),
                    onClick = {},
                )
            }
        }
        // A toggleable control does not take focus in touch mode.
        composeRule.runOnIdle { inputModeManager.requestInputMode(InputMode.Keyboard) }
        val unread = composeRule.onNode(isToggleable() and hasText("Unread"))
        fun topRow(): Int {
            val pixels = unread.captureToImage().toPixelMap()
            return pixels[pixels.width / 2, 1].toArgb()
        }

        unread.requestFocus()
        composeRule.waitForIdle()
        assertEquals("focused row outline", primary.toArgb(), topRow())

        composeRule.onNode(isToggleable() and hasText("Started")).requestFocus()
        composeRule.waitForIdle()
        assertNotEquals("unfocused row outline", primary.toArgb(), topRow())
    }
}
