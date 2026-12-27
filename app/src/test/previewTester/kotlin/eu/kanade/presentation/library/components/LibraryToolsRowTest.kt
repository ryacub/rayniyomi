package eu.kanade.presentation.library.components

import android.app.Application
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertWidthIsAtLeast
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.click
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [34], qualifiers = "w360dp-h800dp")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class LibraryToolsRowTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun toolsExposeAccessibleButtonsAndCallbacks() {
        val clicked = mutableListOf<String>()
        composeRule.setContent {
            LibraryToolsRow(
                sortLabel = "Recent",
                activeFilterCount = 2,
                showsListIcon = true,
                isListScrolled = false,
                onClickSort = { clicked += "sort" },
                onClickFilter = { clicked += "filter" },
                onClickLayout = { clicked += "layout" },
            )
        }

        composeRule.onNodeWithContentDescription("Sort: Recent")
            .assertHasClickAction().assertHeightIsAtLeast(48.dp).assertWidthIsAtLeast(48.dp).performClick()
        composeRule.onNodeWithContentDescription("Filter, 2 active")
            .assertHasClickAction().assertHeightIsAtLeast(48.dp).assertWidthIsAtLeast(48.dp).performClick()
        composeRule.onNodeWithContentDescription("Switch to list view")
            .assertHasClickAction().assertHeightIsAtLeast(48.dp).assertWidthIsAtLeast(48.dp).performClick()
        composeRule.runOnIdle { assertEquals(listOf("sort", "filter", "layout"), clicked) }
    }

    @Test
    fun fadeDoesNotBlockContentTaps() {
        val clicked = mutableIntStateOf(0)
        composeRule.setContent {
            Column {
                LibraryToolsRow("Recent", 0, true, true, {}, {}, {}, Modifier.testTag("tools"))
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(40.dp)
                        .background(Color.Red)
                        .clickable { clicked.intValue++ }
                        .testTag("content"),
                )
            }
        }
        val row = composeRule.onNodeWithTag("tools")
        val rowBottom = row.fetchSemanticsNode().boundsInRoot.bottom
        val pixelY = (rowBottom + with(composeRule.density) { 8.dp.toPx() }).toInt()
        val pixelX = with(composeRule.density) { 10.dp.toPx() }.toInt()
        val pixel = composeRule.onRoot().captureToImage().toPixelMap()[pixelX, pixelY]
        assertNotEquals(Color.Red.toArgb(), pixel.toArgb())
        composeRule.onNodeWithTag("content").performTouchInput { click(Offset(x = 10.dp.toPx(), y = 8.dp.toPx())) }
        composeRule.runOnIdle { assertEquals(1, clicked.intValue) }
    }

    @Test
    fun fadeIsAbsentWhenListIsAtTheTop() {
        composeRule.setContent {
            Column {
                LibraryToolsRow("Recent", 0, true, false, {}, {}, {}, Modifier.testTag("tools"))
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(40.dp)
                        .background(Color.Red)
                        .testTag("content"),
                )
            }
        }
        val rowBottom = composeRule.onNodeWithTag("tools").fetchSemanticsNode().boundsInRoot.bottom
        val pixelY = (rowBottom + with(composeRule.density) { 8.dp.toPx() }).toInt()
        val pixelX = with(composeRule.density) { 10.dp.toPx() }.toInt()
        val pixel = composeRule.onRoot().captureToImage().toPixelMap()[pixelX, pixelY]
        assertEquals(Color.Red.toArgb(), pixel.toArgb())
    }
}
