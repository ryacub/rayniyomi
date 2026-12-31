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
class LargeTextSettingsSheetsTest : SettingsSheetsTestBase() {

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
}
