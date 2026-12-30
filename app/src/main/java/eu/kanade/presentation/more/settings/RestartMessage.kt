package eu.kanade.presentation.more.settings

import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalContext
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
