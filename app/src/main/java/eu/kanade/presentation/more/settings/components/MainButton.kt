package eu.kanade.presentation.more.settings.components

import androidx.compose.material3.ButtonColors
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver

private const val RED_FILL_ALPHA = 0.17f

@Immutable
internal data class RedActionColors(val fill: Color, val text: Color)

internal fun ColorScheme.redActionColors(background: Color): RedActionColors =
    RedActionColors(fill = error.copy(alpha = RED_FILL_ALPHA).compositeOver(background), text = error)

@Composable
internal fun redActionButtonColors(background: Color): ButtonColors = ButtonDefaults.buttonColors()

@Composable
fun MainButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    lockedReason: String? = null,
    colors: ButtonColors = ButtonDefaults.buttonColors(),
) {
}
