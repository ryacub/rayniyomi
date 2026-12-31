package eu.kanade.presentation.more.settings

import android.app.Application
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Info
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
import androidx.compose.ui.platform.LocalInputModeManager
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.hasAnyChild
import androidx.compose.ui.test.hasParent
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.requestFocus
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import cafe.adriel.voyager.navigator.Navigator
import dev.icerock.moko.resources.StringResource
import eu.kanade.domain.source.service.SourcePreferences
import eu.kanade.domain.ui.UiPreferences
import eu.kanade.presentation.more.settings.screen.SettingsBrowseScreen
import eu.kanade.presentation.more.settings.screen.player.PlayerSettingsMainScreen
import eu.kanade.presentation.more.settings.widget.BasePreferenceWidget
import eu.kanade.presentation.more.settings.widget.PreferenceGroupHeader
import eu.kanade.presentation.more.settings.widget.SETTINGS_ROW_END_ARROW_TAG
import eu.kanade.presentation.more.settings.widget.SwitchPreferenceWidget
import eu.kanade.presentation.more.settings.widget.TextPreferenceWidget
import eu.kanade.presentation.theme.TachiyomiPreviewTheme
import eu.kanade.presentation.util.LocalBackPress
import eu.kanade.tachiyomi.di.AppGraph
import eu.kanade.tachiyomi.di.AppGraphHolder
import eu.kanade.tachiyomi.ui.setting.PlayerSettingsScreen
import eu.kanade.tachiyomi.ui.setting.SettingsScreen
import eu.kanade.tachiyomi.ui.updates.InMemoryPreferenceStore
import io.mockk.every
import io.mockk.mockk
import kotlinx.collections.immutable.persistentMapOf
import kotlinx.coroutines.flow.flowOf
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
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import tachiyomi.core.common.i18n.stringResource
import tachiyomi.i18n.MR
import tachiyomi.i18n.aniyomi.AYMR

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = Application::class, sdk = [34], qualifiers = "w411dp-h1200dp")
class SettingsRowTest {

    @get:Rule
    val composeRule = createComposeRule()

    private var previousGraph: AppGraph? = null

    private val testUiPreferences = UiPreferences(InMemoryPreferenceStore())
    private val testSourcePreferences = SourcePreferences(InMemoryPreferenceStore())
    private val isButton = SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Button)

    @Before
    fun setUp() {
        previousGraph = AppGraphHolder.graphOrNull
        AppGraphHolder.graph = mockk<AppGraph>(relaxed = true) {
            every { uiPreferences } returns testUiPreferences
            every { sourcePreferences } returns testSourcePreferences
            every { getMangaExtensionRepoCount.subscribe() } returns flowOf(0)
            every { getAnimeExtensionRepoCount.subscribe() } returns flowOf(0)
        }
    }

    @After
    fun tearDown() {
        AppGraphHolder.graphOrNull = previousGraph
    }

    @Test
    fun playerSettingsRowsHaveEndArrowsInTheNewLook() {
        openPlayerSettings(newUi = true)

        endArrows().assertCountEquals(8)
    }

    @Test
    fun playerSettingsRowsHaveNoEndArrowInTheOldLook() {
        openPlayerSettings(newUi = false)

        composeRule.onNodeWithText(string(AYMR.strings.pref_player_internal)).assertIsDisplayed()
        endArrows().assertCountEquals(0)
    }

    @Test
    fun playerSettingsRowsHaveNoEndArrowBesideTheirPage() {
        val mainScreen = PlayerSettingsMainScreen(mainSettings = true)
        setNewLookContent {
            Navigator(mainScreen) {
                CompositionLocalProvider(LocalBackPress provides {}) {
                    mainScreen.Content(twoPane = true)
                }
            }
        }

        composeRule.onNodeWithText(string(AYMR.strings.pref_player_internal)).assertIsDisplayed()
        endArrows().assertCountEquals(0)
    }

    @Test
    fun settingsScreenRowsAreButtonsInTheNewLook() {
        openSettings(newUi = true)

        composeRule.onNodeWithText(string(MR.strings.pref_category_appearance)).assert(isButton)
    }

    @Test
    fun settingsScreenRowsKeepTheOldLook() {
        openSettings(newUi = false)

        composeRule.onNodeWithText(string(MR.strings.pref_category_appearance)).assert(!isButton)
    }

    @Test
    fun textRowShowsAnArrowOnlyWhenItOpensAPage() {
        setNewLookContent {
            Column {
                TextPreferenceWidget(title = "Opens a page", opensPage = true, onPreferenceClick = {})
                TextPreferenceWidget(title = "Default row", onPreferenceClick = {})
            }
        }

        endArrows().assertCountEquals(1)
        endArrowsOfRow("Opens a page").assertCountEquals(1)
    }

    @Test
    fun browseSettingsHaveArrowsOnlyOnTheTwoRepoRows() {
        setNewLookContent { Navigator(SettingsBrowseScreen) }

        endArrows().assertCountEquals(2)
        endArrowsOfRow(string(AYMR.strings.label_anime_extension_repos)).assertCountEquals(1)
        endArrowsOfRow(string(AYMR.strings.label_manga_extension_repos)).assertCountEquals(1)
    }

    @Test
    fun rowThatIsOffShowsOnlyWithAReason() {
        var clicks = 0
        var reason by mutableStateOf<String?>(null)
        setNewLookContent {
            PreferenceItem(
                item = Preference.PreferenceItem.TextPreference(
                    title = "App lock",
                    enabled = false,
                    lockedReason = reason,
                    onClick = { clicks++ },
                ),
                highlightKey = null,
            )
        }
        composeRule.onNodeWithText("App lock").assertDoesNotExist()

        reason = "Needs App settings"

        composeRule.onNodeWithText("App lock").assertIsDisplayed()
        composeRule.onNodeWithText("Needs App settings", substring = true).assertIsDisplayed()
        composeRule.onNodeWithText("App lock").assertIsNotEnabled().performClick()
        composeRule.waitForIdle()
        assertEquals(0, clicks)
    }

    @Test
    fun lockedListRowDoesNotOpenItsDialog() {
        val preference = InMemoryPreferenceStore().getString("list", "a")
        setNewLookContent {
            PreferenceItem(
                item = Preference.PreferenceItem.ListPreference(
                    preference = preference,
                    entries = persistentMapOf("a" to "Alpha entry"),
                    title = "Locked list",
                    enabled = false,
                    lockedReason = "Needs a setting",
                ),
                highlightKey = null,
            )
        }

        composeRule.onNodeWithText("Locked list").assertIsDisplayed().performClick()

        composeRule.onNodeWithText("Alpha entry").assertDoesNotExist()
    }

    @Test
    fun lockedSwitchKeepsItsStoredValue() {
        val preference = InMemoryPreferenceStore().getBoolean("switch", false)
        preference.set(true)
        setNewLookContent {
            PreferenceItem(
                item = Preference.PreferenceItem.SwitchPreference(
                    preference = preference,
                    title = "Locked switch",
                    enabled = false,
                    lockedReason = "Needs a setting",
                ),
                highlightKey = null,
            )
        }
        composeRule.onNodeWithText("Locked switch").assertIsDisplayed().assertIsOn().assertIsNotEnabled()

        composeRule.onNodeWithText("Locked switch").performClick()

        composeRule.onNodeWithText("Locked switch").assertIsOn()
        assertTrue(preference.get())
    }

    @Test
    fun rowsThatAreOffStayHiddenInTheOldLook() {
        composeRule.setContent {
            TachiyomiPreviewTheme {
                Column {
                    listOf("Without reason" to null, "With reason" to "Needs a setting").forEach { (title, reason) ->
                        PreferenceItem(
                            item = Preference.PreferenceItem.TextPreference(
                                title = title,
                                enabled = false,
                                lockedReason = reason,
                            ),
                            highlightKey = null,
                        )
                    }
                }
            }
        }

        composeRule.onNodeWithText("Without reason").assertDoesNotExist()
        composeRule.onNodeWithText("With reason").assertDoesNotExist()
    }

    @Test
    fun enabledRowWithAReasonIsNotLocked() {
        var clicks = 0
        setNewLookContent {
            PreferenceItem(
                item = Preference.PreferenceItem.TextPreference(
                    title = "Open row",
                    lockedReason = "Needs a setting",
                    onClick = { clicks++ },
                ),
                highlightKey = null,
            )
        }

        composeRule.onNodeWithText("Needs a setting", substring = true).assertDoesNotExist()
        composeRule.onNodeWithText("Open row").performClick()
        composeRule.waitForIdle()
        assertEquals(1, clicks)
    }

    @Test
    fun longNameShowsInFull() {
        val name = List(12) { "WWWWW" }.joinToString(" ")
        var newLook by mutableStateOf(true)
        composeRule.setContent {
            TachiyomiPreviewTheme {
                CompositionLocalProvider(LocalNewSettingsLook provides newLook) {
                    SwitchPreferenceWidget(
                        modifier = Modifier.width(320.dp),
                        title = name,
                        icon = Icons.Outlined.Info,
                        onCheckedChanged = {},
                    )
                }
            }
        }

        val inNewLook = textLayout(name)
        assertTrue("lines: ${inNewLook.lineCount}", inNewLook.lineCount >= 3)
        assertFalse(inNewLook.hasVisualOverflow)
        assertFalse((0 until inNewLook.lineCount).any { inNewLook.isLineEllipsized(it) })

        newLook = false
        composeRule.waitForIdle()

        assertTrue(textLayout(name).hasVisualOverflow)
    }

    @Test
    fun directCallersCanLockARow() {
        var clicks = 0
        setNewLookContent {
            Column {
                TextPreferenceWidget(
                    title = "Text row",
                    lockedReason = "Text reason",
                    onPreferenceClick = { clicks++ },
                )
                SwitchPreferenceWidget(
                    title = "Switch row",
                    lockedReason = "Switch reason",
                    onCheckedChanged = { clicks++ },
                )
            }
        }

        composeRule.onNodeWithText("Text reason", substring = true).assertIsDisplayed()
        composeRule.onNodeWithText("Switch reason", substring = true).assertIsDisplayed()
        composeRule.onNodeWithText("Text row").assertIsNotEnabled().performClick()
        composeRule.onNodeWithText("Switch row").assertIsNotEnabled().performClick()
        composeRule.waitForIdle()
        assertEquals(0, clicks)
    }

    @Test
    fun switchRowSpeaksItsState() {
        var checked by mutableStateOf(true)
        setNewLookContent {
            SwitchPreferenceWidget(title = "Spoken switch", checked = checked, onCheckedChanged = { checked = it })
        }
        val row = composeRule.onNodeWithText("Spoken switch")

        row.assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Switch))
        row.assertIsOn()
        row.performClick()

        row.assertIsOff()
    }

    @Test
    fun focusedRowHasAPrimaryOutline() {
        val primary = setKeyboardContent {
            Column {
                TextPreferenceWidget(title = "First", onPreferenceClick = {})
                TextPreferenceWidget(title = "Second", onPreferenceClick = {})
            }
        }

        composeRule.onNodeWithText("First").requestFocus()
        composeRule.waitForIdle()

        assertEquals(primary, topEdge("First"))
        assertNotEquals(primary, topEdge("Second"))
    }

    @Test
    fun lockedRowDoesNotTakeTheOutlineOfItsButton() {
        val primary = setKeyboardContent {
            BasePreferenceWidget(
                title = "Locked row",
                lockedReason = "Needs a setting",
                onClick = {},
                widget = { TextButton(onClick = {}) { Text("Inner") } },
            )
        }

        composeRule.onNodeWithText("Inner").requestFocus()
        composeRule.waitForIdle()

        composeRule.onNodeWithText("Inner").assertIsFocused()
        assertNotEquals(primary, topEdge("Locked row"))
    }

    @Test
    fun directCallersIgnoreTheReasonInTheOldLook() {
        var clicks = 0
        composeRule.setContent {
            TachiyomiPreviewTheme {
                Column {
                    TextPreferenceWidget(title = "Text row", lockedReason = "Reason", onPreferenceClick = { clicks++ })
                    SwitchPreferenceWidget(title = "Switch row", lockedReason = "Reason", onCheckedChanged = {
                        clicks++
                    })
                }
            }
        }

        composeRule.onNodeWithText("Reason", substring = true).assertDoesNotExist()
        composeRule.onNodeWithText("Text row").performClick()
        composeRule.onNodeWithText("Switch row").performClick()
        composeRule.waitForIdle()
        assertEquals(2, clicks)
    }

    @Test
    fun plainTextRowIsNotDisabled() {
        setNewLookContent { TextPreferenceWidget(title = "Plain row") }

        composeRule.onNodeWithText("Plain row").assertIsEnabled()
    }

    @Test
    fun groupLabelIsAHeading() {
        var newLook by mutableStateOf(true)
        composeRule.setContent {
            TachiyomiPreviewTheme {
                CompositionLocalProvider(LocalNewSettingsLook provides newLook) {
                    PreferenceGroupHeader(title = "Group label")
                }
            }
        }
        val isHeading = SemanticsMatcher.keyIsDefined(SemanticsProperties.Heading)

        composeRule.onNodeWithText("Group label").assert(isHeading)
        newLook = false

        composeRule.onNodeWithText("Group label").assert(!isHeading)
    }

    private fun openPlayerSettings(newUi: Boolean) {
        testUiPreferences.newUi().set(newUi)
        composeRule.setContent {
            TachiyomiPreviewTheme {
                Navigator(PlayerSettingsScreen(mainSettings = true))
            }
        }
    }

    private fun openSettings(newUi: Boolean) {
        testUiPreferences.newUi().set(newUi)
        composeRule.setContent {
            TachiyomiPreviewTheme {
                Navigator(SettingsScreen())
            }
        }
    }

    private fun setNewLookContent(content: @Composable () -> Unit) {
        composeRule.setContent {
            TachiyomiPreviewTheme {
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
            content()
        }
        composeRule.runOnIdle { inputModeManager.requestInputMode(InputMode.Keyboard) }
        return primary.toArgb()
    }

    private fun topEdge(title: String): Int {
        val pixels = composeRule.onNodeWithText(title).captureToImage().toPixelMap()
        return pixels[pixels.width / 2, 1].toArgb()
    }

    private fun endArrows() = composeRule.onAllNodesWithTag(SETTINGS_ROW_END_ARROW_TAG, useUnmergedTree = true)

    private fun endArrowsOfRow(title: String) = composeRule.onAllNodes(
        hasTestTag(SETTINGS_ROW_END_ARROW_TAG) and hasParent(hasAnyChild(hasText(title))),
        useUnmergedTree = true,
    )

    private fun textLayout(text: String): TextLayoutResult {
        val results = mutableListOf<TextLayoutResult>()
        composeRule.onNodeWithText(text, useUnmergedTree = true)
            .fetchSemanticsNode()
            .config[SemanticsActions.GetTextLayoutResult]
            .action!!
            .invoke(results)
        return results.single()
    }

    private fun string(resource: StringResource) =
        ApplicationProvider.getApplicationContext<Application>().stringResource(resource)
}
