package eu.kanade.presentation.library.components

import android.app.Application
import android.view.accessibility.AccessibilityManager
import android.view.accessibility.AccessibilityNodeInfo
import android.view.accessibility.AccessibilityNodeProvider
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.click
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasAnyDescendant
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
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
import eu.kanade.presentation.components.LayoutPicture
import eu.kanade.presentation.components.LayoutTile
import eu.kanade.presentation.components.LayoutTiles
import eu.kanade.presentation.components.SortChoice
import eu.kanade.presentation.components.SortChoiceList
import eu.kanade.presentation.components.TabbedSettingsSheetContent
import eu.kanade.presentation.entries.components.ShownCount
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

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [34], qualifiers = "w411dp-h891dp-mdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class LibrarySheetPartsTest {

    private companion object {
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
    private var onSecondaryContainer = Color.Unspecified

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
                onSecondaryContainer = MaterialTheme.colorScheme.onSecondaryContainer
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

    private fun word(text: String) = composeRule.onNode(hasText(text), useUnmergedTree = true)

    private fun wordBounds(text: String): Rect = word(text).fetchSemanticsNode().boundsInRoot

    private fun textLayout(text: String): TextLayoutResult {
        val results = mutableListOf<TextLayoutResult>()
        word(text).fetchSemanticsNode().config[SemanticsActions.GetTextLayoutResult].action?.invoke(results)
        return results.single()
    }

    private fun unmergedText(text: String) = composeRule.onNode(hasText(text), useUnmergedTree = true)

    private fun hasColor(pixels: androidx.compose.ui.graphics.PixelMap, color: Int, range: IntRange) =
        range.any { x -> (0 until pixels.height).any { y -> pixels[x, y].toArgb() == color } }

    @Test
    fun `resetPlaceFollowsTheScale`() {
        var onSurfaceVariant = Color.Unspecified
        var headlineSmall = TextStyle.Default
        var bodySmall = TextStyle.Default
        var page by mutableIntStateOf(0)
        val preferences = LibraryPreferences(InMemoryPreferenceStore())
        setSheet {
            onSurfaceVariant = MaterialTheme.colorScheme.onSurfaceVariant
            headlineSmall = MaterialTheme.typography.headlineSmall
            bodySmall = MaterialTheme.typography.bodySmall
            when (page) {
                0 -> LibraryFilterPage(
                    count = ShownCount(shown = 2, total = 2),
                    searchActive = false,
                    filters = emptyList(),
                    trackers = emptyList(),
                    onReset = {},
                )
                1 -> LibrarySortPage(
                    firstTitle = "North Road",
                    choices = emptyList<SortChoice<Int>>(),
                    selected = 0,
                    descending = false,
                    resetEnabled = false,
                    onReset = {},
                    onSelect = {},
                )
                else -> LibraryDisplayPage(
                    libraryPreferences = preferences,
                    displayMode = LibraryDisplayMode.CardGrid,
                    portraitColumns = preferences.mangaPortraitColumns(),
                    landscapeColumns = preferences.mangaLandscapeColumns(),
                    unviewedName = "Unread",
                    covers = emptyList(),
                    onSelectDisplayMode = {},
                    onReset = {},
                )
            }
        }

        assertEquals(headlineSmall.fontSize, textLayout("2").layoutInput.style.fontSize)
        assertEquals(onSurfaceVariant, textLayout("titles, all shown").layoutInput.style.color)
        assertEquals(bodySmall.fontSize, textLayout("titles, all shown").layoutInput.style.fontSize)

        /** The header is above the tiles, which repeat the name of the layout. */
        fun headerBounds(text: String): Rect = composeRule.onAllNodes(hasText(text), useUnmergedTree = true)
            .fetchSemanticsNodes().map { it.boundsInRoot }.minBy { it.top }

        fun check(title: String, small: String, width: Int, scale: Float, below: Boolean) {
            widthDp = width
            fontScale = scale
            composeRule.waitForIdle()
            val count = headerBounds(title)
            val line = headerBounds(small)
            val reset = wordBounds("Reset")
            if (below) {
                assertTrue("below at $width/$scale: reset $reset line $line", reset.top >= line.bottom - 0.5f)
            } else {
                assertTrue(
                    "beside at $width/$scale: reset $reset line $line",
                    reset.top < line.bottom && line.top < reset.bottom,
                )
                assertTrue("Reset is after the line at $width/$scale", reset.left >= line.right - 0.5f)
            }
            assertFalse("Reset overlaps the count at $width/$scale", reset.overlaps(count))
            assertFalse("Reset overlaps the line at $width/$scale", reset.overlaps(line))
            assertTrue("Reset stays inside the width", reset.right <= width + 0.5f && reset.left >= 0f)
        }
        val headers = listOf(
            "2" to "titles, all shown",
            "North Road" to "is first in your library",
            "Card" to "automatic size",
        )
        headers.forEachIndexed { index, (title, small) ->
            page = index
            check(title, small, 411, 1f, below = false)
            check(title, small, 411, 1.2f, below = false)
            check(title, small, 320, 1.3f, below = true)
            check(title, small, 320, 2f, below = true)
        }
    }

    @Test
    fun `firstContentIs12DpBelowTheHeader`() {
        var page by mutableIntStateOf(0)
        val preferences = LibraryPreferences(InMemoryPreferenceStore())
        setSheet {
            when (page) {
                0 -> LibraryFilterPage(
                    count = ShownCount(shown = 2, total = 2),
                    searchActive = false,
                    filters = listOf(libraryFilterItem(LibraryFilterKind.UNREAD, TriState.DISABLED) {}),
                    trackers = emptyList(),
                    onReset = {},
                )
                1 -> LibrarySortPage(
                    firstTitle = "North Road",
                    choices = sortChoices().take(2),
                    selected = 0,
                    descending = false,
                    resetEnabled = true,
                    onReset = {},
                    onSelect = {},
                )
                else -> LibraryDisplayPage(
                    libraryPreferences = preferences,
                    displayMode = LibraryDisplayMode.CompactGrid,
                    portraitColumns = preferences.mangaPortraitColumns(),
                    landscapeColumns = preferences.mangaLandscapeColumns(),
                    unviewedName = "Unread",
                    covers = emptyList(),
                    onSelectDisplayMode = {},
                    onReset = {},
                )
            }
        }

        /** Reset is the lowest part of the header when it is below the text. */
        fun headerBottom(small: String): Float {
            val reset = composeRule.onNode(hasText("Reset")).fetchSemanticsNode().boundsInRoot
            return maxOf(wordBounds(small).bottom, reset.bottom)
        }
        fun rowTop(row: SemanticsMatcher): Float =
            composeRule.onAllNodes(row)[0].fetchSemanticsNode().boundsInRoot.top
        fun tileOutlineTop(): Float {
            val tile = composeRule.onNode(hasText("Compact") and isSelectable())
            val pixels = tile.captureToImage().toPixelMap()
            val outline = (0 until pixels.height).first {
                pixels[pixels.width / 2, it].toArgb() == primary.toArgb()
            }
            return tile.fetchSemanticsNode().boundsInRoot.top + outline
        }

        val gaps = mutableMapOf<String, Float>()
        fun measure(index: Int, name: String, small: String, contentTop: () -> Float) {
            page = index
            listOf(1f, 2f).forEach { scale ->
                fontScale = scale
                composeRule.waitForIdle()
                gaps["$name at $scale"] = contentTop() - headerBottom(small)
            }
        }
        measure(0, "Filter", "titles, all shown") { rowTop(isToggleable()) }
        measure(1, "Sort", "is first in your library") { rowTop(isSelectable()) }
        measure(2, "Display", "automatic size") { tileOutlineTop() }

        assertTrue("gaps under the headers: $gaps", gaps.values.all { it in 11f..13f })
    }

    @Test
    fun `chosenTileHasATwoDpOutline`() {
        setSheet {
            LayoutTiles(
                label = "Display mode",
                tiles = listOf(
                    LayoutTile(0, "Compact", LayoutPicture.COMPACT),
                    LayoutTile(1, "List", LayoutPicture.LIST),
                ),
                selected = 0,
                covers = emptyList(),
                onSelect = {},
            )
        }

        val tile = composeRule.onNode(hasText("Compact") and isSelectable())
        val pixels = tile.captureToImage().toPixelMap()
        // The picture box starts 4 dp down. Only a 2 dp outline reaches 1.5 dp into it.
        assertEquals("chosen tile outline", primary.toArgb(), pixels[pixels.width / 2, 5].toArgb())
    }

    private val longTitle = "A very long title of an entry that keeps going ".repeat(3).take(120)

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
                .copy(actionLabel = "shuffle again", reversible = false),
        )
    }

    private var selected by mutableIntStateOf(5)
    private var descending by mutableStateOf(false)
    private var choices by mutableStateOf(sortChoices())
    private val picked = mutableListOf<Int>()

    private fun setSortList() = setSheet {
        Column(Modifier.verticalScroll(rememberScrollState())) {
            SortChoiceList(
                label = "Sort by",
                choices = choices,
                selected = selected,
                descending = descending,
                onSelect = { picked += it },
            )
        }
    }

    private fun choiceNode(name: String) =
        composeRule.onNode(hasText(name) and SemanticsMatcher.keyIsDefined(SemanticsProperties.Selected))

    /** The place and size of each choice, also outside the screen. */
    private fun choiceBounds(): List<Rect> = choices.map { choice ->
        val node = choiceNode(choice.name).fetchSemanticsNode()
        Rect(node.positionInRoot, node.size.toSize())
    }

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
    fun `longFirstTitleLeavesResetVisible`() {
        setSheet {
            LibrarySortPage(
                firstTitle = longTitle,
                choices = sortChoices(),
                selected = selected,
                descending = descending,
                resetEnabled = true,
                onReset = {},
                onSelect = {},
            )
        }

        listOf(320, 411).forEach { width ->
            widthDp = width
            composeRule.waitForIdle()
            val layout = textLayout(longTitle)
            assertEquals("one line at $width", 1, layout.lineCount)
            assertTrue("title is ellipsized at $width", layout.isLineEllipsized(0))
            val title = wordBounds(longTitle)
            val reset = wordBounds("Reset")
            assertTrue("Reset is after the title at $width", reset.left >= title.right - 0.5f)
            assertTrue("Reset is inside the width at $width", reset.right <= width + 0.5f && reset.left >= 0f)
            assertFalse("Reset overlaps the title at $width", reset.overlaps(title))
        }
    }

    @Test
    fun `sortRowsAreOneColumn`() {
        setSortList()

        val bounds = choiceBounds()
        bounds.forEach { row ->
            assertEquals("row left", 0f, row.left, 0f)
            assertEquals("row right", widthDp.toFloat(), row.right, 0f)
        }
        bounds.zipWithNext { row, next ->
            assertEquals("gap between rows", 3f, next.top - row.bottom, 0f)
        }
    }

    @Test
    fun `choosingEachSortMovesNoRow`() {
        setSortList()

        val cases = listOf(320 to 1f, 390 to 1f, 411 to 1f, 320 to 1.3f, 320 to 2f)
        cases.forEach { (width, scale) ->
            widthDp = width
            fontScale = scale
            selected = 5
            descending = false
            composeRule.waitForIdle()
            val expected = choiceBounds()
            assertTrue("row height at $width/$scale: $expected", expected.all { it.height >= 48f })

            choices.indices.forEach { index ->
                listOf(false, true).forEach { down ->
                    selected = index
                    descending = down
                    composeRule.waitForIdle()

                    val case = "choice $index at $width dp, scale $scale, descending $down"
                    assertEquals(case, expected, choiceBounds())
                    assertNoTextIsCut(case)
                }
            }
        }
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

        listOf(1f, 2f).forEach { scale ->
            fontScale = scale
            selected = 0
            descending = true
            composeRule.waitForIdle()
            val expected = choiceBounds()
            assertTrue("row height at scale $scale: $expected", expected.all { it.height >= 48f })

            choices.indices.forEach { index ->
                listOf(false, true).forEach { down ->
                    selected = index
                    descending = down
                    composeRule.waitForIdle()

                    val case = "German choice $index, scale $scale, descending $down"
                    assertEquals(case, expected, choiceBounds())
                    assertNoTextIsCut(case)
                }
            }
        }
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

        val selectedNode = choiceNode("Name").assertIsSelected()
        val texts = selectedNode.fetchSemanticsNode().config[SemanticsProperties.Text].map { it.text }
        assertEquals(listOf("Name", "A to Z"), texts)
        choiceNode("Last read").assertIsNotSelected()
        composeRule.onNode(hasContentDescription("Sort by"))
            .assert(SemanticsMatcher.keyIsDefined(SemanticsProperties.SelectableGroup))
        composeRule.onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsProperties.Role)).assertCountEquals(0)

        val node = selectedNode.fetchSemanticsNode()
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

        unmergedText(SHUFFLE).assertExists()
        val node = choiceNode("Random").assertIsSelected().fetchSemanticsNode()
        assertEquals(
            listOf("Random"),
            node.config[SemanticsProperties.Text].map { it.text },
        )
        assertEquals("shuffle again", node.config[SemanticsActions.OnClick].label)
        composeRule.onAllNodes(hasText("Tap to reverse", substring = true), useUnmergedTree = true)
            .assertCountEquals(0)
    }

    @Test
    fun `sortRowMirrorsInRtl`() {
        layoutDirection = LayoutDirection.Rtl
        setSortList()

        val name = composeRule.onNode(hasText("Name"), useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
        val row = choiceNode("Name").fetchSemanticsNode().boundsInRoot
        assertEquals(60f, row.right - name.right, 1f)
        val pixels = choiceNode("Name").captureToImage().toPixelMap()
        assertTrue("check mark is not at the left", hasColor(pixels, onSecondaryContainer.toArgb(), 24..48))
        assertTrue(
            "icon is not at the right",
            hasColor(pixels, onSecondaryContainer.toArgb(), (widthDp - 44)..(widthDp - 24)),
        )
    }

    @Test
    fun `display switches are at the left in RTL`() {
        layoutDirection = LayoutDirection.Rtl
        val preferences = LibraryPreferences(InMemoryPreferenceStore())
        preferences.downloadBadge().set(true)
        setDisplayPage(preferences)

        val row = composeRule.onNode(isToggleable() and hasText("Downloaded"))
        val pixels = row.captureToImage().toPixelMap()
        val mid = pixels.width / 2
        assertTrue("switch is not in the left half", hasColor(pixels, primary.toArgb(), 0 until mid))
        assertTrue(
            "switch is in the right half",
            !hasColor(pixels, primary.toArgb(), mid until pixels.width),
        )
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

    private var displayCovers by mutableStateOf<List<Any>>(listOf("cover"))

    private fun setDisplayPage(preferences: LibraryPreferences, covers: List<Any> = listOf("cover")) {
        displayCovers = covers
        setSheet {
            LibraryDisplayPage(
                libraryPreferences = preferences,
                displayMode = LibraryDisplayMode.CardGrid,
                portraitColumns = preferences.mangaPortraitColumns(),
                landscapeColumns = preferences.mangaLandscapeColumns(),
                unviewedName = "Unread",
                covers = displayCovers,
                onSelectDisplayMode = {},
                onReset = {},
            )
        }
    }

    @Test
    fun `displayHasTwoHeadings`() {
        setDisplayPage(LibraryPreferences(InMemoryPreferenceStore()))

        listOf("On covers", "On the Library page").forEach { heading ->
            composeRule.onNode(
                hasText(heading) and SemanticsMatcher.keyIsDefined(SemanticsProperties.Heading),
            ).assertExists()
        }
    }

    private fun stripCoverBounds(): Rect = composeRule.onAllNodes(
        hasAnyDescendant(hasContentDescription("Downloaded")) and
            hasAnyDescendant(hasContentDescription("Local")),
        useUnmergedTree = true,
    ).fetchSemanticsNodes().map { it.boundsInRoot }
        .minByOrNull { (it.right - it.left) * (it.bottom - it.top) }!!

    private fun badgeBounds(name: String): Rect =
        composeRule.onAllNodes(hasContentDescription(name), useUnmergedTree = true)
            .fetchSemanticsNodes().map { it.boundsInRoot }.first()

    @Test
    fun `stripShowsTheFirstCovers`() {
        val preferences = LibraryPreferences(InMemoryPreferenceStore())
        preferences.unreadBadge().set(true)
        preferences.downloadBadge().set(false)
        preferences.localBadge().set(false)
        preferences.languageBadge().set(false)
        preferences.showContinueViewingButton().set(false)
        setDisplayPage(preferences, covers = persistentListOf())

        listOf(0, 1, 3, 5).forEach { count ->
            displayCovers = (1..count).map { "cover$it" }
            composeRule.waitForIdle()

            composeRule.onAllNodes(hasContentDescription("Unread"), useUnmergedTree = true)
                .assertCountEquals(count.coerceAtLeast(1))
            composeRule.onAllNodes(hasContentDescription("Unread")).assertCountEquals(0)
        }
    }

    @Test
    @Config(qualifiers = "w320dp-h891dp-mdpi")
    fun `stripScrollsToTheFifthCoverAt200Percent`() {
        widthDp = 320
        fontScale = 2f
        val preferences = LibraryPreferences(InMemoryPreferenceStore())
        preferences.unreadBadge().set(true)
        preferences.downloadBadge().set(false)
        preferences.localBadge().set(false)
        preferences.languageBadge().set(false)
        preferences.showContinueViewingButton().set(false)
        setDisplayPage(preferences, covers = (1..5).map { "cover$it" })

        val fifth = composeRule.onAllNodes(hasContentDescription("Unread"), useUnmergedTree = true)[4]
        fifth.performScrollTo()

        assertTrue("fifth cover right edge", fifth.fetchSemanticsNode().boundsInRoot.right <= 320f)
    }

    @Test
    fun `stripBadgesAreAtTheirCorners`() {
        val preferences = LibraryPreferences(InMemoryPreferenceStore())
        preferences.downloadBadge().set(true)
        preferences.unreadBadge().set(true)
        preferences.localBadge().set(true)
        preferences.languageBadge().set(true)
        preferences.showContinueViewingButton().set(true)
        setDisplayPage(preferences, covers = listOf("cover"))

        listOf(1f, 2f).forEach { scale ->
            fontScale = scale
            composeRule.waitForIdle()
            val cover = stripCoverBounds()
            val downloaded = badgeBounds("Downloaded")
            val unread = badgeBounds("Unread")
            val local = badgeBounds("Local")
            val language = badgeBounds("Language")
            val continueButton = badgeBounds("Continue button")

            assertTrue(
                "Downloaded at the start",
                downloaded.left >= cover.left - 1f && downloaded.left <= cover.left + 12f,
            )
            assertTrue("Downloaded at the top", downloaded.top >= cover.top - 1f && downloaded.top <= cover.top + 12f)
            assertEquals("start badges share the top at $scale", downloaded.top, unread.top, 1f)
            assertTrue("downloaded before unread", downloaded.left < unread.left)
            assertTrue("end badges are kept from the start at $scale", local.left > cover.left + 12f)
            assertTrue("end badges at the end at $scale", language.right >= cover.right - 12f)
            assertTrue("end badges below the start at $scale", local.top > downloaded.top)
            assertTrue(
                "continue button at the bottom end at $scale",
                continueButton.right >= cover.right - 12f && continueButton.bottom >= cover.bottom - 12f,
            )
            val marks = listOf(downloaded, unread, local, language, continueButton)
            marks.forEachIndexed { i, first ->
                marks.drop(i + 1).forEachIndexed { j, second ->
                    assertFalse(
                        "marks $i and ${i + 1 + j} overlap at $scale: $first and $second",
                        first.overlaps(second),
                    )
                }
            }
        }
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
    fun `checkRowDoesNotCutALongWord`() {
        val longWord = "Donaudampfschifffahrtsgesellsc"
        widthDp = 320
        fontScale = 2f
        setSheet {
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
                val filters = listOf(
                    LibraryFilterKind.UNREAD,
                    LibraryFilterKind.DOWNLOADED,
                    LibraryFilterKind.SCHEDULE,
                ).mapIndexed { index, kind ->
                    val state = if (index == 0) TriState.ENABLED_IS else TriState.DISABLED
                    val item = libraryFilterItem(kind, state) {}
                    if (index == 0) {
                        item.copy(offName = longWord, onName = longWord, oppositeName = "Not $longWord")
                    } else {
                        item
                    }
                }
                LibraryFilterPage(
                    count = ShownCount(shown = 9, total = 48),
                    searchActive = false,
                    filters = filters,
                    trackers = listOf(libraryTrackerItem(longWord, TriState.DISABLED) {}),
                    onReset = {},
                )
            }
        }

        val rows = composeRule.onAllNodes(isToggleable()).fetchSemanticsNodes()
            .map { it.boundsInRoot }
            .sortedBy { it.top }
        assertEquals(4, rows.size)
        rows.zipWithNext().forEach { (row, next) ->
            assertTrue("rows overlap: $row over $next", row.bottom <= next.top)
        }

        val texts = composeRule
            .onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsActions.GetTextLayoutResult), useUnmergedTree = true)
            .fetchSemanticsNodes()
        assertTrue("texts rendered", texts.size >= 4)
        texts.forEach { node ->
            val results = mutableListOf<TextLayoutResult>()
            node.config[SemanticsActions.GetTextLayoutResult].action?.invoke(results)
            val layout = results.single()
            val text = layout.layoutInput.text
            assertFalse("$text is cut at the bottom", layout.didOverflowHeight)
            val bounds = node.boundsInRoot
            val row = rows.firstOrNull { bounds.top >= it.top && bounds.bottom <= it.bottom }
                ?: return@forEach
            if (longWord in text) {
                assertFalse("$text is cut at the side", layout.didOverflowWidth)
            } else {
                assertTrue(
                    "$text is cut at the side",
                    layout.multiParagraph.minIntrinsicWidth <= layout.size.width + 1f,
                )
                (0 until layout.lineCount - 1).forEach { line ->
                    assertEquals("$text breaks inside a word", ' ', text[layout.getLineEnd(line) - 1])
                }
            }
            assertTrue(
                "$text reaches the box: right ${bounds.right} in row $row",
                bounds.right <= row.right - 60f + 0.5f,
            )
        }

        val longRow = composeRule.onNode(isToggleable() and hasText(longWord))
        val pixels = longRow.captureToImage().toPixelMap()
        assertTrue(
            "check mark is inside the row",
            hasColor(pixels, onSecondaryContainer.toArgb(), (pixels.width - 48)..(pixels.width - 24)),
        )
    }

    @Test
    fun `filterResetMirrorsInRtl`() {
        layoutDirection = LayoutDirection.Rtl
        setSheet {
            LibraryFilterPage(
                count = ShownCount(shown = 2, total = 2),
                searchActive = false,
                filters = listOf(libraryFilterItem(LibraryFilterKind.UNREAD, TriState.DISABLED) {}),
                trackers = emptyList(),
                onReset = {},
            )
        }

        assertTrue(
            "Reset is not at the left",
            wordBounds("Reset").right <= wordBounds("2").left,
        )
    }
}
