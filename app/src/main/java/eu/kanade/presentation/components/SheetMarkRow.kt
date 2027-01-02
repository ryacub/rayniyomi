package eu.kanade.presentation.components

import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.selection.triStateToggleable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.FileDownload
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.KeyboardArrowUp
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Remove
import androidx.compose.material.icons.outlined.SortByAlpha
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.text
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import eu.kanade.presentation.theme.TachiyomiPreviewTheme
import tachiyomi.core.common.preference.TriState
import tachiyomi.i18n.MR
import tachiyomi.i18n.aniyomi.AYMR
import tachiyomi.presentation.core.components.material.DISABLED_ALPHA
import tachiyomi.presentation.core.i18n.stringResource
import androidx.compose.ui.semantics.onClick as semanticsOnClick

internal val SheetRowGap = 3.dp

internal data class SheetRowText(
    val name: String,
    val detail: String? = null,
    val spokenDetail: String? = detail,
)

internal data class SheetRowIcon(val image: ImageVector, val crossedOut: Boolean = false)

internal sealed interface SheetRowMark {
    data object None : SheetRowMark
    data object Check : SheetRowMark
    data object Dash : SheetRowMark
    data class Switch(val checked: Boolean) : SheetRowMark
    data class Arrow(val value: String, val expanded: Boolean = false) : SheetRowMark
    data class Clear(val value: String) : SheetRowMark
}

@Composable
internal fun SheetMarkRow(
    text: SheetRowText,
    mark: SheetRowMark,
    chosen: Boolean,
    interactionSource: MutableInteractionSource,
    action: Modifier,
    icon: SheetRowIcon? = null,
    enabled: Boolean = true,
    otherTexts: List<SheetRowText> = emptyList(),
) {
    val colorScheme = MaterialTheme.colorScheme
    val nameColor = if (chosen) colorScheme.onSecondaryContainer else colorScheme.onSurface
    val detailColor = if (chosen) colorScheme.onSecondaryContainer else colorScheme.onSurfaceVariant
    val markTint = when {
        chosen -> colorScheme.onSecondaryContainer
        !enabled -> colorScheme.onSurface.copy(alpha = DISABLED_ALPHA)
        else -> colorScheme.onSurfaceVariant
    }
    PillBox(
        interactionSource = interactionSource,
        filled = chosen,
        action = action,
        modifier = Modifier.fillMaxWidth(),
        minHeight = 48.dp,
        horizontalPadding = 12.dp,
        inset = 12.dp,
    ) {
        if (icon != null) {
            CrossedIcon(
                icon = icon.image,
                crossedOut = icon.crossedOut,
                tint = detailColor,
                size = 20.dp,
            )
        }
        TallestText(
            text = text,
            otherTexts = otherTexts,
            nameColor = nameColor,
            detailColor = detailColor,
            modifier = Modifier
                .weight(1f)
                .padding(start = if (icon != null) 8.dp else 0.dp, end = 4.dp),
        )
        when (mark) {
            SheetRowMark.None -> Box(Modifier.size(24.dp))
            SheetRowMark.Check -> Box(Modifier.size(24.dp), contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.Outlined.Check,
                    contentDescription = null,
                    tint = markTint,
                    modifier = Modifier.size(24.dp),
                )
            }
            SheetRowMark.Dash -> Box(Modifier.size(24.dp), contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.Outlined.Remove,
                    contentDescription = null,
                    tint = markTint,
                    modifier = Modifier.size(24.dp),
                )
            }
            is SheetRowMark.Switch -> Switch(checked = mark.checked, onCheckedChange = null)
            is SheetRowMark.Arrow -> Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = mark.value,
                    color = detailColor,
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.widthIn(max = 120.dp),
                )
                Icon(
                    imageVector = if (mark.expanded) {
                        Icons.Outlined.KeyboardArrowUp
                    } else {
                        Icons.Outlined.KeyboardArrowDown
                    },
                    contentDescription = null,
                    tint = detailColor,
                    modifier = Modifier.size(24.dp),
                )
            }
            is SheetRowMark.Clear -> Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = mark.value,
                    color = detailColor,
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.widthIn(max = 120.dp),
                )
                Box(Modifier.size(24.dp))
            }
        }
    }
}

@Composable
internal fun SheetCheckRow(
    icon: SheetRowIcon?,
    text: SheetRowText,
    state: ToggleableState,
    otherTexts: List<SheetRowText>,
    onClick: (() -> Unit)?,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val locked = onClick == null
    val stateName = if (state == ToggleableState.Indeterminate) {
        null
    } else {
        stringResource(if (state == ToggleableState.Off) MR.strings.off else MR.strings.on)
    }
    val action = Modifier
        .triStateToggleable(
            state = state,
            enabled = !locked,
            role = Role.Checkbox,
            interactionSource = interactionSource,
            indication = null,
            onClick = onClick ?: {},
        )
        .semantics {
            if (stateName != null) stateDescription = stateName
        }
    SheetMarkRow(
        text = text,
        mark = when (state) {
            ToggleableState.Off -> SheetRowMark.None
            ToggleableState.On -> SheetRowMark.Check
            ToggleableState.Indeterminate -> SheetRowMark.Dash
        },
        chosen = state != ToggleableState.Off && !locked,
        interactionSource = interactionSource,
        action = action,
        icon = icon,
        enabled = !locked,
        otherTexts = otherTexts,
    )
}

@Composable
internal fun SheetChoiceRow(
    icon: SheetRowIcon?,
    text: SheetRowText,
    chosen: Boolean,
    otherTexts: List<SheetRowText>,
    actionLabel: String?,
    onClick: () -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val action = Modifier
        .selectable(
            selected = chosen,
            interactionSource = interactionSource,
            indication = null,
            role = if (actionLabel == null) Role.RadioButton else null,
            onClick = onClick,
        )
        .then(
            if (chosen && actionLabel != null) {
                Modifier.semantics { semanticsOnClick(label = actionLabel, action = null) }
            } else {
                Modifier
            },
        )
    SheetMarkRow(
        text = text,
        mark = if (chosen) SheetRowMark.Check else SheetRowMark.None,
        chosen = chosen,
        interactionSource = interactionSource,
        action = action,
        icon = icon,
        otherTexts = otherTexts,
    )
}

@Composable
internal fun SheetFilterRow(
    icon: SheetRowIcon?,
    offName: String,
    onName: String,
    oppositeName: String,
    state: TriState,
    onClick: () -> Unit,
    oppositeIcon: SheetRowIcon? = null,
) {
    val off = SheetRowText(offName)
    val on = SheetRowText(onName, detail = stringResource(AYMR.strings.library_sheet_tap_again, oppositeName))
    val opposite = SheetRowText(
        oppositeName,
        detail = stringResource(AYMR.strings.library_sheet_tap_again_off),
    )
    val text = when (state) {
        TriState.ENABLED_IS -> on
        TriState.ENABLED_NOT -> opposite
        TriState.DISABLED -> off
    }
    val shownIcon = if (state == TriState.ENABLED_NOT) oppositeIcon ?: icon else icon
    SheetCheckRow(
        icon = shownIcon,
        text = text,
        state = if (state == TriState.DISABLED) ToggleableState.Off else ToggleableState.On,
        otherTexts = listOf(off, on, opposite) - text,
        onClick = onClick,
    )
}

@Composable
internal fun SheetToggleRow(icon: SheetRowIcon?, name: String, checked: Boolean, onToggle: () -> Unit) {
    val interactionSource = remember { MutableInteractionSource() }
    val action = Modifier.toggleable(
        value = checked,
        interactionSource = interactionSource,
        indication = null,
        role = Role.Switch,
    ) { onToggle() }
    SheetMarkRow(
        text = SheetRowText(name),
        mark = SheetRowMark.Switch(checked),
        chosen = false,
        interactionSource = interactionSource,
        action = action,
        icon = icon,
    )
}

/** Draws [text] in a space as high as the tallest of [text] and [otherTexts]. */
@Composable
private fun TallestText(
    text: SheetRowText,
    otherTexts: List<SheetRowText>,
    nameColor: Color,
    detailColor: Color,
    modifier: Modifier,
) {
    Layout(
        content = {
            SheetRowTextColumn(text, nameColor, detailColor)
            otherTexts.forEach {
                SheetRowTextColumn(it, nameColor, detailColor, hidden = true)
            }
        },
        modifier = modifier,
    ) { measurables, constraints ->
        val placeables = measurables.map { it.measure(constraints.copy(minHeight = 0)) }
        val shown = placeables.first()
        val height = maxOf(placeables.maxOf { it.height }, constraints.minHeight)
        layout(constraints.maxWidth, height) {
            shown.placeRelative(0, (height - shown.height) / 2)
        }
    }
}

/** A hidden column clears each text, because clearing the column keeps its texts in the unmerged tree. */
@Composable
private fun SheetRowTextColumn(
    text: SheetRowText,
    nameColor: Color,
    detailColor: Color,
    hidden: Boolean = false,
) {
    val textModifier = if (hidden) Modifier.clearAndSetSemantics {} else Modifier
    Column {
        Text(
            text = text.name,
            modifier = textModifier,
            color = nameColor,
            fontWeight = FontWeight.Medium,
            style = MaterialTheme.typography.bodyMedium,
        )
        val detail = text.detail
        if (detail != null) {
            val shownDetail = @Composable {
                Text(
                    text = detail,
                    modifier = textModifier,
                    color = detailColor,
                    style = MaterialTheme.typography.bodySmall,
                )
            }
            if (!hidden && text.spokenDetail != detail) {
                Box(
                    Modifier.clearAndSetSemantics {
                        text.spokenDetail?.let { this.text = AnnotatedString(it) }
                    },
                ) {
                    shownDetail()
                }
            } else {
                shownDetail()
            }
        }
    }
}

@PreviewLightDark
@Composable
private fun SheetRowStatesPreview() {
    TachiyomiPreviewTheme {
        Surface(color = MaterialTheme.colorScheme.surfaceContainer) {
            val unread = stringResource(MR.strings.action_filter_unread)
            val read = stringResource(MR.strings.label_read_chapters)
            Column(verticalArrangement = Arrangement.spacedBy(SheetRowGap)) {
                SheetCheckRow(
                    icon = SheetRowIcon(Icons.Outlined.VisibilityOff),
                    text = SheetRowText(unread),
                    state = ToggleableState.Off,
                    otherTexts = emptyList(),
                    onClick = {},
                )
                SheetCheckRow(
                    icon = SheetRowIcon(Icons.Outlined.VisibilityOff),
                    text = SheetRowText(unread, stringResource(AYMR.strings.library_sheet_tap_again, read)),
                    state = ToggleableState.On,
                    otherTexts = emptyList(),
                    onClick = {},
                )
                SheetCheckRow(
                    icon = SheetRowIcon(Icons.Outlined.Visibility),
                    text = SheetRowText(read, stringResource(AYMR.strings.library_sheet_tap_again_off)),
                    state = ToggleableState.On,
                    otherTexts = emptyList(),
                    onClick = {},
                )
                SheetCheckRow(
                    icon = SheetRowIcon(Icons.Outlined.FileDownload, crossedOut = true),
                    text = SheetRowText(stringResource(AYMR.strings.entry_sheet_not_downloaded)),
                    state = ToggleableState.On,
                    otherTexts = emptyList(),
                    onClick = {},
                )
                SheetCheckRow(
                    icon = SheetRowIcon(Icons.Outlined.Lock),
                    text = SheetRowText(
                        stringResource(MR.strings.label_downloaded),
                        stringResource(AYMR.strings.library_sheet_downloaded_locked),
                    ),
                    state = ToggleableState.On,
                    otherTexts = emptyList(),
                    onClick = null,
                )
                SheetCheckRow(
                    icon = null,
                    text = SheetRowText(stringResource(AYMR.strings.library_sheet_custom_schedule)),
                    state = ToggleableState.Indeterminate,
                    otherTexts = emptyList(),
                    onClick = {},
                )
                SheetToggleRow(
                    icon = SheetRowIcon(Icons.Outlined.FileDownload),
                    name = stringResource(MR.strings.label_downloaded),
                    checked = true,
                    onToggle = {},
                )
                SheetMarkRow(
                    text = SheetRowText(stringResource(AYMR.strings.all_trackers)),
                    mark = SheetRowMark.Arrow(stringResource(AYMR.strings.library_sheet_on_tracker, "AniList")),
                    chosen = false,
                    interactionSource = remember { MutableInteractionSource() },
                    action = Modifier,
                    icon = SheetRowIcon(Icons.Outlined.StarOutline),
                )
                SheetChoiceRow(
                    icon = SheetRowIcon(Icons.Outlined.SortByAlpha),
                    text = SheetRowText(
                        stringResource(AYMR.strings.entry_sheet_sort_name),
                        stringResource(
                            AYMR.strings.library_sheet_tap_to_reverse,
                            stringResource(AYMR.strings.entry_sheet_a_to_z),
                        ),
                    ),
                    chosen = true,
                    otherTexts = emptyList(),
                    actionLabel = stringResource(AYMR.strings.entry_sheet_reverse_order),
                    onClick = {},
                )
            }
        }
    }
}
