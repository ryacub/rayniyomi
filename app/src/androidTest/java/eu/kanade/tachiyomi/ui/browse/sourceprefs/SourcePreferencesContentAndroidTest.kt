package eu.kanade.tachiyomi.ui.browse.sourceprefs

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.StateRestorationTester
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.runComposeUiTest
import androidx.preference.EditTextPreference
import androidx.preference.ListPreference
import androidx.preference.MultiSelectListPreference
import androidx.preference.Preference
import androidx.preference.PreferenceScreen
import androidx.preference.SwitchPreferenceCompat
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import dev.icerock.moko.resources.StringResource
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import tachiyomi.core.common.i18n.stringResource
import tachiyomi.i18n.MR

@RunWith(AndroidJUnit4::class)
class SourcePreferencesContentAndroidTest {

    @get:Rule
    val composeRule = createComposeRule()

    private lateinit var context: Context
    private val prefsName = "source_pref_content_android_test"

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        context.getSharedPreferences(prefsName, Context.MODE_PRIVATE).edit().clear().commit()
    }

    @After
    fun tearDown() {
        context.getSharedPreferences(prefsName, Context.MODE_PRIVATE).edit().clear().commit()
    }

    @Test
    fun sourcePreferencesContent_switchAndListPersistChanges() {
        val sharedPrefs = context.getSharedPreferences(prefsName, Context.MODE_PRIVATE)
        val screen = buildSourcePreferenceScreen(
            context = context,
            sourcePreferences = sharedPrefs,
        ) { preferenceScreen: PreferenceScreen ->
            val switchPreference = SwitchPreferenceCompat(context).apply {
                key = "switch_key"
                title = "Switch Pref"
                summary = "Enable toggle"
                setDefaultValue(false)
            }
            val listPreference = ListPreference(context).apply {
                key = "list_key"
                title = "List Pref"
                entries = arrayOf("First", "Second")
                entryValues = arrayOf("first", "second")
                setDefaultValue("first")
            }

            preferenceScreen.addPreference(switchPreference)
            preferenceScreen.addPreference(listPreference)
        }

        composeRule.setContent {
            SourcePreferencesContent(
                preferenceScreen = screen,
                sourcePreferences = sharedPrefs,
                contentPadding = PaddingValues(),
            )
        }

        composeRule.onNodeWithText("Switch Pref").assertIsDisplayed().performClick()
        assertEquals(true, sharedPrefs.getBoolean("switch_key", false))

        composeRule.onNodeWithText("List Pref").assertIsDisplayed().performClick()
        composeRule.onNodeWithText("Second").assertIsDisplayed().performClick()
        assertEquals("second", sharedPrefs.getString("list_key", null))
    }

    @Test
    fun multiSelect_opensWithSavedValuesChecked() {
        val sharedPrefs = setMultiSelectContent(saved = setOf("a"))

        composeRule.onNodeWithText("Multi Pref").performClick()
        composeRule.onNode(dialogRow("Beta")).performClick()
        composeRule.onNode(dialogButton(MR.strings.action_ok)).performClick()

        assertEquals(setOf("a", "b"), sharedPrefs.getStringSet("multi_key", null))

        composeRule.onNodeWithText("Multi Pref").performClick()
        composeRule.onNode(dialogRow("Alpha")).assertIsOn()
        composeRule.onNode(dialogRow("Beta")).assertIsOn()
    }

    @OptIn(ExperimentalTestApi::class)
    @Test
    fun multiSelect_keepsDraftAfterRecreation() = runComposeUiTest {
        val sharedPrefs = context.getSharedPreferences(prefsName, Context.MODE_PRIVATE)
        sharedPrefs.edit().putStringSet("multi_key", setOf("a")).commit()
        val screen = buildSourcePreferenceScreen(context, sharedPrefs) { it.addPreference(multiSelectPreference()) }
        val restorationTester = StateRestorationTester(this)
        restorationTester.setContent {
            SourcePreferencesContent(
                preferenceScreen = screen,
                sourcePreferences = sharedPrefs,
                contentPadding = PaddingValues(),
            )
        }

        onNodeWithText("Multi Pref").performClick()
        onNode(dialogRow("Beta")).performClick()
        restorationTester.emulateSaveAndRestore()
        onNode(dialogButton(MR.strings.action_ok)).performClick()

        assertEquals(setOf("a", "b"), sharedPrefs.getStringSet("multi_key", null))
    }

    @Test
    fun multiSelect_okWithoutChangeKeepsSavedValues() {
        val sharedPrefs = setMultiSelectContent(saved = setOf("a"))

        composeRule.onNodeWithText("Multi Pref").performClick()
        composeRule.onNode(dialogButton(MR.strings.action_ok)).performClick()

        assertEquals(setOf("a"), sharedPrefs.getStringSet("multi_key", null))
    }

    @Test
    fun disabledRows_lookDisabledAndDoNotOpen() {
        val sharedPrefs = context.getSharedPreferences(prefsName, Context.MODE_PRIVATE)
        var plainClicked = false
        val screen = buildSourcePreferenceScreen(context, sharedPrefs) { preferenceScreen ->
            preferenceScreen.addPreference(
                SwitchPreferenceCompat(context).apply {
                    key = "switch_key"
                    title = "Disabled Switch"
                    isEnabled = false
                },
            )
            preferenceScreen.addPreference(
                ListPreference(context).apply {
                    key = "list_key"
                    title = "Disabled List"
                    entries = arrayOf("First", "Second")
                    entryValues = arrayOf("first", "second")
                    isEnabled = false
                },
            )
            preferenceScreen.addPreference(multiSelectPreference().apply { isEnabled = false })
            preferenceScreen.addPreference(
                EditTextPreference(context).apply {
                    key = "edit_key"
                    title = "Disabled Edit"
                    isEnabled = false
                },
            )
            preferenceScreen.addPreference(
                Preference(context).apply {
                    key = "plain_key"
                    title = "Disabled Plain"
                    isEnabled = false
                    setOnPreferenceClickListener {
                        plainClicked = true
                        true
                    }
                },
            )
        }
        composeRule.setContent {
            SourcePreferencesContent(
                preferenceScreen = screen,
                sourcePreferences = sharedPrefs,
                contentPadding = PaddingValues(),
            )
        }

        listOf("Disabled Switch", "Disabled List", "Multi Pref", "Disabled Edit", "Disabled Plain").forEach { title ->
            composeRule.onNodeWithText(title).assertIsNotEnabled()
            composeRule.onNodeWithText(title).performClick()
            composeRule.onNode(isDialog()).assertDoesNotExist()
        }
        assertFalse(plainClicked)
        assertEquals(emptySet<String>(), sharedPrefs.all.keys)
    }

    private fun multiSelectPreference() = MultiSelectListPreference(context).apply {
        key = "multi_key"
        title = "Multi Pref"
        entries = arrayOf("Alpha", "Beta")
        entryValues = arrayOf("a", "b")
    }

    private fun setMultiSelectContent(saved: Set<String>): SharedPreferences {
        val sharedPrefs = context.getSharedPreferences(prefsName, Context.MODE_PRIVATE)
        sharedPrefs.edit().putStringSet("multi_key", saved).commit()
        val screen = buildSourcePreferenceScreen(context, sharedPrefs) { it.addPreference(multiSelectPreference()) }
        composeRule.setContent {
            SourcePreferencesContent(
                preferenceScreen = screen,
                sourcePreferences = sharedPrefs,
                contentPadding = PaddingValues(),
            )
        }
        return sharedPrefs
    }

    private fun dialogRow(label: String): SemanticsMatcher = hasText(label) and hasAnyAncestor(isDialog())

    private fun dialogButton(text: StringResource): SemanticsMatcher =
        hasText(context.stringResource(text)) and hasAnyAncestor(isDialog())
}
