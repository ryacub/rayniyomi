package eu.kanade.tachiyomi.data.download.model

import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class DownloadPriorityTest {

    @Test
    fun `priority enum has correct ordering`() {
        assertTrue(DownloadPriority.HIGH.value > DownloadPriority.NORMAL.value)
        assertTrue(DownloadPriority.NORMAL.value > DownloadPriority.LOW.value)
    }
}
