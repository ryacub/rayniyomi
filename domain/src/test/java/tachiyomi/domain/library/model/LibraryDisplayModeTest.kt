package tachiyomi.domain.library.model

import io.kotest.matchers.shouldBe
import io.mockk.every
import io.mockk.mockk
import org.junit.jupiter.api.Test
import tachiyomi.core.common.preference.Preference

class LibraryDisplayModeTest {

    @Test
    fun `CardGrid key round trips`() {
        LibraryDisplayMode.CardGrid.preferenceKey shouldBe "CARD_GRID"
        LibraryDisplayMode.fromPreferenceKey("CARD_GRID") shouldBe LibraryDisplayMode.CardGrid
        LibraryDisplayMode.deserialize(LibraryDisplayMode.CardGrid.serialize()) shouldBe LibraryDisplayMode.CardGrid
    }

    @Test
    fun `legacy display mode maps CardGrid to ComfortableGrid`() {
        legacyDisplayMode(LibraryDisplayMode.CardGrid) shouldBe LibraryDisplayMode.ComfortableGrid
    }

    @Test
    fun `legacy display mode keeps the other modes`() {
        listOf(
            LibraryDisplayMode.CompactGrid,
            LibraryDisplayMode.ComfortableGrid,
            LibraryDisplayMode.CoverOnlyGrid,
            LibraryDisplayMode.List,
        ).forEach { legacyDisplayMode(it) shouldBe it }
    }

    @Test
    fun `new interface display mode is CardGrid when the preference is not set`() {
        val preference = mockk<Preference<LibraryDisplayMode>>()
        every { preference.isSet() } returns false
        every { preference.get() } returns LibraryDisplayMode.default

        newUiDisplayMode(preference) shouldBe LibraryDisplayMode.CardGrid
    }

    @Test
    fun `new interface display mode is the saved value when the preference is set`() {
        val preference = mockk<Preference<LibraryDisplayMode>>()
        every { preference.isSet() } returns true
        every { preference.get() } returns LibraryDisplayMode.List

        newUiDisplayMode(preference) shouldBe LibraryDisplayMode.List
    }

    @Test
    fun `shown mode with the switch on is CardGrid when the preference is not set`() {
        shownDisplayMode(unset(), newUi = true) shouldBe LibraryDisplayMode.CardGrid
    }

    @Test
    fun `shown mode with the switch on keeps a set value`() {
        shownDisplayMode(set(LibraryDisplayMode.List), newUi = true) shouldBe LibraryDisplayMode.List
        shownDisplayMode(set(LibraryDisplayMode.CardGrid), newUi = true) shouldBe LibraryDisplayMode.CardGrid
    }

    @Test
    fun `shown mode with the switch off maps CardGrid to ComfortableGrid`() {
        shownDisplayMode(set(LibraryDisplayMode.CardGrid), newUi = false) shouldBe LibraryDisplayMode.ComfortableGrid
    }

    @Test
    fun `shown mode with the switch off keeps the other modes`() {
        shownDisplayMode(set(LibraryDisplayMode.List), newUi = false) shouldBe LibraryDisplayMode.List
        shownDisplayMode(unset(), newUi = false) shouldBe LibraryDisplayMode.default
    }

    private fun unset() = mockk<Preference<LibraryDisplayMode>>().also {
        every { it.isSet() } returns false
        every { it.get() } returns LibraryDisplayMode.default
    }

    private fun set(mode: LibraryDisplayMode) = mockk<Preference<LibraryDisplayMode>>().also {
        every { it.isSet() } returns true
        every { it.get() } returns mode
    }
}
