package eu.kanade.presentation.more.settings.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import eu.kanade.presentation.components.ConnectedGroup
import eu.kanade.presentation.components.SettingsSectionLabel
import eu.kanade.presentation.theme.TachiyomiPreviewTheme
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf

@Composable
fun ConnectedButtons(
    label: String,
    options: ImmutableList<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    require(options.size in 2..3)
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        SettingsSectionLabel(label, horizontalPadding = 16.dp)
        ConnectedGroup(
            description = label,
            options = options,
            selectedIndex = selectedIndex,
            onSelect = onSelect,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
        )
    }
}

@Composable
private fun ConnectedButtonsSample() {
    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        ConnectedButtons(
            label = "Display",
            options = persistentListOf("Grid", "List"),
            selectedIndex = 0,
            onSelect = {},
        )
        ConnectedButtons(
            label = "Cover size",
            options = persistentListOf("Small", "Medium", "Large"),
            selectedIndex = 1,
            onSelect = {},
        )
    }
}

@PreviewLightDark
@Composable
private fun ConnectedButtonsPreview() {
    TachiyomiPreviewTheme {
        Surface {
            Column { ConnectedButtonsSample() }
        }
    }
}

@PreviewLightDark
@Composable
private fun ConnectedButtonsLargeTextPreview() {
    TachiyomiPreviewTheme {
        CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, 2f)) {
            Surface {
                Column(modifier = Modifier.width(320.dp)) { ConnectedButtonsSample() }
            }
        }
    }
}
