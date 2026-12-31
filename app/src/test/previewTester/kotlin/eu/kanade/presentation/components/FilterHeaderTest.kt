package eu.kanade.presentation.components

import android.app.Application
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import eu.kanade.presentation.theme.TachiyomiPreviewTheme
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [34], qualifiers = "w390dp-h800dp-mdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class FilterHeaderTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun setHeader(fontScale: Float) {
        composeRule.setContent {
            TachiyomiPreviewTheme {
                CompositionLocalProvider(
                    LocalDensity provides Density(LocalDensity.current.density, fontScale),
                ) {
                    androidx.compose.foundation.layout.Column(Modifier.width(390.dp)) {
                        FilterHeader(
                            count = "1,100",
                            line = "of 1,100 chapters",
                            onReset = {},
                            resetEnabled = true,
                        )
                    }
                }
            }
        }
        composeRule.waitForIdle()
    }

    @Test
    fun `reset is below the count at font scale 1_3`() {
        setHeader(1.3f)

        val count = composeRule.onNode(hasText("1,100"), useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
        val reset = composeRule.onNode(hasText("Reset"), useUnmergedTree = true)
            .assertIsDisplayed().fetchSemanticsNode().boundsInRoot

        assertTrue("reset is below the count", reset.top >= count.bottom)
    }

    @Test
    fun `reset is beside the count at font scale 1_29`() {
        setHeader(1.29f)

        val count = composeRule.onNode(hasText("1,100"), useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
        val reset = composeRule.onNode(hasText("Reset"), useUnmergedTree = true)
            .assertIsDisplayed().fetchSemanticsNode().boundsInRoot

        assertTrue("reset is beside the count", reset.left >= count.right)
    }
}
