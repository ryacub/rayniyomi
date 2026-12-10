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
}
