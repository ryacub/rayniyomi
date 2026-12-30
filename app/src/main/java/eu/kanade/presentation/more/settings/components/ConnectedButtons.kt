package eu.kanade.presentation.more.settings.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import eu.kanade.presentation.components.ConnectedGroup
import eu.kanade.presentation.components.SettingsSectionLabel
import kotlinx.collections.immutable.ImmutableList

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
