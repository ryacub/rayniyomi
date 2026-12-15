package eu.kanade.tachiyomi.core.security

import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test
import tachiyomi.core.common.preference.InMemoryPreferenceStore
import tachiyomi.core.common.preference.Preference

class SecurityPreferencesTest {

    private val preferences = SecurityPreferences(InMemoryPreferenceStore())

    @Test
    fun `usageAnalytics is on when nothing is stored`() {
        preferences.usageAnalytics().get() shouldBe true
    }

    @Test
    fun `usageAnalytics uses a private key so backups skip it`() {
        Preference.isPrivate(preferences.usageAnalytics().key()) shouldBe true
    }
}
