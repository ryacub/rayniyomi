package eu.kanade.tachiyomi.ui.browse.manga.migration

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import tachiyomi.i18n.MR

class MangaMigrationFlagsTest {

    private val chapters = flag(0b00001)
    private val categories = flag(0b00010)
    private val customCover = flag(0b01000)
    private val deleteDownloaded = flag(0b10000)

    @Test
    fun `a bit that no row shows keeps its saved value`() {
        val saved = MangaMigrationFlags.savedFlagsBitMap(
            savedBitMap = 0b00100,
            selectedBitMap = 0b00011,
            shownFlags = listOf(chapters, categories),
        )

        assertEquals(0b00111, saved)
    }

    @Test
    fun `a hidden custom cover bit keeps its saved value`() {
        val saved = MangaMigrationFlags.savedFlagsBitMap(
            savedBitMap = 0b11011,
            selectedBitMap = 0b00001,
            shownFlags = listOf(chapters, categories),
        )

        assertEquals(0b11001, saved)
    }

    @Test
    fun `a hidden delete downloaded bit keeps its saved value`() {
        val saved = MangaMigrationFlags.savedFlagsBitMap(
            savedBitMap = 0b10011,
            selectedBitMap = 0b00010,
            shownFlags = listOf(chapters, categories, customCover),
        )

        assertEquals(0b10010, saved)
    }

    @Test
    fun `shown bits take the selection`() {
        val saved = MangaMigrationFlags.savedFlagsBitMap(
            savedBitMap = 0b11011,
            selectedBitMap = 0b01000,
            shownFlags = listOf(chapters, categories, customCover, deleteDownloaded),
        )

        assertEquals(0b01000, saved)
    }

    private fun flag(bit: Int) = MangaMigrationFlag(bit, isDefaultSelected = false, titleId = MR.strings.chapters)
}
