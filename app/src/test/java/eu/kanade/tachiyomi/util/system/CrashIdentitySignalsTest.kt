package eu.kanade.tachiyomi.util.system

import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.CsvSource

class CrashIdentitySignalsTest {

    private fun signals(
        storedIds: List<String> = emptyList(),
        currentAndroidId: String? = "a",
        isUserAMonkey: Boolean = false,
        testLabSetting: String? = null,
    ) = crashIdentitySignals(storedIds, currentAndroidId, isUserAMonkey, testLabSetting)

    @Test
    fun `first start stores the current id and reports no change`() {
        val result = signals(storedIds = emptyList(), currentAndroidId = "a")

        result.identityChanged shouldBe false
        result.androidIdCount shouldBe 1
        result.updatedIds shouldBe listOf("a")
    }

    @Test
    fun `same id as the last stored id reports no change`() {
        val result = signals(storedIds = listOf("a"), currentAndroidId = "a")

        result.identityChanged shouldBe false
        result.androidIdCount shouldBe 1
        result.updatedIds shouldBe listOf("a")
    }

    @Test
    fun `a different id is appended and reports a change`() {
        val result = signals(storedIds = listOf("a"), currentAndroidId = "b")

        result.identityChanged shouldBe true
        result.androidIdCount shouldBe 2
        result.updatedIds shouldBe listOf("a", "b")
    }

    @Test
    fun `null id leaves the stored list unchanged and reports no change`() {
        val result = signals(storedIds = listOf("a", "b"), currentAndroidId = null)

        result.identityChanged shouldBe false
        result.androidIdCount shouldBe 2
        result.updatedIds shouldBe listOf("a", "b")
    }

    @Test
    fun `null id with an empty list stores nothing and counts nothing`() {
        val result = signals(storedIds = emptyList(), currentAndroidId = null)

        result.identityChanged shouldBe false
        result.androidIdCount shouldBe 0
        result.updatedIds shouldBe emptyList()
    }

    @Test
    fun `a full list drops the oldest id when a new id arrives`() {
        val stored = (1..10).map { "id$it" }

        val result = signals(storedIds = stored, currentAndroidId = "new")

        result.identityChanged shouldBe true
        result.androidIdCount shouldBe 10
        result.updatedIds shouldBe (2..10).map { "id$it" } + "new"
    }

    @Test
    fun `an id that returns after a different id counts as a change and is not duplicated in the count`() {
        val result = signals(storedIds = listOf("a", "b"), currentAndroidId = "a")

        result.identityChanged shouldBe true
        result.androidIdCount shouldBe 2
        result.updatedIds shouldBe listOf("a", "b", "a")
    }

    @ParameterizedTest
    @CsvSource("true, true", "false, false")
    fun `user_is_monkey follows isUserAMonkey`(isUserAMonkey: Boolean, expected: Boolean) {
        signals(isUserAMonkey = isUserAMonkey).userIsMonkey shouldBe expected
    }

    @Test
    fun `firebase_test_lab is true only for the string true`() {
        signals(testLabSetting = "true").firebaseTestLab shouldBe true
        signals(testLabSetting = "false").firebaseTestLab shouldBe false
        signals(testLabSetting = "1").firebaseTestLab shouldBe false
        signals(testLabSetting = "TRUE").firebaseTestLab shouldBe false
        signals(testLabSetting = null).firebaseTestLab shouldBe false
    }
}
