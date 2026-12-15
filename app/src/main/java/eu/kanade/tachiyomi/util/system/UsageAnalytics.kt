package eu.kanade.tachiyomi.util.system

import eu.kanade.presentation.util.WindowWidthClass
import eu.kanade.presentation.util.windowWidthClassFor
import kotlinx.coroutines.CancellationException
import logcat.LogPriority
import tachiyomi.core.common.preference.Preference
import tachiyomi.core.common.util.system.logcat

/**
 * The calls that [UsageAnalytics] can make to the analytics service.
 *
 * It has no user ID, default event parameter or consent call, so no code can send them.
 */
interface UsageAnalyticsClient {
    fun setCollectionEnabled(enabled: Boolean)
    fun resetData()
    fun logEvent(name: String, params: Map<String, String>)
    fun setUserProperty(name: String, value: String)
}

/**
 * The only names and values that [UsageAnalytics] sends.
 *
 * [events] maps an event name to its parameter names, and each parameter name to its permitted values.
 * [userProperties] maps a user property name to its permitted values.
 * Each value must be on the list, so free text (titles, search terms, URLs) cannot pass.
 */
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

/**
 * Sends privacy-limited usage analytics in release builds only.
 *
 * [preference] is the user switch. Turning it off stops collection and resets the analytics data.
 * Other builds never create the client.
 */
class UsageAnalytics(
    private val clientFactory: () -> UsageAnalyticsClient,
    private val preference: Preference<Boolean>,
    private val isRelease: Boolean = isReleaseBuildType,
    private val allowlist: UsageAnalyticsAllowlist = UsageAnalyticsAllowlist.DEFAULT,
) {

    @Volatile
    private var client: UsageAnalyticsClient? = null

    /**
     * Applies the switch to the analytics service, and applies each change until the caller is cancelled.
     */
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

    /**
     * Sends the event only when the switch is on and the name, each parameter and each value are on the allowlist.
     * Otherwise it drops the full event.
     */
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

/** The device class user property for a smallest screen width, in the [WindowWidthClass] buckets. */
fun deviceClassFor(smallestWidthDp: Int): String = when (windowWidthClassFor(smallestWidthDp)) {
    WindowWidthClass.Compact -> PHONE
    WindowWidthClass.Medium -> SMALL_TABLET
    WindowWidthClass.Expanded -> LARGE_TABLET
}

private const val DEVICE_CLASS = "device_class"
private const val PHONE = "phone"
private const val SMALL_TABLET = "small_tablet"
private const val LARGE_TABLET = "large_tablet"
