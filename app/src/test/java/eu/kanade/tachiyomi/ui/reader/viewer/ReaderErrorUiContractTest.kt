package eu.kanade.tachiyomi.ui.reader.viewer

import eu.kanade.presentation.util.SourceErrorAction
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class ReaderErrorUiContractTest {

    @Test
    fun `canOpenReaderPageInWebView returns true for http and https urls`() {
        assertTrue(canOpenReaderPageInWebView("http://example.com/page.jpg"))
        assertTrue(canOpenReaderPageInWebView("https://example.com/page.jpg"))
    }

    @Test
    fun `canOpenReaderPageInWebView returns false for null and non-http urls`() {
        assertFalse(canOpenReaderPageInWebView(null))
        assertFalse(canOpenReaderPageInWebView("content://example/image"))
        assertFalse(canOpenReaderPageInWebView("file:///tmp/image.jpg"))
    }

    @Test
    fun `reader error always shows retry and help`() {
        val actions = readerErrorActions(ReaderErrorUiState(showOpenInWebView = false, showMigrate = false))

        assertEquals(listOf(SourceErrorAction.Retry, SourceErrorAction.Help), actions)
    }

    @Test
    fun `reader error shows web view and migrate when they have a target`() {
        val actions = readerErrorActions(ReaderErrorUiState(showOpenInWebView = true, showMigrate = true))

        assertEquals(
            listOf(
                SourceErrorAction.Retry,
                SourceErrorAction.OpenInWebView,
                SourceErrorAction.Help,
                SourceErrorAction.Migrate,
            ),
            actions,
        )
    }
}
