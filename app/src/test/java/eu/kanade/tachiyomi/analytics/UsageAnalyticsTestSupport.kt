package eu.kanade.tachiyomi.analytics

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import tachiyomi.core.common.preference.InMemoryPreferenceStore.InMemoryPreference

class RecordingUsageAnalyticsClient : UsageAnalyticsClient {
    val calls = mutableListOf<String>()
    var failNextUserProperty = false

    val events: List<String>
        get() = calls.filter { it.startsWith("logEvent(") }

    override fun setCollectionEnabled(enabled: Boolean) {
        calls += "setCollectionEnabled($enabled)"
    }

    override fun resetData() {
        calls += "resetData()"
    }

    override fun logEvent(name: String, params: Map<String, String>) {
        calls += "logEvent($name, $params)"
    }

    override fun setUserProperty(name: String, value: String) {
        if (failNextUserProperty) {
            failNextUserProperty = false
            error("Test client failure")
        }
        calls += "setUserProperty($name, $value)"
    }
}

@OptIn(ExperimentalCoroutinesApi::class)
fun TestScope.startedUsageAnalytics(client: RecordingUsageAnalyticsClient): UsageAnalytics {
    val analytics = UsageAnalytics(
        clientFactory = { client },
        preference = InMemoryPreference("__PRIVATE_usage_analytics", true, true),
        isRelease = true,
    )
    backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
        analytics.start { 400 }
    }
    return analytics
}

fun disabledUsageAnalytics(): UsageAnalytics = UsageAnalytics(
    clientFactory = { RecordingUsageAnalyticsClient() },
    preference = InMemoryPreference("__PRIVATE_usage_analytics", false, true),
    isRelease = false,
)
