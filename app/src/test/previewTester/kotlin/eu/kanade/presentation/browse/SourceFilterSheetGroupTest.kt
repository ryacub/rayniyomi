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
class SourceFilterSheetGroupTest {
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

}
