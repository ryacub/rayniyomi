package xyz.rayniyomi.plugin.lightnovel.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ProgressIndicatorDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import xyz.rayniyomi.lightnovel.contract.LightNovelTransferDisplayStatus
import xyz.rayniyomi.lightnovel.contract.LightNovelTransferSnapshot
import xyz.rayniyomi.plugin.lightnovel.R
import xyz.rayniyomi.plugin.lightnovel.data.NovelBook
import xyz.rayniyomi.plugin.lightnovel.data.NovelImportStatus
import xyz.rayniyomi.plugin.lightnovel.theme.CoverAccentTokens

private val progressStatuses = setOf(
    LightNovelTransferDisplayStatus.PREPARING,
    LightNovelTransferDisplayStatus.IMPORTING,
    LightNovelTransferDisplayStatus.STALLED,
    LightNovelTransferDisplayStatus.VERIFYING,
)

private val retryStatuses = setOf(
    LightNovelTransferDisplayStatus.FAILED,
    LightNovelTransferDisplayStatus.PAUSED_LOW_STORAGE,
)

@Composable
internal fun LibraryScreen(
    books: List<NovelBook>,
    status: LightNovelTransferSnapshot,
    importRunning: Boolean,
    accent: CoverAccentTokens?,
    onImport: () -> Unit,
    onRetry: () -> Unit,
    onBookClick: (NovelBook) -> Unit,
) {
    Column(Modifier.fillMaxSize().safeDrawingPadding().padding(16.dp)) {
        Button(
            onClick = onImport,
            enabled = !importRunning,
            colors = accentButtonColors(accent),
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
        ) {
            Text(stringResource(R.string.import_epub))
        }
        if (status.displayStatus in retryStatuses) {
            Button(
                onClick = onRetry,
                colors = accentButtonColors(accent),
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp).heightIn(min = 48.dp),
            ) {
                Text(stringResource(R.string.retry_import_epub))
            }
        }
        if (status.displayStatus in progressStatuses) {
            ImportProgress(status, accent)
        }
        if (status.displayStatus != LightNovelTransferDisplayStatus.COMPLETED) {
            ImportStatusText(status, accent)
        }
        Box(Modifier.weight(1f).fillMaxWidth().padding(top = 12.dp)) {
            if (books.isEmpty()) {
                Text(
                    text = stringResource(R.string.no_books),
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth().padding(12.dp).align(Alignment.Center),
                )
            } else {
                LazyColumn(Modifier.fillMaxSize(), verticalArrangement = Arrangement.Top) {
                    items(books, key = { it.id }) { book ->
                        Text(
                            text = book.title,
                            style = MaterialTheme.typography.bodyLarge,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onBookClick(book) }
                                .heightIn(min = 48.dp)
                                .padding(vertical = 12.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ImportProgress(status: LightNovelTransferSnapshot, accent: CoverAccentTokens?) {
    val percent = status.progressPercent?.takeIf { status.displayStatus != LightNovelTransferDisplayStatus.STALLED }
    val description = if (percent == null) {
        stringResource(R.string.import_progress_unknown)
    } else {
        stringResource(R.string.import_progress_percent, percent)
    }
    val modifier = Modifier
        .fillMaxWidth()
        .padding(top = 8.dp)
        .semantics {
            contentDescription = description
            stateDescription = description
        }
    val color = accent?.let { Color(it.accent) } ?: ProgressIndicatorDefaults.linearColor
    val trackColor = accent?.let { Color(it.track) } ?: ProgressIndicatorDefaults.linearTrackColor
    if (percent == null) {
        LinearProgressIndicator(modifier = modifier, color = color, trackColor = trackColor)
    } else {
        LinearProgressIndicator(
            progress = { percent / 100f },
            modifier = modifier,
            color = color,
            trackColor = trackColor,
        )
    }
}

@Composable
private fun ImportStatusText(status: LightNovelTransferSnapshot, accent: CoverAccentTokens?) {
    val text = status.displayReasonText(LocalContext.current)
    val importing = status.displayStatus == LightNovelTransferDisplayStatus.IMPORTING
    Surface(
        color = accent?.let { Color(it.surface) } ?: Color.Transparent,
        contentColor = accent?.let { Color(it.onSurface) } ?: MaterialTheme.colorScheme.onSurfaceVariant,
        shadowElevation = if (accent != null) 2.dp else 0.dp,
        modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.bodyLarge,
            modifier = Modifier.semantics {
                contentDescription = text
                if (!importing) liveRegion = LiveRegionMode.Polite
            },
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun LibraryScreenPreview() {
    PluginTheme {
        LibraryScreen(
            books = listOf(NovelBook(id = "a", title = "A light novel", epubFileName = "a.epub")),
            status = NovelImportStatus(
                displayStatus = LightNovelTransferDisplayStatus.IMPORTING,
                progressPercent = 40,
            ),
            importRunning = true,
            accent = null,
            onImport = {},
            onRetry = {},
            onBookClick = {},
        )
    }
}
