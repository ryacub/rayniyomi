package eu.kanade.presentation.more.settings.components

import android.content.res.Configuration
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Label
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import eu.kanade.presentation.components.focusRing
import eu.kanade.presentation.theme.TachiyomiPreviewTheme
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.i18n.stringResource

@Immutable
data class EmptyPageAction(val label: String, val onClick: () -> Unit)

@Composable
fun EmptyPage(icon: ImageVector, text: String, modifier: Modifier = Modifier, action: EmptyPageAction? = null) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            modifier = Modifier.size(48.dp),
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = text,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.bodyLarge,
            textAlign = TextAlign.Center,
        )
        if (action != null) {
            FilledTonalButton(
                onClick = action.onClick,
                modifier = Modifier
                    .focusRing(CircleShape)
                    .padding(4.dp)
                    .heightIn(min = 48.dp),
            ) {
                Text(text = action.label, textAlign = TextAlign.Center)
            }
        }
    }
}

@Composable
fun ErrorPage(text: String, onRetry: () -> Unit, modifier: Modifier = Modifier) {
    EmptyPage(
        icon = Icons.Outlined.ErrorOutline,
        text = text,
        modifier = modifier,
        action = EmptyPageAction(stringResource(MR.strings.action_retry), onRetry),
    )
}

@Composable
private fun EmptyPageSample() {
    val page = Modifier
        .width(320.dp)
        .height(400.dp)
    Column {
        Column(modifier = page) {
            EmptyPage(
                icon = Icons.AutoMirrored.Outlined.Label,
                text = "You have no categories yet",
                action = EmptyPageAction("Add a category") {},
            )
        }
        Column(modifier = page) {
            ErrorPage(text = "The list did not load", onRetry = {})
        }
    }
}

@Preview(name = "Light", widthDp = 320, heightDp = 800)
@Preview(
    name = "Dark",
    widthDp = 320,
    heightDp = 800,
    uiMode = Configuration.UI_MODE_NIGHT_YES or Configuration.UI_MODE_TYPE_NORMAL,
)
@Composable
private fun EmptyPagePreview() {
    TachiyomiPreviewTheme {
        Surface {
            EmptyPageSample()
        }
    }
}

@Preview(name = "Light", widthDp = 320, heightDp = 800)
@Preview(
    name = "Dark",
    widthDp = 320,
    heightDp = 800,
    uiMode = Configuration.UI_MODE_NIGHT_YES or Configuration.UI_MODE_TYPE_NORMAL,
)
@Composable
private fun EmptyPageLargeTextPreview() {
    TachiyomiPreviewTheme {
        CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, 2f)) {
            Surface {
                Column(modifier = Modifier.width(320.dp)) { EmptyPageSample() }
            }
        }
    }
}
