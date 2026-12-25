package eu.kanade.presentation.components

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import eu.kanade.presentation.theme.TachiyomiPreviewTheme
import tachiyomi.i18n.aniyomi.AYMR
import tachiyomi.presentation.core.i18n.stringResource

/** One quiet line with Reset at its end. Reset goes below when the whole line does not fit beside it. */
@Composable
internal fun SheetLineHeader(text: String, onReset: () -> Unit, resetEnabled: Boolean = true) {
    val style = MaterialTheme.typography.bodyMedium
    val measurer = rememberTextMeasurer()
    val textWidth = with(LocalDensity.current) { measurer.measure(text, style).size.width.toDp() }
    SideOrBelowRow(
        minStartWidth = textWidth,
        forceBelow = false,
        modifier = Modifier.fillMaxWidth().padding(start = 24.dp, end = 12.dp),
        start = { Text(text = text, color = MaterialTheme.colorScheme.onSurfaceVariant, style = style) },
        end = { SheetResetButton(onReset = onReset, enabled = resetEnabled) },
    )
}

@Composable
private fun SheetLineHeaderExample(widthDp: Int, fontScale: Float) {
    TachiyomiPreviewTheme {
        val density = LocalDensity.current
        CompositionLocalProvider(LocalDensity provides Density(density.density * 320f / widthDp, fontScale)) {
            Surface(color = MaterialTheme.colorScheme.surfaceContainer) {
                SheetLineHeader(
                    text = stringResource(AYMR.strings.library_sheet_titles_shown, 9, 48),
                    onReset = {},
                )
            }
        }
    }
}

@PreviewLightDark
@Composable
private fun SheetLineHeaderPreview() {
    SheetLineHeaderExample(widthDp = 411, fontScale = 1f)
}

@PreviewLightDark
@Composable
private fun SheetLineHeaderLargeTextPreview() {
    SheetLineHeaderExample(widthDp = 320, fontScale = 2f)
}
