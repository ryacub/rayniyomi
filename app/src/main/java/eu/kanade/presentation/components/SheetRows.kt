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
internal fun SheetSortRow(
    name: String,
    icon: ImageVector,
    chosen: Boolean,
    orderText: String,
    reverseLabel: String,
    onClick: () -> Unit,
) {
    val colorScheme = MaterialTheme.colorScheme
    val interactionSource = remember { MutableInteractionSource() }
    val action = Modifier
        .selectable(
            selected = chosen,
            interactionSource = interactionSource,
            indication = null,
            role = null,
            onClick = onClick,
        )
        .then(
            if (chosen) {
                Modifier.semantics {
                    semanticsOnClick(label = reverseLabel, action = null)
                }
            } else {
                Modifier
            },
        )
    PillBox(
        interactionSource = interactionSource,
        filled = chosen,
        action = action,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 2.dp),
    ) {
        Icon(
            imageVector = if (chosen) Icons.Outlined.Check else icon,
            contentDescription = null,
            tint = if (chosen) colorScheme.onSecondaryContainer else colorScheme.onSurfaceVariant,
            modifier = Modifier.size(20.dp),
        )
        NameAndOrder(
            modifier = Modifier.weight(1f),
            name = {
                Text(
                    text = name,
                    color = if (chosen) colorScheme.onSecondaryContainer else colorScheme.onSurface,
                    fontWeight = FontWeight.Medium,
                    style = MaterialTheme.typography.bodyMedium,
                )
            },
            order = if (chosen) {
                {
                    Text(
                        text = orderText,
                        color = colorScheme.onSecondaryContainer,
                        fontWeight = FontWeight.Medium,
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
            } else {
                null
            },
        )
        if (chosen) {
            Icon(
                imageVector = Icons.Outlined.SwapVert,
                contentDescription = null,
                tint = colorScheme.onSecondaryContainer,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

@Composable
private fun NameAndOrder(modifier: Modifier, name: @Composable () -> Unit, order: (@Composable () -> Unit)?) {
    Layout(
        content = {
            name()
            order?.invoke()
        },
        modifier = modifier,
    ) { measurables, constraints ->
        val gap = 8.dp.roundToPx()
        val width = constraints.maxWidth
        val loose = Constraints(maxWidth = width)
        val orderMeasurable = measurables.getOrNull(1)
        val needed = measurables.sumOf { it.maxIntrinsicWidth(Constraints.Infinity) } + gap
        val nameText = measurables[0].measure(loose)
        val orderTextPlaceable = orderMeasurable?.measure(loose)
        if (orderTextPlaceable == null || needed <= width) {
            val height = maxOf(nameText.height, orderTextPlaceable?.height ?: 0)
            layout(width, height) {
                nameText.placeRelative(0, (height - nameText.height) / 2)
                orderTextPlaceable?.placeRelative(
                    width - orderTextPlaceable.width,
                    (height - orderTextPlaceable.height) / 2,
                )
            }
        } else {
            layout(width, nameText.height + orderTextPlaceable.height) {
                nameText.placeRelative(0, 0)
                orderTextPlaceable.placeRelative(0, nameText.height)
            }
        }
    }
}

internal data class SheetNameChoice(val name: String, val icon: ImageVector, val example: String?)

@Composable
internal fun SheetNamePair(
    label: String,
    first: SheetNameChoice,
    second: SheetNameChoice,
    firstSelected: Boolean,
    onSelect: (first: Boolean) -> Unit,
) {
    PairLayout(
        modifier = Modifier
            .fillMaxWidth()
            .selectableGroup()
            .semantics { contentDescription = label },
        first = {
            NameHalf(choice = first, selected = firstSelected, onSelect = { if (!firstSelected) onSelect(true) })
        },
        second = {
            NameHalf(choice = second, selected = !firstSelected, onSelect = { if (firstSelected) onSelect(false) })
        },
    )
}

@Composable
private fun NameHalf(choice: SheetNameChoice, selected: Boolean, onSelect: () -> Unit) {
    val colorScheme = MaterialTheme.colorScheme
    val interactionSource = remember { MutableInteractionSource() }
    PillBox(
        interactionSource = interactionSource,
        filled = selected,
        action = Modifier.selectable(
            selected = selected,
            interactionSource = interactionSource,
            indication = null,
            role = Role.RadioButton,
            onClick = onSelect,
        ),
    ) {
        Icon(
            imageVector = if (selected) Icons.Outlined.Check else choice.icon,
            contentDescription = null,
            tint = if (selected) colorScheme.onSecondaryContainer else colorScheme.onSurfaceVariant,
            modifier = Modifier.size(20.dp),
        )
        Column(Modifier.weight(1f)) {
            Text(
                text = choice.name,
                color = if (selected) colorScheme.onSecondaryContainer else colorScheme.onSurface,
                fontWeight = FontWeight.Medium,
                style = MaterialTheme.typography.bodyMedium,
            )
            choice.example?.let { example ->
                Text(
                    text = example,
                    color = if (selected) colorScheme.onSecondaryContainer else colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.then(IgnoreMinWidth),
                )
            }
        }
    }
}

private object IgnoreMinWidth : LayoutModifier {
    override fun MeasureScope.measure(measurable: Measurable, constraints: Constraints): MeasureResult {
        val placeable = measurable.measure(constraints)
        return layout(placeable.width, placeable.height) { placeable.place(0, 0) }
    }

    override fun IntrinsicMeasureScope.minIntrinsicWidth(measurable: IntrinsicMeasurable, height: Int): Int = 0
}

@Composable
internal fun SheetSwitchRow(
    name: String,
    icon: ImageVector?,
    checked: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 2.dp),
    minHeight: Dp = 54.dp,
) {
    val colorScheme = MaterialTheme.colorScheme
    val interactionSource = remember { MutableInteractionSource() }
    PillBox(
        interactionSource = interactionSource,
        filled = false,
        action = Modifier.toggleable(
            value = checked,
            interactionSource = interactionSource,
            indication = null,
            role = Role.Switch,
        ) { onToggle() },
        modifier = modifier,
        minHeight = minHeight,
    ) {
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp),
            )
        }
        Text(
            text = name,
            color = colorScheme.onSurface,
            fontWeight = FontWeight.Medium,
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.weight(1f),
        )
        Switch(
            checked = checked,
            onCheckedChange = null,
        )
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

@PreviewLightDark
@Composable
private fun SheetSortRowsGerman320Preview() {
    TachiyomiPreviewTheme {
        Surface(color = MaterialTheme.colorScheme.surfaceContainer) {
            Column(Modifier.padding(vertical = 8.dp)) {
                SheetSortRow(
                    name = "Hochladedatum",
                    icon = Icons.Outlined.CalendarToday,
                    chosen = false,
                    orderText = "",
                    reverseLabel = "reverse the order",
                    onClick = {},
                )
                SheetSortRow(
                    name = "Hochladedatum",
                    icon = Icons.Outlined.CalendarToday,
                    chosen = true,
                    orderText = "Neueste zuerst",
                    reverseLabel = "reverse the order",
                    onClick = {},
                )
            }
        }
    }
}
