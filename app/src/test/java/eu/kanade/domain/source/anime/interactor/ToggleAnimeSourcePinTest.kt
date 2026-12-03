package eu.kanade.domain.source.anime.interactor

import eu.kanade.domain.source.service.SourcePreferences
import io.mockk.every
import io.mockk.mockk
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import tachiyomi.core.common.preference.Preference
import tachiyomi.domain.source.anime.model.AnimeSource

class ToggleAnimeSourcePinTest {

    private var pinned = setOf("1", "9")

    private val pinPreference = mockk<Preference<Set<String>>> {
        every { get() } answers { pinned }
        every { set(any()) } answers { pinned = firstArg() }
    }
    private val preferences = mockk<SourcePreferences> {
        every { pinnedAnimeSources() } returns pinPreference
    }
    private val toggle = ToggleAnimeSourcePin(preferences)
    private val source = AnimeSource(5, "en", "Source", true, false)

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
