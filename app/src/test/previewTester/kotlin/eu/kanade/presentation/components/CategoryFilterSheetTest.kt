package eu.kanade.presentation.components

import android.app.Application
import android.content.Context
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.requiredHeight
import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import eu.kanade.presentation.theme.TachiyomiPreviewTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import tachiyomi.core.common.i18n.pluralStringResource
import tachiyomi.core.common.i18n.stringResource
import tachiyomi.domain.category.model.Category
import tachiyomi.i18n.MR
import tachiyomi.i18n.aniyomi.AYMR

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [34], qualifiers = "w411dp-h1000dp")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class CategoryFilterSheetTest {
    @get:Rule
    val composeRule = createComposeRule()
    private val context: Context get() = ApplicationProvider.getApplicationContext()
    private val categories = listOf(
        Category(1, "Watching", 0, 0, false),
        Category(2, "Reading", 1, 0, false),
        Category(3, "Completed", 2, 0, false),
        Category(4, "Dropped", 3, 0, false),
    )
    private var widthDp by mutableStateOf(411)
    private var fontScale by mutableStateOf(1f)

    private fun setContent(
        included: Set<String> = emptySet(),
        excluded: Set<String> = emptySet(),
        categories: List<Category> = this.categories,
        onCycle: (Category) -> Unit = {},
        onReset: () -> Unit = {},
    ) {
        composeRule.setContent {
            TachiyomiPreviewTheme {
                CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, fontScale)) {
                    Surface(color = MaterialTheme.colorScheme.surfaceContainer) {
                        Column(Modifier.requiredWidth(widthDp.dp)) {
                            CategoryFilterContent(
                                categories = categories,
                                included = included,
                                excluded = excluded,
                                detailsText = "Updates in a hidden category never show.",
                                onCycleCategory = onCycle,
                                onReset = onReset,
                            )
                        }
                    }
                }
            }
        }
        composeRule.waitForIdle()
    }

    @Test
    fun `header texts for 0 1 and 3 filters of four categories`() {
        var included by mutableStateOf(emptySet<String>())
        var excluded by mutableStateOf(emptySet<String>())
        composeRule.setContent {
            TachiyomiPreviewTheme {
                Surface {
                    CategoryFilterContent(categories, included, excluded, "Note", {}, {})
                }
            }
        }
        composeRule.onNodeWithText(context.stringResource(AYMR.strings.filter_sheet_all_shown)).assertIsDisplayed()
        composeRule.onNodeWithText(
            context.pluralStringResource(AYMR.plurals.filter_sheet_categories_no_filter, 4),
        ).assertIsDisplayed()
        included = setOf("1")
        composeRule.waitForIdle()
        composeRule.onNodeWithText(
            context.pluralStringResource(AYMR.plurals.filter_sheet_filters_on, 1, 1),
        ).assertIsDisplayed()
        composeRule.onNodeWithText(
            context.pluralStringResource(AYMR.plurals.filter_sheet_of_categories, 4, 4),
        ).assertIsDisplayed()
        included = setOf("1", "2")
        excluded = setOf("3")
        composeRule.waitForIdle()
        composeRule.onNodeWithText(
            context.pluralStringResource(AYMR.plurals.filter_sheet_filters_on, 3, 3),
        ).assertIsDisplayed()
    }

    @Test
    fun `Reset is disabled without a filter and calls onReset with one`() {
        var resets = 0
        var included by mutableStateOf(emptySet<String>())
        composeRule.setContent {
            TachiyomiPreviewTheme {
                Surface {
                    CategoryFilterContent(categories, included, emptySet(), "Note", {}, { resets++ })
                }
            }
        }
        composeRule.onNodeWithText(context.stringResource(MR.strings.action_reset)).assertIsNotEnabled()
        assertEquals(0, resets)
        included = setOf("1")
        composeRule.waitForIdle()
        composeRule.onNodeWithText(context.stringResource(MR.strings.action_reset)).assertIsEnabled().performClick()
        assertEquals(1, resets)
    }

    @Test
    fun `three states show the right name and second line`() {
        var included by mutableStateOf(emptySet<String>())
        var excluded by mutableStateOf(emptySet<String>())
        composeRule.setContent {
            TachiyomiPreviewTheme {
                Surface {
                    CategoryFilterContent(categories, included, excluded, "Note", {}, {})
                }
            }
        }
        composeRule.onNodeWithText("Watching").assertIsDisplayed()
        composeRule.onNodeWithText("Only Watching", useUnmergedTree = true).assertDoesNotExist()
        included = setOf("1")
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Only Watching").assertIsDisplayed()
        composeRule.onNodeWithText("Tap again: Hide Watching").assertIsDisplayed()
        included = emptySet()
        excluded = setOf("1")
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Hide Watching").assertIsDisplayed()
        composeRule.onNodeWithText("Tap again: off").assertIsDisplayed()
    }

    @Test
    fun `a tap gives the category to the callback one time`() {
        val cycled = mutableListOf<Category>()
        setContent(onCycle = { cycled += it })
        composeRule.onNodeWithText("Watching").performClick()
        assertEquals(listOf(categories[0]), cycled)
    }

    @Test
    fun `a row is one checkbox with on or off`() {
        setContent(included = setOf("1"))
        val node = composeRule.onNode(
            isToggleable() and SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Checkbox) and
                androidx.compose.ui.test.hasText("Only Watching"),
        )
        node.assertIsOn()
        composeRule.onNodeWithText("Only Watching").assertIsDisplayed()
        composeRule.onNode(
            isToggleable() and SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Checkbox) and
                androidx.compose.ui.test.hasText("Reading"),
        ).assertIsOff()
    }

    @Test
    fun `rows keep height and position in all states at 1_0 1_3 and 2_0`() {
        widthDp = 320
        var included by mutableStateOf(emptySet<String>())
        var excluded by mutableStateOf(emptySet<String>())
        composeRule.setContent {
            TachiyomiPreviewTheme {
                CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, fontScale)) {
                    Surface(color = MaterialTheme.colorScheme.surfaceContainer) {
                        Column(Modifier.requiredWidth(widthDp.dp)) {
                            CategoryFilterContent(categories, included, excluded, "Note", {}, {})
                        }
                    }
                }
            }
        }
        listOf(1f, 1.3f, 2f).forEach { scale ->
            fontScale = scale
            composeRule.waitForIdle()
            val root = composeRule.onRoot().fetchSemanticsNode().boundsInRoot
            assertEquals("width at $scale", 320f * context.resources.displayMetrics.density, root.width)
            included = emptySet()
            excluded = emptySet()
            composeRule.waitForIdle()
            val off = composeRule.onNode(
                isToggleable() and
                    SemanticsMatcher.expectValue(
                        SemanticsProperties.StateDescription,
                        context.stringResource(MR.strings.off),
                    ) and
                    androidx.compose.ui.test.hasText("Watching"),
            ).fetchSemanticsNode().boundsInRoot
            included = setOf("1")
            composeRule.waitForIdle()
            val on = composeRule.onNode(
                isToggleable() and
                    SemanticsMatcher.expectValue(
                        SemanticsProperties.StateDescription,
                        context.stringResource(MR.strings.on),
                    ) and
                    androidx.compose.ui.test.hasText("Only Watching"),
            ).fetchSemanticsNode().boundsInRoot
            excluded = setOf("1")
            included = emptySet()
            composeRule.waitForIdle()
            val hidden = composeRule.onNode(
                isToggleable() and
                    SemanticsMatcher.expectValue(
                        SemanticsProperties.StateDescription,
                        context.stringResource(MR.strings.on),
                    ) and
                    androidx.compose.ui.test.hasText("Hide Watching"),
            ).fetchSemanticsNode().boundsInRoot
            assertEquals("height off/on at $scale", off.height, on.height)
            assertEquals("height off/hidden at $scale", off.height, hidden.height)
            assertEquals("top off/on at $scale", off.top, on.top)
            assertEquals("top off/hidden at $scale", off.top, hidden.top)
        }
    }

    @Test
    fun `first category stays visible when categories arrive after an empty sheet`() {
        var loaded by mutableStateOf(emptyList<Category>())
        composeRule.setContent {
            TachiyomiPreviewTheme {
                Surface {
                    CategoryFilterContent(loaded, emptySet(), emptySet(), "Note", {}, {})
                }
            }
        }
        loaded =
            (1..20).map {
                Category(id = it.toLong(), name = "Category $it", order = it.toLong(), flags = 0L, hidden = false)
            }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Category 1").assertIsDisplayed()
    }

    @Test
    fun `first category stays visible in a small window when categories arrive`() {
        var loaded by mutableStateOf(emptyList<Category>())
        composeRule.setContent {
            TachiyomiPreviewTheme {
                Surface {
                    Column(Modifier.requiredWidth(320.dp).requiredHeight(300.dp)) {
                        CategoryFilterContent(loaded, emptySet(), emptySet(), "Note", {}, {})
                    }
                }
            }
        }
        loaded =
            (1..20).map {
                Category(id = it.toLong(), name = "Category $it", order = it.toLong(), flags = 0L, hidden = false)
            }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Category 1").assertIsDisplayed()
    }

    @Test
    fun `the details text is the last line`() {
        setContent()
        val details = composeRule.onNodeWithText("Updates in a hidden category never show.")
            .fetchSemanticsNode().boundsInRoot.top
        val lastRow = composeRule.onAllNodes(isToggleable()).fetchSemanticsNodes().maxOf { it.boundsInRoot.bottom }
        assertTrue(details >= lastRow)
    }
}
