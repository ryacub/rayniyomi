package eu.kanade.tachiyomi.ui.library

import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test
import tachiyomi.core.common.preference.TriState

class CustomIntervalFilterTest {

    @Test
    fun `disabled state keeps both custom and automatic intervals`() {
        matchesCustomIntervalFilter(TriState.DISABLED, fetchInterval = -7) shouldBe true
        matchesCustomIntervalFilter(TriState.DISABLED, fetchInterval = 7) shouldBe true
    }

    @Test
    fun `enabled is keeps only custom intervals`() {
        matchesCustomIntervalFilter(TriState.ENABLED_IS, fetchInterval = -7) shouldBe true
        matchesCustomIntervalFilter(TriState.ENABLED_IS, fetchInterval = 7) shouldBe false
    }

    @Test
    fun `enabled not excludes custom intervals`() {
        matchesCustomIntervalFilter(TriState.ENABLED_NOT, fetchInterval = -7) shouldBe false
        matchesCustomIntervalFilter(TriState.ENABLED_NOT, fetchInterval = 7) shouldBe true
    }
}
