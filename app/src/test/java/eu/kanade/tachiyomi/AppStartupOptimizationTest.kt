package eu.kanade.tachiyomi

import eu.kanade.tachiyomi.network.NetworkPreferences
import io.mockk.coEvery
import io.mockk.mockk
import kotlinx.coroutines.test.TestDispatcher
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import logcat.LogcatLogger
import org.junit.jupiter.api.Test

class AppStartupOptimizationTest {

    private val testDispatcher: TestDispatcher = UnconfinedTestDispatcher()

    // ===== LogcatLogger Deferral Tests =====

    @Test
    fun `installLogcatLoggerIfEnabled installs logger when verbose logging enabled`() = runTest(testDispatcher) {
        val networkPrefs = mockk<NetworkPreferences> {
            coEvery { verboseLogging().get() } returns true
        }

        installLogcatLoggerIfEnabled(networkPrefs)

        assert(LogcatLogger.isInstalled) { "LogcatLogger should be installed" }
    }

    @Test
    fun `installLogcatLoggerIfEnabled skips installation when verbose logging disabled`() = runTest(testDispatcher) {
        val networkPrefs = mockk<NetworkPreferences> {
            coEvery { verboseLogging().get() } returns false
        }

        val wasAlreadyInstalled = LogcatLogger.isInstalled
        installLogcatLoggerIfEnabled(networkPrefs)

        assert(LogcatLogger.isInstalled == wasAlreadyInstalled) {
            "LogcatLogger state should not change when verbose logging is disabled"
        }
    }
}
