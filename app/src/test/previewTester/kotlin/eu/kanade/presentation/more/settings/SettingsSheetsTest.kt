package eu.kanade.presentation.more.settings

import android.app.Application
import android.content.Context
import android.widget.EditText
import androidx.activity.ComponentActivity
import androidx.activity.ComponentDialog
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PixelMap
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isHeading
import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.preference.EditTextPreference
import androidx.preference.ListPreference
import androidx.preference.MultiSelectListPreference
import androidx.test.core.app.ApplicationProvider
import dev.icerock.moko.resources.StringResource
import eu.kanade.domain.base.BasePreferences
import eu.kanade.domain.ui.UiPreferences
import eu.kanade.presentation.more.settings.components.ChoiceSheetContent
import eu.kanade.presentation.more.settings.components.MultiChoiceSheetContent
import eu.kanade.presentation.more.settings.components.QuestionSheet
import eu.kanade.presentation.more.settings.components.QuestionSheetContent
import eu.kanade.presentation.more.settings.components.TextFieldSheetContent
import eu.kanade.presentation.more.settings.components.ThreeStateSheetContent
import eu.kanade.presentation.more.settings.components.redActionColors
import eu.kanade.presentation.more.settings.widget.EditTextPreferenceWidget
import eu.kanade.presentation.more.settings.widget.ListPreferenceWidget
import eu.kanade.presentation.more.settings.widget.MultiSelectListPreferenceWidget
import eu.kanade.presentation.more.settings.widget.TriStateListDialog
import eu.kanade.presentation.theme.TachiyomiPreviewTheme
import eu.kanade.tachiyomi.R
import eu.kanade.tachiyomi.di.AppGraph
import eu.kanade.tachiyomi.di.AppGraphHolder
import eu.kanade.tachiyomi.ui.browse.sourceprefs.SourcePreferenceEditTextDialog
import eu.kanade.tachiyomi.ui.browse.sourceprefs.SourcePreferenceEditTextUiModel
import eu.kanade.tachiyomi.ui.browse.sourceprefs.SourcePreferencesContent
import eu.kanade.tachiyomi.ui.browse.sourceprefs.buildSourcePreferenceScreen
import eu.kanade.tachiyomi.ui.updates.InMemoryPreferenceStore
import io.mockk.every
import io.mockk.mockk
import kotlinx.collections.immutable.persistentMapOf
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowDialog
import tachiyomi.core.common.i18n.stringResource
import tachiyomi.core.common.preference.TriState
import tachiyomi.i18n.MR
import androidx.preference.Preference as AndroidPreference
import tachiyomi.core.common.preference.Preference as PreferenceData

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = Application::class, sdk = [34], qualifiers = "w320dp-h640dp-xhdpi")
class SettingsSheetsTest : SettingsSheetsTestBase() {

    @Test
    fun oneChoiceWritesOnceAndCloses() = oneChoice(2)

    @Test
    fun oneChoiceWritesOnceAndClosesWithEightValues() = oneChoice(8)

    private fun oneChoice(count: Int) {
        val entries = (1..count).associate { "v$it" to "Choice $it" }
        var stored by mutableStateOf("v1")
        val writes = mutableListOf<String>()
        setNewLookContent {
            ListPreferenceWidget(
                value = stored,
                title = "Pick one",
                subtitle = entries[stored],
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
        composeRule.onNodeWithText(string(MR.strings.action_cancel)).assertDoesNotExist()
        composeRule.onNode(hasText("Choice 2") and radio).assertIsSelected()
        composeRule.onNode(hasText("Choice 2") and radio).performClick()
        composeRule.waitForIdle()

        assertEquals(1, writes.size)
    }

    @Test
    fun tapOnTheChosenValueCloses() {
        var stored by mutableStateOf("a")
        val writes = mutableListOf<String>()
        setNewLookContent {
            Choice(stored, mapOf("a" to "Alpha", "b" to "Beta"), {
                writes += it
                stored = it
            })
        }

        composeRule.onNodeWithText("Pick").performClick()
        composeRule.onNodeWithText("Alpha").performClick()
        composeRule.waitForIdle()

        assertTrue(writes.isEmpty())
        composeRule.onNodeWithText("Beta").assertDoesNotExist()
    }

    @Test
    fun refusedChoiceKeepsTheOldValue() {
        val preference = TestPreference("a")
        var writes = 0
        setNewLookContent {
            PreferenceItem(
                Preference.PreferenceItem.ListPreference(
                    preference = preference,
                    entries = persistentMapOf("a" to "Alpha", "b" to "Beta"),
                    title = "Pick",
                    onValueChanged = {
                        writes++
                        false
                    },
                ),
                highlightKey = null,
            )
        }

        composeRule.onNodeWithText("Pick").performClick()
        val radio = SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.RadioButton)
        composeRule.onNode(hasText("Beta") and radio).performClick()
        composeRule.waitForIdle()

        assertEquals("a", preference.get())
        assertEquals(1, writes)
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
                onValuesChange = {
                    writes += it
                    stored = it
                },
            )
        }

        composeRule.onNode(hasText("Several") and isHeading()).assertDoesNotExist()
        composeRule.onNodeWithText("Several").performClick()
        composeRule.onNode(hasText("Several") and isHeading()).assertIsDisplayed()
        val checkbox = SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Checkbox)
        fun state(name: String) = SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, name)
        composeRule.onNode(hasText("Alpha") and isToggleable())
            .assert(checkbox).assert(state(string(MR.strings.on)))
        composeRule.onNode(hasText("Beta") and isToggleable())
            .assert(checkbox).assert(state(string(MR.strings.off)))
        composeRule.onNode(hasText("Beta") and isToggleable()).performClick()
        composeRule.onNode(hasText("Gamma") and isToggleable()).performClick()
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
        var writes = 0
        setNewLookContent {
            TriStateListDialog(
                title = "Categories",
                message = "Pick categories",
                items = listOf("Watching"),
                initialChecked = emptyList(),
                initialInversed = emptyList(),
                itemLabel = { it },
                onDismissRequest = {},
                onValueChanged = { _, _ -> writes++ },
            )
        }
        composeRule.onNodeWithText("Pick categories").assertIsDisplayed()
        composeRule.onNode(hasText("Categories") and isHeading()).assertIsDisplayed()
        fun row(name: String) = composeRule.onNode(hasText(name) and isToggleable())
        fun isCheckbox() = SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Checkbox)
        fun state(name: String) = SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, name)

        row("Watching").assert(isCheckbox()).assert(state(string(MR.strings.off))).assertIsDisplayed()
        composeRule.onNodeWithText("Tap again: Exclude Watching").assertDoesNotExist()
        row("Watching").performClick()

        row("Include Watching").assert(isCheckbox()).assert(state(string(MR.strings.on))).assertIsDisplayed()
        composeRule.onNodeWithText("Tap again: Exclude Watching").assertIsDisplayed()
        row("Include Watching").performClick()

        row("Exclude Watching").assert(isCheckbox()).assert(state(string(MR.strings.on))).assertIsDisplayed()
        composeRule.onNodeWithText("Tap again: off").assertIsDisplayed()
        row("Exclude Watching").performClick()

        row("Watching").assert(isCheckbox()).assert(state(string(MR.strings.off))).assertIsDisplayed()
        composeRule.onNodeWithText("Tap again: off").assertDoesNotExist()
        assertEquals(0, writes)
    }

    @Test
    fun threeStatesReturnBothListsWithOk() {
        var included by mutableStateOf(listOf<String>())
        var excluded by mutableStateOf(listOf<String>())
        var confirms = 0
        setNewLookContent {
            TriStateListDialog(
                title = "Categories",
                items = listOf("First", "Second", "Third"),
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

        composeRule.onNode(hasText("First") and isToggleable()).performClick()
        composeRule.onNode(hasText("Second") and isToggleable()).performClick()
        composeRule.onNode(hasText("Include Second") and isToggleable()).performClick()
        assertEquals(0, confirms)

        composeRule.onNodeWithText(string(MR.strings.action_ok)).performClick()
        composeRule.waitForIdle()

        assertEquals(1, confirms)
        assertEquals(listOf("First"), included)
        assertEquals(listOf("Second"), excluded)
    }

    @Test
    fun threeStateSheetRestoresBeforeCategoriesLoad() {
        val categories = listOf("First", "Second", "Third")
        var loadedCategories by mutableStateOf(categories)
        var confirms = 0
        var included: List<String>? = null
        var excluded: List<String>? = null
        val restoration = StateRestorationTester(composeRule)
        restoration.setContent {
            TachiyomiPreviewTheme {
                CompositionLocalProvider(LocalNewSettingsLook provides true) {
                    TriStateListDialog(
                        title = "Categories",
                        items = loadedCategories,
                        initialChecked = listOf("First"),
                        initialInversed = listOf("Second"),
                        itemLabel = { it },
                        onDismissRequest = {},
                        onValueChanged = { newIncluded, newExcluded ->
                            confirms++
                            included = newIncluded
                            excluded = newExcluded
                        },
                    )
                }
            }
        }
        fun row(name: String) = composeRule.onNode(hasText(name) and isToggleable())
        fun state(name: String) = SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, name)
        row("Include First").assert(state(string(MR.strings.on)))
        row("Exclude Second").assert(state(string(MR.strings.on)))
        row("Third").assert(state(string(MR.strings.off)))
        row("Third").performClick()
        row("Include Third").assert(state(string(MR.strings.on)))

        loadedCategories = emptyList()
        composeRule.waitForIdle()
        restoration.emulateSavedInstanceStateRestore()
        composeRule.waitForIdle()

        composeRule.onNodeWithText(string(MR.strings.action_ok)).assertDoesNotExist()
        composeRule.onNodeWithText("Categories").assertDoesNotExist()
        assertEquals(0, confirms)

        loadedCategories = categories
        composeRule.waitForIdle()
        composeRule.onNode(hasText("Categories") and isHeading()).assertIsDisplayed()
        row("Include First").assert(state(string(MR.strings.on)))
        row("Exclude Second").assert(state(string(MR.strings.on)))
        row("Include Third").assert(state(string(MR.strings.on)))
        composeRule.onNodeWithText(string(MR.strings.action_ok)).performClick()
        composeRule.waitForIdle()

        assertEquals(1, confirms)
        assertEquals(listOf("First", "Third"), included)
        assertEquals(listOf("Second"), excluded)
    }

    @Test
    fun oldThreeStateDialogRestoresBeforeCategoriesLoad() {
        val categories = listOf("First", "Second", "Third")
        var loadedCategories by mutableStateOf(categories)
        var confirms = 0
        var included: List<String>? = null
        var excluded: List<String>? = null
        val restoration = StateRestorationTester(composeRule)
        restoration.setContent {
            TachiyomiPreviewTheme {
                CompositionLocalProvider(LocalNewSettingsLook provides false) {
                    TriStateListDialog(
                        title = "Categories",
                        items = loadedCategories,
                        initialChecked = listOf("First"),
                        initialInversed = listOf("Second"),
                        itemLabel = { it },
                        onDismissRequest = {},
                        onValueChanged = { newIncluded, newExcluded ->
                            confirms++
                            included = newIncluded
                            excluded = newExcluded
                        },
                    )
                }
            }
        }
        composeRule.onNodeWithText("Third").performClick()
        composeRule.waitForIdle()

        loadedCategories = emptyList()
        composeRule.waitForIdle()
        restoration.emulateSavedInstanceStateRestore()
        composeRule.waitForIdle()

        composeRule.onNodeWithText(string(MR.strings.action_ok)).assertDoesNotExist()
        composeRule.onNodeWithText("Categories").assertDoesNotExist()
        assertEquals(0, confirms)

        loadedCategories = categories
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Categories").assertIsDisplayed()
        composeRule.onNodeWithText(string(MR.strings.action_ok)).performClick()
        composeRule.waitForIdle()

        assertEquals(1, confirms)
        assertEquals(listOf("First", "Third"), included)
        assertEquals(listOf("Second"), excluded)
    }
}
