package eu.kanade.presentation.more.settings.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import eu.kanade.presentation.components.focusRing
import eu.kanade.presentation.more.settings.widget.PrefsHorizontalPadding
import eu.kanade.presentation.more.settings.widget.PrefsVerticalPadding
import eu.kanade.presentation.more.settings.widget.TitleFontSize
import eu.kanade.presentation.theme.TachiyomiPreviewTheme

/** The page puts `Modifier.selectableGroup()` on the list. */
@Composable
fun CheckMarkRow(
    title: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
) {
    Row(
        modifier = modifier
            .heightIn(min = 56.dp)
            .focusRing(RoundedCornerShape(24.dp))
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
            .fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(vertical = PrefsVerticalPadding),
        ) {
            Text(
                text = title,
                modifier = Modifier.padding(horizontal = PrefsHorizontalPadding),
                color = MaterialTheme.colorScheme.onSurface,
                style = MaterialTheme.typography.titleLarge,
                fontSize = TitleFontSize,
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    modifier = Modifier.padding(horizontal = PrefsHorizontalPadding),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodySmall,
                    maxLines = 10,
                )
            }
        }
        val markSlot = Modifier
            .padding(end = PrefsHorizontalPadding)
            .size(24.dp)
        if (selected) {
            Icon(
                imageVector = Icons.Outlined.Check,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurface,
                modifier = markSlot,
            )
        } else {
            Spacer(markSlot)
        }
    }
}

@Composable
private fun CheckMarkRowSample() {
    Column(modifier = Modifier.selectableGroup()) {
        CheckMarkRow(title = "Compact grid", selected = true, onClick = {})
        CheckMarkRow(title = "List", selected = false, onClick = {}, subtitle = "One entry on each line")
        CheckMarkRow(title = "Comfortable grid with the title below each cover", selected = false, onClick = {})
    }
}

@PreviewLightDark
@Composable
private fun CheckMarkRowPreview() {
    TachiyomiPreviewTheme {
        Surface {
            Column { CheckMarkRowSample() }
        }
    }
}

@PreviewLightDark
@Composable
private fun CheckMarkRowLargeTextPreview() {
    TachiyomiPreviewTheme {
        CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, 2f)) {
            Surface {
                Column(modifier = Modifier.width(320.dp)) { CheckMarkRowSample() }
            }
        }
    }
}
