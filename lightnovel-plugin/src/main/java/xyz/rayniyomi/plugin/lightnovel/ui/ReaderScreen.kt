package xyz.rayniyomi.plugin.lightnovel.ui

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.first
import xyz.rayniyomi.plugin.lightnovel.R
import xyz.rayniyomi.plugin.lightnovel.theme.CoverAccentTokens

private const val SAVE_DEBOUNCE_MS = 250L

internal fun restoreScrollTarget(savedOffset: Int, textLength: Int, maxScroll: Int): Int {
    val ratio = savedOffset.toFloat() / textLength.coerceAtLeast(1)
    return (ratio * maxScroll).toInt().coerceIn(0, maxScroll)
}

internal fun savedCharOffset(scrollValue: Int, maxScroll: Int, textLength: Int): Int? {
    if (maxScroll == Int.MAX_VALUE) return null
    val max = maxScroll.coerceAtLeast(1)
    val ratio = scrollValue.coerceIn(0, max).toFloat() / max.toFloat()
    return (ratio * textLength).toInt().coerceIn(0, textLength)
}

@Composable
internal fun ReaderScreen(
    title: String,
    chapterIndex: Int,
    chapterCount: Int,
    chapterText: String,
    restoreOffset: Int,
    scrollState: ScrollState,
    accent: CoverAccentTokens?,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onScrollIdle: () -> Unit,
) {
    val currentOnScrollIdle by rememberUpdatedState(onScrollIdle)
    LaunchedEffect(scrollState, restoreOffset) {
        val maxScroll = snapshotFlow { scrollState.maxValue }.first { it != Int.MAX_VALUE }
        if (maxScroll > 0) {
            scrollState.scrollTo(restoreScrollTarget(restoreOffset, chapterText.length, maxScroll))
        }
    }
    LaunchedEffect(scrollState) {
        snapshotFlow { scrollState.value }.drop(1).collectLatest {
            delay(SAVE_DEBOUNCE_MS)
            currentOnScrollIdle()
        }
    }

    Column(Modifier.fillMaxSize().safeDrawingPadding().padding(12.dp)) {
        Surface(
            color = accent?.let { Color(it.surface) } ?: Color.Transparent,
            contentColor = accent?.let { Color(it.onSurface) } ?: MaterialTheme.colorScheme.onSurface,
            shadowElevation = if (accent != null) 2.dp else 0.dp,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(text = title, fontWeight = FontWeight.Bold, fontSize = 18.sp)
        }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
        ) {
            Button(
                onClick = onPrevious,
                enabled = chapterIndex > 0,
                colors = accentButtonColors(accent),
                modifier = Modifier.weight(1f),
            ) {
                Text(stringResource(R.string.previous_chapter))
            }
            Text(
                text = stringResource(R.string.chapter_format, chapterIndex + 1, chapterCount),
                color = accent?.let { Color(it.accent) } ?: Color.Unspecified,
                modifier = Modifier.padding(horizontal = 12.dp),
            )
            Button(
                onClick = onNext,
                enabled = chapterIndex < chapterCount - 1,
                colors = accentButtonColors(accent),
                modifier = Modifier.weight(1f),
            ) {
                Text(stringResource(R.string.next_chapter))
            }
        }
        Text(
            text = chapterText,
            fontSize = 17.sp,
            lineHeight = 25.sp,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(top = 8.dp)
                .verticalScroll(scrollState),
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun ReaderScreenPreview() {
    PluginTheme {
        ReaderScreen(
            title = "A light novel",
            chapterIndex = 1,
            chapterCount = 3,
            chapterText = "Chapter text. ".repeat(200),
            restoreOffset = 0,
            scrollState = ScrollState(0),
            accent = null,
            onPrevious = {},
            onNext = {},
            onScrollIdle = {},
        )
    }
}
