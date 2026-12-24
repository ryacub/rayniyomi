package eu.kanade.presentation.components

import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.indication
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.isTraversalGroup
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import eu.kanade.presentation.theme.TachiyomiPreviewTheme
import tachiyomi.core.common.preference.TriState
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.components.material.DISABLED_ALPHA
import tachiyomi.presentation.core.i18n.stringResource

private const val STACK_FONT_SCALE = 1.3f
private val HalfShape = RoundedCornerShape(27.dp)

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
    Layout(
        content = {
            PairHalf(half = first, wanted = TriState.ENABLED_IS, state = state, onChange = onChange)
            PairHalf(half = second, wanted = TriState.ENABLED_NOT, state = state, onChange = onChange)
            if (state == TriState.DISABLED) {
                Box(Modifier.size(width = 1.dp, height = 20.dp).background(MaterialTheme.colorScheme.outlineVariant))
            }
        },
        modifier = modifier
            .fillMaxWidth()
            .semantics {
                contentDescription = first.name
                isTraversalGroup = true
            }
            .padding(horizontal = 12.dp, vertical = 2.dp),
    ) { measurables, constraints ->
        val gap = 9.dp.roundToPx()
        val halfWidth = (constraints.maxWidth - gap) / 2
        val stacked = fontScale >= STACK_FONT_SCALE ||
            measurables.take(2).maxOf { it.minIntrinsicWidth(Constraints.Infinity) } > halfWidth
        if (stacked) {
            val halfConstraints = Constraints(minWidth = constraints.maxWidth, maxWidth = constraints.maxWidth)
            val (top, bottom) = measurables.take(2).map { it.measure(halfConstraints) }
            val bottomY = top.height + 4.dp.roundToPx()
            layout(constraints.maxWidth, bottomY + bottom.height) {
                top.placeRelative(0, 0)
                bottom.placeRelative(0, bottomY)
            }
        } else {
            val height = measurables.take(2).maxOf { it.maxIntrinsicHeight(halfWidth) }
            val halfConstraints = Constraints(minWidth = halfWidth, maxWidth = halfWidth, minHeight = height)
            val (start, end) = measurables.take(2).map { it.measure(halfConstraints) }
            val line = measurables.getOrNull(2)?.measure(Constraints())
            val rowHeight = maxOf(start.height, end.height)
            layout(constraints.maxWidth, rowHeight) {
                start.placeRelative(0, 0)
                end.placeRelative(constraints.maxWidth - halfWidth, 0)
                line?.placeRelative((constraints.maxWidth - line.width) / 2, (rowHeight - line.height) / 2)
            }
        }
    }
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
    val focused by interactionSource.collectIsFocusedAsState()
    val selected = state == wanted
    val locked = onChange == null
    val filled = selected && !locked
    val detailColor = if (filled) colorScheme.onSecondaryContainer else colorScheme.onSurfaceVariant
    val border = when {
        focused -> Modifier.border(2.dp, colorScheme.primary, HalfShape)
        filled -> Modifier.border(1.dp, colorScheme.primary, HalfShape)
        selected -> Modifier.border(1.dp, colorScheme.outline, HalfShape)
        else -> Modifier
    }
    Box(
        modifier = Modifier
            .heightIn(min = 54.dp)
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
        contentAlignment = Alignment.CenterStart,
    ) {
        // The clip shapes the fill and the ripple only, so the whole rectangle takes touch.
        Box(
            Modifier
                .matchParentSize()
                .clip(HalfShape)
                .then(border)
                .background(if (filled) colorScheme.secondaryContainer else Color.Transparent)
                .indication(interactionSource, LocalIndication.current),
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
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
}

@Composable
internal fun FilterHeader(count: String, line: String, onReset: () -> Unit, resetEnabled: Boolean) {
    SideOrBelowRow(
        minStartWidth = 120.dp,
        belowIndent = 0.dp,
        forceBelow = isLargeTextSheet(),
        stretchEndBelow = false,
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 24.dp, end = 12.dp),
        start = {
            Column(Modifier.semantics(mergeDescendants = true) {}) {
                Text(
                    text = count,
                    color = MaterialTheme.colorScheme.onSurface,
                    fontWeight = FontWeight.Medium,
                    style = MaterialTheme.typography.headlineSmall,
                )
                Text(
                    text = line,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        },
        end = {
            val interactionSource = remember { MutableInteractionSource() }
            TextButton(
                onClick = onReset,
                enabled = resetEnabled,
                border = focusedBorder(interactionSource),
                interactionSource = interactionSource,
            ) {
                Text(stringResource(MR.strings.action_reset))
            }
        },
    )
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
