package eu.kanade.tachiyomi.ui.browse.anime.migration

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import tachiyomi.i18n.MR

class AnimeMigrationFlagsTest {

    private val episodes = flag(0b00001)
    private val categories = flag(0b00010)
    private val customBackground = flag(0b00100)
    private val customCover = flag(0b01000)
    private val deleteDownloaded = flag(0b10000)

    @Test
    fun `the episodes bit of a Seasons entry keeps its saved value`() {
        val saved = AnimeMigrationFlags.savedFlagsBitMap(
            savedBitMap = 0b00001,
            selectedBitMap = 0b00010,
            shownFlags = listOf(categories),
        )

        assertEquals(0b00011, saved)
    }

    @Test
    fun `a hidden custom cover bit keeps its saved value`() {
        val saved = AnimeMigrationFlags.savedFlagsBitMap(
            savedBitMap = 0b01011,
            selectedBitMap = 0b00001,
            shownFlags = listOf(episodes, categories),
        )

        assertEquals(0b01001, saved)
    }

    @Test
    fun `a hidden delete downloaded bit keeps its saved value`() {
        val saved = AnimeMigrationFlags.savedFlagsBitMap(
            savedBitMap = 0b10011,
            selectedBitMap = 0b00010,
            shownFlags = listOf(episodes, categories, customBackground, customCover),
        )

        assertEquals(0b10010, saved)
    }

    @Test
    fun `shown bits take the selection`() {
        val saved = AnimeMigrationFlags.savedFlagsBitMap(
            savedBitMap = 0b11111,
            selectedBitMap = 0b01010,
            shownFlags = listOf(episodes, categories, customBackground, customCover, deleteDownloaded),
        )

        assertEquals(0b01010, saved)
    }

    private fun flag(bit: Int) = AnimeMigrationFlag(bit, isDefaultSelected = false, titleId = MR.strings.categories)
}
