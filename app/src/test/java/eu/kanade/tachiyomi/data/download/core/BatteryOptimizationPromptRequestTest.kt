package eu.kanade.tachiyomi.data.download.core

import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class BatteryOptimizationPromptRequestTest {

    @Test
    fun `can instantiate BatteryOptimizationPromptRequest`() {
        val request = BatteryOptimizationPromptRequest()
        assertEquals(BatteryOptimizationPromptRequest(), request)
    }

    @Test
    fun `hashCode is consistent for equal instances`() {
        val request1 = BatteryOptimizationPromptRequest()
        val request2 = BatteryOptimizationPromptRequest()
        request1.hashCode() shouldBe request2.hashCode()
    }

    @Test
    fun `toString is consistent`() {
        val request1 = BatteryOptimizationPromptRequest()
        val request2 = BatteryOptimizationPromptRequest()

        request1.toString() shouldBe request2.toString()
    }
}
