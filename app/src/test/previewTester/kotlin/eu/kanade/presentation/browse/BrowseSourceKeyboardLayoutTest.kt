package eu.kanade.presentation.browse

import android.app.Application
import android.graphics.Insets
import android.view.View
import android.view.WindowInsets
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.dp
import eu.kanade.presentation.theme.TachiyomiPreviewTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.math.roundToInt

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [34], qualifiers = "w411dp-h891dp")
class BrowseSourceKeyboardLayoutTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun lastRowAndSnackbarClearTheImeWithoutExtraNavigationBarPadding() {
        lateinit var composeView: View
        val newUi = mutableStateOf(true)
        val imeHeight = 280
        val navigationBarHeight = 32
        composeRule.setContent {
            val view = LocalView.current
            SideEffect { composeView = view }
            TachiyomiPreviewTheme {
                Box(Modifier.fillMaxSize().testTag("viewport")) {
                    BrowseSourceScaffold(
                        newUi = newUi.value,
                        topBar = {},
                        snackbarHost = { Box(Modifier.size(32.dp).testTag("snackbar")) },
                    ) { contentPadding ->
                        Box(Modifier.fillMaxSize().padding(contentPadding)) {
                            Box(Modifier.align(Alignment.BottomCenter).size(32.dp).testTag("last row"))
                        }
                    }
                }
            }
        }
        composeRule.runOnIdle {
            composeView.dispatchApplyWindowInsets(
                WindowInsets.Builder()
                    .setInsets(WindowInsets.Type.navigationBars(), Insets.of(0, 0, 0, navigationBarHeight))
                    .setVisible(WindowInsets.Type.navigationBars(), true)
                    .setInsets(WindowInsets.Type.ime(), Insets.of(0, 0, 0, imeHeight))
                    .setVisible(WindowInsets.Type.ime(), true)
                    .build(),
            )
        }

        val keyboardTop = bottomOf("viewport") - imeHeight
        val expectedBottoms = mapOf("last row" to keyboardTop, "snackbar" to keyboardTop)
        val actualBottoms = expectedBottoms.keys.associateWith(::bottomOf)
        assertEquals("Bottom edges with the keyboard open", expectedBottoms, actualBottoms)

        composeRule.runOnIdle { newUi.value = false }
        val navigationBarTop = bottomOf("viewport") - navigationBarHeight
        assertEquals(
            "Bottom edges with the redesign off",
            expectedBottoms.mapValues { navigationBarTop },
            expectedBottoms.keys.associateWith(::bottomOf),
        )
    }

    private fun bottomOf(tag: String): Int =
        composeRule.onNodeWithTag(tag).fetchSemanticsNode().boundsInRoot.bottom.roundToInt()
}
