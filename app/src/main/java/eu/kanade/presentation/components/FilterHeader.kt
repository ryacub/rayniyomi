package eu.kanade.presentation.components

import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.i18n.stringResource

@Composable
internal fun FilterHeader(
    count: String,
    line: String,
    onReset: () -> Unit,
    resetEnabled: Boolean,
    resetBelowFontScale: Float = 1.3f,
    countMaxLines: Int = 1,
) {
    SideOrBelowRow(
        minStartWidth = 120.dp,
        forceBelow = LocalDensity.current.fontScale >= resetBelowFontScale,
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 24.dp, end = 12.dp),
        start = {
            Column(Modifier.semantics(mergeDescendants = true) {}) {
                Text(
                    text = count,
                    color = MaterialTheme.colorScheme.onSurface,
                    fontWeight = FontWeight.Medium,
                    maxLines = countMaxLines,
                    overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.headlineSmall,
                )
                Text(
                    text = line,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        },
        end = { SheetResetButton(onReset = onReset, enabled = resetEnabled) },
    )
}

@Composable
internal fun SheetResetButton(onReset: () -> Unit, enabled: Boolean) {
    val interactionSource = remember { MutableInteractionSource() }
    TextButton(
        onClick = onReset,
        enabled = enabled,
        border = focusedBorder(interactionSource),
        interactionSource = interactionSource,
    ) {
        Text(stringResource(MR.strings.action_reset))
    }
}
