package eu.kanade.presentation.more.settings

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarData
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarVisuals
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import eu.kanade.presentation.theme.TachiyomiPreviewTheme
import eu.kanade.tachiyomi.util.system.toast
import kotlinx.coroutines.launch
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.i18n.stringResource

/** Null in the old look, where the message is a toast. */
internal val LocalSettingsSnackbarHost = staticCompositionLocalOf<SnackbarHostState?> { null }

@Composable
fun rememberRestartMessage(): () -> Unit {
    val context = LocalContext.current
    val host = LocalSettingsSnackbarHost.current
    val scope = rememberCoroutineScope()
    val message = stringResource(MR.strings.requires_app_restart)
    val ok = stringResource(MR.strings.action_ok)
    return {
        if (host == null) {
            context.toast(MR.strings.requires_app_restart)
        } else {
            scope.launch {
                host.currentSnackbarData?.dismiss()
                host.showSnackbar(message = message, actionLabel = ok, duration = SnackbarDuration.Long)
            }
        }
    }
}

/** Material uses `inversePrimary` here, but that misses 4.5:1 in nine theme modes. */
internal val ColorScheme.restartActionColor: Color
    get() = inverseOnSurface

/** Draws the restart message. The settings snackbar host and the previews use it. */
@Composable
internal fun RestartSnackbar(data: SnackbarData, modifier: Modifier = Modifier) {
    Snackbar(
        snackbarData = data,
        modifier = modifier,
        actionColor = MaterialTheme.colorScheme.restartActionColor,
    )
}

private class PreviewSnackbarData(override val visuals: SnackbarVisuals) : SnackbarData {
    override fun performAction() = Unit
    override fun dismiss() = Unit
}

private class PreviewSnackbarVisuals(
    override val message: String,
    override val actionLabel: String,
) : SnackbarVisuals {
    override val duration = SnackbarDuration.Long
    override val withDismissAction = false
}

@Composable
internal fun RestartSnackbarSample() {
    val visuals = PreviewSnackbarVisuals(
        message = stringResource(MR.strings.requires_app_restart),
        actionLabel = stringResource(MR.strings.action_ok),
    )
    RestartSnackbar(data = PreviewSnackbarData(visuals), modifier = Modifier.padding(12.dp))
}

@PreviewLightDark
@Composable
private fun RestartSnackbarPreview() {
    TachiyomiPreviewTheme {
        Surface {
            Column { RestartSnackbarSample() }
        }
    }
}

@PreviewLightDark
@Composable
private fun RestartSnackbarLargeTextPreview() {
    TachiyomiPreviewTheme {
        CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, 2f)) {
            Surface {
                Column(modifier = Modifier.width(320.dp)) { RestartSnackbarSample() }
            }
        }
    }
}
