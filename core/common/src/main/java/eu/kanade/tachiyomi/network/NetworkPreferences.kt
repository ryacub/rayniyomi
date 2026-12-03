package eu.kanade.tachiyomi.network

import tachiyomi.core.common.preference.Preference
import tachiyomi.core.common.preference.PreferenceStore

class NetworkPreferences(
    private val preferenceStore: PreferenceStore,
    private val verboseLogging: Boolean = false,
) {

    fun verboseLogging(): Preference<Boolean> {
        return preferenceStore.getBoolean("verbose_logging", verboseLogging)
    }

    fun dohProvider(): Preference<Int> {
        return preferenceStore.getInt("doh_provider", -1)
    }

    /**
     * Sent by UserAgentInterceptor on every source request and by the in-app WebView. It claims
     * Chrome on Android because the WebView engine is Chromium: Sec-CH-UA, navigator.userAgentData
     * and WebViewUtil's client-hint rewrite (which needs a `Chrome/N` token) all back that claim.
     * `Android 10; K` and the `.0.0.0` suffix are Chrome's own reduced-UA placeholders; only N
     * moves (scripts/check_user_agent_freshness.py gates releases on it). A change touches every
     * manga and anime source: treat it as risk tier T3.
     */
    fun defaultUserAgent(): Preference<String> {
        return preferenceStore.getString(
            "default_user_agent",
            "Mozilla/5.0 (Linux; Android 10; K) AppleWebKit/537.36 (KHTML, like Gecko) " +
                "Chrome/149.0.0.0 Mobile Safari/537.36",
        )
    }
}
