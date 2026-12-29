package eu.kanade.presentation.components

import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.triStateToggleable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TriStateCheckbox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import eu.kanade.presentation.theme.TachiyomiPreviewTheme
import tachiyomi.i18n.MR
import tachiyomi.i18n.aniyomi.AYMR
import tachiyomi.presentation.core.components.material.DISABLED_ALPHA
import tachiyomi.presentation.core.i18n.stringResource

internal data class FilterCheckText(val name: String, val detail: String? = null)

/** A null [onClick] locks the row. [otherTexts] are the texts that a tap can show, so the height stays. */
@Composable
internal fun FilterCheckRow(
    icon: ImageVector,
    text: FilterCheckText,
    box: ToggleableState,
    otherTexts: List<FilterCheckText>,
    onClick: (() -> Unit)?,
) {
    val colorScheme = MaterialTheme.colorScheme
    val interactionSource = remember { MutableInteractionSource() }
    val locked = onClick == null
    val off = box == ToggleableState.Off
    val stateName = stringResource(if (off) MR.strings.off else MR.strings.on)
    val border = focusedBorder(interactionSource)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(if (border != null) Modifier.border(border, RectangleShape) else Modifier)
            .triStateToggleable(
                state = box,
                enabled = !locked,
                role = Role.Checkbox,
                interactionSource = interactionSource,
                indication = LocalIndication.current,
                onClick = onClick ?: {},
            )
            .semantics { if (box != ToggleableState.Indeterminate) stateDescription = stateName }
            .heightIn(min = 50.dp)
            .padding(start = 24.dp, end = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (!off && !locked) colorScheme.primary else colorScheme.onSurfaceVariant,
            modifier = Modifier.size(20.dp),
        )
        Spacer(Modifier.width(16.dp))
        TallestText(text, otherTexts, Modifier.weight(1f).padding(vertical = 7.dp))
        Spacer(Modifier.width(12.dp))
        Box(Modifier.width(48.dp), contentAlignment = Alignment.Center) {
            TriStateCheckbox(
                state = box,
                onClick = null,
                modifier = if (locked) Modifier.alpha(DISABLED_ALPHA) else Modifier,
                colors = CheckboxDefaults.colors(
                    checkedColor = colorScheme.primary,
                    checkmarkColor = colorScheme.onPrimary,
                    uncheckedColor = colorScheme.onSurfaceVariant,
                ),
            )
        }
    }
}

/** Draws [text] in a space as high as the tallest of [text] and [otherTexts]. */
@Composable
private fun TallestText(text: FilterCheckText, otherTexts: List<FilterCheckText>, modifier: Modifier) {
    Layout(
        content = {
            FilterCheckTextColumn(text)
            otherTexts.forEach { FilterCheckTextColumn(it, Modifier.clearAndSetSemantics {}) }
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

/** [textModifier] goes on each text, because clearing the column keeps its texts in the unmerged tree. */
@Composable
private fun FilterCheckTextColumn(text: FilterCheckText, textModifier: Modifier = Modifier) {
    Column {
        Text(
            text = text.name,
            modifier = textModifier,
            color = MaterialTheme.colorScheme.onSurface,
            fontWeight = FontWeight.Medium,
            style = MaterialTheme.typography.bodyMedium,
        )
        if (text.detail != null) {
            Text(
                text = text.detail,
                modifier = textModifier,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodySmall,
            )
        }
    }
}

@PreviewLightDark
@Composable
private fun FilterCheckRowStatesPreview() {
    TachiyomiPreviewTheme {
        Surface(color = MaterialTheme.colorScheme.surfaceContainer) {
            val unread = stringResource(MR.strings.action_filter_unread)
            val read = stringResource(MR.strings.label_read_chapters)
            Column(Modifier.padding(vertical = 8.dp)) {
                FilterCheckRow(
                    icon = Icons.Outlined.Visibility,
                    text = FilterCheckText(unread),
                    box = ToggleableState.Off,
                    otherTexts = emptyList(),
                    onClick = {},
                )
                FilterCheckRow(
                    icon = Icons.Outlined.Visibility,
                    text = FilterCheckText(unread, stringResource(AYMR.strings.library_sheet_tap_again, read)),
                    box = ToggleableState.On,
                    otherTexts = emptyList(),
                    onClick = {},
                )
                FilterCheckRow(
                    icon = Icons.Outlined.Visibility,
                    text = FilterCheckText(read, stringResource(AYMR.strings.library_sheet_tap_again_off)),
                    box = ToggleableState.On,
                    otherTexts = emptyList(),
                    onClick = {},
                )
                FilterCheckRow(
                    icon = Icons.Outlined.Lock,
                    text = FilterCheckText(
                        stringResource(MR.strings.label_downloaded),
                        stringResource(AYMR.strings.library_sheet_downloaded_locked),
                    ),
                    box = ToggleableState.On,
                    otherTexts = emptyList(),
                    onClick = null,
                )
            }
        }
    }
}
