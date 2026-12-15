package eu.kanade.tachiyomi.analytics

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import tachiyomi.core.common.preference.InMemoryPreferenceStore.InMemoryPreference

@OptIn(ExperimentalCoroutinesApi::class)
class UsageAnalyticsTest {

    private val client = RecordingUsageAnalyticsClient()
    private var clientsCreated = 0

    private val testAllowlist = UsageAnalyticsAllowlist(
        events = mapOf(TEST_EVENT to mapOf(TEST_PARAM to setOf(TEST_VALUE))),
        userProperties = UsageAnalyticsAllowlist.DEFAULT.userProperties,
    )

    private fun analytics(
        enabled: InMemoryPreference<Boolean>,
        isRelease: Boolean = true,
        allowlist: UsageAnalyticsAllowlist = testAllowlist,
    ) = UsageAnalytics(
        clientFactory = {
            clientsCreated++
            client
        },
        preference = enabled,
        isRelease = isRelease,
        allowlist = allowlist,
    )

    private fun TestScope.start(analytics: UsageAnalytics, smallestWidthDp: Int = 400) {
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            analytics.start { smallestWidthDp }
        }
    }

    @AfterEach
    fun noForbiddenCalls() {
        val forbidden = client.calls.filter { call ->
            FORBIDDEN_CALLS.any { call.startsWith(it) }
        }
        assertEquals(emptyList<String>(), forbidden)
    }

    @Test
    fun `release with the switch off turns collection off and sends no event`() = runTest {
        val analytics = analytics(enabled = preference(false))
        start(analytics)

        analytics.logEvent(TEST_EVENT, mapOf(TEST_PARAM to TEST_VALUE))

        assertEquals(listOf("setCollectionEnabled(false)"), client.calls)
    }

    @Test
    fun `release with the switch on turns collection on and sends an allowlisted event`() = runTest {
        val analytics = analytics(enabled = preference(true))
        start(analytics)

        analytics.logEvent(TEST_EVENT, mapOf(TEST_PARAM to TEST_VALUE))

        assertEquals("setCollectionEnabled(true)", client.calls.first())
        assertTrue("logEvent($TEST_EVENT, {$TEST_PARAM=$TEST_VALUE})" in client.calls, client.calls.toString())
    }

    @Test
    fun `release with the switch on sets the device class from the smallest width`() = runTest {
        val analytics = analytics(enabled = preference(true), allowlist = UsageAnalyticsAllowlist.DEFAULT)
        start(analytics, smallestWidthDp = 700)

        assertEquals(
            listOf("setCollectionEnabled(true)", "setUserProperty(device_class, small_tablet)"),
            client.calls,
        )
    }

    @Test
    fun `non-release build never creates the client and sends nothing`() = runTest {
        val analytics = analytics(enabled = preference(true), isRelease = false)
        start(analytics)

        analytics.logEvent(TEST_EVENT, mapOf(TEST_PARAM to TEST_VALUE))

        assertEquals(0, clientsCreated)
        assertEquals(emptyList<String>(), client.calls)
    }

    @Test
    fun `turning the switch off turns collection off and resets the data`() = runTest {
        val enabled = preference(true)
        val analytics = analytics(enabled = enabled)
        start(analytics)
        client.calls.clear()

        enabled.set(false)

        assertEquals(listOf("setCollectionEnabled(false)", "resetData()"), client.calls)
    }

    @Test
    fun `turning the switch on again sets the device class again`() = runTest {
        val enabled = preference(true)
        val analytics = analytics(enabled = enabled)
        start(analytics, smallestWidthDp = 900)
        enabled.set(false)
        client.calls.clear()

        enabled.set(true)

        assertEquals(
            listOf("setCollectionEnabled(true)", "setUserProperty(device_class, large_tablet)"),
            client.calls,
        )
    }

    @Test
    fun `a client error at start does not stop later switch changes`() = runTest {
        val enabled = preference(true)
        client.failNextUserProperty = true
        val analytics = analytics(enabled = enabled)
        start(analytics)
        client.calls.clear()

        enabled.set(false)

        assertEquals(listOf("setCollectionEnabled(false)", "resetData()"), client.calls)
    }

    @Test
    fun `starting with the switch off does not reset the data`() = runTest {
        val analytics = analytics(enabled = preference(false))
        start(analytics)

        assertTrue("resetData()" !in client.calls, client.calls.toString())
    }

    @Test
    fun `events, parameters and values that are not on the allowlist are dropped`() = runTest {
        val analytics = analytics(enabled = preference(true))
        start(analytics)
        client.calls.clear()

        analytics.logEvent("unknown_event")
        analytics.logEvent("unknown_event", mapOf(TEST_PARAM to TEST_VALUE))
        analytics.logEvent(TEST_EVENT, mapOf("search_query" to TEST_VALUE))
        analytics.logEvent(TEST_EVENT, mapOf(TEST_PARAM to "Some anime title"))

        assertEquals(emptyList<String>(), client.calls)
    }

    @Test
    fun `a user property that is not on the allowlist is dropped`() = runTest {
        val noProperties = UsageAnalyticsAllowlist(events = emptyMap(), userProperties = emptyMap())
        val analytics = analytics(enabled = preference(true), allowlist = noProperties)
        start(analytics, smallestWidthDp = 700)

        assertEquals(listOf("setCollectionEnabled(true)"), client.calls)
    }

    @Test
    fun `a user property value that is not on the allowlist is dropped`() = runTest {
        val phoneOnly = UsageAnalyticsAllowlist(
            events = emptyMap(),
            userProperties = mapOf("device_class" to setOf("phone")),
        )
        val analytics = analytics(enabled = preference(true), allowlist = phoneOnly)
        start(analytics, smallestWidthDp = 700)

        assertEquals(listOf("setCollectionEnabled(true)"), client.calls)
    }

    @Test
    fun `after the switch turns off an allowlisted event is dropped`() = runTest {
        val enabled = preference(true)
        val analytics = analytics(enabled = enabled)
        start(analytics)
        enabled.set(false)
        client.calls.clear()

        analytics.logEvent(TEST_EVENT, mapOf(TEST_PARAM to TEST_VALUE))

        assertEquals(emptyList<String>(), client.calls)
    }

    @Test
    fun `deviceClassFor uses the window width class buckets`() {
        assertEquals("phone", deviceClassFor(0))
        assertEquals("phone", deviceClassFor(599))
        assertEquals("small_tablet", deviceClassFor(600))
        assertEquals("small_tablet", deviceClassFor(839))
        assertEquals("large_tablet", deviceClassFor(840))
    }

    @Test
    fun `each feature value reaches the client as feature_open`() = runTest {
        val analytics = analytics(enabled = preference(true), allowlist = UsageAnalyticsAllowlist.DEFAULT)
        start(analytics)
        client.calls.clear()

        FEATURE_VALUES.forEach { analytics.logEvent("feature_open", mapOf("feature" to it)) }

        assertEquals(FEATURE_VALUES.map { "logEvent(feature_open, {feature=$it})" }, client.calls)
    }

    @Test
    fun `a download item count bucket reaches the client with the feature`() = runTest {
        val analytics = analytics(enabled = preference(true), allowlist = UsageAnalyticsAllowlist.DEFAULT)
        start(analytics)
        client.calls.clear()

        listOf("1", "2-10", "11+").forEach {
            analytics.logEvent("feature_open", mapOf("feature" to "anime_download", "item_count" to it))
        }

        assertEquals(
            listOf("1", "2-10", "11+").map { "logEvent(feature_open, {feature=anime_download, item_count=$it})" },
            client.calls,
        )
    }

    @Test
    fun `with the switch off no feature_open event reaches the client`() = runTest {
        val enabled = preference(false)
        val analytics = analytics(enabled = enabled, allowlist = UsageAnalyticsAllowlist.DEFAULT)
        start(analytics)

        FEATURE_VALUES.forEach { analytics.logEvent("feature_open", mapOf("feature" to it)) }

        assertEquals(listOf("setCollectionEnabled(false)"), client.calls)
    }

    @Test
    fun `each tab value reaches the client as home_tab_view`() = runTest {
        val analytics = analytics(enabled = preference(true), allowlist = UsageAnalyticsAllowlist.DEFAULT)
        start(analytics)
        client.calls.clear()

        TAB_VALUES.forEach { analytics.logEvent("home_tab_view", mapOf("tab" to it)) }

        assertEquals(TAB_VALUES.map { "logEvent(home_tab_view, {tab=$it})" }, client.calls)
    }

    @Test
    fun `a tab value and a feature value outside the enums do not reach the client`() = runTest {
        val analytics = analytics(enabled = preference(true), allowlist = UsageAnalyticsAllowlist.DEFAULT)
        start(analytics)
        client.calls.clear()

        analytics.logEvent("home_tab_view", mapOf("tab" to "downloads"))
        analytics.logEvent("feature_open", mapOf("feature" to "settings"))
        analytics.logEvent("feature_open", mapOf("feature" to "anime_download", "item_count" to "12"))

        assertEquals(emptyList<String>(), client.calls)
    }

    @Test
    fun `item count bucket splits at one, ten and eleven`() {
        assertEquals("1", itemCountBucket(1))
        assertEquals("2-10", itemCountBucket(2))
        assertEquals("2-10", itemCountBucket(10))
        assertEquals("11+", itemCountBucket(11))
    }

    @Test
    fun `logDownloadsQueued sends the feature then the bucket`() = runTest {
        val analytics = analytics(enabled = preference(true), allowlist = UsageAnalyticsAllowlist.DEFAULT)
        start(analytics)
        client.calls.clear()

        analytics.logDownloadsQueued(UsageFeature.MangaDownload, 11)

        assertEquals(listOf("logEvent(feature_open, {feature=manga_download, item_count=11+})"), client.calls)
    }

    @Test
    fun `logDownloadsQueued with no items sends nothing`() = runTest {
        val analytics = analytics(enabled = preference(true), allowlist = UsageAnalyticsAllowlist.DEFAULT)
        start(analytics)
        client.calls.clear()

        analytics.logDownloadsQueued(UsageFeature.AnimeDownload, 0)

        assertEquals(emptyList<String>(), client.calls)
    }

    @Test
    fun `logFeatureOpen and logHomeTab send their events`() = runTest {
        val analytics = analytics(enabled = preference(true), allowlist = UsageAnalyticsAllowlist.DEFAULT)
        start(analytics)
        client.calls.clear()

        analytics.logFeatureOpen(UsageFeature.VideoPlayer)
        analytics.logHomeTab("browse")

        assertEquals(
            listOf("logEvent(feature_open, {feature=video_player})", "logEvent(home_tab_view, {tab=browse})"),
            client.calls,
        )
    }

    private fun preference(value: Boolean) = InMemoryPreference(KEY, value, true)

    private companion object {
        const val KEY = "__PRIVATE_usage_analytics"
        const val TEST_EVENT = "test_event"
        const val TEST_PARAM = "test_param"
        const val TEST_VALUE = "test_value"
        val FEATURE_VALUES = listOf("video_player", "manga_reader", "light_novel", "anime_download", "manga_download")
        val TAB_VALUES = listOf("anime_library", "manga_library", "library", "updates", "history", "browse", "more")
        val FORBIDDEN_CALLS = listOf("setUserId", "setDefaultEventParameters", "setConsent")
    }
}
