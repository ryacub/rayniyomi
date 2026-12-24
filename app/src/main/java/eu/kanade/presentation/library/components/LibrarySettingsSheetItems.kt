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
import eu.kanade.domain.ui.model.AppTheme
import eu.kanade.presentation.theme.TachiyomiPreviewTheme
import eu.kanade.presentation.theme.pairedColorOrNull
import eu.kanade.presentation.updates.stateLabel
import tachiyomi.core.common.preference.TriState
import tachiyomi.domain.library.model.LibraryDisplayMode
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.components.BaseSortItem
import tachiyomi.presentation.core.components.SettingsChipRow
import tachiyomi.presentation.core.components.SettingsItemsPaddings
import tachiyomi.presentation.core.components.SortItem
import tachiyomi.presentation.core.components.TriStateItem
import tachiyomi.presentation.core.components.material.DISABLED_ALPHA
import tachiyomi.presentation.core.components.material.padding
import tachiyomi.presentation.core.i18n.stringResource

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
                tint = pairedColorOrNull(
                    fill = MaterialTheme.colorScheme.secondaryContainer,
                    paired = MaterialTheme.colorScheme.onSecondaryContainer,
                ) ?: MaterialTheme.colorScheme.primary,
            )
        } else {
            Spacer(modifier = Modifier.size(24.dp))
        }
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = if (active) {
                MaterialTheme.colorScheme.onSecondaryContainer
            } else {
                MaterialTheme.colorScheme.onSurface
            },
        )
    }
}

@Composable
internal fun LibrarySettingsHint(
    text: String?,
    onReset: (() -> Unit)? = null,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(
                start = SettingsItemsPaddings.Horizontal,
                end = if (onReset != null) 12.dp else SettingsItemsPaddings.Horizontal,
                top = if (onReset != null) 0.dp else 8.dp,
                bottom = if (onReset != null) 0.dp else 4.dp,
            ),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = text.orEmpty(),
            modifier = Modifier.weight(1f),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.bodySmall,
        )
        if (onReset != null) {
            TextButton(onClick = onReset) {
                Text(stringResource(MR.strings.action_reset))
            }
        }
    }
}

/** Display mode chips, laid out like the old dialog: sized to their label and wrapping onto the next line. */
@Composable
internal fun LibraryDisplayModeChips(
    modes: List<Pair<StringResource, LibraryDisplayMode>>,
    selected: LibraryDisplayMode,
    onSelect: (LibraryDisplayMode) -> Unit,
) {
    SettingsChipRow(MR.strings.action_display_mode) {
        modes.forEach { (titleRes, mode) ->
            FilterChip(
                selected = selected == mode,
                onClick = { onSelect(mode) },
                label = { Text(stringResource(titleRes)) },
            )
        }
    }
}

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
            LibraryDisplayModeChips(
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

@Composable
private fun SortRowsPreview(appTheme: AppTheme) {
    TachiyomiPreviewTheme(appTheme = appTheme) {
        Column(modifier = Modifier.background(MaterialTheme.colorScheme.surfaceContainer)) {
            LibrarySortRow(label = "Alphabetically", sortDescending = false, onClick = {})
            LibrarySortRow(label = "Date added", sortDescending = null, onClick = {})
        }
    }
}

@PreviewLightDark
@Composable
private fun LibrarySortRowDoomPreview() = SortRowsPreview(AppTheme.DOOM)

@PreviewLightDark
@Composable
private fun LibrarySortRowMatrixPreview() = SortRowsPreview(AppTheme.MATRIX)
