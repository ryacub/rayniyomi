package xyz.rayniyomi.plugin.lightnovel

import android.content.res.Configuration
import android.os.Bundle
import android.util.Log
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.ScrollState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import xyz.rayniyomi.plugin.lightnovel.data.NovelBook
import xyz.rayniyomi.plugin.lightnovel.data.NovelStorage
import xyz.rayniyomi.plugin.lightnovel.epub.EpubContent
import xyz.rayniyomi.plugin.lightnovel.epub.EpubTextExtractor
import xyz.rayniyomi.plugin.lightnovel.theme.CoverAccentTheme
import xyz.rayniyomi.plugin.lightnovel.theme.CoverAccentTokens
import xyz.rayniyomi.plugin.lightnovel.ui.PluginTheme
import xyz.rayniyomi.plugin.lightnovel.ui.ReaderScreen
import xyz.rayniyomi.plugin.lightnovel.ui.savedCharOffset

class ReaderActivity : ComponentActivity() {
    private lateinit var storage: NovelStorage
    private lateinit var book: NovelBook

    private var content by mutableStateOf<EpubContent?>(null)
    private var accent by mutableStateOf<CoverAccentTokens?>(null)
    private var chapterIndex by mutableIntStateOf(0)
    private var restoreOffset by mutableIntStateOf(0)
    private var scrollState by mutableStateOf(ScrollState(0))

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        setContent {
            PluginTheme {
                content?.let { loaded ->
                    ReaderScreen(
                        title = loaded.title,
                        chapterIndex = chapterIndex,
                        chapterCount = loaded.chapters.size,
                        chapterText = loaded.chapters[chapterIndex].text,
                        restoreOffset = restoreOffset,
                        scrollState = scrollState,
                        accent = accent,
                        onPrevious = { showChapter(chapterIndex - 1) },
                        onNext = { showChapter(chapterIndex + 1) },
                        onScrollIdle = ::persistProgress,
                    )
                }
            }
        }

        val bookId = intent.getStringExtra(EXTRA_BOOK_ID)
            ?: run {
                Toast.makeText(this, getString(R.string.reader_open_failed), Toast.LENGTH_SHORT).show()
                finish()
                return
            }

        lifecycleScope.launch {
            val loadedBook = try {
                loadReaderBook(this@ReaderActivity, bookId)
            } catch (cause: CancellationException) {
                throw cause
            } catch (cause: Exception) {
                Toast.makeText(this@ReaderActivity, getString(R.string.reader_parse_failed), Toast.LENGTH_SHORT).show()
                finish()
                return@launch
            } ?: run {
                Toast.makeText(this@ReaderActivity, getString(R.string.reader_open_failed), Toast.LENGTH_SHORT).show()
                finish()
                return@launch
            }
            storage = loadedBook.storage
            book = loadedBook.book

            val seedColor = withContext(Dispatchers.IO) {
                EpubTextExtractor.extractCoverSeedColor(storage.getBookFile(book))
            }
            if (seedColor != null) {
                val isDarkMode = (resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
                    Configuration.UI_MODE_NIGHT_YES
                accent = CoverAccentTheme.tokensFor(seedColor, isDarkMode)
            }

            if (loadedBook.content.chapters.isEmpty()) {
                Toast.makeText(this@ReaderActivity, getString(R.string.reader_no_chapters), Toast.LENGTH_SHORT).show()
                finish()
                return@launch
            }

            chapterIndex = book.lastReadChapter.coerceIn(0, loadedBook.content.chapters.lastIndex)
            restoreOffset = if (chapterIndex == book.lastReadChapter) book.lastReadOffset else 0
            content = loadedBook.content
        }
    }

    override fun onPause() {
        super.onPause()
        persistProgress()
    }

    private fun showChapter(index: Int) {
        val lastChapterIndex = content?.chapters?.lastIndex ?: return
        if (index !in 0..lastChapterIndex) return
        persistProgress()
        chapterIndex = index
        restoreOffset = 0
        scrollState = ScrollState(0)
    }

    private fun persistProgress() {
        if (!::book.isInitialized) return
        val chapterText = content?.chapters?.getOrNull(chapterIndex)?.text.orEmpty()
        if (chapterText.isEmpty()) return

        val charOffset = savedCharOffset(scrollState.value, scrollState.maxValue, chapterText.length) ?: restoreOffset
        val updatedBook = book.copy(lastReadChapter = chapterIndex, lastReadOffset = charOffset)
        book = updatedBook

        lifecycleScope.launch {
            withContext(NonCancellable + Dispatchers.IO) {
                try {
                    storage.updateProgress(
                        bookId = updatedBook.id,
                        chapterIndex = updatedBook.lastReadChapter,
                        charOffset = updatedBook.lastReadOffset,
                    )
                } catch (cause: Exception) {
                    Log.e("ReaderActivity", "Unable to save reading progress", cause)
                }
            }
        }
    }

    companion object {
        const val EXTRA_BOOK_ID = "extra_book_id"
    }
}
