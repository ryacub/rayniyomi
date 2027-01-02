package eu.kanade.presentation.components

import android.app.Application
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.FilterList
import androidx.compose.material3.Surface
import androidx.compose.ui.test.assertDoesNotExist
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import eu.kanade.presentation.theme.TachiyomiPreviewTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [34])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class AppBarActionCountTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `no count draws no badge and keeps the title as description`() {
        composeRule.setContent {
            TachiyomiPreviewTheme {
                Surface {
                    AppBarActionButton(
                        AppBar.Action(
                            title = "Filter",
                            icon = Icons.Outlined.FilterList,
                            onClick = {},
                        ),
                    )
                }
            }
        }
        composeRule.onNodeWithContentDescription("Filter").assertIsDisplayed()
        composeRule.onNodeWithText("2", useUnmergedTree = true).assertDoesNotExist()
    }

    @Test
    fun `a count draws the number and the spoken text`() {
        composeRule.setContent {
            TachiyomiPreviewTheme {
                Surface {
                    AppBarActionButton(
                        AppBar.Action(
                            title = "Filter",
                            icon = Icons.Outlined.FilterList,
                            onClick = {},
                            count = AppBar.ActionCount(2, "Filter, 2 filters on"),
                        ),
                    )
                }
            }
        }
        composeRule.onNodeWithText("2", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Filter, 2 filters on").assertIsDisplayed()
    }
}
