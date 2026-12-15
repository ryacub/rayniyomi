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

enum class UsageFeature(val analyticsName: String) {
    VideoPlayer("video_player"),
    MangaReader("manga_reader"),
    LightNovel("light_novel"),
    AnimeDownload("anime_download"),
    MangaDownload("manga_download"),
}

object HomeTabName {
    const val ANIME_LIBRARY = "anime_library"
    const val MANGA_LIBRARY = "manga_library"
    const val LIBRARY = "library"
    const val UPDATES = "updates"
    const val HISTORY = "history"
    const val BROWSE = "browse"
    const val MORE = "more"
}

object ItemCountBucket {
    const val ONE = "1"
    const val TWO_TO_TEN = "2-10"
    const val ELEVEN_PLUS = "11+"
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
            events = mapOf(
                FEATURE_OPEN to mapOf(
                    FEATURE to UsageFeature.entries.map { it.analyticsName }.toSet(),
                    ITEM_COUNT to setOf(ItemCountBucket.ONE, ItemCountBucket.TWO_TO_TEN, ItemCountBucket.ELEVEN_PLUS),
                ),
                HOME_TAB_VIEW to mapOf(
                    TAB to setOf(
                        HomeTabName.ANIME_LIBRARY,
                        HomeTabName.MANGA_LIBRARY,
                        HomeTabName.LIBRARY,
                        HomeTabName.UPDATES,
                        HomeTabName.HISTORY,
                        HomeTabName.BROWSE,
                        HomeTabName.MORE,
                    ),
                ),
            ),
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

    fun logFeatureOpen(feature: UsageFeature) {
        logEvent(FEATURE_OPEN, mapOf(FEATURE to feature.analyticsName))
    }

    fun logDownloadsQueued(feature: UsageFeature, itemCount: Int) {
        if (itemCount == 0) return
        logEvent(FEATURE_OPEN, mapOf(FEATURE to feature.analyticsName, ITEM_COUNT to itemCountBucket(itemCount)))
    }

    fun logHomeTab(tab: String) {
        logEvent(HOME_TAB_VIEW, mapOf(TAB to tab))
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

fun itemCountBucket(count: Int): String = when {
    count <= 1 -> ItemCountBucket.ONE
    count <= 10 -> ItemCountBucket.TWO_TO_TEN
    else -> ItemCountBucket.ELEVEN_PLUS
}

private const val FEATURE_OPEN = "feature_open"
private const val FEATURE = "feature"
private const val ITEM_COUNT = "item_count"
private const val HOME_TAB_VIEW = "home_tab_view"
private const val TAB = "tab"
private const val DEVICE_CLASS = "device_class"
private const val PHONE = "phone"
private const val SMALL_TABLET = "small_tablet"
private const val LARGE_TABLET = "large_tablet"
