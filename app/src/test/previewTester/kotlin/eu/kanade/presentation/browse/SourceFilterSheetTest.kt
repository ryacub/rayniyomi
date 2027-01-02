package eu.kanade.presentation.browse

import android.app.Application
import android.content.Context
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import eu.kanade.presentation.theme.TachiyomiPreviewTheme
import eu.kanade.tachiyomi.ui.browse.filter.SourceFilterDraft
import eu.kanade.tachiyomi.ui.browse.filter.SourceFilterEdit
import eu.kanade.tachiyomi.ui.browse.filter.SourceFilterValue
import eu.kanade.tachiyomi.ui.browse.filter.SourceFilterValue.CheckBox
import eu.kanade.tachiyomi.ui.browse.filter.SourceFilterValue.Group
import eu.kanade.tachiyomi.ui.browse.filter.SourceFilterValue.Header
import eu.kanade.tachiyomi.ui.browse.filter.SourceFilterValue.Select
import eu.kanade.tachiyomi.ui.browse.filter.SourceFilterValue.Separator
import eu.kanade.tachiyomi.ui.browse.filter.SourceFilterValue.Sort
import eu.kanade.tachiyomi.ui.browse.filter.SourceFilterValue.Text
import eu.kanade.tachiyomi.ui.browse.filter.SourceFilterValue.TriState
import eu.kanade.tachiyomi.ui.browse.filter.SourceSortSelection
import eu.kanade.tachiyomi.ui.browse.filter.edited
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import tachiyomi.core.common.i18n.pluralStringResource
import tachiyomi.core.common.i18n.stringResource
import tachiyomi.i18n.MR
import tachiyomi.i18n.aniyomi.AYMR
import tachiyomi.core.common.preference.TriState as TriStateValue

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [34], qualifiers = "w411dp-h1000dp")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class SourceFilterSheetTest {
    @get:Rule
    val composeRule = createComposeRule()
    private val context: Context get() = ApplicationProvider.getApplicationContext()
    private var widthDp by mutableStateOf(411)
    private var heightDp by mutableStateOf(1000)
    private var fontScale by mutableStateOf(1f)

    private fun fixture() = listOf<SourceFilterValue>(
        Header("Heading"),
        Separator("sep"),
        TriState("Action", TriStateValue.DISABLED),
        CheckBox("Box", false),
        Select("Genre", listOf("Drama", "Action"), 0),
        Text("Query", ""),
        Group(
            "Group",
            listOf(CheckBox("One", true), CheckBox("Two", true), CheckBox("Three", false)),
        ),
        Sort("Order", listOf("Popular", "Latest"), null),
        Select("Zero", emptyList(), 0),
    )

    private fun content(draft: SourceFilterDraft) {
        composeRule.setContent {
            TachiyomiPreviewTheme {
                CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, fontScale)) {
                    Surface(color = MaterialTheme.colorScheme.surfaceContainer) {
                        Box(Modifier.requiredSize(widthDp.dp, heightDp.dp)) {
                            StatefulContent(draft)
                        }
                    }
                }
            }
        }
    }

    private fun stateful(values: List<SourceFilterValue> = fixture(), initiallyOpen: Set<String> = emptySet()) {
        composeRule.setContent {
            TachiyomiPreviewTheme {
                CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, fontScale)) {
                    Surface(color = MaterialTheme.colorScheme.surfaceContainer) {
                        Box(Modifier.requiredSize(widthDp.dp, heightDp.dp)) {
                            StatefulContent(SourceFilterDraft(values, values), initiallyOpen)
                        }
                    }
                }
            }
        }
    }

    @androidx.compose.runtime.Composable
    private fun StatefulContent(initial: SourceFilterDraft, initiallyOpen: Set<String> = emptySet()) {
        var draft by androidx.compose.runtime.remember { mutableStateOf(initial) }
        SourceFilterSheetContent(
            draft = draft,
            onEdit = { path, edit -> draft = draft.edited(path, edit) },
            onReset = {},
            onFilter = {},
            initiallyOpen = initiallyOpen,
        )
    }

    @Test
    fun `header texts for 0 1 and 3 filters`() {
        val values = fixture()
        var draft by mutableStateOf(SourceFilterDraft(values, values))
        composeRule.setContent {
            TachiyomiPreviewTheme {
                Surface {
                    Box(Modifier.requiredSize(411.dp, 1000.dp)) {
                        SourceFilterSheetContent(draft, { p, e -> draft = draft.edited(p, e) }, {}, {})
                    }
                }
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithText(context.stringResource(AYMR.strings.filter_sheet_no_filters_on)).assertIsDisplayed()
        draft = draft.edited(listOf(2), SourceFilterEdit.CycleTriState)
        composeRule.waitForIdle()
        composeRule.onNodeWithText(
            context.pluralStringResource(AYMR.plurals.filter_sheet_filters_on, 1, 1),
        ).assertIsDisplayed()
        draft = draft.edited(listOf(3), SourceFilterEdit.ToggleCheckBox)
            .edited(listOf(4), SourceFilterEdit.Choose(1))
        composeRule.waitForIdle()
        composeRule.onNodeWithText(
            context.pluralStringResource(AYMR.plurals.filter_sheet_filters_on, 3, 3),
        ).assertIsDisplayed()
    }

    @Test
    fun `Reset is enabled at count 0 when the sheet has rows`() {
        stateful()
        composeRule.onNodeWithText(context.stringResource(MR.strings.action_reset)).assertIsEnabled()
    }

    @Test
    fun `an empty list locks Reset and Filter`() {
        content(SourceFilterDraft(emptyList(), emptyList()))
        composeRule.onNodeWithText(context.stringResource(MR.strings.action_reset))
            .assertIsDisplayed()
            .assertIsNotEnabled()
        composeRule.onNode(hasText(context.stringResource(MR.strings.action_filter)) and hasClickAction())
            .assertIsDisplayed().assertIsNotEnabled()
    }

    @Test
    fun `a choice with 0 options is disabled and takes no tap`() {
        var edits = 0
        val values = fixture()
        composeRule.setContent {
            TachiyomiPreviewTheme {
                Surface {
                    Box(Modifier.requiredSize(411.dp, 1000.dp)) {
                        SourceFilterSheetContent(
                            draft = SourceFilterDraft(values, values),
                            onEdit = { _, _ -> edits++ },
                            onReset = {},
                            onFilter = {},
                        )
                    }
                }
            }
        }
        composeRule.onNodeWithText(context.stringResource(AYMR.strings.source_filter_no_options)).assertIsDisplayed()
        composeRule.onNodeWithText("Zero").performClick()
        assertEquals(0, edits)
    }

    @Test
    fun `choices with 1 5 and 40 options open and their last option is reachable`() {
        val values = listOf<SourceFilterValue>(
            Select("One", listOf("Only"), 0),
            Select("Five", (1..5).map { "Five $it" }, 0),
            Select("Forty", (1..40).map { "Forty $it" }, 0),
        )
        stateful(values)
        listOf("One", "Five", "Forty").forEachIndexed { index, name ->
            composeRule.onAllNodesWithText(name).onFirst().performClick()
            composeRule.waitForIdle()
            val last = if (index == 0) {
                "Only"
            } else if (index == 1) {
                "Five 5"
            } else {
                "Forty 40"
            }
            composeRule.onNode(hasScrollAction()).performScrollToNode(hasText(last))
            composeRule.onAllNodesWithText(last).onFirst().assertIsDisplayed()
            composeRule.onNode(hasScrollAction()).performScrollToNode(hasText(name))
            composeRule.onAllNodesWithText(name).onFirst().performClick()
            composeRule.waitForIdle()
        }
    }

    @Test
    fun `sort without a value has no chosen row and first tap shows Descending`() {
        val values = listOf<SourceFilterValue>(Sort("Order", listOf("Popular", "Latest"), null))
        stateful(values)
        composeRule.onNodeWithText("Order").performClick()
        composeRule.onNode(hasText("Popular") and isSelectable()).assertIsNotSelected()
        composeRule.onNode(hasText("Latest") and isSelectable()).assertIsNotSelected()
        composeRule.onNodeWithText("Popular").performClick()
        composeRule.onNodeWithText(
            context.stringResource(
                AYMR.strings.library_sheet_tap_to_reverse,
                context.stringResource(MR.strings.action_desc),
            ),
            useUnmergedTree = true,
        ).assertIsDisplayed()
    }

    @Test
    fun `a group shows 2 on and opens in place`() {
        stateful()
        composeRule.onNodeWithText("2 on").assertIsDisplayed()
        composeRule.onNodeWithText("Group").performClick()
        composeRule.onNodeWithText("One").assertIsDisplayed()
        composeRule.onNodeWithText("Two").assertIsDisplayed()
    }

    @Test
    fun `a group with nothing on shows no on count`() {
        val values = listOf<SourceFilterValue>(
            Group("Group", listOf(CheckBox("One", false), CheckBox("Two", false))),
        )
        stateful(values)
        composeRule.onNodeWithText("Group").assertIsDisplayed()
        composeRule.onNodeWithText("0 on").assertDoesNotExist()
    }

    @Test
    fun `a group in a group opens in place`() {
        val values = listOf<SourceFilterValue>(
            Group("Outer", listOf(Group("Inner", listOf(CheckBox("Leaf", false))))),
        )
        stateful(values)
        composeRule.onNodeWithText("Outer").performClick()
        composeRule.onNodeWithText("Inner").performScrollTo().performClick()
        composeRule.onNodeWithText("Leaf").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun `an open group stays open after a scroll of 100 rows`() {
        val values: List<SourceFilterValue> =
            listOf(Group("Group", listOf(CheckBox("Child", false)))) + (1..100).map { CheckBox("Row $it", false) }
        stateful(values)
        composeRule.onNodeWithText("Group").performClick()
        composeRule.onNodeWithText("Child").performScrollTo().assertIsDisplayed()
        val scroll = composeRule.onNode(hasScrollAction())
        scroll.performScrollToNode(hasText("Row 100"))
        scroll.performScrollToNode(hasText("Group"))
        composeRule.onNodeWithText("Child").assertIsDisplayed()
    }

    @Test
    fun `open rows survive recreation`() {
        val restoration = StateRestorationTester(composeRule)
        val values = listOf<SourceFilterValue>(Group("Group", listOf(CheckBox("Child", false))))
        restoration.setContent {
            TachiyomiPreviewTheme {
                Surface {
                    Box(Modifier.requiredSize(411.dp, 1000.dp)) {
                        StatefulContent(SourceFilterDraft(values, values))
                    }
                }
            }
        }
        composeRule.onNodeWithText("Group").performClick()
        composeRule.onNodeWithText("Child").assertIsDisplayed()
        restoration.emulateSavedInstanceStateRestore()
        composeRule.onNodeWithText("Child").assertIsDisplayed()
    }

    @Test
    fun `opening rows say expanded and collapsed`() {
        val values = listOf<SourceFilterValue>(Group("Group", listOf(CheckBox("Child", false))))
        stateful(values)
        val row = composeRule.onNode(hasText("Group") and hasClickAction())
        row.assert(
            SemanticsMatcher.expectValue(
                SemanticsProperties.StateDescription,
                context.stringResource(AYMR.strings.filter_sheet_collapsed),
            ),
        )
        row.performClick()
        row.assert(
            SemanticsMatcher.expectValue(
                SemanticsProperties.StateDescription,
                context.stringResource(AYMR.strings.filter_sheet_expanded),
            ),
        )
    }

    @Test
    fun `options are one single-choice group with the filter name`() {
        stateful()
        composeRule.onNodeWithText("Genre").performClick()
        composeRule.onNodeWithContentDescription("Genre")
            .assertIsDisplayed()
            .assert(SemanticsMatcher.keyIsDefined(SemanticsProperties.SelectableGroup))
        composeRule.onNode(hasText("Drama") and isSelectable()).assertIsSelected()
    }

    @Test
    fun `typing in a text filter gives the text to the callback`() {
        var edits = 0
        val values = fixture()
        var draft by mutableStateOf(SourceFilterDraft(values, values))
        composeRule.setContent {
            TachiyomiPreviewTheme {
                Surface {
                    Box(Modifier.requiredSize(411.dp, 1000.dp)) {
                        SourceFilterSheetContent(draft, { p, e ->
                            edits++
                            draft = draft.edited(p, e)
                        }, {}, {})
                    }
                }
            }
        }
        composeRule.onNodeWithContentDescription("Query").performTextInput("hello")
        composeRule.onNodeWithContentDescription("Query").performTextInput(" world")
        assertEquals("hello world", (draft.values[5] as Text).text)
        assertTrue(edits > 0)
    }

    @Test
    fun `the change message is a polite live region`() {
        val values = fixture()
        var draft by mutableStateOf(SourceFilterDraft(values, values))
        composeRule.setContent {
            TachiyomiPreviewTheme {
                Surface {
                    Box(Modifier.requiredSize(411.dp, 1000.dp)) {
                        SourceFilterSheetContent(draft, { _, _ -> }, {}, {})
                    }
                }
            }
        }
        composeRule.onNodeWithText(
            context.stringResource(AYMR.strings.source_filter_changed),
            useUnmergedTree = true,
        ).assertDoesNotExist()
        draft = draft.copy(filtersChanged = true)
        composeRule.waitForIdle()
        composeRule.onNode(
            hasText(context.stringResource(AYMR.strings.source_filter_changed)) and
                SemanticsMatcher.expectValue(SemanticsProperties.LiveRegion, LiveRegionMode.Polite),
        ).assertIsDisplayed()
    }

    @Test
    fun `Reset and Filter each call back once`() {
        val values = listOf<SourceFilterValue>(CheckBox("Box", false))
        var resets = 0
        var filters = 0
        composeRule.setContent {
            TachiyomiPreviewTheme {
                Surface {
                    Box(Modifier.requiredSize(411.dp, 1000.dp)) {
                        SourceFilterSheetContent(
                            draft = SourceFilterDraft(values, values)
                                .edited(listOf(0), SourceFilterEdit.ToggleCheckBox),
                            onEdit = { _, _ -> },
                            onReset = { resets++ },
                            onFilter = { filters++ },
                        )
                    }
                }
            }
        }
        composeRule.onNodeWithText(context.stringResource(MR.strings.action_reset)).performClick()
        composeRule.onNode(hasText(context.stringResource(MR.strings.action_filter)) and hasClickAction())
            .performClick()
        assertEquals(1, resets)
        assertEquals(1, filters)
    }

    @Test
    fun `two changed rows in a group give 2 filters on`() {
        val values = listOf<SourceFilterValue>(
            Group("Group", listOf(CheckBox("One", false), CheckBox("Two", false), CheckBox("Three", false))),
        )
        stateful(values)
        composeRule.onNodeWithText("Group").performClick()
        composeRule.onNodeWithText("One").performClick()
        composeRule.onNodeWithText("Two").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText(
            context.pluralStringResource(AYMR.plurals.filter_sheet_filters_on, 2, 2),
        ).assertIsDisplayed()
    }

    @Test
    fun `a checkbox row is a switch with on and off state`() {
        stateful(listOf<SourceFilterValue>(CheckBox("Box", false)))
        val node = composeRule.onNode(
            isToggleable() and SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Switch) and hasText("Box"),
        )
        node.assertIsOff()
        node.performClick()
        composeRule.waitForIdle()
        composeRule.onNode(
            isToggleable() and SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Switch) and hasText("Box"),
        ).assertIsOn()
    }

    @Test
    fun `a tri-state row is a checkbox with on and off state`() {
        stateful(listOf<SourceFilterValue>(TriState("Action", TriStateValue.DISABLED)))
        val node = composeRule.onNode(
            isToggleable() and
                SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Checkbox) and
                hasText("Action"),
        )
        node.assertIsOff()
        node.performClick()
        composeRule.waitForIdle()
        composeRule.onNode(
            isToggleable() and SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Checkbox) and
                hasText(context.stringResource(AYMR.strings.filter_sheet_only, "Action")),
        ).assertIsOn()
    }

    @Test
    fun `the Filter button shows in a short window`() {
        org.robolectric.RuntimeEnvironment.setQualifiers("w1200dp-h1200dp")
        widthDp = 800
        heightDp = 250
        content(SourceFilterDraft(fixture(), fixture()))
        composeRule.onNode(hasScrollAction()).performScrollToNode(hasText("Zero"))
        composeRule.onNodeWithText("Zero").assertIsDisplayed()
        composeRule.onNode(hasText(context.stringResource(MR.strings.action_filter)) and hasClickAction())
            .assertIsDisplayed()
    }

    @Test
    fun `the Filter button shows in a 300 dp window with a pinned header`() {
        org.robolectric.RuntimeEnvironment.setQualifiers("w1200dp-h1200dp")
        widthDp = 800
        heightDp = 300
        content(SourceFilterDraft(fixture(), fixture()))
        composeRule.onNode(hasScrollAction()).performScrollToNode(hasText("Zero"))
        composeRule.onNodeWithText("Zero").assertIsDisplayed()
        composeRule.onNodeWithText(context.stringResource(AYMR.strings.filter_sheet_no_filters_on))
            .assertIsDisplayed()
        composeRule.onNode(hasText(context.stringResource(MR.strings.action_filter)) and hasClickAction())
            .assertIsDisplayed()
    }

    @Test
    fun `the changed message comes back into view after a scroll`() {
        org.robolectric.RuntimeEnvironment.setQualifiers("w1200dp-h1200dp")
        widthDp = 800
        heightDp = 250
        val values = fixture()
        var draft by mutableStateOf(SourceFilterDraft(values, values))
        composeRule.setContent {
            TachiyomiPreviewTheme {
                CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, fontScale)) {
                    Surface(color = MaterialTheme.colorScheme.surfaceContainer) {
                        Box(Modifier.requiredSize(widthDp.dp, heightDp.dp)) {
                            SourceFilterSheetContent(draft, { _, _ -> }, {}, {})
                        }
                    }
                }
            }
        }
        composeRule.onNode(hasScrollAction()).performScrollToNode(hasText("Zero"))
        composeRule.onNodeWithText("Zero").assertIsDisplayed()
        draft = draft.copy(filtersChanged = true)
        composeRule.waitForIdle()
        composeRule.onNode(hasText(context.stringResource(AYMR.strings.source_filter_changed))).assertIsDisplayed()
    }

    @Test
    fun `three taps on a tri-state row cycle Only Hide and off without moving the row`() {
        val values = listOf<SourceFilterValue>(TriState("Action", TriStateValue.DISABLED), CheckBox("Below", false))
        stateful(values)
        val row = { composeRule.onAllNodes(isToggleable()).onFirst() }
        val below = { composeRule.onAllNodes(isToggleable())[1] }
        val top = row().fetchSemanticsNode().boundsInRoot.top
        val height = row().fetchSemanticsNode().boundsInRoot.height
        val belowTop = below().fetchSemanticsNode().boundsInRoot.top
        row().performClick()
        composeRule.onNodeWithText(context.stringResource(AYMR.strings.filter_sheet_only, "Action")).assertIsDisplayed()
        assertEquals(top, row().fetchSemanticsNode().boundsInRoot.top)
        assertEquals(height, row().fetchSemanticsNode().boundsInRoot.height)
        assertEquals(belowTop, below().fetchSemanticsNode().boundsInRoot.top)
        row().performClick()
        composeRule.onNodeWithText(context.stringResource(AYMR.strings.filter_sheet_hide, "Action")).assertIsDisplayed()
        assertEquals(top, row().fetchSemanticsNode().boundsInRoot.top)
        assertEquals(height, row().fetchSemanticsNode().boundsInRoot.height)
        assertEquals(belowTop, below().fetchSemanticsNode().boundsInRoot.top)
        row().performClick()
        composeRule.onAllNodesWithText("Action").onFirst().assertIsDisplayed()
        assertEquals(top, row().fetchSemanticsNode().boundsInRoot.top)
        assertEquals(height, row().fetchSemanticsNode().boundsInRoot.height)
        assertEquals(belowTop, below().fetchSemanticsNode().boundsInRoot.top)
    }

    @Test
    fun `another sort option keeps the chosen direction`() {
        val values = listOf<SourceFilterValue>(Sort("Order", listOf("Popular", "Latest"), null))
        stateful(values)
        composeRule.onNodeWithText("Order").performClick()
        composeRule.onNode(SemanticsMatcher.keyIsDefined(SemanticsProperties.SelectableGroup)).assertExists()
        composeRule.onNode(hasText("Popular") and isSelectable()).assertIsNotSelected()
        composeRule.onNode(hasText("Popular") and isSelectable()).performClick()
        composeRule.waitForIdle()
        val descending = context.stringResource(
            AYMR.strings.library_sheet_tap_to_reverse,
            context.stringResource(MR.strings.action_desc),
        )
        val ascending = context.stringResource(
            AYMR.strings.library_sheet_tap_to_reverse,
            context.stringResource(MR.strings.action_asc),
        )
        composeRule.onNodeWithText(descending, useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNode(hasText("Popular") and isSelectable()).performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText(ascending, useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNode(hasText("Latest") and isSelectable()).performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText(ascending, useUnmergedTree = true).assertIsDisplayed()
    }

    @Test
    fun `a choice with 0 options has disabled semantics and no click action`() {
        val values = listOf<SourceFilterValue>(Select("Zero", emptyList(), 0))
        stateful(values)
        val row = composeRule.onNode(hasText("Zero") and hasClickAction())
        row.assertDoesNotExist()
        composeRule.onNodeWithText("Zero").assertIsNotEnabled()
    }

    @Test
    fun `long option and value names at 200 percent on 320 dp have no visual overflow`() {
        widthDp = 320
        heightDp = 2400
        fontScale = 2f
        val long = "b".repeat(60)
        val values = listOf<SourceFilterValue>(
            Select("Genre", listOf(long), 0),
            Text("Query", long),
            TriState(long, TriStateValue.ENABLED_IS),
            Group("Group", listOf(CheckBox(long, true))),
            Sort("Order", listOf(long), SourceSortSelection(0, ascending = false)),
        )
        stateful(values, initiallyOpen = setOf("0", "3", "4"))
        val root = composeRule.onRoot().fetchSemanticsNode().boundsInRoot
        assertEquals(320f * context.resources.displayMetrics.density, root.width)
        val textField = composeRule.onNode(hasText(long) and androidx.compose.ui.test.hasSetTextAction())
        textField.assertExists()
        val editResults = mutableListOf<androidx.compose.ui.text.TextLayoutResult>()
        textField.fetchSemanticsNode()
            .config[androidx.compose.ui.semantics.SemanticsActions.GetTextLayoutResult]
            .action?.invoke(editResults)
        assertTrue(editResults.isNotEmpty())
        assertFalse(editResults.single().hasVisualOverflow)
        val matches = composeRule.onAllNodesWithText(long, substring = true, useUnmergedTree = true)
        val count = matches.fetchSemanticsNodes().size
        assertTrue(count >= 4)
        repeat(count) { index ->
            val results = mutableListOf<androidx.compose.ui.text.TextLayoutResult>()
            matches[index].fetchSemanticsNode()
                .config[androidx.compose.ui.semantics.SemanticsActions.GetTextLayoutResult]
                .action?.invoke(results)
            assertTrue(results.isNotEmpty())
            assertFalse(results.single().hasVisualOverflow)
        }
    }
}
