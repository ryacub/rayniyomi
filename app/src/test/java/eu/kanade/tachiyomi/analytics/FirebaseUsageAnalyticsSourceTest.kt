package eu.kanade.tachiyomi.analytics

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import java.io.File

/**
 * The fake client in [UsageAnalyticsTest] cannot receive the forbidden calls, so these checks read the
 * real source: only [FirebaseUsageAnalyticsClient] may use the Firebase Analytics API, and it must not
 * call the forbidden methods.
 */
class FirebaseUsageAnalyticsSourceTest {

    private val sourceRoot = File("src/main/java")

    @Test
    fun `only the Firebase client uses the Firebase Analytics API`() {
        val users = sourceRoot.walk()
            .filter { it.isFile && it.extension == "kt" }
            .filter { it.readText().contains("com.google.firebase.analytics") }
            .map { it.relativeTo(sourceRoot).path }
            .toList()

        assertEquals(listOf(CLIENT_PATH), users)
    }

    @Test
    fun `the Firebase client never sets a user ID, default event parameters or consent`() {
        val source = File(sourceRoot, CLIENT_PATH).readText()

        val forbidden = listOf("setUserId", "setDefaultEventParameters", "setConsent").filter { source.contains(it) }

        assertEquals(emptyList<String>(), forbidden)
    }

    private companion object {
        const val CLIENT_PATH = "eu/kanade/tachiyomi/analytics/FirebaseUsageAnalyticsClient.kt"
    }
}
