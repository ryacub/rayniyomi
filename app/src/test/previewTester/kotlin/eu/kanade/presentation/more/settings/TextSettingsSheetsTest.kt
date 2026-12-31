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
class TextSettingsSheetsTest : SettingsSheetsTestBase() {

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
}
