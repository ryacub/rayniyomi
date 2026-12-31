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
class SourceSettingsSheetsTest : SettingsSheetsTestBase() {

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
}
