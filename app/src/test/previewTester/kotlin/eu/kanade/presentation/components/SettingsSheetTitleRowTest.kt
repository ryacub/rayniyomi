package eu.kanade.presentation.components

import android.app.Application
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.text.TextLayoutResult
import eu.kanade.presentation.theme.TachiyomiPreviewTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * The title row sits outside a Surface in these tests, so the title only has a readable color in dark mode
 * when the row sets it itself. This is the row that the sheets and their previews draw.
 */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [34], qualifiers = "night")
class SettingsSheetTitleRowTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun titleColor(title: String): Color {
        val results = mutableListOf<TextLayoutResult>()
        val node = composeRule.onNodeWithText(title).fetchSemanticsNode()
        val action = node.config.getOrNull(SemanticsActions.GetTextLayoutResult)!!.action!!
        check(action(results)) { "No text layout for $title" }
        return results.single().layoutInput.style.color
    }

    @Test
    fun `the title uses the onSurface color in dark mode`() {
        var onSurface = Color.Unspecified
        composeRule.setContent {
            TachiyomiPreviewTheme {
                onSurface = MaterialTheme.colorScheme.onSurface
                SettingsSheetTitleRow(title = "Episode settings", trailing = null)
            }
        }
        composeRule.waitForIdle()

        assertNotEquals("the dark onSurface must not be black", Color.Black, onSurface)
        assertEquals(onSurface, titleColor("Episode settings"))
    }
}
