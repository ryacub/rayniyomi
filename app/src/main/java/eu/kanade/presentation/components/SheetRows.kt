package eu.kanade.presentation.components

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.SwapVert
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.IntrinsicMeasurable
import androidx.compose.ui.layout.IntrinsicMeasureScope
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.LayoutModifier
import androidx.compose.ui.layout.Measurable
import androidx.compose.ui.layout.MeasureResult
import androidx.compose.ui.layout.MeasureScope
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import eu.kanade.presentation.theme.TachiyomiPreviewTheme
import tachiyomi.presentation.core.components.material.Slider
import androidx.compose.ui.semantics.onClick as semanticsOnClick

private const val STACK_FONT_SCALE = 1.3f
private val PillShape = RoundedCornerShape(27.dp)

@Composable
internal fun PillBox(
    interactionSource: MutableInteractionSource,
    filled: Boolean,
    action: Modifier,
    modifier: Modifier = Modifier,
    idleBorder: BorderStroke? = null,
    minHeight: Dp = 54.dp,
    horizontalPadding: Dp = 14.dp,
    inset: Dp = 0.dp,
    content: @Composable RowScope.() -> Unit,
) {
    val colorScheme = MaterialTheme.colorScheme
    val focused by interactionSource.collectIsFocusedAsState()
    val border = when {
        focused -> BorderStroke(2.dp, colorScheme.primary)
        filled -> BorderStroke(1.dp, colorScheme.primary)
        else -> idleBorder
    }
    Box(modifier = modifier.heightIn(min = minHeight).then(action), contentAlignment = Alignment.CenterStart) {
        // The clip shapes the fill and the ripple only, so the whole rectangle takes touch.
        Box(
            Modifier
                .matchParentSize()
                .padding(horizontal = inset)
                .clip(PillShape)
                .then(if (border != null) Modifier.border(border, PillShape) else Modifier)
                .background(if (filled) colorScheme.secondaryContainer else Color.Transparent)
                .indication(interactionSource, LocalIndication.current),
        )
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = inset + horizontalPadding, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
            content = content,
        )
    }
}

@Composable
internal fun PairLayout(
    first: @Composable () -> Unit,
    second: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    divider: (@Composable () -> Unit)? = null,
) {
    Layout(
        content = {
            first()
            second()
            divider?.invoke()
        },
        modifier = modifier.padding(horizontal = 12.dp, vertical = 2.dp),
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
internal fun SheetSlider(
    label: String,
    valueText: String,
    value: Int,
    valueRange: IntProgression,
    onValueChange: (Int) -> Unit,
) {
    val colorScheme = MaterialTheme.colorScheme
    val haptic = LocalHapticFeedback.current
    Column(Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 4.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = label,
                color = colorScheme.onSurface,
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.weight(1f),
            )
            Text(text = valueText, color = colorScheme.onSurface, style = MaterialTheme.typography.bodyMedium)
        }
        Slider(
            value = value,
            onValueChange = {
                if (it != value) {
                    onValueChange(it)
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                }
            },
            valueRange = valueRange,
            modifier = Modifier.semantics {
                contentDescription = label
                stateDescription = valueText
            },
            colors = SliderDefaults.colors(
                thumbColor = colorScheme.primary,
                activeTrackColor = colorScheme.primary,
                inactiveTrackColor = colorScheme.outlineVariant,
                activeTickColor = Color.Transparent,
                inactiveTickColor = Color.Transparent,
            ),
        )
    }
}
