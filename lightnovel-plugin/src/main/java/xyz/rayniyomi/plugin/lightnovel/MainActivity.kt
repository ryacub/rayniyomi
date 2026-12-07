package xyz.rayniyomi.plugin.lightnovel

import android.content.Intent
import android.content.res.Configuration
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import xyz.rayniyomi.plugin.lightnovel.data.NovelBook
import xyz.rayniyomi.plugin.lightnovel.data.NovelStorage
import xyz.rayniyomi.plugin.lightnovel.epub.EpubTextExtractor
import xyz.rayniyomi.plugin.lightnovel.theme.CoverAccentTheme
import xyz.rayniyomi.plugin.lightnovel.theme.CoverAccentTokens
import xyz.rayniyomi.plugin.lightnovel.ui.LibraryScreen
import xyz.rayniyomi.plugin.lightnovel.ui.PluginTheme

class MainActivity : ComponentActivity() {
    private lateinit var viewModel: MainViewModel
    private lateinit var storage: NovelStorage

    private var accent by mutableStateOf<CoverAccentTokens?>(null)
    private val coverColorCache = object : LinkedHashMap<String, Int?>(50, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, Int?>): Boolean {
            return size > 50
        }
    }

    private val importLauncher = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@registerForActivityResult

        runCatching {
            contentResolver.takePersistableUriPermission(
                uri,
                Intent.FLAG_GRANT_READ_URI_PERMISSION,
            )
        }
        if (!viewModel.importEpub(uri)) {
            Toast.makeText(this, getString(R.string.import_already_running), Toast.LENGTH_SHORT).show()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        storage = NovelStorage(this)
        viewModel = ViewModelProvider(this)[MainViewModel::class.java]

        setContent {
            PluginTheme {
                val books by viewModel.books.collectAsState()
                val status by viewModel.importStatus.collectAsState()
                val importRunning = remember(status) { viewModel.isImportRunning() }
                LibraryScreen(
                    books = books,
                    status = status,
                    importRunning = importRunning,
                    accent = accent,
                    onImport = ::launchImport,
                    onRetry = ::retryImport,
                    onBookClick = ::openBook,
                )
            }
        }

        lifecycleScope.launch {
            viewModel.books.collectLatest { applyDynamicTheme(it) }
        }
    }

    override fun onResume() {
        super.onResume()
        viewModel.refreshBooks()
    }

    private fun launchImport() {
        if (viewModel.isImportRunning()) {
            Toast.makeText(this, getString(R.string.import_already_running), Toast.LENGTH_SHORT).show()
            return
        }
        importLauncher.launch(arrayOf("application/epub+zip", "application/octet-stream"))
    }

    private fun retryImport() {
        if (!viewModel.retryLastImport()) {
            Toast.makeText(this, getString(R.string.import_failed), Toast.LENGTH_SHORT).show()
        }
    }

    private fun openBook(book: NovelBook) {
        val intent = Intent(this, ReaderActivity::class.java)
            .putExtra(ReaderActivity.EXTRA_BOOK_ID, book.id)
        startActivity(intent)
    }

    private suspend fun applyDynamicTheme(books: List<NovelBook>) {
        val firstBook = books.firstOrNull() ?: return
        val cacheKey = "${firstBook.id}:${firstBook.updatedAt}"
        val seedColor = if (coverColorCache.containsKey(cacheKey)) {
            coverColorCache[cacheKey]
        } else {
            withContext(Dispatchers.IO) {
                val bookFile = storage.getBookFile(firstBook)
                if (!bookFile.exists()) {
                    null
                } else {
                    EpubTextExtractor.extractCoverSeedColor(bookFile)
                }
            }.also { coverColorCache[cacheKey] = it }
        }
        val seed = seedColor ?: return
        val isDarkMode = (resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
            Configuration.UI_MODE_NIGHT_YES
        accent = CoverAccentTheme.tokensFor(seed, isDarkMode)
    }
}
