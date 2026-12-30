package eu.kanade.presentation.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.FileDownload
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.isTraversalGroup
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import eu.kanade.presentation.theme.TachiyomiPreviewTheme
import tachiyomi.core.common.preference.TriState
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.components.material.DISABLED_ALPHA
import tachiyomi.presentation.core.i18n.stringResource

internal data class FilterHalf(
    val name: String,
    val icon: ImageVector,
    val crossedOut: Boolean,
    val count: String,
)

/**
 * Two opposite filters side by side. A tap on the chosen half turns the filter off.
 * The halves go one below the other when a word does not fit in a half. A null [onChange] locks the
 * pair on its first half.
 */
@Composable
internal fun FilterPair(
    first: FilterHalf,
    second: FilterHalf,
    state: TriState,
    onChange: ((TriState) -> Unit)?,
    modifier: Modifier = Modifier,
) {
    PairLayout(
        modifier = modifier
            .fillMaxWidth()
            .semantics {
                contentDescription = first.name
                isTraversalGroup = true
            },
        first = { PairHalf(half = first, wanted = TriState.ENABLED_IS, state = state, onChange = onChange) },
        second = { PairHalf(half = second, wanted = TriState.ENABLED_NOT, state = state, onChange = onChange) },
        divider = if (state == TriState.DISABLED) {
            {
                Box(Modifier.size(width = 1.dp, height = 20.dp).background(MaterialTheme.colorScheme.outlineVariant))
            }
        } else {
            null
        },
    )
}

@Composable
internal fun PairHalf(
    half: FilterHalf,
    wanted: TriState,
    state: TriState,
    onChange: ((TriState) -> Unit)?,
) {
    val colorScheme = MaterialTheme.colorScheme
    val interactionSource = remember { MutableInteractionSource() }
    val selected = state == wanted
    val locked = onChange == null
    val filled = selected && !locked
    val detailColor = if (filled) colorScheme.onSecondaryContainer else colorScheme.onSurfaceVariant
    PillBox(
        interactionSource = interactionSource,
        filled = filled,
        action = Modifier
            .selectable(
                selected = selected,
                interactionSource = interactionSource,
                indication = null,
                enabled = !locked,
                role = null,
            ) {
                onChange?.invoke(if (selected) TriState.DISABLED else wanted)
            }
            .then(if (locked && !selected) Modifier.alpha(DISABLED_ALPHA) else Modifier),
        idleBorder = if (selected && locked) BorderStroke(1.dp, colorScheme.outline) else null,
    ) {
        CrossedIcon(
            icon = when {
                selected && locked -> Icons.Outlined.Lock
                selected -> Icons.Outlined.Check
                else -> half.icon
            },
            crossedOut = half.crossedOut && !selected,
            tint = detailColor,
            size = 20.dp,
        )
        Column(Modifier.weight(1f)) {
            Text(
                text = half.name,
                color = if (filled) colorScheme.onSecondaryContainer else colorScheme.onSurface,
                fontWeight = FontWeight.Medium,
                style = MaterialTheme.typography.bodyMedium,
            )
            Text(
                text = half.count,
                color = detailColor,
                maxLines = 1,
                softWrap = false,
                style = MaterialTheme.typography.bodySmall,
            )
        }
    }
}

@Composable
internal fun FilterHeader(
    count: String,
    line: String,
    onReset: () -> Unit,
    resetEnabled: Boolean,
    resetBelowFontScale: Float = LARGE_TEXT_SCALE,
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
                    maxLines = 1,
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

@Composable
private fun GermanPairs(widthDp: Int) {
    TachiyomiPreviewTheme {
        val density = LocalDensity.current
        CompositionLocalProvider(LocalDensity provides Density(density.density * 320f / widthDp, 1f)) {
            Surface(color = MaterialTheme.colorScheme.surfaceContainer) {
                Column(Modifier.padding(vertical = 8.dp)) {
                    FilterPair(
                        first = FilterHalf("Heruntergeladen", Icons.Outlined.FileDownload, false, "312"),
                        second = FilterHalf("Nicht heruntergeladen", Icons.Outlined.FileDownload, true, "788"),
                        state = TriState.DISABLED,
                        onChange = {},
                    )
                    FilterPair(
                        first = FilterHalf("Ungelesen", Icons.Outlined.VisibilityOff, false, "900"),
                        second = FilterHalf("Gelesen", Icons.Outlined.Visibility, false, "200"),
                        state = TriState.ENABLED_IS,
                        onChange = {},
                    )
                }
            }
        }
    }
}

@PreviewLightDark
@Composable
private fun FilterPairGerman320Preview() {
    GermanPairs(widthDp = 320)
}

@PreviewLightDark
@Composable
private fun FilterPairGerman360Preview() {
    GermanPairs(widthDp = 360)
}
