package eu.kanade.domain.source.manga.interactor

import eu.kanade.domain.source.service.SourcePreferences
import io.mockk.every
import io.mockk.mockk
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import tachiyomi.core.common.preference.Preference
import tachiyomi.domain.source.manga.model.Source

class ToggleMangaSourcePinTest {

    private var pinned = setOf("1", "9")

    private val pinPreference = mockk<Preference<Set<String>>> {
        every { get() } answers { pinned }
        every { set(any()) } answers { pinned = firstArg() }
    }
    private val preferences = mockk<SourcePreferences> {
        every { pinnedMangaSources() } returns pinPreference
    }
    private val toggle = ToggleMangaSourcePin(preferences)
    private val source = Source(5, "en", "Source", true, false)

    @Test
    fun `pinned true adds an unpinned source`() {
        toggle.await(source, pinned = true)

        assertEquals(setOf("1", "9", "5"), pinned)
    }

    @Test
    fun `pinned true keeps an already pinned source`() {
        pinned = setOf("1", "5", "9")

        toggle.await(source, pinned = true)

        assertEquals(setOf("1", "5", "9"), pinned)
    }

    @Test
    fun `pinned false removes a pinned source`() {
        pinned = setOf("1", "5", "9")

        toggle.await(source, pinned = false)

        assertEquals(setOf("1", "9"), pinned)
    }

    @Test
    fun `pinned false leaves an unpinned source unpinned`() {
        toggle.await(source, pinned = false)

        assertEquals(setOf("1", "9"), pinned)
    }

    @Test
    fun `no pinned argument toggles the source`() {
        toggle.await(source)
        assertEquals(setOf("1", "9", "5"), pinned)

        toggle.await(source)
        assertEquals(setOf("1", "9"), pinned)
    }
}
