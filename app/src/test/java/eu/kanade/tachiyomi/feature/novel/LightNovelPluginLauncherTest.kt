package eu.kanade.tachiyomi.feature.novel

import android.content.ActivityNotFoundException
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import eu.kanade.domain.novel.NovelFeaturePreferences
import eu.kanade.tachiyomi.analytics.RecordingUsageAnalyticsClient
import eu.kanade.tachiyomi.analytics.UsageAnalytics
import eu.kanade.tachiyomi.analytics.disabledUsageAnalytics
import eu.kanade.tachiyomi.analytics.startedUsageAnalytics
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import tachiyomi.core.common.preference.InMemoryPreferenceStore

class LightNovelPluginLauncherTest {

    private lateinit var pluginReadiness: LightNovelPluginReadiness

    /** Collects intents passed to the activityStarter. */
    private val launchedIntents = mutableListOf<Intent>()

    /** A mock Intent pre-configured with the expected ComponentName. */
    private lateinit var mockLibraryIntent: Intent

    @BeforeEach
    fun setUp() {
        pluginReadiness = mockk()
        launchedIntents.clear()

        val mockComponent = mockk<ComponentName>(relaxed = true)
        every { mockComponent.packageName } returns LightNovelPluginManager.PLUGIN_PACKAGE_NAME
        every { mockComponent.className } returns "${LightNovelPluginManager.PLUGIN_PACKAGE_NAME}.MainActivity"

        mockLibraryIntent = mockk(relaxed = true)
        every { mockLibraryIntent.component } returns mockComponent
    }

    // -------------------------------------------------------------------------
    // getAvailability tests
    // -------------------------------------------------------------------------

    @Test
    fun `getAvailability_whenGateOff_returnsFalse`() {
        val launcher = createLauncher(enabled = false, pluginReady = true)

        assertFalse(launcher.isAvailable())
    }

    @Test
    fun `getAvailability_whenGateOnAndReady_returnsTrue`() {
        val launcher = createLauncher(enabled = true, pluginReady = true)

        assertTrue(launcher.isAvailable())
    }

    @Test
    fun `isAvailable returns false when gate is on but plugin is not ready`() {
        val launcher = createLauncher(enabled = true, pluginReady = false)
        assertFalse(launcher.isAvailable())
    }

    // -------------------------------------------------------------------------
    // launch tests
    // -------------------------------------------------------------------------

    @Test
    fun `launch_whenFeatureGateOff_doesNotLaunchIntent`() {
        val launcher = createLauncher(enabled = false, pluginReady = true)

        val result = launcher.launchLibrary()

        assertFalse(result)
        assertTrue(launchedIntents.isEmpty(), "Expected no intents to be launched")
    }

    @Test
    fun `launch_whenGateOnButPluginNotReady_doesNotLaunchIntent`() {
        val launcher = createLauncher(enabled = true, pluginReady = false)

        val result = launcher.launchLibrary()

        assertFalse(result)
        assertTrue(launchedIntents.isEmpty(), "Expected no intents to be launched")
    }

    @Test
    fun `launch_whenGateOnAndPluginReady_launchesMainActivityIntent`() {
        val launcher = createLauncher(enabled = true, pluginReady = true)

        val result = launcher.launchLibrary()

        assertTrue(result)
        assertEquals(1, launchedIntents.size)
        val capturedIntent = launchedIntents.first()
        assertEquals(LightNovelPluginManager.PLUGIN_PACKAGE_NAME, capturedIntent.component?.packageName)
        assertTrue(capturedIntent.component?.className?.endsWith("MainActivity") ?: false)
    }

    @Test
    fun `launch_whenActivityNotFound_returnsFalseWithoutCrash`() {
        val throwingStarter: (Intent) -> Unit = { throw ActivityNotFoundException("not found") }
        val launcher = createLauncher(enabled = true, pluginReady = true, starter = throwingStarter)

        val result = launcher.launchLibrary()

        assertFalse(result)
    }

    @Test
    fun `launch_whenSecurityException_returnsFalseWithoutCrash`() {
        val throwingStarter: (Intent) -> Unit = { throw SecurityException("blocked") }
        val launcher = createLauncher(enabled = true, pluginReady = true, starter = throwingStarter)

        val result = launcher.launchLibrary()

        assertFalse(result)
    }

    @Test
    fun `a successful launch logs the light novel feature once`() = runTest {
        val client = RecordingUsageAnalyticsClient()
        val launcher =
            createLauncher(enabled = true, pluginReady = true, usageAnalytics = startedUsageAnalytics(client))

        launcher.launchLibrary()

        assertEquals(listOf("logEvent(feature_open, {feature=light_novel})"), client.events)
    }

    @Test
    fun `a launch with the gate off logs nothing`() = runTest {
        val client = RecordingUsageAnalyticsClient()
        val launcher =
            createLauncher(enabled = false, pluginReady = true, usageAnalytics = startedUsageAnalytics(client))

        launcher.launchLibrary()

        assertEquals(emptyList<String>(), client.events)
    }

    @Test
    fun `a launch with the plugin not ready logs nothing`() = runTest {
        val client = RecordingUsageAnalyticsClient()
        val launcher =
            createLauncher(enabled = true, pluginReady = false, usageAnalytics = startedUsageAnalytics(client))

        launcher.launchLibrary()

        assertEquals(emptyList<String>(), client.events)
    }

    @Test
    fun `a launch the system refuses logs nothing`() = runTest {
        val client = RecordingUsageAnalyticsClient()
        val notFound: (Intent) -> Unit = { throw ActivityNotFoundException("not found") }
        val blocked: (Intent) -> Unit = { throw SecurityException("blocked") }

        createLauncher(true, true, notFound, startedUsageAnalytics(client)).launchLibrary()
        createLauncher(true, true, blocked, startedUsageAnalytics(client)).launchLibrary()

        assertEquals(emptyList<String>(), client.events)
    }

    // -------------------------------------------------------------------------
    // Helpers
    // -------------------------------------------------------------------------

    private fun createLauncher(
        enabled: Boolean,
        pluginReady: Boolean,
        starter: (Intent) -> Unit = { launchedIntents.add(it) },
        usageAnalytics: UsageAnalytics = disabledUsageAnalytics(),
    ): LightNovelPluginLauncher {
        val preferences = NovelFeaturePreferences(
            InMemoryPreferenceStore(
                sequenceOf(
                    InMemoryPreferenceStore.InMemoryPreference(
                        key = "enable_light_novels",
                        data = enabled,
                        defaultValue = false,
                    ),
                ),
            ),
        )
        every { pluginReadiness.isPluginReady() } returns pluginReady
        val gate = LightNovelFeatureGate(preferences, pluginReadiness)
        val context = mockk<Context>(relaxed = true)
        return LightNovelPluginLauncher(
            context = context,
            featureGate = gate,
            usageAnalytics = usageAnalytics,
            activityStarter = starter,
            libraryIntentFactory = { mockLibraryIntent },
        )
    }
}
