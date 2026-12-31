package eu.kanade.presentation.more.settings.widget

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Preview
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.tooling.preview.PreviewLightDark
import eu.kanade.presentation.more.settings.LocalNewSettingsLook
import eu.kanade.presentation.theme.TachiyomiPreviewTheme
import tachiyomi.presentation.core.components.material.DISABLED_ALPHA
import tachiyomi.presentation.core.util.secondaryItemAlpha

@Composable
fun TextPreferenceWidget(
    modifier: Modifier = Modifier,
    title: String? = null,
    subtitle: String? = null,
    icon: ImageVector? = null,
    iconTint: Color = if (LocalNewSettingsLook.current) {
        MaterialTheme.colorScheme.onSurfaceVariant
    } else {
        MaterialTheme.colorScheme.primary
    },
    widget: @Composable (() -> Unit)? = null,
    onPreferenceClick: (() -> Unit)? = null,
    enabled: Boolean = true,
    opensPage: Boolean = false,
    lockedReason: String? = null,
    toggled: Boolean? = null,
) {
    val newLook = LocalNewSettingsLook.current
    val secondLine = lockedReason?.takeIf { newLook && it.isNotBlank() } ?: subtitle
    BasePreferenceWidget(
        modifier = modifier,
        title = title,
        subcomponent = if (!secondLine.isNullOrBlank()) {
            {
                Text(
                    text = secondLine,
                    modifier = Modifier
                        .padding(horizontal = PrefsHorizontalPadding)
                        .then(
                            if (newLook) {
                                if (!enabled &&
                                    lockedReason.isNullOrBlank()
                                ) {
                                    Modifier.alpha(DISABLED_ALPHA)
                                } else {
                                    Modifier
                                }
                            } else {
                                Modifier.secondaryItemAlpha()
                            },
                        ),
                    color = if (newLook) MaterialTheme.colorScheme.onSurfaceVariant else Color.Unspecified,
                    style = MaterialTheme.typography.bodySmall,
                    maxLines = 10,
                )
            }
        } else {
            null
        },
        icon = if (icon != null) {
            {
                Icon(
                    imageVector = icon,
                    tint = iconTint,
                    contentDescription = null, // Decorative - title provides semantic meaning
                )
            }
        } else {
            null
        },
        onClick = if (enabled) onPreferenceClick else null,
        widget = widget,
        enabled = enabled,
        opensPage = opensPage,
        lockedReason = lockedReason,
        toggled = toggled,
    )
}

@PreviewLightDark
@Composable
private fun TextPreferenceWidgetPreview() {
    TachiyomiPreviewTheme {
        Surface {
            Column {
                TextPreferenceWidget(
                    title = "Text preference with icon",
                    subtitle = "Text preference summary",
                    icon = Icons.Filled.Preview,
                    onPreferenceClick = {},
                )
                TextPreferenceWidget(
                    title = "Text preference",
                    subtitle = "Text preference summary",
                    onPreferenceClick = {},
                )
                TextPreferenceWidget(
                    title = "Disabled text preference",
                    subtitle = "Text preference summary",
                    onPreferenceClick = {},
                    enabled = false,
                )
            }
        }
    }
}
