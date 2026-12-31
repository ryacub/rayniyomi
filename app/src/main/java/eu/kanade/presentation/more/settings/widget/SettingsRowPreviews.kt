package eu.kanade.presentation.more.settings.widget

import android.content.res.Configuration
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import eu.kanade.presentation.more.settings.LocalNewSettingsLook
import eu.kanade.presentation.theme.TachiyomiPreviewTheme

@Composable
private fun SettingsRowsSample() {
    CompositionLocalProvider(LocalNewSettingsLook provides true) {
        Column {
            PreferenceGroupHeader(title = "Display")
            TextPreferenceWidget(
                title = "Theme",
                subtitle = "Follow the system",
                icon = Icons.Outlined.Palette,
                onPreferenceClick = {},
            )
            TextPreferenceWidget(
                title = "Edit anime categories",
                subtitle = "3 categories",
                opensPage = true,
                onPreferenceClick = {},
            )
            SwitchPreferenceWidget(title = "Show the number of unseen episodes", checked = true, onCheckedChanged = {})
            TextPreferenceWidget(title = "App lock", lockedReason = "Set a screen lock on your device first")
            SwitchPreferenceWidget(
                title = "Hide notification content",
                checked = true,
                lockedReason = "Turn on app lock first",
                onCheckedChanged = {},
            )
            InfoWidget(text = "These settings apply to all categories.")
        }
    }
}

@Preview(name = "Light", widthDp = 320, heightDp = 640)
@Preview(
    name = "Dark",
    widthDp = 320,
    heightDp = 640,
    uiMode = Configuration.UI_MODE_NIGHT_YES or Configuration.UI_MODE_TYPE_NORMAL,
)
@Composable
private fun SettingsRowsPreview() {
    TachiyomiPreviewTheme {
        Surface {
            SettingsRowsSample()
        }
    }
}

@Preview(name = "Light", widthDp = 320, heightDp = 1300)
@Preview(
    name = "Dark",
    widthDp = 320,
    heightDp = 1300,
    uiMode = Configuration.UI_MODE_NIGHT_YES or Configuration.UI_MODE_TYPE_NORMAL,
)
@Composable
private fun SettingsRowsLargeTextPreview() {
    TachiyomiPreviewTheme {
        CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, 2f)) {
            Surface {
                Column(modifier = Modifier.width(320.dp)) { SettingsRowsSample() }
            }
        }
    }
}
