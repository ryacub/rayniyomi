package eu.kanade.presentation.more.settings.widget

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import eu.kanade.presentation.more.settings.LocalNewSettingsLook
import eu.kanade.presentation.theme.accentTextOn

@Composable
fun PreferenceGroupHeader(title: String) {
    val newLook = LocalNewSettingsLook.current
    val colorScheme = MaterialTheme.colorScheme
    Box(
        contentAlignment = Alignment.CenterStart,
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 8.dp, top = 14.dp),
    ) {
        Text(
            text = title,
            color = if (newLook) {
                colorScheme.accentTextOn(colorScheme.background, primaryShare = 1f)
            } else {
                colorScheme.secondary
            },
            modifier = Modifier
                .padding(horizontal = PrefsHorizontalPadding)
                .then(if (newLook) Modifier.semantics { heading() } else Modifier),
            style = if (newLook) MaterialTheme.typography.titleSmall else MaterialTheme.typography.bodyMedium,
        )
    }
}
