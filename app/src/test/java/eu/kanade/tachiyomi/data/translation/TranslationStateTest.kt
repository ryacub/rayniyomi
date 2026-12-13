package eu.kanade.tachiyomi.data.translation

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class TranslationStateTest {

    @Test
    fun `Translating defaults to the progressing phase`() {
        assertEquals(TranslationPhase.Progressing, TranslationState.Translating(3, 10).phase)
    }
}
