package eu.kanade.presentation.more.settings.screen

import android.app.Application
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import eu.kanade.domain.novel.NovelFeaturePreferences
import eu.kanade.presentation.theme.TachiyomiPreviewTheme
import eu.kanade.tachiyomi.di.AppGraph
import eu.kanade.tachiyomi.di.AppGraphHolder
import eu.kanade.tachiyomi.feature.novel.LightNovelPluginManager
import eu.kanade.tachiyomi.feature.novel.LightNovelPluginManager.InstallErrorCode
import eu.kanade.tachiyomi.feature.novel.LightNovelPluginManager.InstallResult
import eu.kanade.tachiyomi.feature.novel.LightNovelPluginManager.PluginStatus
import eu.kanade.tachiyomi.feature.novel.LightNovelPluginStateManager
import eu.kanade.tachiyomi.ui.updates.InMemoryPreferenceStore
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import kotlinx.coroutines.awaitCancellation
import org.junit.After
import org.junit.Assert.assertFalse
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [34], qualifiers = "w411dp-h891dp")
class SettingsLightNovelScreenTest {

    @get:Rule
    val composeRule = createComposeRule()

    private var previousGraph: AppGraph? = null

    private val novelPreferences = NovelFeaturePreferences(InMemoryPreferenceStore())
    private val pluginManager = mockk<LightNovelPluginManager>(relaxed = true)
    private val stateManager = mockk<LightNovelPluginStateManager>(relaxed = true)

    private val absent = PluginStatus(
        installed = false,
        signedAndTrusted = false,
        compatible = false,
        installedVersionCode = null,
    )
    private val ready = PluginStatus(
        installed = true,
        signedAndTrusted = true,
        compatible = true,
        installedVersionCode = 3L,
    )

    @Before
    fun setUp() {
        previousGraph = AppGraphHolder.graphOrNull
        AppGraphHolder.graph = mockk<AppGraph>(relaxed = true) {
            every { novelFeaturePreferences } returns novelPreferences
            every { lightNovelPluginManager } returns pluginManager
            every { lightNovelPluginStateManager } returns stateManager
        }
    }

    @After
    fun tearDown() {
        AppGraphHolder.graphOrNull = previousGraph
    }

    private fun openPage(status: PluginStatus) {
        every { pluginManager.getPluginStatus() } returns status
        every { pluginManager.isPluginReady() } returns (status == ready)
        composeRule.setContent {
            TachiyomiPreviewTheme {
                SettingsLightNovelScreen.Content()
            }
        }
    }

    private fun turnTheSwitchOnAndConfirmTheInstall() {
        composeRule.onNodeWithText("Enable light novels").performClick()
        composeRule.onNodeWithText("Install").performClick()
    }

    private fun statusRow() = composeRule.onNodeWithText("Plugin status")

    private fun assertStatus(text: String) {
        statusRow().assertTextEquals("Plugin status", text)
    }

    @Test
    fun showsNotInstalledWhenThePluginIsAbsentAndTheSwitchIsOff() {
        openPage(absent)
        assertStatus("Not installed")
    }

    @Test
    fun showsTheVersionOfACompatiblePlugin() {
        openPage(ready)
        assertStatus("Installed (version 3), trusted, and compatible")
    }

    @Test
    fun showsThatTheSignatureIsNotTrusted() {
        openPage(ready.copy(signedAndTrusted = false))
        assertStatus("Installed but signature is not trusted")
    }

    @Test
    fun showsThatThePluginIsNotCompatible() {
        openPage(ready.copy(compatible = false))
        assertStatus("Installed but incompatible with this app version")
    }

    @Test
    fun showsTheReasonWhenTheDownloadFails() {
        coEvery { pluginManager.ensurePluginReady() } returns InstallResult.Error(InstallErrorCode.DOWNLOAD_FAILED)
        openPage(absent)
        turnTheSwitchOnAndConfirmTheInstall()
        assertStatus("Install failed: Failed to download plugin package.")
        assertFalse("The switch is on after a failed install", novelPreferences.enableLightNovels().get())
    }

    @Test
    fun showsThatAnInstallIsInProgress() {
        coEvery { pluginManager.ensurePluginReady() } coAnswers { awaitCancellation() }
        openPage(absent)
        turnTheSwitchOnAndConfirmTheInstall()
        assertStatus("Install in progress")
    }

    @Test
    fun aTapOnTheStatusRowDoesNothing() {
        openPage(ready)
        statusRow().assertIsNotEnabled()
        statusRow().performClick()
        composeRule.onNodeWithText("Install light novel plugin?").assertDoesNotExist()
        verify(exactly = 0) { pluginManager.uninstallPlugin() }
        coVerify(exactly = 0) { pluginManager.ensurePluginReady() }
    }
}
