package eu.kanade.presentation.more.settings

import android.app.Application
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.test.core.app.ApplicationProvider
import cafe.adriel.voyager.navigator.Navigator
import dev.icerock.moko.resources.StringResource
import eu.kanade.domain.ui.UiPreferences
import eu.kanade.presentation.theme.TachiyomiPreviewTheme
import eu.kanade.tachiyomi.di.AppGraph
import eu.kanade.tachiyomi.di.AppGraphHolder
import eu.kanade.tachiyomi.ui.setting.PlayerSettingsScreen
import eu.kanade.tachiyomi.ui.updates.InMemoryPreferenceStore
import io.mockk.every
import io.mockk.mockk
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import tachiyomi.core.common.i18n.stringResource
import tachiyomi.i18n.aniyomi.AYMR

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = Application::class, sdk = [34], qualifiers = "w411dp-h1200dp")
class SettingsRowTest {

    @get:Rule
    val composeRule = createComposeRule()

    private var previousGraph: AppGraph? = null

    private val testUiPreferences = UiPreferences(InMemoryPreferenceStore())

    @Before
    fun setUp() {
        previousGraph = AppGraphHolder.graphOrNull
        AppGraphHolder.graph = mockk<AppGraph>(relaxed = true) {
            every { uiPreferences } returns testUiPreferences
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

    private fun openPlayerSettings(newUi: Boolean) {
        testUiPreferences.newUi().set(newUi)
        composeRule.setContent {
            TachiyomiPreviewTheme {
                Navigator(PlayerSettingsScreen(mainSettings = true))
            }
        }
    }

    private fun endArrows() = composeRule.onAllNodesWithTag("settingsRowEndArrow", useUnmergedTree = true)

    private fun string(resource: StringResource) =
        ApplicationProvider.getApplicationContext<Application>().stringResource(resource)
}
