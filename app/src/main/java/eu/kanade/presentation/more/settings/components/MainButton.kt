package eu.kanade.presentation.more.settings.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonColors
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import eu.kanade.presentation.components.focusRing
import eu.kanade.presentation.theme.TachiyomiPreviewTheme
import eu.kanade.presentation.theme.readableBlend

private const val RED_FILL_ALPHA = 0.17f
private const val RED_TEXT_SHARE = 0.6f

@Immutable
internal data class RedActionColors(val fill: Color, val text: Color)

internal fun ColorScheme.redActionColors(background: Color): RedActionColors {
    val fill = error.copy(alpha = RED_FILL_ALPHA).compositeOver(background)
    return RedActionColors(fill = fill, text = readableBlend(error, fill, RED_TEXT_SHARE))
}

@Composable
internal fun redActionButtonColors(background: Color): ButtonColors {
    val colors = MaterialTheme.colorScheme.redActionColors(background)
    return ButtonDefaults.buttonColors(containerColor = colors.fill, contentColor = colors.text)
}

/**
 * Put it in the `bottomBar` slot of the page `Scaffold`, and do not add bottom insets again.
 * For a red action, pass the same background to `redActionButtonColors` and `containerColor`.
 */
@Composable
fun MainButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    lockedReason: String? = null,
    colors: ButtonColors = ButtonDefaults.buttonColors(),
    containerColor: Color = MaterialTheme.colorScheme.background,
) {
    val reason = lockedReason?.takeIf { !enabled && it.isNotBlank() }
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(containerColor)
            .windowInsetsPadding(
                WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom),
            ),
    ) {
        if (reason != null) {
            Text(
                text = reason,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodyMedium,
                textAlign = TextAlign.Center,
            )
        }
        Button(
            onClick = onClick,
            // The inner padding keeps the focus ring apart from a primary fill.
            modifier = Modifier
                .padding(horizontal = 12.dp, vertical = 4.dp)
                .focusRing(CircleShape)
                .padding(4.dp)
                .fillMaxWidth()
                .heightIn(min = 52.dp)
                .semantics { if (reason != null) stateDescription = reason },
            enabled = enabled,
            shape = CircleShape,
            colors = colors,
        ) {
            Text(text = text, textAlign = TextAlign.Center)
        }
    }
}

@Composable
private fun MainButtonSample() {
    val colors = MaterialTheme.colorScheme
    Column {
        MainButton(text = "Create backup", onClick = {})
        MainButton(text = "Restore", onClick = {}, enabled = false, lockedReason = "Select a backup file first")
        MainButton(
            text = "Delete downloads",
            onClick = {},
            colors = redActionButtonColors(colors.surface),
            containerColor = colors.surface,
        )
        MainButton(
            text = "Clear database",
            onClick = {},
            colors = redActionButtonColors(colors.surfaceContainer),
            containerColor = colors.surfaceContainer,
        )
    }
}

@PreviewLightDark
@Composable
private fun MainButtonPreview() {
    TachiyomiPreviewTheme {
        Surface {
            Column { MainButtonSample() }
        }
    }
}

@PreviewLightDark
@Composable
private fun MainButtonLargeTextPreview() {
    TachiyomiPreviewTheme {
        CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, 2f)) {
            Surface {
                Column(modifier = Modifier.width(320.dp)) { MainButtonSample() }
            }
        }
    }
}
