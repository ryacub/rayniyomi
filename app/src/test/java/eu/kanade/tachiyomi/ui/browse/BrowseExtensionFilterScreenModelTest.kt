package eu.kanade.tachiyomi.ui.browse

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class BrowseExtensionFilterScreenModelTest {

    @Test
    fun `languages from both media are distinct with enabled ones first`() {
        val merged = mergedExtensionLanguages(
            anime = listOf("ja", "en"),
            manga = listOf("en", "fr"),
            enabled = setOf("fr"),
        )

        assertEquals(listOf("fr", "en", "ja"), merged)
    }

    @Test
    fun `the multi language entry stays at the top of its group`() {
        val merged = mergedExtensionLanguages(
            anime = listOf("en"),
            manga = listOf("all", "ja"),
            enabled = emptySet(),
        )

        assertEquals(listOf("all", "en", "ja"), merged)
    }
}
