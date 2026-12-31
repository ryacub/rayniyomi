package eu.kanade.presentation.more.settings

import android.app.Application
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CollectionsBookmark
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.PlayCircleOutline
import androidx.compose.material3.Button
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.input.InputMode
import androidx.compose.ui.input.InputModeManager
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalInputModeManager
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasStateDescription
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.requestFocus
import androidx.compose.ui.test.swipeRight
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import dev.icerock.moko.resources.StringResource
import eu.kanade.presentation.components.TabContent
import eu.kanade.presentation.components.TabbedScreen
import eu.kanade.presentation.more.settings.components.CheckMarkRow
import eu.kanade.presentation.more.settings.components.ConnectedButtons
import eu.kanade.presentation.more.settings.components.EmptyPage
import eu.kanade.presentation.more.settings.components.EmptyPageAction
import eu.kanade.presentation.more.settings.components.ErrorPage
import eu.kanade.presentation.more.settings.components.MainButton
import eu.kanade.presentation.more.settings.components.SettingsTextField
import eu.kanade.presentation.theme.TachiyomiPreviewTheme
import kotlinx.collections.immutable.persistentListOf
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowToast
import tachiyomi.core.common.i18n.stringResource
import tachiyomi.i18n.MR
import tachiyomi.i18n.aniyomi.AYMR

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = Application::class, sdk = [34], qualifiers = "w411dp-h891dp")
class SettingsPartsTest {

    @get:Rule
    val composeRule = createComposeRule()

    private lateinit var colors: ColorScheme

    @Test
    fun okClosesTheRestartSnackbar() {
        openRestartPage(newLook = true)

        composeRule.onNodeWithText(CHANGE).performClick()

        composeRule.onNodeWithText(string(MR.strings.requires_app_restart)).assertIsDisplayed()
        composeRule.onNodeWithText(string(MR.strings.action_ok)).performClick()
        composeRule.onNodeWithText(string(MR.strings.requires_app_restart)).assertDoesNotExist()
        assertEquals(0, ShadowToast.shownToastCount())
    }

    @Test
    fun aSecondRestartMessageReplacesTheFirst() {
        openRestartPage(newLook = true)

        composeRule.onNodeWithText(CHANGE).performClick()
        composeRule.onNodeWithText(CHANGE).performClick()

        composeRule.onNodeWithText(string(MR.strings.action_ok)).performClick()
        composeRule.onNodeWithText(string(MR.strings.requires_app_restart)).assertDoesNotExist()
    }

    @Test
    fun restartMessageIsAToastInTheOldLook() {
        openRestartPage(newLook = false)

        composeRule.onNodeWithText(CHANGE).performClick()
        composeRule.waitForIdle()

        assertEquals(string(MR.strings.requires_app_restart), ShadowToast.getTextOfLatestToast())
        composeRule.onNodeWithText(string(MR.strings.requires_app_restart)).assertDoesNotExist()
    }

    @Test
    fun okOnASettingsPageUsesInverseOnSurface() {
        openRestartPage(newLook = true)

        composeRule.onNodeWithText(CHANGE).performClick()

        assertEquals(colors.inverseOnSurface, textColor(string(MR.strings.action_ok)))
    }

    @Test
    fun okInTheRestartPreviewUsesInverseOnSurface() {
        setNewLookContent { RestartSnackbarSample() }

        assertEquals(colors.inverseOnSurface, textColor(string(MR.strings.action_ok)))
    }

    @Test
    fun lockedMainButtonShowsItsReason() {
        var clicks = 0
        var locked by mutableStateOf(true)
        setNewLookContent {
            MainButton(text = "Start", onClick = { clicks++ }, enabled = !locked, lockedReason = "Pick a folder")
        }

        composeRule.onNodeWithText("Pick a folder").assertIsDisplayed()
        composeRule.onNodeWithText("Start")
            .assert(hasStateDescription("Pick a folder"))
            .assertIsNotEnabled()
            .performClick()
        composeRule.waitForIdle()
        assertEquals(0, clicks)

        locked = false

        composeRule.onNodeWithText("Pick a folder").assertDoesNotExist()
        composeRule.onNodeWithText("Start").performClick()
        composeRule.waitForIdle()
        assertEquals(1, clicks)
    }

    @Test
    fun textFieldShowsItsErrorAndLocksSave() {
        var errorMessage by mutableStateOf<String?>("Enter a number")
        setNewLookContent {
            Column {
                SettingsTextField(value = "abc", onValueChange = {}, label = "Port", errorMessage = errorMessage)
                MainButton(text = "Save", onClick = {}, enabled = errorMessage == null)
            }
        }

        composeRule.onNodeWithText("Enter a number", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNode(hasSetTextAction())
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.Error, "Enter a number"))
        composeRule.onNodeWithText("Save").assertIsNotEnabled()

        errorMessage = null

        composeRule.onNodeWithText("Enter a number", useUnmergedTree = true).assertDoesNotExist()
        composeRule.onNode(hasSetTextAction()).assert(SemanticsMatcher.keyNotDefined(SemanticsProperties.Error))
        composeRule.onNodeWithText("Save").assertIsEnabled()
    }

    @Test
    fun secretStaysHiddenUntilTheEyeIsTapped() {
        setNewLookContent {
            SettingsTextField(value = "s3cret", onValueChange = {}, label = "Password", isSecret = true)
        }

        composeRule.onNode(hasSetTextAction()).assertIsDisplayed()
        assertEquals("••••••", editableText())
        composeRule.onNodeWithContentDescription(string(MR.strings.action_show_text)).performClick()

        assertEquals("s3cret", editableText())
    }

    @Test
    fun crossClearsTheTextField() {
        var clears = 0
        var value by mutableStateOf("query")
        setNewLookContent {
            SettingsTextField(
                value = value,
                onValueChange = { value = it },
                label = "Name",
                onClear = { clears++ },
            )
        }

        composeRule.onNodeWithContentDescription(clearText()).performClick()
        composeRule.waitForIdle()
        assertEquals(1, clears)

        value = ""

        composeRule.onNodeWithContentDescription(clearText()).assertDoesNotExist()
    }

    @Test
    fun textFieldKeepsTheSelectionOfATextFieldValue() {
        setNewLookContent {
            SettingsTextField(
                value = TextFieldValue("selected text", TextRange(1, 4)),
                onValueChange = {},
                label = "Config",
            )
        }

        composeRule.onNode(hasSetTextAction())
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.TextSelectionRange, TextRange(1, 4)))
        assertEquals("selected text", editableText())
    }

    @Test
    fun emptyPageHasAButtonOnlyWithAnAction() {
        var calls = 0
        var action by mutableStateOf<EmptyPageAction?>(null)
        setNewLookContent { EmptyPage(icon = Icons.Outlined.Info, text = "Nothing here", action = action) }

        composeRule.onAllNodes(hasClickAction()).assertCountEquals(0)

        action = EmptyPageAction("Add one") { calls++ }

        composeRule.onAllNodes(hasClickAction()).assertCountEquals(1)
        composeRule.onNodeWithText("Add one").performClick()
        composeRule.waitForIdle()
        assertEquals(1, calls)
    }

    @Test
    fun errorPageCallsRetry() {
        var calls = 0
        setNewLookContent { ErrorPage(text = "No network", onRetry = { calls++ }) }

        composeRule.onNodeWithText(string(MR.strings.action_retry)).performClick()
        composeRule.waitForIdle()

        assertEquals(1, calls)
    }

    @Test
    fun checkMarkRowsSpeakTheSelectedOne() {
        setNewLookContent {
            Column(modifier = Modifier.selectableGroup()) {
                CheckMarkRow(title = "First", selected = false, onClick = {})
                CheckMarkRow(title = "Second", selected = true, onClick = {})
            }
        }
        val isRadioButton = SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.RadioButton)

        composeRule.onNodeWithText("First").assert(isRadioButton).assertIsNotSelected()
        composeRule.onNodeWithText("Second").assert(isRadioButton).assertIsSelected()
    }

    @Test
    fun focusedCheckMarkRowHasAPrimaryOutline() {
        val primary = setKeyboardContent {
            Column {
                CheckMarkRow(title = "First", selected = false, onClick = {})
                CheckMarkRow(title = "Second", selected = false, onClick = {})
            }
        }

        assertOutlineOnFocus(composeRule.onNodeWithText("First"), primary, edge = 1)
        assertNotEquals(primary, pixelAtTop(composeRule.onNodeWithText("Second"), edge = 1))
    }

    @Test
    fun focusedMainButtonHasAPrimaryOutline() {
        val primary = setKeyboardContent { MainButton(text = "Start", onClick = {}) }

        // The outline is outside the button, in the padding around it.
        assertOutlineOnFocus(composeRule.onNodeWithText("Start"), primary, edge = -3)
    }

    @Test
    fun focusedEmptyPageButtonHasAPrimaryOutline() {
        val primary = setKeyboardContent {
            EmptyPage(icon = Icons.Outlined.Info, text = "Nothing here", action = EmptyPageAction("Add one") {})
        }

        assertOutlineOnFocus(composeRule.onNodeWithText("Add one"), primary, edge = -3)
    }

    @Test
    fun focusedTextFieldButtonsHaveAPrimaryOutline() {
        val primary = setKeyboardContent {
            SettingsTextField(value = "s3cret", onValueChange = {}, label = "Password", isSecret = true, onClear = {})
        }

        assertOutlineOnFocus(composeRule.onNodeWithContentDescription(clearText()), primary, edge = 1)
        assertOutlineOnFocus(
            composeRule.onNodeWithContentDescription(string(MR.strings.action_show_text)),
            primary,
            edge = 1,
        )
    }

    @Test
    fun connectedButtonsSelectOneOfThree() {
        val selections = mutableListOf<Int>()
        setNewLookContent {
            ConnectedButtons(
                label = "Layout",
                options = persistentListOf("One", "Two", "Three"),
                selectedIndex = 1,
                onSelect = { selections += it },
            )
        }

        composeRule.onNodeWithText("One").assertIsNotSelected()
        composeRule.onNodeWithText("Two").assertIsSelected()
        composeRule.onNodeWithText("Three").assertIsNotSelected().performClick()
        composeRule.onNodeWithText("Two").performClick()
        composeRule.waitForIdle()
        assertEquals(listOf(2), selections)
    }

    @Test
    fun connectedButtonsStackAtLargeText() {
        val options = persistentListOf("Compact", "Comfortable", "Cover only")
        setNewLookContent {
            CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, 2f)) {
                ConnectedButtons(
                    label = "Layout",
                    options = options,
                    selectedIndex = 0,
                    onSelect = {},
                    modifier = Modifier.width(320.dp),
                )
            }
        }

        val bounds = options.map { composeRule.onNodeWithText(it).assertIsDisplayed().getBoundsInRoot() }

        assertEquals(bounds.map { it.top }.sorted().distinct(), bounds.map { it.top })
        assertEquals(1, bounds.map { it.left }.distinct().size)
    }

    @Test
    fun mediaChipsFollowThePager() {
        openTabbedScreen(mediaChips = true)
        composeRule.onAllNodes(isTab()).assertCountEquals(0)

        composeRule.onNodeWithText(string(AYMR.strings.label_manga)).performClick()

        composeRule.onNodeWithText(PAGE_TWO).assertIsDisplayed()
        composeRule.onNodeWithText(string(AYMR.strings.label_manga)).assertIsSelected()

        composeRule.onRoot().performTouchInput { swipeRight() }

        composeRule.onNodeWithText(PAGE_ONE).assertIsDisplayed()
        composeRule.onNodeWithText(string(AYMR.strings.label_anime)).assertIsSelected()
    }

    @Test
    fun tabbedScreenKeepsItsTabRowByDefault() {
        openTabbedScreen(mediaChips = false)

        composeRule.onAllNodes(isTab()).assertCountEquals(2)
    }

    private fun openRestartPage(newLook: Boolean) {
        composeRule.setContent {
            TachiyomiPreviewTheme {
                colors = MaterialTheme.colorScheme
                CompositionLocalProvider(LocalNewSettingsLook provides newLook) {
                    PreferenceScaffold(
                        titleRes = MR.strings.label_settings,
                        itemsProvider = {
                            listOf(
                                Preference.PreferenceItem.CustomPreference(title = CHANGE) {
                                    val showRestartMessage = rememberRestartMessage()
                                    Button(onClick = showRestartMessage) { Text(CHANGE) }
                                },
                            )
                        },
                    )
                }
            }
        }
    }

    private fun openTabbedScreen(mediaChips: Boolean) {
        setNewLookContent {
            TabbedScreen(
                titleRes = null,
                tabs = persistentListOf(
                    TabContent(
                        titleRes = AYMR.strings.label_anime,
                        content = { _, _ -> Box(Modifier.fillMaxSize()) { Text(PAGE_ONE) } },
                    ),
                    TabContent(
                        titleRes = AYMR.strings.label_manga,
                        content = { _, _ -> Box(Modifier.fillMaxSize()) { Text(PAGE_TWO) } },
                    ),
                ),
                mediaChips = if (mediaChips) {
                    persistentListOf(Icons.Outlined.PlayCircleOutline, Icons.Outlined.CollectionsBookmark)
                } else {
                    null
                },
            )
        }
    }

    private fun setNewLookContent(content: @Composable () -> Unit) {
        composeRule.setContent {
            TachiyomiPreviewTheme {
                colors = MaterialTheme.colorScheme
                CompositionLocalProvider(LocalNewSettingsLook provides true, content = content)
            }
        }
    }

    private fun setKeyboardContent(content: @Composable () -> Unit): Int {
        lateinit var inputModeManager: InputModeManager
        var primary = Color.Unspecified
        setNewLookContent {
            inputModeManager = LocalInputModeManager.current
            primary = MaterialTheme.colorScheme.primary
            Column {
                // Keyboard mode focuses the first button, so the part under test must come second.
                TextButton(onClick = {}) { Text("Before") }
                content()
            }
        }
        composeRule.runOnIdle { inputModeManager.requestInputMode(InputMode.Keyboard) }
        return primary.toArgb()
    }

    private fun assertOutlineOnFocus(node: SemanticsNodeInteraction, primary: Int, edge: Int) {
        assertNotEquals(primary, pixelAtTop(node, edge))

        node.requestFocus()
        composeRule.waitForIdle()

        assertEquals(primary, pixelAtTop(node, edge))
    }

    // `edge` counts pixels down from the top of the node.
    private fun pixelAtTop(node: SemanticsNodeInteraction, edge: Int): Int {
        val bounds = node.fetchSemanticsNode().boundsInRoot
        val pixels = composeRule.onRoot().captureToImage().toPixelMap()
        return pixels[bounds.center.x.toInt(), bounds.top.toInt() + edge].toArgb()
    }

    private fun isTab() = SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Tab)

    private fun editableText(): String =
        composeRule.onNode(hasSetTextAction()).fetchSemanticsNode().config[SemanticsProperties.EditableText].text

    private fun textColor(text: String): Color {
        val results = mutableListOf<TextLayoutResult>()
        val node = composeRule.onNodeWithText(text, useUnmergedTree = true).fetchSemanticsNode()
        composeRule.runOnIdle { node.config[SemanticsActions.GetTextLayoutResult].action?.invoke(results) }
        return results.single().layoutInput.style.color
    }

    private fun clearText() = string(MR.strings.pref_source_preference_clear_text)

    private fun string(resource: StringResource) =
        ApplicationProvider.getApplicationContext<Application>().stringResource(resource)

    private companion object {
        const val CHANGE = "Change a setting"
        const val PAGE_ONE = "Page one"
        const val PAGE_TWO = "Page two"
    }
}
