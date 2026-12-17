package eu.kanade.presentation.library.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.rounded.CheckBox
import androidx.compose.material.icons.rounded.CheckBoxOutlineBlank
import androidx.compose.material.icons.rounded.DisabledByDefault
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import dev.icerock.moko.resources.StringResource
import eu.kanade.presentation.theme.TachiyomiPreviewTheme
import eu.kanade.presentation.updates.stateLabel
import tachiyomi.core.common.preference.TriState
import tachiyomi.domain.library.model.LibraryDisplayMode
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.components.BaseSortItem
import tachiyomi.presentation.core.components.SettingsItemsPaddings
import tachiyomi.presentation.core.components.SortItem
import tachiyomi.presentation.core.components.TriStateItem
import tachiyomi.presentation.core.components.material.DISABLED_ALPHA
import tachiyomi.presentation.core.components.material.padding
import tachiyomi.presentation.core.i18n.stringResource

/**
 * Rows of the library Filter, Sort and Display sheets shown behind "Use new interface".
 * The old [tachiyomi.presentation.core.components.TriStateItem] and
 * [tachiyomi.presentation.core.components.SortItem] stay as they are for the old dialogs.
 */

/** Tri-state filter row with a trailing Included / Excluded badge. */
@Composable
internal fun LibraryTriStateRow(
    label: String,
    state: TriState,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    val stateAlpha = if (enabled) 1f else DISABLED_ALPHA
    val stateText = state.stateLabel()
    Row(
        modifier = Modifier
            .clickable(enabled = enabled, role = Role.Checkbox, onClick = onClick)
            .semantics(mergeDescendants = true) { stateDescription = stateText }
            .fillMaxWidth()
            .padding(
                horizontal = SettingsItemsPaddings.Horizontal,
                vertical = SettingsItemsPaddings.Vertical,
            ),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(MaterialTheme.padding.large),
    ) {
        Icon(
            imageVector = when (state) {
                TriState.DISABLED -> Icons.Rounded.CheckBoxOutlineBlank
                TriState.ENABLED_IS -> Icons.Rounded.CheckBox
                TriState.ENABLED_NOT -> Icons.Rounded.DisabledByDefault
            },
            contentDescription = null,
            tint = if (!enabled || state == TriState.DISABLED) {
                MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = stateAlpha)
            } else {
                MaterialTheme.colorScheme.primary
            },
        )
        Text(
            text = label,
            modifier = Modifier.weight(1f),
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = stateAlpha),
            style = MaterialTheme.typography.bodyMedium,
        )
        when (state) {
            TriState.DISABLED -> Unit
            TriState.ENABLED_IS -> StateBadge(stringResource(MR.strings.updates_filter_state_included))
            TriState.ENABLED_NOT -> StateBadge(stringResource(MR.strings.updates_filter_state_excluded))
        }
    }
}

@Composable
private fun StateBadge(text: String) {
    Text(
        text = text,
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(MaterialTheme.colorScheme.secondaryContainer)
            .padding(horizontal = 10.dp, vertical = 2.dp),
        color = MaterialTheme.colorScheme.onSecondaryContainer,
        style = MaterialTheme.typography.labelSmall,
    )
}

/** Sort row. The active option is highlighted and exposed as selected. */
@Composable
internal fun LibrarySortRow(
    label: String,
    sortDescending: Boolean?,
    onClick: () -> Unit,
) {
    LibrarySortRow(
        label = label,
        icon = when (sortDescending) {
            true -> Icons.Default.ArrowDownward
            false -> Icons.Default.ArrowUpward
            null -> null
        },
        onClick = onClick,
    )
}

/** Sort row with a custom icon, such as the Random option. A row with an icon is the active one. */
@Composable
internal fun LibrarySortRow(
    label: String,
    icon: ImageVector?,
    onClick: () -> Unit,
) {
    val active = icon != null
    Row(
        modifier = Modifier
            .padding(horizontal = 12.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(if (active) MaterialTheme.colorScheme.secondaryContainer else Color.Transparent)
            .clickable(onClick = onClick)
            .semantics(mergeDescendants = true) { selected = active }
            .fillMaxWidth()
            .padding(
                horizontal = SettingsItemsPaddings.Horizontal - 12.dp,
                vertical = SettingsItemsPaddings.Vertical,
            ),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(24.dp),
    ) {
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
            )
        } else {
            Spacer(modifier = Modifier.size(24.dp))
        }
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
        )
    }
}

/** Hint line with a Reset button on the same row. */
@Composable
internal fun LibrarySettingsHint(
    text: String?,
    onReset: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = SettingsItemsPaddings.Horizontal, end = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = text.orEmpty(),
            modifier = Modifier.weight(1f),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.bodySmall,
        )
        TextButton(onClick = onReset) {
            Text(stringResource(MR.strings.action_reset))
        }
    }
}

/** Display modes in two columns. */
@Composable
internal fun LibraryDisplayModeGrid(
    modes: List<Pair<StringResource, LibraryDisplayMode>>,
    selected: LibraryDisplayMode,
    onSelect: (LibraryDisplayMode) -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = SettingsItemsPaddings.Horizontal, vertical = SettingsItemsPaddings.Vertical),
        verticalArrangement = Arrangement.spacedBy(MaterialTheme.padding.small),
    ) {
        modes.chunked(2).forEach { rowModes ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(MaterialTheme.padding.small),
            ) {
                rowModes.forEach { (titleRes, mode) ->
                    FilterChip(
                        modifier = Modifier.weight(1f),
                        selected = selected == mode,
                        onClick = { onSelect(mode) },
                        label = { Text(stringResource(titleRes)) },
                    )
                }
                if (rowModes.size == 1) Spacer(modifier = Modifier.weight(1f))
            }
        }
    }
}

/** Filter row of the new sheet, or the old [TriStateItem] when [newUi] is off. */
@Composable
internal fun LibraryFilterRow(
    newUi: Boolean,
    label: String,
    state: TriState,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    if (newUi) {
        LibraryTriStateRow(label = label, state = state, enabled = enabled, onClick = onClick)
    } else {
        TriStateItem(label = label, state = state, enabled = enabled, onClick = { onClick() })
    }
}

/** Sort row of the new sheet, or the old [SortItem] when [newUi] is off. */
@Composable
internal fun LibrarySortOption(
    newUi: Boolean,
    label: String,
    sortDescending: Boolean?,
    onClick: () -> Unit,
) {
    if (newUi) {
        LibrarySortRow(label = label, sortDescending = sortDescending, onClick = onClick)
    } else {
        SortItem(label = label, sortDescending = sortDescending, onClick = onClick)
    }
}

/** Random sort row with the refresh icon while active. */
@Composable
internal fun LibraryRandomSortOption(
    newUi: Boolean,
    label: String,
    active: Boolean,
    onClick: () -> Unit,
) {
    val icon = Icons.Default.Refresh.takeIf { active }
    if (newUi) {
        LibrarySortRow(label = label, icon = icon, onClick = onClick)
    } else {
        BaseSortItem(label = label, icon = icon, onClick = onClick)
    }
}

@PreviewLightDark
@Composable
private fun LibrarySettingsSheetRowsPreview() {
    TachiyomiPreviewTheme {
        Column(modifier = Modifier.background(MaterialTheme.colorScheme.surfaceContainer)) {
            LibrarySettingsHint(text = "Tap to include, tap again to exclude", onReset = {})
            LibraryTriStateRow(label = "Downloaded", state = TriState.ENABLED_IS, onClick = {})
            LibraryTriStateRow(label = "Started", state = TriState.ENABLED_NOT, onClick = {})
            LibraryTriStateRow(label = "Completed", state = TriState.DISABLED, onClick = {})
            LibrarySortRow(label = "Alphabetically", sortDescending = false, onClick = {})
            LibrarySortRow(label = "Date added", sortDescending = null, onClick = {})
            LibraryDisplayModeGrid(
                modes = listOf(
                    MR.strings.action_display_grid to LibraryDisplayMode.CompactGrid,
                    MR.strings.action_display_comfortable_grid to LibraryDisplayMode.ComfortableGrid,
                    MR.strings.action_display_cover_only_grid to LibraryDisplayMode.CoverOnlyGrid,
                    MR.strings.action_display_list to LibraryDisplayMode.List,
                ),
                selected = LibraryDisplayMode.CompactGrid,
                onSelect = {},
            )
        }
    }
}
