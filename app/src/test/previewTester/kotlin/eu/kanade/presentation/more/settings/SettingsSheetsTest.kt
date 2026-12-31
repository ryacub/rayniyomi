package eu.kanade.presentation.more.settings

import android.app.Application
import android.widget.EditText
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isHeading
import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.test.core.app.ApplicationProvider
import eu.kanade.presentation.more.settings.components.ChoiceSheetContent
import eu.kanade.presentation.more.settings.components.MultiChoiceSheetContent
import eu.kanade.presentation.more.settings.components.QuestionSheetContent
import eu.kanade.presentation.more.settings.components.TextFieldSheetContent
import eu.kanade.presentation.more.settings.widget.EditTextPreferenceWidget
import eu.kanade.presentation.more.settings.widget.ListPreferenceWidget
import eu.kanade.presentation.more.settings.widget.MultiSelectListPreferenceWidget
import eu.kanade.presentation.more.settings.widget.TriStateListDialog
import eu.kanade.presentation.theme.TachiyomiPreviewTheme
import eu.kanade.tachiyomi.ui.browse.sourceprefs.SourcePreferenceEditTextDialog
import eu.kanade.tachiyomi.ui.browse.sourceprefs.SourcePreferenceEditTextUiModel
import eu.kanade.tachiyomi.ui.browse.sourceprefs.SourcePreferenceMultiSelectDialog
import eu.kanade.tachiyomi.ui.browse.sourceprefs.SourcePreferenceMultiSelectUiModel
import kotlinx.collections.immutable.persistentMapOf
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import tachiyomi.core.common.i18n.stringResource
import tachiyomi.core.common.preference.Preference as PreferenceData
import tachiyomi.i18n.MR

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = Application::class, sdk = [34], qualifiers = "w320dp-h640dp-xhdpi")
class SettingsSheetsTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun oneChoiceWritesOnceAndCloses() {
        listOf(2, 8).forEach { count ->
            val entries = (1..count).associate { "v$it" to "Choice $it" }
            var stored by mutableStateOf("v1")
            val writes = mutableListOf<String>()
            setNewLookContent {
                ListPreferenceWidget(
                    value = stored,
                    title = "Pick one",
                    subtitle = null,
                    icon = null,
                    entries = entries,
                    onValueChange = {
                        writes += it
                        stored = it
                    },
                )
            }

            composeRule.onNodeWithText("Pick one").performClick()
            val radio = SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.RadioButton)
            composeRule.onNode(hasText("Choice 2") and radio).assertIsDisplayed().performClick()
            composeRule.waitForIdle()

            assertEquals(listOf("v2"), writes)
            composeRule.onNodeWithText("Choice 1").assertDoesNotExist()
            composeRule.onNodeWithText("Choice 2").assertIsDisplayed()

            composeRule.onNodeWithText("Pick one").performClick()
            composeRule.onNodeWithText("Cancel").assertDoesNotExist()
            composeRule.onNode(hasText("Choice 2") and radio).performClick()
            composeRule.waitForIdle()

            assertEquals(1, writes.size)

            composeRule.activityRule.scenario.recreate()
        }
    }

    @Test
    fun tapOnTheChosenValueCloses() {
        var stored by mutableStateOf("a")
        val writes = mutableListOf<String>()
        setNewLookContent { Choice(stored, mapOf("a" to "Alpha", "b" to "Beta"), { writes += it; stored = it }) }

        composeRule.onNodeWithText("Pick").performClick()
        composeRule.onNodeWithText("Alpha").performClick()
        composeRule.waitForIdle()

        assertTrue(writes.isEmpty())
        composeRule.onNodeWithText("Beta").assertDoesNotExist()
    }

    @Test
    fun refusedChoiceKeepsTheOldValue() {
        var stored by mutableStateOf("a")
        setNewLookContent {
            ListPreferenceWidget(
                value = stored,
                title = "Pick",
                subtitle = null,
                icon = null,
                entries = mapOf("a" to "Alpha", "b" to "Beta"),
                onValueChange = {},
            )
        }

        composeRule.onNodeWithText("Pick").performClick()
        val radio = SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.RadioButton)
        composeRule.onNode(hasText("Beta") and radio).performClick()
        composeRule.waitForIdle()

        assertEquals("a", stored)
        composeRule.onNodeWithText("Beta").assertDoesNotExist()
    }

    @Test
    fun longListOpensAtTheChosenRow() {
        val entries = (1..40).associate { "v$it" to "Row $it" }
        setNewLookContent { Choice("v35", entries, {}) }

        composeRule.onNodeWithText("Pick").performClick()

        composeRule.onNodeWithText("Row 35").assertIsDisplayed()
    }

    @Test
    fun severalChoicesWriteOnlyWithOk() {
        var stored by mutableStateOf(setOf("a"))
        val writes = mutableListOf<Set<String>>()
        setNewLookContent {
            MultiSelectListPreferenceWidget(
                preference = multiPref("Several"),
                values = stored,
                onValuesChange = { writes += it; stored = it },
            )
        }

        composeRule.onNode(hasText("Several") and isHeading()).assertDoesNotExist()
        composeRule.onNodeWithText("Several").performClick()
        composeRule.onNode(hasText("Several") and isHeading()).assertIsDisplayed()
        composeRule.onNode(hasText("Beta") and isToggleable()).performClick()
        composeRule.onNodeWithText(string(MR.strings.action_cancel)).performClick()
        composeRule.waitForIdle()
        assertTrue(writes.isEmpty())

        composeRule.onNodeWithText("Several").performClick()
        composeRule.onNode(hasText("Beta") and isToggleable()).performClick()
        composeRule.onNode(hasText("Gamma") and isToggleable()).performClick()
        composeRule.onNodeWithText(string(MR.strings.action_ok)).performClick()
        composeRule.waitForIdle()

        assertEquals(listOf(setOf("a", "b", "c")), writes)
    }

    @Test
    fun threeStatesNameTheNextTap() {
        setNewLookContent {
            var included by mutableStateOf(listOf<String>())
            var excluded by mutableStateOf(listOf<String>())
            TriStateListDialog(
                title = "Categories",
                items = listOf("Watching"),
                initialChecked = included,
                initialInversed = excluded,
                itemLabel = { it },
                onDismissRequest = {},
                onValueChanged = { i, e -> included = i; excluded = e },
            )
        }

        composeRule.onNode(hasText("Watching") and isToggleable()).performClick()
        composeRule.onNodeWithText("Include Watching").assertDoesNotExist()
        composeRule.onNodeWithText("Watching").assertIsDisplayed()
    }

    @Test
    fun threeStatesReturnBothListsWithOk() {
        var included by mutableStateOf(listOf<String>())
        var excluded by mutableStateOf(listOf<String>())
        var confirms = 0
        setNewLookContent {
            TriStateListDialog(
                title = "Categories",
                items = listOf("First", "Second"),
                initialChecked = included,
                initialInversed = excluded,
                itemLabel = { it },
                onDismissRequest = {},
                onValueChanged = { i, e ->
                    confirms++
                    included = i
                    excluded = e
                },
            )
        }

        val first = composeRule.onNode(hasText("First") and isToggleable())
        val second = composeRule.onNode(hasText("Second") and isToggleable())
        first.performClick()
        second.performClick()
        second.performClick()
        assertEquals(0, confirms)

        composeRule.onNodeWithText(string(MR.strings.action_ok)).performClick()
        composeRule.waitForIdle()

        assertEquals(1, confirms)
        assertEquals(listOf("First"), included)
        assertEquals(listOf("Second"), excluded)
    }

    @Test
    fun textLocksOkUntilItIsValid() {
        var value by mutableStateOf("abc")
        val writes = mutableListOf<String>()
        setNewLookContent {
            EditTextPreferenceWidget(
                title = "Name",
                subtitle = null,
                icon = null,
                value = value,
                onConfirm = { writes += it; value = it; true },
                canBeBlank = false,
                validate = { it.length >= 3 },
                errorMessage = { "Too short" },
            )
        }

        composeRule.onNodeWithText("Name").performClick()
        val field = composeRule.onNode(hasSetTextAction() and hasText("Name"))
        val ok = composeRule.onNodeWithText(string(MR.strings.action_ok))
        ok.assertIsNotEnabled()
        field.performTextReplacement("")
        ok.assertIsNotEnabled()
        field.performTextReplacement("ab")
        ok.assertIsNotEnabled()
        composeRule.onNodeWithText("Too short").assertIsDisplayed()
        field.performTextReplacement("abcd")
        ok.assertIsEnabled().performClick()
        composeRule.waitForIdle()

        assertEquals(listOf("abcd"), writes)
    }

    @Test
    fun blankTextIsWrittenOnceWhereAllowed() {
        var value by mutableStateOf("abc")
        val writes = mutableListOf<String>()
        setNewLookContent {
            EditTextPreferenceWidget(
                title = "Name",
                subtitle = null,
                icon = null,
                value = value,
                onConfirm = { writes += it; value = it; true },
                canBeBlank = true,
            )
        }

        composeRule.onNodeWithText("Name").performClick()
        composeRule.onNode(hasSetTextAction() and hasText("Name")).performTextReplacement("")
        composeRule.onNodeWithText(string(MR.strings.action_ok)).assertIsEnabled().performClick()
        composeRule.waitForIdle()

        assertEquals(listOf(""), writes)
    }

    @Test
    fun refusedTextStaysInTheSheet() {
        setNewLookContent {
            EditTextPreferenceWidget(
                title = "Name",
                subtitle = null,
                icon = null,
                value = "old",
                onConfirm = { false },
            )
        }

        composeRule.onNodeWithText("Name").performClick()
        val field = composeRule.onNode(hasSetTextAction() and hasText("Name"))
        field.performTextReplacement("taken")
        composeRule.onNodeWithText(string(MR.strings.action_ok)).performClick()
        composeRule.waitForIdle()

        composeRule.onNode(hasSetTextAction() and hasText("Name")).assertIsDisplayed()
        assertEquals("taken", editableText())
    }

    @Test
    fun secretStartsEmptyAndHidden() {
        setNewLookContent {
            EditTextPreferenceWidget(
                title = "Token",
                subtitle = null,
                icon = null,
                value = "secret",
                isSecret = true,
                onConfirm = { true },
            )
        }

        composeRule.onNodeWithText("Token").performClick()
        assertEquals("", editableText())
        composeRule.onNodeWithContentDescription(string(MR.strings.action_show_text)).performClick()
        composeRule.onNodeWithContentDescription(string(MR.strings.action_hide_text)).assertIsDisplayed()
    }

    @Test
    fun sourceListOpensAsASheet() {
        var selected by mutableStateOf(setOf("a"))
        setNewLookContent {
            SourcePreferenceMultiSelectDialog(
                model = SourcePreferenceMultiSelectUiModel(
                    title = "Genres",
                    subtitle = null,
                    entries = mapOf("a" to "Action", "b" to "Comedy"),
                    selectedValues = selected,
                    enabled = true,
                ),
                onValuesConfirmed = { selected = it },
            )
        }

        composeRule.onNodeWithText("Genres").performClick()
        composeRule.onNode(hasText("Comedy") and isToggleable()).performClick()
        composeRule.onNodeWithText(string(MR.strings.action_ok)).performClick()
        composeRule.waitForIdle()

        assertEquals(setOf("a", "b"), selected)
    }

    @Test
    fun sourceSeveralKeepsUnknownStoredValues() {
        var selected by mutableStateOf(setOf("a", "unknown"))
        setNewLookContent {
            SourcePreferenceMultiSelectDialog(
                model = SourcePreferenceMultiSelectUiModel(
                    title = "Genres",
                    subtitle = null,
                    entries = mapOf("a" to "Action", "b" to "Comedy"),
                    selectedValues = selected,
                    enabled = true,
                ),
                onValuesConfirmed = { selected = it },
            )
        }

        composeRule.onNodeWithText("Genres").performClick()
        composeRule.onNode(hasText("Comedy") and isToggleable()).performClick()
        composeRule.onNodeWithText(string(MR.strings.action_ok)).performClick()
        composeRule.waitForIdle()

        assertTrue("unknown" in selected)
    }

    @Test
    fun sourceTextAcceptsAnEmptyValue() {
        var confirmed: String? = null
        var native: EditText? = null
        setNewLookContent {
            SourcePreferenceEditTextDialog(
                model = SourcePreferenceEditTextUiModel(
                    title = "Server",
                    subtitle = null,
                    dialogTitle = "Server",
                    currentValue = "https://old",
                    enabled = true,
                    onBindEditText = { native = it },
                ),
                onValueConfirmed = { confirmed = it; true },
            )
        }

        composeRule.onNodeWithText("Server").performClick()
        composeRule.runOnIdle { native!!.setText("") }
        composeRule.onNodeWithText(string(MR.strings.action_ok)).performClick()
        composeRule.waitForIdle()

        assertEquals("", confirmed)
    }

    @Test
    fun sourceTextRefusalKeepsTheDraft() {
        var native: EditText? = null
        setNewLookContent {
            SourcePreferenceEditTextDialog(
                model = SourcePreferenceEditTextUiModel(
                    title = "Server",
                    subtitle = null,
                    dialogTitle = "Server",
                    currentValue = "https://old",
                    enabled = true,
                    onBindEditText = { native = it },
                ),
                onValueConfirmed = { false },
            )
        }

        composeRule.onNodeWithText("Server").performClick()
        composeRule.runOnIdle { native!!.setText("https://new") }
        composeRule.onNodeWithText(string(MR.strings.action_ok)).performClick()
        composeRule.waitForIdle()

        assertEquals("https://new", native!!.text.toString())
        composeRule.onNodeWithText(string(MR.strings.action_ok)).assertIsDisplayed()
    }

    @Test
    fun oldLookKeepsTheDialogs() {
        setNewLookContent(newLook = false) {
            Column {
                ListPreferenceWidget(
                    value = "a",
                    title = "Pick",
                    subtitle = null,
                    icon = null,
                    entries = mapOf("a" to "Alpha", "b" to "Beta"),
                    onValueChange = {},
                )
            }
        }
        composeRule.onNodeWithText("Pick").performClick()
        composeRule.onNodeWithText("Cancel").assertIsDisplayed()
        composeRule.onNode(isSelectable() and SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.RadioButton)).assertDoesNotExist()
        composeRule.onNodeWithText("Cancel").performClick()

        composeRule.activityRule.scenario.recreate()
    }

    @Composable
    @Test
    fun onlyTheChosenRowHasThePill() {
        var chosen by mutableStateOf("b")
        var surfaceColor = androidx.compose.ui.graphics.Color.Unspecified
        var secondaryContainer = androidx.compose.ui.graphics.Color.Unspecified
        composeRule.setContent {
            TachiyomiPreviewTheme {
                surfaceColor = MaterialTheme.colorScheme.surfaceContainer
                secondaryContainer = MaterialTheme.colorScheme.secondaryContainer
                CompositionLocalProvider(LocalNewSettingsLook provides true) {
                    Surface(Modifier.width(320.dp), color = surfaceColor) {
                        ChoiceSheetContent(
                            title = "Pick",
                            entries = mapOf("a" to "Alpha", "b" to "Beta", "c" to "Gamma"),
                            selected = chosen,
                            onChoose = { chosen = it },
                        )
                    }
                }
            }
        }
        val density = composeRule.density.density
        val beta = composeRule.onNodeWithText("Beta").getBoundsInRoot()
        val alpha = composeRule.onNodeWithText("Alpha").getBoundsInRoot()
        val pixels = composeRule.onRoot().captureToImage().toPixelMap()
        val chosenPixel = pixels[((beta.left + beta.right).value * density / 2).toInt(), (beta.top.value * density + 3 * density).toInt()].toArgb()
        val plainPixel = pixels[((alpha.left + alpha.right).value * density / 2).toInt(), (alpha.top.value * density + 3 * density).toInt()].toArgb()
        assertEquals(secondaryContainer.toArgb(), chosenPixel)
        assertEquals(surfaceColor.toArgb(), plainPixel)
    }

    @Test
    fun severalRowsKeepTheirPlace() {
        var fontScale by mutableStateOf(1f)
        var selected by mutableStateOf(setOf("a"))
        composeRule.setContent {
            val density = LocalDensity.current.density
            TachiyomiPreviewTheme {
                CompositionLocalProvider(
                    LocalNewSettingsLook provides true,
                    LocalDensity provides Density(density, fontScale),
                ) {
                    Surface(Modifier.width(320.dp)) {
                        MultiChoiceSheetContent(
                            title = "Several",
                            entries = mapOf("a" to "Alpha", "b" to "Beta", "c" to "Gamma"),
                            selected = selected,
                            onToggle = { key ->
                                selected = if (key in selected) selected - key else selected + key
                            },
                            onConfirm = {},
                            onCancel = {},
                        )
                    }
                }
            }
        }
        for (scale in listOf(1f, 1.3f, 2f)) {
            fontScale = scale
            composeRule.waitForIdle()
            val before = listOf("Alpha", "Beta", "Gamma").map {
                composeRule.onNodeWithText(it).getBoundsInRoot()
            }
            composeRule.onNodeWithText("Beta").performClick()
            composeRule.waitForIdle()
            val after = listOf("Alpha", "Beta", "Gamma").map {
                composeRule.onNodeWithText(it).getBoundsInRoot()
            }
            assertEquals(before, after)
        }
    }

    @Test
    fun buttonsStackAtLargeText() {
        var fontScale by mutableStateOf(1f)
        composeRule.setContent {
            val density = LocalDensity.current.density
            TachiyomiPreviewTheme {
                CompositionLocalProvider(
                    LocalNewSettingsLook provides true,
                    LocalDensity provides Density(density, fontScale),
                ) {
                    Surface(Modifier.width(320.dp)) {
                        TextFieldSheetContent(
                            title = "Name",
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
        val cancel = string(MR.strings.action_cancel)
        val ok = string(MR.strings.action_ok)
        fontScale = 1f
        composeRule.waitForIdle()
        val cancelSmall = composeRule.onNodeWithText(cancel).getBoundsInRoot()
        val okSmall = composeRule.onNodeWithText(ok).getBoundsInRoot()
        assertEquals(cancelSmall.top, okSmall.top)

        fontScale = 2f
        composeRule.waitForIdle()
        val cancelLarge = composeRule.onNodeWithText(cancel).getBoundsInRoot()
        val okLarge = composeRule.onNodeWithText(ok).getBoundsInRoot()
        assertTrue(cancelLarge.bottom <= okLarge.top)
        assertTrue((cancelLarge.bottom - cancelLarge.top).value >= 48f)
        assertTrue((okLarge.bottom - okLarge.top).value >= 48f)
    }

    @Test
    fun questionRunsOnlyFromTheRedAction() {
        var show by mutableStateOf(true)
        var confirmed = 0
        composeRule.setContent {
            TachiyomiPreviewTheme {
                CompositionLocalProvider(LocalNewSettingsLook provides true) {
                    if (show) {
                        QuestionSheetContent(
                            title = "Remove?",
                            text = "This cannot be undone.",
                            confirmText = "Remove",
                            onConfirm = { confirmed++ },
                            onCancel = { show = false },
                        )
                    }
                }
            }
        }
        androidx.test.espresso.Espresso.pressBack()
        composeRule.waitForIdle()
        assertEquals(0, confirmed)

        show = true
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Remove").performClick()
        composeRule.waitForIdle()
        assertEquals(1, confirmed)
    }

    @Test
    fun listIsOneNamedGroup() {
        composeRule.setContent {
            TachiyomiPreviewTheme {
                CompositionLocalProvider(LocalNewSettingsLook provides true) {
                    Surface(Modifier.width(320.dp)) {
                        ChoiceSheetContent(
                            title = "Pick",
                            entries = mapOf("a" to "Alpha", "b" to "Beta"),
                            selected = "a",
                            onChoose = {},
                        )
                    }
                }
            }
        }
        val group = SemanticsMatcher.keyIsDefined(SemanticsProperties.SelectableGroup)
        composeRule.onNode(group and androidx.compose.ui.test.hasContentDescription("Pick")).assertIsDisplayed()
        composeRule.onNode(hasText("Alpha") and SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.RadioButton))
            .assertIsSelected()
    }

    @Composable
    private fun Choice(value: String, entries: Map<String, String>, onValueChange: (String) -> Unit) {
        ListPreferenceWidget(
            value = value,
            title = "Pick",
            subtitle = null,
            icon = null,
            entries = entries,
            onValueChange = onValueChange,
        )
    }

    private fun multiPref(title: String) = Preference.PreferenceItem.MultiSelectListPreference(
        preference = TestPreference(setOf("a")),
        entries = persistentMapOf("a" to "Alpha", "b" to "Beta", "c" to "Gamma"),
        title = title,
        subtitle = null,
        subtitleProvider = { _, _ -> null },
    )

    private fun setNewLookContent(newLook: Boolean = true, content: @Composable () -> Unit) {
        composeRule.setContent {
            TachiyomiPreviewTheme {
                CompositionLocalProvider(LocalNewSettingsLook provides newLook, content = content)
            }
        }
    }

    private fun editableText(): String =
        composeRule.onNode(hasSetTextAction()).fetchSemanticsNode().config[SemanticsProperties.EditableText].text

    private fun string(resource: dev.icerock.moko.resources.StringResource) =
        ApplicationProvider.getApplicationContext<Application>().stringResource(resource)

    private class TestPreference<T>(initial: T) : PreferenceData<T> {
        private val state = MutableStateFlow(initial)
        override fun key(): String = "key"
        override fun get(): T = state.value
        override fun set(value: T) {
            state.value = value
        }
        override fun isSet(): Boolean = true
        override fun delete() = set(get())
        override fun defaultValue(): T = state.value
        override fun changes(): Flow<T> = state
        override fun stateIn(scope: CoroutineScope): StateFlow<T> =
            state.stateIn(scope, SharingStarted.Eagerly, state.value)
    }
}
