package eu.kanade.presentation.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.indication
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.CornerSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.DoneAll
import androidx.compose.material.icons.outlined.FileDownload
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import eu.kanade.presentation.theme.TachiyomiPreviewTheme
import kotlinx.collections.immutable.ImmutableList
import tachiyomi.core.common.preference.TriState
import tachiyomi.i18n.MR
import tachiyomi.i18n.aniyomi.AYMR
import tachiyomi.presentation.core.components.material.DISABLED_ALPHA
import tachiyomi.presentation.core.i18n.stringResource

internal data class FilterTrack(val color: Color, val bordered: Boolean)

internal data class SheetChip(val label: String, val selected: Boolean, val onClick: () -> Unit)

internal fun filterTrack(sheet: Color, colorScheme: ColorScheme, isDark: Boolean): FilterTrack {
    val color = if (isDark) {
        colorScheme.scrim.copy(alpha = 0.3f).compositeOver(sheet)
    } else {
        colorScheme.onSurface.copy(alpha = 0.1f).compositeOver(sheet)
    }
    return FilterTrack(color = color, bordered = sheet.luminance() < 0.005f)
}

@Composable
internal fun CrossedIcon(icon: ImageVector, crossedOut: Boolean, tint: Color, size: Dp = 24.dp) {
    Box(Modifier.size(size), contentAlignment = Alignment.Center) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(size),
        )
        if (crossedOut) {
            Canvas(Modifier.size(size)) {
                drawLine(
                    color = tint,
                    start = Offset(this.size.width * 0.18f, this.size.height * 0.82f),
                    end = Offset(this.size.width * 0.82f, this.size.height * 0.18f),
                    strokeWidth = 2.dp.toPx(),
                )
            }
        }
    }
}

@Composable
internal fun SingleChoiceChips(
    label: String,
    options: ImmutableList<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth(),
    ) {
        SettingsSectionLabel(label)
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
                .selectableGroup()
                .semantics { contentDescription = label },
        ) {
            options.forEachIndexed { index, option ->
                val selected = index == selectedIndex
                Box(Modifier.heightIn(min = 48.dp), contentAlignment = Alignment.Center) {
                    SettingsFilterChip(
                        label = option,
                        selected = selected,
                        onClick = { if (!selected) onSelect(index) },
                        singleChoice = true,
                    )
                }
            }
        }
    }
}

@Composable
internal fun MultiChoiceChips(label: String, chips: ImmutableList<SheetChip>) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .semantics { contentDescription = label },
    ) {
        SettingsSectionLabel(label)
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp),
        ) {
            chips.forEach { chip ->
                Box(Modifier.heightIn(min = 48.dp), contentAlignment = Alignment.Center) {
                    SettingsFilterChip(
                        label = chip.label,
                        selected = chip.selected,
                        onClick = chip.onClick,
                        singleChoice = false,
                    )
                }
            }
        }
    }
}

@Composable
private fun SettingsFilterChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    singleChoice: Boolean,
) {
    val colorScheme = MaterialTheme.colorScheme
    val interactionSource = remember { MutableInteractionSource() }
    val focused by interactionSource.collectIsFocusedAsState()
    FilterChip(
        selected = selected,
        onClick = onClick,
        leadingIcon = if (selected) {
            {
                Icon(
                    imageVector = Icons.Outlined.Check,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
            }
        } else {
            null
        },
        label = {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
            )
        },
        shape = CircleShape,
        colors = FilterChipDefaults.filterChipColors(
            containerColor = Color.Transparent,
            labelColor = colorScheme.onSurfaceVariant,
            selectedContainerColor = colorScheme.secondaryContainer,
            selectedLabelColor = colorScheme.onSecondaryContainer,
            selectedLeadingIconColor = colorScheme.onSecondaryContainer,
        ),
        // The border follows the chip shape. A ring on the modifier would follow the larger touch target.
        border = if (focused) {
            focusBorder()
        } else {
            FilterChipDefaults.filterChipBorder(
                enabled = true,
                selected = selected,
                borderColor = colorScheme.outlineVariant,
                selectedBorderColor = colorScheme.secondaryContainer,
            )
        },
        interactionSource = interactionSource,
        modifier = Modifier
            .heightIn(min = 36.dp)
            .then(
                if (singleChoice) {
                    Modifier.semantics { role = Role.RadioButton }
                } else {
                    Modifier
                },
            ),
    )
}

// Side padding, tick and gap. The tick always counts, so a choice does not change the layout.
private val PairHalfExtraWidth = 50.dp

private val StartHalfShape = RoundedCornerShape(
    topStart = CornerSize(50),
    bottomStart = CornerSize(50),
    topEnd = CornerSize(8.dp),
    bottomEnd = CornerSize(8.dp),
)

private val EndHalfShape = RoundedCornerShape(
    topStart = CornerSize(8.dp),
    bottomStart = CornerSize(8.dp),
    topEnd = CornerSize(50),
    bottomEnd = CornerSize(50),
)

private val TopHalfShape = RoundedCornerShape(
    topStart = 24.dp,
    topEnd = 24.dp,
    bottomEnd = 8.dp,
    bottomStart = 8.dp,
)

private val BottomHalfShape = RoundedCornerShape(
    topStart = 8.dp,
    topEnd = 8.dp,
    bottomEnd = 24.dp,
    bottomStart = 24.dp,
)

@Composable
internal fun ConnectedPair(
    label: String,
    first: String,
    second: String,
    firstSelected: Boolean,
    onSelect: (first: Boolean) -> Unit,
) {
    val style = MaterialTheme.typography.labelLarge
    val measurer = rememberTextMeasurer()
    val widestWord = with(LocalDensity.current) {
        maxOf(
            measurer.measure(first, style).multiParagraph.minIntrinsicWidth,
            measurer.measure(second, style).multiParagraph.minIntrinsicWidth,
        ).toDp()
    }
    Column(modifier = Modifier.fillMaxWidth()) {
        SettingsSectionLabel(label)
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp),
        ) {
            val halfWidth = (maxWidth - 2.dp) / 2
            val stacked = widestWord + PairHalfExtraWidth > halfWidth
            val group = Modifier
                .fillMaxWidth()
                .selectableGroup()
                .semantics { contentDescription = label }
            val halves: @Composable (Modifier) -> Unit = { half ->
                PairHalf(
                    text = first,
                    selected = firstSelected,
                    shape = if (stacked) TopHalfShape else StartHalfShape,
                    onClick = { if (!firstSelected) onSelect(true) },
                    modifier = half,
                )
                PairHalf(
                    text = second,
                    selected = !firstSelected,
                    shape = if (stacked) BottomHalfShape else EndHalfShape,
                    onClick = { if (firstSelected) onSelect(false) },
                    modifier = half,
                )
            }
            if (stacked) {
                Column(modifier = group, verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    halves(Modifier.fillMaxWidth())
                }
            } else {
                Row(
                    modifier = group.height(IntrinsicSize.Min),
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    halves(Modifier.weight(1f).fillMaxHeight())
                }
            }
        }
    }
}

@PreviewLightDark
@Composable
private fun ConnectedPairGermanLargeTextPreview() {
    TachiyomiPreviewTheme {
        CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, 2f)) {
            Surface(color = MaterialTheme.colorScheme.surfaceContainer) {
                Column(
                    modifier = Modifier.width(320.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    ConnectedPair("Anzeige", "Titel", "Kapitelnummer", firstSelected = true, onSelect = {})
                    ConnectedPair("Anzeige", "Titel", "Folgennummer", firstSelected = false, onSelect = {})
                }
            }
        }
    }
}

@Composable
private fun PairHalf(
    text: String,
    selected: Boolean,
    shape: Shape,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colorScheme = MaterialTheme.colorScheme
    val interaction = remember { MutableInteractionSource() }
    Box(
        modifier = modifier
            .heightIn(min = 48.dp)
            .background(
                if (selected) colorScheme.secondaryContainer else colorScheme.surfaceContainerHighest,
                shape,
            )
            .focusRing(shape)
            .selectable(
                selected = selected,
                interactionSource = interaction,
                indication = null,
                role = Role.RadioButton,
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (selected) {
                Icon(
                    imageVector = Icons.Outlined.Check,
                    contentDescription = null,
                    tint = colorScheme.onSecondaryContainer,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(Modifier.width(8.dp))
            }
            Text(
                text = text,
                style = MaterialTheme.typography.labelLarge,
                color = if (selected) {
                    colorScheme.onSecondaryContainer
                } else {
                    colorScheme.onSurface
                },
                textAlign = TextAlign.Center,
            )
        }
        // The clip shapes the ripple only, so the whole rectangle takes touch.
        Box(
            Modifier
                .matchParentSize()
                .clip(shape)
                .indication(interaction, LocalIndication.current),
        )
    }
}

private const val FILTER_WORDS_BELOW_SCALE = 1.3f
private val FilterIconSize = 24.dp
private val FilterNameGap = 12.dp
private val FilterMinNameWidth = 96.dp

private val filterWords = listOf(
    TriState.DISABLED to AYMR.strings.entry_sheet_filter_any,
    TriState.ENABLED_IS to AYMR.strings.entry_sheet_filter_only,
    TriState.ENABLED_NOT to AYMR.strings.entry_sheet_filter_hide,
)

/** One filter with the words Any, Only and Hide. A null [onStateChange] locks the row. */
@Composable
internal fun FilterRow3(
    icon: ImageVector,
    name: String,
    state: TriState,
    onStateChange: ((TriState) -> Unit)?,
) {
    val colorScheme = MaterialTheme.colorScheme
    SideOrBelowRow(
        minStartWidth = FilterMinNameWidth + FilterIconSize + FilterNameGap,
        forceBelow = LocalDensity.current.fontScale >= FILTER_WORDS_BELOW_SCALE,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp)
            .then(if (onStateChange == null) Modifier.alpha(DISABLED_ALPHA) else Modifier),
        belowIndent = FilterIconSize + FilterNameGap,
        stretchEndBelow = true,
        start = {
            // The group of words carries the name for screen readers.
            Row(
                modifier = Modifier.heightIn(min = 32.dp).clearAndSetSemantics {},
                horizontalArrangement = Arrangement.spacedBy(FilterNameGap),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                CrossedIcon(
                    icon = icon,
                    crossedOut = state == TriState.ENABLED_NOT,
                    tint = if (state == TriState.ENABLED_IS) colorScheme.primary else colorScheme.onSurfaceVariant,
                    size = FilterIconSize,
                )
                Text(
                    text = name,
                    color = if (state == TriState.ENABLED_NOT) colorScheme.onSurfaceVariant else colorScheme.onSurface,
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
        },
        end = { FilterWords(name = name, state = state, onStateChange = onStateChange) },
    )
}

@Composable
private fun FilterWords(name: String, state: TriState, onStateChange: ((TriState) -> Unit)?) {
    val colorScheme = MaterialTheme.colorScheme
    val active = state != TriState.DISABLED
    Box(Modifier.selectableGroup().semantics { contentDescription = name }) {
        if (active) {
            val track = filterTrack(colorScheme.surfaceContainer, colorScheme, isSystemInDarkTheme())
            Box(
                Modifier
                    .matchParentSize()
                    .padding(vertical = 6.dp)
                    .background(track.color, CircleShape)
                    .then(
                        if (track.bordered) {
                            Modifier.border(1.dp, colorScheme.outlineVariant, CircleShape)
                        } else {
                            Modifier
                        },
                    ),
            )
        }
        Row(Modifier.height(IntrinsicSize.Min)) {
            filterWords.forEach { (value, text) ->
                val selected = state == value
                FilterWord(
                    text = stringResource(text),
                    selected = selected,
                    onTrack = active,
                    enabled = onStateChange != null,
                    onClick = { if (!selected) onStateChange?.invoke(value) },
                    modifier = Modifier.weight(1f).fillMaxHeight(),
                )
            }
        }
    }
}

@Composable
private fun FilterWord(
    text: String,
    selected: Boolean,
    onTrack: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier,
) {
    val colorScheme = MaterialTheme.colorScheme
    val interactionSource = remember { MutableInteractionSource() }
    val border = focusedBorder(interactionSource)
    Box(
        modifier = modifier
            .widthIn(min = 48.dp)
            .heightIn(min = 48.dp)
            .selectable(
                selected = selected,
                interactionSource = interactionSource,
                indication = null,
                enabled = enabled,
                role = Role.RadioButton,
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        // The clip shapes the key and the ripple only, so the whole rectangle takes touch.
        Box(
            Modifier
                .matchParentSize()
                .padding(vertical = 6.dp)
                .clip(CircleShape)
                .background(if (selected && onTrack) colorScheme.secondaryContainer else Color.Transparent)
                .then(border?.let { Modifier.border(it, CircleShape) } ?: Modifier)
                .indication(interactionSource, LocalIndication.current),
        )
        Text(
            text = text,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            color = when {
                selected && onTrack -> colorScheme.onSecondaryContainer
                selected -> colorScheme.onSurface
                else -> colorScheme.onSurfaceVariant
            },
            textAlign = TextAlign.Center,
            style = MaterialTheme.typography.labelLarge,
        )
    }
}

@Composable
private fun FilterRow3States(fontScale: Float) {
    TachiyomiPreviewTheme {
        val density = LocalDensity.current
        CompositionLocalProvider(LocalDensity provides Density(density.density * 320f / 411, fontScale)) {
            Surface(color = MaterialTheme.colorScheme.surfaceContainer) {
                Column(Modifier.padding(vertical = 8.dp)) {
                    FilterRow3(
                        icon = Icons.Outlined.Visibility,
                        name = stringResource(MR.strings.action_filter_unread),
                        state = TriState.DISABLED,
                        onStateChange = {},
                    )
                    FilterRow3(
                        icon = Icons.Outlined.PlayArrow,
                        name = stringResource(MR.strings.label_started),
                        state = TriState.ENABLED_IS,
                        onStateChange = {},
                    )
                    FilterRow3(
                        icon = Icons.Outlined.DoneAll,
                        name = stringResource(MR.strings.completed),
                        state = TriState.ENABLED_NOT,
                        onStateChange = {},
                    )
                    FilterRow3(
                        icon = Icons.Outlined.FileDownload,
                        name = stringResource(MR.strings.label_downloaded),
                        state = TriState.ENABLED_IS,
                        onStateChange = null,
                    )
                }
            }
        }
    }
}

@PreviewLightDark
@Composable
private fun FilterRow3StatesPreview() {
    FilterRow3States(fontScale = 1f)
}

@PreviewLightDark
@Composable
private fun FilterRow3StatesLargeTextPreview() {
    FilterRow3States(fontScale = 1.3f)
}

@Composable
internal fun SettingsSectionLabel(text: String) {
    Text(
        text = text,
        modifier = Modifier
            .padding(horizontal = 24.dp)
            .clearAndSetSemantics {},
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

@Composable
internal fun SideOrBelowRow(
    minStartWidth: Dp,
    forceBelow: Boolean,
    modifier: Modifier = Modifier,
    belowIndent: Dp = 0.dp,
    stretchEndBelow: Boolean = false,
    start: @Composable () -> Unit,
    end: @Composable () -> Unit,
) {
    Layout(
        content = {
            start()
            end()
        },
        modifier = modifier,
    ) { measurables, constraints ->
        val startMeasurable = measurables[0]
        val endMeasurable = measurables[1]
        val gapPx = 12.dp.toPx()
        val maxWidth = constraints.maxWidth
        val endIntrinsicWidth = endMeasurable.maxIntrinsicWidth(constraints.maxHeight)
        val below = forceBelow ||
            (maxWidth != Constraints.Infinity && maxWidth - endIntrinsicWidth - gapPx < minStartWidth.toPx())

        if (!below) {
            // Weighted children fill the max width, so hold the end at the width it asks for.
            val endPlaceable = endMeasurable.measure(
                constraints.copy(
                    minWidth = 0,
                    minHeight = 0,
                    maxWidth = endIntrinsicWidth.coerceAtMost(constraints.maxWidth),
                ),
            )
            val remaining = (maxWidth - endPlaceable.width - gapPx).toInt().coerceAtLeast(0)
            val startPlaceable = startMeasurable.measure(
                constraints.copy(minWidth = 0, minHeight = 0, maxWidth = remaining),
            )
            val width = if (maxWidth == Constraints.Infinity) {
                startPlaceable.width + gapPx.toInt() + endPlaceable.width
            } else {
                maxWidth
            }
            val height = maxOf(startPlaceable.height, endPlaceable.height)
            layout(width, height) {
                startPlaceable.placeRelative(0, (height - startPlaceable.height) / 2)
                endPlaceable.placeRelative(width - endPlaceable.width, (height - endPlaceable.height) / 2)
            }
        } else {
            val indent = belowIndent.roundToPx()
            val endMax = if (maxWidth == Constraints.Infinity) maxWidth else (maxWidth - indent).coerceAtLeast(0)
            val stretch = stretchEndBelow && endMax != Constraints.Infinity
            val startPlaceable = startMeasurable.measure(constraints.copy(minWidth = 0, minHeight = 0))
            val endPlaceable = endMeasurable.measure(
                constraints.copy(minWidth = if (stretch) endMax else 0, minHeight = 0, maxWidth = endMax),
            )
            val width = if (maxWidth == Constraints.Infinity) {
                maxOf(startPlaceable.width, indent + endPlaceable.width)
            } else {
                maxWidth
            }
            layout(width, startPlaceable.height + endPlaceable.height) {
                startPlaceable.placeRelative(0, 0)
                endPlaceable.placeRelative(if (stretch) indent else width - endPlaceable.width, startPlaceable.height)
            }
        }
    }
}

@Composable
private fun focusBorder() = BorderStroke(2.dp, MaterialTheme.colorScheme.primary)

@Composable
internal fun focusedBorder(interactionSource: InteractionSource): BorderStroke? {
    val focused by interactionSource.collectIsFocusedAsState()
    return if (focused) focusBorder() else null
}

@Composable
internal fun Modifier.focusRing(shape: Shape): Modifier {
    var focused by remember { mutableStateOf(false) }
    val primary = MaterialTheme.colorScheme.primary
    return this
        .onFocusChanged { focused = it.isFocused }
        .then(if (focused) Modifier.border(2.dp, primary, shape) else Modifier)
}
