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
class LayoutSettingsSheetsTest : SettingsSheetsTestBase() {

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
}
