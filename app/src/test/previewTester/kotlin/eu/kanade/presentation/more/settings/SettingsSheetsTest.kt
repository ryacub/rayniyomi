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
class SettingsSheetsTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private var previousGraph: AppGraph? = null

    @Before
    fun setUp() {
        composeRule.activity.setTheme(R.style.Theme_Tachiyomi)
        previousGraph = AppGraphHolder.graphOrNull
        val basePreferences = BasePreferences(RuntimeEnvironment.getApplication(), InMemoryPreferenceStore())
        AppGraphHolder.graph = mockk<AppGraph>(relaxed = true) {
            every { this@mockk.basePreferences } returns basePreferences
            every { uiPreferences } returns UiPreferences(InMemoryPreferenceStore())
        }
    }

    @After
    fun tearDown() {
        AppGraphHolder.graphOrNull = previousGraph
    }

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
                onConfirm = {
                    writes += it
                    value = it
                    true
                },
                canBeBlank = false,
                validate = { it.isBlank() || it.length >= 3 },
                errorMessage = { "Too short" },
            )
        }

        composeRule.onNodeWithText("Name").performClick()
        composeRule.onNode(hasText("Name") and isHeading()).assertIsDisplayed()
        val field = composeRule.onNode(hasSetTextAction() and hasText("Name"))
        val ok = composeRule.onNodeWithText(string(MR.strings.action_ok))
        ok.assertIsNotEnabled()
        field.performTextReplacement("")
        ok.assertIsNotEnabled()
        composeRule.onNodeWithText("Too short").assertDoesNotExist()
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
                onConfirm = {
                    writes += it
                    value = it
                    true
                },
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
    fun hiddenFieldStartsEmptyAndRevealsOnEye() {
        setNewLookContent {
            EditTextPreferenceWidget(
                title = "Token",
                subtitle = null,
                icon = null,
                value = "stored-value",
                isSecret = true,
                onConfirm = { true },
            )
        }

        composeRule.onNodeWithText("Token").performClick()
        val field = composeRule.onNode(hasSetTextAction() and hasText("Token"))
        assertEquals("", editableText())
        field.performTextInput("abc")
        assertNotEquals("abc", editableText())
        composeRule.onNodeWithContentDescription(string(MR.strings.action_show_text)).performClick()
        composeRule.waitForIdle()
        assertEquals("abc", editableText())
        composeRule.onNodeWithContentDescription(string(MR.strings.action_hide_text)).performClick()
        composeRule.waitForIdle()
        assertNotEquals("abc", editableText())
    }

    @Test
    fun sourceListOpensAsASheet() {
        val context = RuntimeEnvironment.getApplication()
        val shared = context.getSharedPreferences("r1317_source_list", Context.MODE_PRIVATE)
        shared.edit().clear().commit()
        val screen = buildSourcePreferenceScreen(context, shared) { parent ->
            parent.addPreference(
                ListPreference(context).apply {
                    key = "mode"
                    title = "Mode"
                    entries = arrayOf("Alpha", "Beta")
                    entryValues = arrayOf("a", "b")
                    value = "a"
                },
            )
        }
        setNewLookContent(newLook = false) {
            SourcePreferencesContent(
                preferenceScreen = screen,
                sourcePreferences = shared,
                contentPadding = PaddingValues(0.dp),
                newUi = true,
            )
        }

        composeRule.onNodeWithText("Mode").performClick()
        val radio = SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.RadioButton)
        composeRule.onNode(hasText("Beta") and radio).assertIsDisplayed().performClick()
        composeRule.waitForIdle()

        assertEquals("b", shared.getString("mode", null))
    }

    @Test
    fun sourceListRefusalKeepsTheOldValue() {
        val context = RuntimeEnvironment.getApplication()
        val shared = context.getSharedPreferences("r1317_source_list_reject", Context.MODE_PRIVATE)
        shared.edit().clear().commit()
        var rejected = 0
        val screen = buildSourcePreferenceScreen(context, shared) { parent ->
            parent.addPreference(
                ListPreference(context).apply {
                    key = "mode"
                    title = "Mode"
                    entries = arrayOf("Alpha", "Beta")
                    entryValues = arrayOf("a", "b")
                    value = "a"
                    onPreferenceChangeListener = AndroidPreference.OnPreferenceChangeListener { _, _ -> false }
                },
            )
        }
        setNewLookContent(newLook = false) {
            SourcePreferencesContent(
                preferenceScreen = screen,
                sourcePreferences = shared,
                contentPadding = PaddingValues(0.dp),
                newUi = true,
                onChangeRejected = { rejected++ },
            )
        }

        composeRule.onNodeWithText("Mode").performClick()
        val radio = SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.RadioButton)
        composeRule.onNode(hasText("Beta") and radio).performClick()
        composeRule.waitForIdle()

        assertEquals("a", shared.getString("mode", "a"))
        assertEquals(1, rejected)
    }

    @Test
    fun sourceSeveralChoicesUseSheetThroughPage() {
        val context = RuntimeEnvironment.getApplication()
        val shared = context.getSharedPreferences("r1317_source_several", Context.MODE_PRIVATE)
        shared.edit().clear().putStringSet("genres", setOf("a")).commit()
        val screen = buildSourcePreferenceScreen(context, shared) { parent ->
            parent.addPreference(
                MultiSelectListPreference(context).apply {
                    key = "genres"
                    title = "Genres"
                    entries = arrayOf("Action", "Comedy")
                    entryValues = arrayOf("a", "b")
                },
            )
        }
        setNewLookContent(newLook = false) {
            SourcePreferencesContent(
                preferenceScreen = screen,
                sourcePreferences = shared,
                contentPadding = PaddingValues(0.dp),
                newUi = true,
            )
        }

        composeRule.onNodeWithText("Genres").performClick()
        composeRule.onNode(hasText("Genres") and isHeading()).assertIsDisplayed()
        composeRule.onNode(hasText("Comedy") and isToggleable()).performClick()
        composeRule.onNodeWithText(string(MR.strings.action_ok)).performClick()
        composeRule.waitForIdle()

        assertEquals(setOf("a", "b"), shared.getStringSet("genres", emptySet()))
    }

    @Test
    fun sourceSeveralChoicesRefusalKeepsTheOldSet() {
        val context = RuntimeEnvironment.getApplication()
        val shared = context.getSharedPreferences("r1317_source_several_reject", Context.MODE_PRIVATE)
        shared.edit().clear().putStringSet("genres", setOf("a")).commit()
        var rejected = 0
        val screen = buildSourcePreferenceScreen(context, shared) { parent ->
            parent.addPreference(
                MultiSelectListPreference(context).apply {
                    key = "genres"
                    title = "Genres"
                    entries = arrayOf("Action", "Comedy")
                    entryValues = arrayOf("a", "b")
                    onPreferenceChangeListener = AndroidPreference.OnPreferenceChangeListener { _, _ -> false }
                },
            )
        }
        setNewLookContent(newLook = false) {
            SourcePreferencesContent(
                preferenceScreen = screen,
                sourcePreferences = shared,
                contentPadding = PaddingValues(0.dp),
                newUi = true,
                onChangeRejected = { rejected++ },
            )
        }

        composeRule.onNodeWithText("Genres").performClick()
        composeRule.onNode(hasText("Genres") and isHeading()).assertIsDisplayed()
        composeRule.onNode(hasText("Comedy") and isToggleable()).performClick()
        composeRule.onNodeWithText(string(MR.strings.action_ok)).performClick()
        composeRule.waitForIdle()

        assertEquals(setOf("a"), shared.getStringSet("genres", emptySet()))
        assertEquals(1, rejected)
    }

    @Test
    fun sourceTextUsesSheetThroughPage() {
        val context = RuntimeEnvironment.getApplication()
        val shared = context.getSharedPreferences("r1317_source_text", Context.MODE_PRIVATE)
        shared.edit().clear().commit()
        var native: EditText? = null
        val screen = buildSourcePreferenceScreen(context, shared) { parent ->
            parent.addPreference(
                EditTextPreference(context).apply {
                    key = "server"
                    title = "Server"
                    text = "https://old"
                    setOnBindEditTextListener { native = it }
                },
            )
        }
        setNewLookContent(newLook = false) {
            SourcePreferencesContent(
                preferenceScreen = screen,
                sourcePreferences = shared,
                contentPadding = PaddingValues(0.dp),
                newUi = true,
            )
        }

        composeRule.onNodeWithText("Server").performClick()
        composeRule.onNode(hasText("Server") and isHeading()).assertIsDisplayed()
        composeRule.runOnIdle { native!!.setText("https://new") }
        composeRule.onNodeWithText(string(MR.strings.action_ok)).performClick()
        composeRule.waitForIdle()

        assertEquals("https://new", shared.getString("server", null))
    }

    @Test
    fun sourceSeveralKeepsUnknownStoredValues() {
        val context = RuntimeEnvironment.getApplication()
        val shared = context.getSharedPreferences("r1317_source_several_unknown", Context.MODE_PRIVATE)
        shared.edit().clear().putStringSet("genres", setOf("a", "unknown")).commit()
        val screen = buildSourcePreferenceScreen(context, shared) { parent ->
            parent.addPreference(
                MultiSelectListPreference(context).apply {
                    key = "genres"
                    title = "Genres"
                    entries = arrayOf("Action", "Comedy")
                    entryValues = arrayOf("a", "b")
                },
            )
        }
        setNewLookContent(newLook = false) {
            SourcePreferencesContent(
                preferenceScreen = screen,
                sourcePreferences = shared,
                contentPadding = PaddingValues(0.dp),
                newUi = true,
            )
        }

        composeRule.onNodeWithText("Genres").performClick()
        composeRule.onNode(hasText("Genres") and isHeading()).assertIsDisplayed()
        composeRule.onNode(hasText("Comedy") and isToggleable()).performClick()
        composeRule.onNodeWithText(string(MR.strings.action_ok)).performClick()
        composeRule.waitForIdle()

        assertEquals(setOf("a", "b", "unknown"), shared.getStringSet("genres", emptySet()))
    }

    @Test
    fun sourceTextAcceptsAnEmptyValue() {
        val context = RuntimeEnvironment.getApplication()
        val shared = context.getSharedPreferences("r1317_source_text_empty", Context.MODE_PRIVATE)
        shared.edit().clear().putString("server", "https://old").commit()
        val screen = buildSourcePreferenceScreen(context, shared) { parent ->
            parent.addPreference(
                EditTextPreference(context).apply {
                    key = "server"
                    title = "Server"
                },
            )
        }
        setNewLookContent(newLook = false) {
            SourcePreferencesContent(
                preferenceScreen = screen,
                sourcePreferences = shared,
                contentPadding = PaddingValues(0.dp),
                newUi = true,
            )
        }

        composeRule.onNodeWithText("Server").performClick()
        composeRule.onNode(hasText("Server") and isHeading()).assertIsDisplayed()
        composeRule.onNodeWithContentDescription(string(MR.strings.pref_source_preference_clear_text)).performClick()
        composeRule.onNodeWithText(string(MR.strings.action_ok)).performClick()
        composeRule.waitForIdle()

        assertEquals("", shared.getString("server", null))
    }

    @Test
    fun sourceTextRefusalKeepsTheDraft() {
        val context = RuntimeEnvironment.getApplication()
        val shared = context.getSharedPreferences("r1317_source_text_reject", Context.MODE_PRIVATE)
        shared.edit().clear().putString("server", "https://old").commit()
        var native: EditText? = null
        val screen = buildSourcePreferenceScreen(context, shared) { parent ->
            parent.addPreference(
                EditTextPreference(context).apply {
                    key = "server"
                    title = "Server"
                    text = "https://old"
                    setOnBindEditTextListener { native = it }
                    onPreferenceChangeListener = AndroidPreference.OnPreferenceChangeListener { _, _ -> false }
                },
            )
        }
        setNewLookContent(newLook = false) {
            SourcePreferencesContent(
                preferenceScreen = screen,
                sourcePreferences = shared,
                contentPadding = PaddingValues(0.dp),
                newUi = true,
            )
        }

        composeRule.onNodeWithText("Server").performClick()
        composeRule.onNode(hasText("Server") and isHeading()).assertIsDisplayed()
        composeRule.runOnIdle { native!!.setText("https://new") }
        composeRule.onNodeWithText(string(MR.strings.action_ok)).performClick()
        composeRule.waitForIdle()

        assertEquals("https://new", native!!.text.toString())
        assertEquals("https://old", shared.getString("server", null))
        composeRule.onNodeWithText(string(MR.strings.pref_source_preference_invalid_input)).assertIsDisplayed()
        composeRule.onNodeWithText(string(MR.strings.action_ok)).assertIsDisplayed()
    }

    @Test
    fun sourceTextDraftSurvivesRecreation() {
        var native: EditText? = null
        val restoration = StateRestorationTester(composeRule)
        restoration.setContent {
            TachiyomiPreviewTheme {
                CompositionLocalProvider(LocalNewSettingsLook provides true) {
                    SourcePreferenceEditTextDialog(
                        model = SourcePreferenceEditTextUiModel(
                            title = "Server",
                            subtitle = null,
                            dialogTitle = "Server",
                            currentValue = "https://old",
                            enabled = true,
                            onBindEditText = { native = it },
                        ),
                        onValueConfirmed = { true },
                        newUi = true,
                    )
                }
            }
        }
        composeRule.onNodeWithText("Server").performClick()
        composeRule.waitForIdle()
        composeRule.runOnIdle { native!!.setText("https://new") }
        composeRule.waitForIdle()

        restoration.emulateSavedInstanceStateRestore()
        composeRule.waitForIdle()

        composeRule.onNode(hasText("Server") and isHeading()).assertIsDisplayed()
        composeRule.runOnIdle { assertEquals("https://new", native!!.text.toString()) }
    }

    @Test
    fun clearButtonClearsTheText() {
        setNewLookContent {
            EditTextPreferenceWidget(
                title = "Name",
                subtitle = null,
                icon = null,
                value = "abc",
                onConfirm = { true },
            )
        }
        composeRule.onNodeWithText("Name").performClick()
        composeRule.onNodeWithContentDescription(string(MR.strings.pref_source_preference_clear_text)).performClick()
        composeRule.waitForIdle()
        assertEquals("", editableText())
    }

    @Test
    fun questionUsesTheRedActionColors() {
        var fill = Color.Unspecified
        var text = Color.Unspecified
        composeRule.setContent {
            TachiyomiPreviewTheme {
                CompositionLocalProvider(LocalNewSettingsLook provides true) {
                    val action = MaterialTheme.colorScheme.redActionColors(MaterialTheme.colorScheme.surfaceContainer)
                    fill = action.fill
                    text = action.text
                    Surface(Modifier.width(320.dp), color = MaterialTheme.colorScheme.surfaceContainer) {
                        QuestionSheetContent(
                            title = "Remove?",
                            text = "This cannot be undone.",
                            confirmText = "Remove",
                            onConfirm = {},
                            onCancel = {},
                        )
                    }
                }
            }
        }
        val pixels = composeRule.onNodeWithText("Remove").captureToImage().toPixelMap()
        var hasFill = false
        var hasText = false
        for (x in 0 until pixels.width) {
            for (y in 0 until pixels.height) {
                val color = pixels[x, y]
                if (color == fill) hasFill = true
                if (color == text) hasText = true
            }
        }
        assertTrue(hasFill)
        assertTrue(hasText)
    }

    @Test
    fun disabledSourceRowsDimTitleAndSummary() {
        val context = RuntimeEnvironment.getApplication()
        val shared = context.getSharedPreferences("r1317_source_dim", Context.MODE_PRIVATE)
        shared.edit().clear().commit()
        val screen = buildSourcePreferenceScreen(context, shared) { parent ->
            parent.addPreference(
                ListPreference(context).apply {
                    key = "enabled"
                    title = "Enabled row"
                    summary = "Enabled summary"
                    entries = arrayOf("One")
                    entryValues = arrayOf("1")
                },
            )
            parent.addPreference(
                ListPreference(context).apply {
                    key = "disabled"
                    title = "Disabled row"
                    summary = "Disabled summary"
                    entries = arrayOf("One")
                    entryValues = arrayOf("1")
                    isEnabled = false
                },
            )
        }
        setNewLookContent(newLook = false) {
            SourcePreferencesContent(
                preferenceScreen = screen,
                sourcePreferences = shared,
                contentPadding = PaddingValues(0.dp),
                newUi = true,
            )
        }
        val pixels = composeRule.onRoot().captureToImage().toPixelMap()
        val density = composeRule.density.density
        fun colorsIn(text: String): Set<Int> {
            val bounds = composeRule.onNodeWithText(text, useUnmergedTree = true).getBoundsInRoot()
            val colors = mutableSetOf<Int>()
            for (x in (bounds.left.value * density).toInt() until (bounds.right.value * density).toInt()) {
                for (y in (bounds.top.value * density).toInt() until (bounds.bottom.value * density).toInt()) {
                    if (x in 0 until pixels.width && y in 0 until pixels.height) {
                        colors += pixels[x, y].toArgb()
                    }
                }
            }
            return colors
        }
        val enabledTitle = colorsIn("Enabled row")
        val disabledTitle = colorsIn("Disabled row")
        val enabledSummary = colorsIn("Enabled summary")
        val disabledSummary = colorsIn("Disabled summary")
        val summaryBounds = composeRule.onNodeWithText("Enabled summary", useUnmergedTree = true).getBoundsInRoot()
        val sampleX = ((320 - 40) * density).toInt()
        val sampleY = (((summaryBounds.top + summaryBounds.bottom).value / 2) * density).toInt()
        val cardBackground = pixels[sampleX, sampleY]
        fun distance(a: Int, b: Int): Int {
            val ar = (a shr 16) and 0xFF
            val ag = (a shr 8) and 0xFF
            val ab = a and 0xFF
            val br = (b shr 16) and 0xFF
            val bg = (b shr 8) and 0xFF
            val bb = b and 0xFF
            return kotlin.math.abs(ar - br) + kotlin.math.abs(ag - bg) + kotlin.math.abs(ab - bb)
        }
        fun strongest(colors: Set<Int>) = colors.maxOf { distance(it, cardBackground.toArgb()) }.toFloat()
        val titleRatio = strongest(disabledTitle) / strongest(enabledTitle)
        val summaryRatio = strongest(disabledSummary) / strongest(enabledSummary)
        assertTrue("title ratio $titleRatio", titleRatio in 0.25f..0.55f)
        assertTrue("summary ratio $summaryRatio", summaryRatio in 0.25f..0.55f)
    }

    @Test
    fun longInfoScrollsWithTheTextField() {
        composeRule.setContent {
            val density = LocalDensity.current.density
            TachiyomiPreviewTheme {
                CompositionLocalProvider(
                    LocalNewSettingsLook provides true,
                    LocalDensity provides Density(density, 2f),
                ) {
                    Surface(Modifier.width(320.dp).height(470.dp), color = MaterialTheme.colorScheme.surfaceContainer) {
                        TextFieldSheetContent(
                            title = "Whitelist",
                            info = "Enter the words or phrases to allow. Separate each one with a comma. " +
                                "Leave it empty to allow every word.",
                            text = TextFieldValue(""),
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
        val fieldMatcher = hasSetTextAction() and hasText("Whitelist")
        assertScrollsFullyIntoView(fieldMatcher)
        val ok = composeRule.onNodeWithText(string(MR.strings.action_ok))
        ok.assertIsDisplayed()
        val cancel = composeRule.onNodeWithText(string(MR.strings.action_cancel))
        cancel.assertIsDisplayed()
    }

    @Test
    fun onlyTheChosenRowsHavePillAndCheckWithTwoValues() = choicePillAndCheck(2)

    @Test
    fun onlyTheChosenRowsHavePillAndCheckWithEightValues() = choicePillAndCheck(8)

    private fun choicePillAndCheck(count: Int) {
        val entries = (1..count).associate { "v$it" to "Choice $it" }
        val chosen = "v$count"
        var surfaceColor = Color.Unspecified
        var secondaryContainer = Color.Unspecified
        var onSecondaryContainer = Color.Unspecified
        composeRule.setContent {
            TachiyomiPreviewTheme {
                surfaceColor = MaterialTheme.colorScheme.surfaceContainer
                secondaryContainer = MaterialTheme.colorScheme.secondaryContainer
                onSecondaryContainer = MaterialTheme.colorScheme.onSecondaryContainer
                CompositionLocalProvider(LocalNewSettingsLook provides true) {
                    Surface(Modifier.width(320.dp), color = surfaceColor) {
                        ChoiceSheetContent(
                            title = "Pick",
                            entries = entries,
                            selected = chosen,
                            onChoose = {},
                        )
                    }
                }
            }
        }
        val density = composeRule.density.density
        val pixels = composeRule.onRoot().captureToImage().toPixelMap()
        entries.forEach { (key, label) ->
            assertPillAndCheck(
                label = label,
                isChosen = key == chosen,
                surfaceColor = surfaceColor,
                secondaryContainer = secondaryContainer,
                onSecondaryContainer = onSecondaryContainer,
                pixels = pixels,
                density = density,
            )
        }
    }

    @Test
    fun severalChoiceRowsHavePillAndCheck() {
        var surfaceColor = Color.Unspecified
        var secondaryContainer = Color.Unspecified
        var onSecondaryContainer = Color.Unspecified
        composeRule.setContent {
            TachiyomiPreviewTheme {
                surfaceColor = MaterialTheme.colorScheme.surfaceContainer
                secondaryContainer = MaterialTheme.colorScheme.secondaryContainer
                onSecondaryContainer = MaterialTheme.colorScheme.onSecondaryContainer
                CompositionLocalProvider(LocalNewSettingsLook provides true) {
                    Surface(Modifier.width(320.dp), color = surfaceColor) {
                        MultiChoiceSheetContent(
                            title = "Several",
                            entries = mapOf("a" to "Alpha", "b" to "Beta", "c" to "Gamma"),
                            selected = setOf("a", "b"),
                            onToggle = {},
                            onConfirm = {},
                            onCancel = {},
                        )
                    }
                }
            }
        }
        val density = composeRule.density.density
        val pixels = composeRule.onRoot().captureToImage().toPixelMap()
        listOf("a" to "Alpha", "b" to "Beta", "c" to "Gamma").forEach { (key, label) ->
            assertPillAndCheck(
                label = label,
                isChosen = key in setOf("a", "b"),
                surfaceColor = surfaceColor,
                secondaryContainer = secondaryContainer,
                onSecondaryContainer = onSecondaryContainer,
                pixels = pixels,
                density = density,
            )
        }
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
        composeRule.onNodeWithText(string(MR.strings.action_cancel)).assertIsDisplayed()
        composeRule.onNode(
            isSelectable() and SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.RadioButton),
        ).assertDoesNotExist()
        composeRule.onNodeWithText(string(MR.strings.action_cancel)).performClick()
    }

    @Test
    fun oldLookKeepsSeveralChoicesDialog() {
        setNewLookContent(newLook = false) {
            MultiSelectListPreferenceWidget(
                preference = multiPref("Several"),
                values = setOf("a"),
                onValuesChange = {},
            )
        }
        composeRule.onNodeWithText("Several").performClick()
        composeRule.onNodeWithText(string(MR.strings.action_cancel)).assertIsDisplayed()
        composeRule.onNode(hasText("Several") and isHeading()).assertDoesNotExist()
        composeRule.onNodeWithText(string(MR.strings.action_cancel)).performClick()
    }

    @Test
    fun oldLookKeepsTextDialog() {
        setNewLookContent(newLook = false) {
            EditTextPreferenceWidget(
                title = "Name",
                subtitle = null,
                icon = null,
                value = "abc",
                onConfirm = { true },
            )
        }
        composeRule.onNodeWithText("Name").performClick()
        composeRule.onNodeWithText(string(MR.strings.action_cancel)).assertIsDisplayed()
        composeRule.onNode(hasText("Name") and isHeading()).assertDoesNotExist()
        composeRule.onNodeWithText(string(MR.strings.action_cancel)).performClick()
    }

    @Test
    fun oldLookKeepsThreeStateDialog() {
        setNewLookContent(newLook = false) {
            TriStateListDialog(
                title = "Categories",
                items = listOf("Watching"),
                initialChecked = emptyList(),
                initialInversed = emptyList(),
                itemLabel = { it },
                onDismissRequest = {},
                onValueChanged = { _, _ -> },
            )
        }
        composeRule.onNodeWithText(string(MR.strings.action_cancel)).assertIsDisplayed()
        composeRule.onNode(hasText("Categories") and isHeading()).assertDoesNotExist()
        composeRule.onNodeWithText(string(MR.strings.action_cancel)).performClick()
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
    fun threeStateRowsKeepTheirPlace() {
        var fontScale by mutableStateOf(1f)
        var states by mutableStateOf(listOf(TriState.DISABLED, TriState.DISABLED, TriState.DISABLED))
        composeRule.setContent {
            val density = LocalDensity.current.density
            TachiyomiPreviewTheme {
                CompositionLocalProvider(
                    LocalNewSettingsLook provides true,
                    LocalDensity provides Density(density, fontScale),
                ) {
                    Surface(Modifier.width(320.dp)) {
                        ThreeStateSheetContent(
                            title = "Categories",
                            message = null,
                            items = listOf("One", "Two", "Three"),
                            states = states,
                            itemLabel = { it },
                            onToggle = { index ->
                                states = states.toMutableList().also { it[index] = it[index].next() }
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
            repeat(3) {
                val before = (0..2).map {
                    composeRule.onAllNodes(isToggleable())[it].getBoundsInRoot()
                }
                composeRule.onAllNodes(isToggleable())[1].performClick()
                composeRule.waitForIdle()
                val after = (0..2).map {
                    composeRule.onAllNodes(isToggleable())[it].getBoundsInRoot()
                }
                assertEquals(before, after)
            }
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
        assertTrue((cancelSmall.bottom - cancelSmall.top).value >= 48f)
        assertTrue((okSmall.bottom - okSmall.top).value >= 48f)

        fontScale = 2f
        composeRule.waitForIdle()
        val cancelLarge = composeRule.onNodeWithText(cancel).getBoundsInRoot()
        val okLarge = composeRule.onNodeWithText(ok).getBoundsInRoot()
        assertTrue(cancelLarge.bottom <= okLarge.top)
        assertTrue((cancelLarge.bottom - cancelLarge.top).value >= 48f)
        assertTrue((okLarge.bottom - okLarge.top).value >= 48f)
        assertFalse(textLayout(cancel).hasVisualOverflow)
        assertFalse(textLayout(ok).hasVisualOverflow)
    }

    @Test
    fun questionRunsOnlyFromTheRedAction() {
        var show by mutableStateOf(true)
        var confirmed = 0
        composeRule.setContent {
            TachiyomiPreviewTheme {
                CompositionLocalProvider(LocalNewSettingsLook provides true) {
                    if (show) {
                        QuestionSheet(
                            title = "Remove?",
                            text = "This cannot be undone.",
                            confirmText = "Remove",
                            onConfirm = { confirmed++ },
                            onDismissRequest = { show = false },
                        )
                    }
                }
            }
        }
        composeRule.onNode(hasText("Remove?") and isHeading()).assertIsDisplayed()
        val dialog = ShadowDialog.getLatestDialog() as ComponentDialog
        composeRule.runOnIdle { dialog.onBackPressedDispatcher.onBackPressed() }
        composeRule.waitForIdle()
        assertEquals(0, confirmed)
        composeRule.onNodeWithText("Remove").assertDoesNotExist()

        show = true
        composeRule.waitForIdle()
        composeRule.onNodeWithText(string(MR.strings.action_cancel)).performClick()
        composeRule.waitForIdle()
        assertEquals(0, confirmed)
        composeRule.onNodeWithText("Remove").assertDoesNotExist()

        show = true
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Remove").performClick()
        composeRule.waitForIdle()
        assertEquals(1, confirmed)
        composeRule.onNodeWithText("Remove").assertDoesNotExist()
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
        composeRule.onNode(hasText("Pick") and isHeading()).assertIsDisplayed()
        composeRule.onNode(group and hasContentDescription("Pick")).assertIsDisplayed()
        composeRule.onNode(
            hasText("Alpha") and SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.RadioButton),
        )
            .assertIsSelected()
    }

    @Test
    @Config(qualifiers = "w640dp-h640dp-xhdpi")
    fun severalChoicesScrollAtLargeTextInLandscape() {
        var confirms = 0
        setSizedContent(width = 640.dp, height = 220.dp, fontScale = 2f) {
            MultiChoiceSheetContent(
                title = "Several",
                entries = (1..8).associate { "v$it" to "Row $it" },
                selected = setOf("v1"),
                onToggle = {},
                onConfirm = { confirms++ },
                onCancel = {},
            )
        }
        assertScrollsFullyIntoView(hasText("Row 8") and isToggleable())
        val ok = hasText(string(MR.strings.action_ok))
        assertScrollsFullyIntoView(ok)
        composeRule.onNode(ok).performClick()
        composeRule.runOnIdle { assertEquals(1, confirms) }
    }

    @Test
    @Config(qualifiers = "w640dp-h640dp-xhdpi")
    fun threeStatesScrollAtLargeTextInLandscape() {
        var confirms = 0
        setSizedContent(width = 640.dp, height = 220.dp, fontScale = 2f) {
            ThreeStateSheetContent(
                title = "Categories",
                message = "Pick categories",
                items = (1..8).map { "Row $it" },
                states = List(8) { TriState.ENABLED_IS },
                itemLabel = { it },
                onToggle = {},
                onConfirm = { confirms++ },
                onCancel = {},
            )
        }
        assertScrollsFullyIntoView(hasText("Include Row 8") and isToggleable())
        val ok = hasText(string(MR.strings.action_ok))
        assertScrollsFullyIntoView(ok)
        composeRule.onNode(ok).performClick()
        composeRule.runOnIdle { assertEquals(1, confirms) }
    }

    @Test
    fun listButtonsStayFixedWithRoom() {
        setSizedContent(width = 320.dp, height = 500.dp, fontScale = 1f) {
            MultiChoiceSheetContent(
                title = "Several",
                entries = (1..20).associate { "v$it" to "Row $it" },
                selected = setOf("v1"),
                onToggle = {},
                onConfirm = {},
                onCancel = {},
            )
        }
        val ok = composeRule.onNodeWithText(string(MR.strings.action_ok))
        composeRule.onNodeWithText("Row 20").assertDoesNotExist()
        ok.assertIsDisplayed()
        assertScrollsFullyIntoView(hasText("Row 20") and isToggleable())
        ok.assertIsDisplayed()
    }

    @Test
    fun focusedFieldSurvivesCrossingThePinnedHeightLimit() {
        var height by mutableStateOf(221.dp)
        var text by mutableStateOf(TextFieldValue("abc"))
        composeRule.setContent {
            val density = LocalDensity.current.density
            TachiyomiPreviewTheme {
                CompositionLocalProvider(
                    LocalNewSettingsLook provides true,
                    LocalDensity provides Density(density, 1f),
                ) {
                    Surface(
                        Modifier.width(320.dp).height(height),
                        color = MaterialTheme.colorScheme.surfaceContainer,
                    ) {
                        TextFieldSheetContent(
                            title = "Name",
                            info = "Some info",
                            text = text,
                            onTextChange = { text = it },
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
        val field = composeRule.onNode(hasSetTextAction())
        field.performClick()
        field.assertIsFocused()
        height = 219.dp
        composeRule.waitForIdle()
        field.assertIsFocused()
        field.performTextReplacement("xyz")
        assertEquals("xyz", editableText())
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

    private fun textLayout(text: String): TextLayoutResult {
        val results = mutableListOf<TextLayoutResult>()
        val node = composeRule.onNodeWithText(text, useUnmergedTree = true).fetchSemanticsNode()
        composeRule.runOnIdle { node.config[SemanticsActions.GetTextLayoutResult].action?.invoke(results) }
        return results.single()
    }

    private fun setSizedContent(width: Dp, height: Dp, fontScale: Float, content: @Composable () -> Unit) {
        composeRule.setContent {
            val density = LocalDensity.current.density
            TachiyomiPreviewTheme {
                CompositionLocalProvider(
                    LocalNewSettingsLook provides true,
                    LocalDensity provides Density(density, fontScale),
                ) {
                    Surface(
                        Modifier.width(width).height(height),
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        content = content,
                    )
                }
            }
        }
    }

    private fun assertPillAndCheck(
        label: String,
        isChosen: Boolean,
        surfaceColor: Color,
        secondaryContainer: Color,
        onSecondaryContainer: Color,
        pixels: PixelMap,
        density: Float,
    ) {
        val bounds = composeRule.onNodeWithText(label).getBoundsInRoot()
        val middleX = ((bounds.left + bounds.right).value * density / 2).toInt()
        val topY = (bounds.top.value * density + 3 * density).toInt()
        assertEquals(
            if (isChosen) secondaryContainer.toArgb() else surfaceColor.toArgb(),
            pixels[middleX, topY].toArgb(),
        )
        var markPixels = 0
        val startX = ((bounds.right.value - 36) * density).toInt()
        val endX = (bounds.right.value * density).toInt()
        val startY = (bounds.top.value * density).toInt()
        val endY = (bounds.bottom.value * density).toInt()
        for (x in startX.coerceAtLeast(0) until endX.coerceAtMost(pixels.width)) {
            for (y in startY.coerceAtLeast(0) until endY.coerceAtMost(pixels.height)) {
                if (pixels[x, y].toArgb() == onSecondaryContainer.toArgb()) markPixels++
            }
        }
        if (isChosen) assertTrue(markPixels > 0) else assertEquals(0, markPixels)
    }

    private fun assertScrollsFullyIntoView(matcher: SemanticsMatcher) {
        composeRule.onNode(hasScrollAction()).performScrollToNode(matcher)
        val node = composeRule.onNode(matcher)
        val shown = node.getBoundsInRoot()
        val full = node.getUnclippedBoundsInRoot()
        assertEquals((full.bottom - full.top).value, (shown.bottom - shown.top).value, 0.5f)
    }

    private fun string(resource: StringResource) =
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
