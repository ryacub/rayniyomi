package eu.kanade.tachiyomi.util.system

import android.content.Context
import android.os.Bundle
import com.google.firebase.analytics.FirebaseAnalytics

/** The Firebase Analytics side of [UsageAnalytics]. Only this file uses the Firebase Analytics API. */
internal class FirebaseUsageAnalyticsClient(context: Context) : UsageAnalyticsClient {

    private val analytics = FirebaseAnalytics.getInstance(context)

    override fun setCollectionEnabled(enabled: Boolean) {
        analytics.setAnalyticsCollectionEnabled(enabled)
    }

    override fun resetData() {
        analytics.resetAnalyticsData()
    }

    override fun logEvent(name: String, params: Map<String, String>) {
        val bundle = Bundle()
        params.forEach { (key, value) -> bundle.putString(key, value) }
        analytics.logEvent(name, bundle)
    }

    override fun setUserProperty(name: String, value: String) {
        analytics.setUserProperty(name, value)
    }
}
