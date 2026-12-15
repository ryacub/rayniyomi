package eu.kanade.tachiyomi.analytics

import eu.kanade.presentation.util.WindowWidthClass
import eu.kanade.presentation.util.windowWidthClassFor
import eu.kanade.tachiyomi.util.system.isReleaseBuildType
import kotlinx.coroutines.CancellationException
import logcat.LogPriority
import tachiyomi.core.common.preference.Preference
import tachiyomi.core.common.util.system.logcat

// No user ID, default event parameter or consent call, so no code can send them.
interface UsageAnalyticsClient {
    fun setCollectionEnabled(enabled: Boolean)
    fun resetData()
    fun logEvent(name: String, params: Map<String, String>)
    fun setUserProperty(name: String, value: String)
}

// Every value must be listed, so free text (titles, search terms, URLs) cannot pass.
class UsageAnalyticsAllowlist(
    val events: Map<String, Map<String, Set<String>>>,
    val userProperties: Map<String, Set<String>>,
) {
    fun allowsEvent(name: String, params: Map<String, String>): Boolean {
        val allowedParams = events[name] ?: return false
        return params.all { (param, value) -> allowedParams[param]?.contains(value) == true }
    }

    fun allowsUserProperty(name: String, value: String): Boolean = userProperties[name]?.contains(value) == true

    companion object {
        val DEFAULT = UsageAnalyticsAllowlist(
            events = emptyMap(),
            userProperties = mapOf(DEVICE_CLASS to setOf(PHONE, SMALL_TABLET, LARGE_TABLET)),
        )
    }
}

// Release builds only, so debug and preview builds never create the client.
class UsageAnalytics(
    private val clientFactory: () -> UsageAnalyticsClient,
    private val preference: Preference<Boolean>,
    private val isRelease: Boolean = isReleaseBuildType,
    private val allowlist: UsageAnalyticsAllowlist = UsageAnalyticsAllowlist.DEFAULT,
) {

    @Volatile
    private var client: UsageAnalyticsClient? = null

    suspend fun start(smallestScreenWidthDp: () -> Int) {
        if (!isRelease) return
        val client = clientFactory()
        this.client = client
        var wasEnabled = false
        preference.changes().collect { enabled ->
            val turnedOff = wasEnabled && !enabled
            wasEnabled = enabled
            try {
                client.setCollectionEnabled(enabled)
                if (enabled) {
                    setUserProperty(client, DEVICE_CLASS, deviceClassFor(smallestScreenWidthDp()))
                }
                if (turnedOff) client.resetData()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                logcat(LogPriority.ERROR, e) { "Failed to apply the usage analytics switch" }
            }
        }
    }

    internal fun logEvent(name: String, params: Map<String, String> = emptyMap()) {
        val client = client ?: return
        if (!preference.get() || !allowlist.allowsEvent(name, params)) return
        client.logEvent(name, params)
    }

    private fun setUserProperty(client: UsageAnalyticsClient, name: String, value: String) {
        if (!allowlist.allowsUserProperty(name, value)) return
        client.setUserProperty(name, value)
    }
}

fun deviceClassFor(smallestWidthDp: Int): String = when (windowWidthClassFor(smallestWidthDp)) {
    WindowWidthClass.Compact -> PHONE
    WindowWidthClass.Medium -> SMALL_TABLET
    WindowWidthClass.Expanded -> LARGE_TABLET
}

private const val DEVICE_CLASS = "device_class"
private const val PHONE = "phone"
private const val SMALL_TABLET = "small_tablet"
private const val LARGE_TABLET = "large_tablet"
