package eu.kanade.presentation.browse

import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SelectableChipColors
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

internal enum class BrowseChipKind { CHOICE, TOGGLE }

@Composable
internal fun browseChipColors(kind: BrowseChipKind): SelectableChipColors {
    val colors = MaterialTheme.colorScheme
    return FilterChipDefaults.filterChipColors(
        containerColor = if (kind == BrowseChipKind.TOGGLE) colors.surfaceContainerHighest else Color.Transparent,
        labelColor = colors.onSurfaceVariant,
        iconColor = colors.onSurfaceVariant,
        selectedContainerColor = colors.secondaryContainer,
        selectedLabelColor = colors.onSecondaryContainer,
        selectedLeadingIconColor = colors.onSecondaryContainer,
    )
}

@Composable
internal fun BrowseRedesignChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    kind: BrowseChipKind = BrowseChipKind.CHOICE,
) {
    val colors = MaterialTheme.colorScheme
    val leadingIcon = icon ?: Icons.Outlined.Check.takeIf { selected }
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = { Text(text = label, fontSize = 14.sp) },
        leadingIcon = if (leadingIcon != null) {
            {
                Icon(
                    imageVector = leadingIcon,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
            }
        } else {
            null
        },
        shape = CircleShape,
        colors = browseChipColors(kind),
        border = if (!selected && kind == BrowseChipKind.CHOICE) {
            null
        } else {
            FilterChipDefaults.filterChipBorder(
                enabled = true,
                selected = selected,
                borderColor = colors.outlineVariant,
                selectedBorderColor = colors.secondaryContainer,
            )
        },
        modifier = modifier.height(32.dp),
    )
}
