package eu.kanade.presentation.more.settings

import android.app.Application
import android.os.SystemClock
import android.view.KeyEvent
import androidx.activity.ComponentActivity
import androidx.activity.ComponentDialog
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.text.input.TextFieldValue
import eu.kanade.presentation.components.SettingsSheet
import eu.kanade.presentation.more.settings.components.TextFieldSheetContent
import eu.kanade.presentation.theme.TachiyomiPreviewTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowDialog
import java.io.ByteArrayOutputStream
import java.io.PrintStream

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = Application::class, sdk = [34], qualifiers = "w320dp-h640dp-xhdpi")
class EscapeSettingsSheetsTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    @Before
    fun setUp() {
        composeRule.activity.setTheme(eu.kanade.tachiyomi.R.style.Theme_Tachiyomi)
    }

    @Test
    fun sheetTakesFocusOnOpenSoEscapeWithoutBackCloses() {
        var show by mutableStateOf(true)
        var closes = 0
        composeRule.setContent {
            TachiyomiPreviewTheme {
                if (show) {
                    SettingsSheet(
                        onDismissRequest = {
                            closes++
                            show = false
                        },
                        title = "Only sheet",
                    ) {
                        Text("Sheet body")
                    }
                }
            }
        }
        composeRule.onNodeWithText("Only sheet").assertIsDisplayed()

        pressEscape()

        assertEquals(1, closes)
        composeRule.onNodeWithText("Only sheet").assertDoesNotExist()
    }

    @Test
    fun sheetFocusRequestFindsItsTarget() {
        var show by mutableStateOf(true)
        val output = ByteArrayOutputStream()
        val original = System.out
        try {
            System.setOut(PrintStream(output, true))
            composeRule.setContent {
                TachiyomiPreviewTheme {
                    if (show) {
                        SettingsSheet(
                            onDismissRequest = { show = false },
                            title = "Only sheet",
                        ) {
                            Text("Sheet body")
                        }
                    }
                }
            }
            composeRule.waitForIdle()
        } finally {
            System.setOut(original)
        }

        assertFalse(output.toString().contains("FocusRequester is not initialized"))
        composeRule.onNodeWithText("Only sheet").assertIsDisplayed()
    }

    @Test
    fun escapeWithOnBackGoesBackOnePageAndKeepsTheSheet() {
        var show by mutableStateOf(true)
        var page by mutableStateOf(2)
        var closes = 0
        composeRule.setContent {
            TachiyomiPreviewTheme {
                if (show) {
                    SettingsSheet(
                        onDismissRequest = {
                            closes++
                            show = false
                        },
                        title = "Page $page",
                        onBack = {
                            if (page > 1) {
                                page--
                                true
                            } else {
                                false
                            }
                        },
                    ) {
                        Text("Sheet body")
                    }
                }
            }
        }
        composeRule.onNodeWithText("Page 2").assertIsDisplayed()

        pressEscape()
        assertEquals(1, page)
        assertEquals(0, closes)
        composeRule.onNodeWithText("Page 1").assertIsDisplayed()

        pressEscape()
        assertEquals(1, closes)
        composeRule.onNodeWithText("Page 1").assertDoesNotExist()
    }

    @Test
    fun heldEscapeCallsBackOnlyOnce() {
        var show by mutableStateOf(true)
        var page by mutableStateOf(2)
        var closes = 0
        var backs = 0
        composeRule.setContent {
            TachiyomiPreviewTheme {
                if (show) {
                    SettingsSheet(
                        onDismissRequest = {
                            closes++
                            show = false
                        },
                        title = "Page $page",
                        onBack = {
                            backs++
                            if (page > 1) {
                                page--
                                true
                            } else {
                                false
                            }
                        },
                    ) {
                        Text("Sheet body")
                    }
                }
            }
        }
        composeRule.onNodeWithText("Page 2").assertIsDisplayed()

        pressEscape(held = true)

        assertEquals(1, backs)
        assertEquals(1, page)
        assertEquals(0, closes)
        composeRule.onNodeWithText("Page 1").assertIsDisplayed()
    }

    @Test
    fun escapeClosesWhileTheTextFieldHasFocus() {
        var show by mutableStateOf(true)
        var closes = 0
        composeRule.setContent {
            TachiyomiPreviewTheme {
                if (show) {
                    SettingsSheet(
                        onDismissRequest = {
                            closes++
                            show = false
                        },
                        title = "Text sheet",
                    ) {
                        TextFieldSheetContent(
                            title = "Text sheet",
                            info = null,
                            text = TextFieldValue("abc"),
                            onTextChange = {},
                            isSecret = false,
                            singleLine = true,
                            error = null,
                            confirmEnabled = true,
                            onConfirm = {},
                            onCancel = {},
                        )
                    }
                }
            }
        }
        composeRule.onNode(hasSetTextAction()).performClick()
        composeRule.onNode(hasSetTextAction()).assertIsFocused()

        pressEscape()

        assertEquals(1, closes)
        composeRule.onNodeWithText("Text sheet").assertDoesNotExist()
    }

    private fun pressEscape(held: Boolean = false) {
        val dialog = ShadowDialog.getLatestDialog() as ComponentDialog
        composeRule.runOnIdle {
            val now = SystemClock.uptimeMillis()
            dialog.dispatchKeyEvent(KeyEvent(now, now, KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_ESCAPE, 0))
            if (held) {
                dialog.dispatchKeyEvent(KeyEvent(now, now + 50, KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_ESCAPE, 1))
            }
            dialog.dispatchKeyEvent(KeyEvent(now, now + 100, KeyEvent.ACTION_UP, KeyEvent.KEYCODE_ESCAPE, 0))
        }
        composeRule.waitForIdle()
    }
}
