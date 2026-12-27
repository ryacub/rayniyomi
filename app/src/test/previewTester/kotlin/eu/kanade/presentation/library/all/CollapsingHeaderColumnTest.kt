package eu.kanade.presentation.library.all

import android.app.Application
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTopPositionInRootIsEqualTo
import androidx.compose.ui.test.hasAnyDescendant
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.isNotDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeUp
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [34], qualifiers = "w914dp-h411dp")
class CollapsingHeaderColumnTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `a drag on a header taller than the screen reveals the content`() {
        setTallHeader()
        assertTrue(composeRule.onNodeWithTag("row 0").isNotDisplayed())

        composeRule.onNodeWithTag("viewport").performTouchInput { swipeUp() }

        composeRule.onNodeWithTag("row 0").assertIsDisplayed()
    }

    @Test
    fun `an accessibility scroll on the header reveals the content`() {
        setTallHeader()

        composeRule.onNode(hasScrollAction() and hasAnyDescendant(hasTestTag("header")))
            .performSemanticsAction(SemanticsActions.ScrollBy) { it(0f, 2000f) }

        composeRule.onNodeWithTag("row 0").assertIsDisplayed()
    }

    @Test
    fun `a header taller than the screen starts at its top edge`() {
        setTallHeader()

        composeRule.onNodeWithTag("header").assertTopPositionInRootIsEqualTo(0.dp)
    }

    @Test
    fun `a header that gets shorter while collapsed opens by the amount scrolled`() {
        val headerHeight = mutableStateOf(600.dp)
        setTallHeader(headerHeight)
        val header = composeRule.onNode(hasScrollAction() and hasAnyDescendant(hasTestTag("header")))
        header.performSemanticsAction(SemanticsActions.ScrollBy) { it(0f, 2000f) }

        composeRule.runOnIdle { headerHeight.value = 200.dp }
        header.performSemanticsAction(SemanticsActions.ScrollBy) { it(0f, -50f) }

        composeRule.onNodeWithTag("row 0").assertTopPositionInRootIsEqualTo(50.dp)
    }

    @Test
    fun pinnedToolsStayVisibleAfterHeaderCollapse() {
        composeRule.setContent {
            Box(Modifier.height(320.dp).testTag("viewport")) {
                CollapsingHeaderColumn(
                    header = { Box(Modifier.fillMaxWidth().height(600.dp).testTag("header")) },
                    pinned = { Box(Modifier.fillMaxWidth().height(48.dp).testTag("tools")) },
                ) {
                    LazyColumn {
                        items(20) { index -> Box(Modifier.fillMaxWidth().height(80.dp).testTag("row $index")) }
                    }
                }
            }
        }
        composeRule.onNode(hasScrollAction() and hasAnyDescendant(hasTestTag("header")))
            .performSemanticsAction(SemanticsActions.ScrollBy) { it(0f, 2000f) }
        composeRule.onNodeWithTag("tools").assertIsDisplayed().assertTopPositionInRootIsEqualTo(0.dp)
        composeRule.onNodeWithTag("row 0").assertIsDisplayed()
    }

    private fun setTallHeader(headerHeight: State<Dp> = mutableStateOf(600.dp)) {
        composeRule.setContent {
            Box(Modifier.height(400.dp).testTag("viewport")) {
                CollapsingHeaderColumn(
                    header = { Box(Modifier.fillMaxWidth().height(headerHeight.value).testTag("header")) },
                ) {
                    LazyColumn {
                        items(20) { index ->
                            Box(Modifier.fillMaxWidth().height(80.dp).testTag("row $index"))
                        }
                    }
                }
            }
        }
    }
}
