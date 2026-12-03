package eu.kanade.presentation.browse

import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarVisuals
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.snapshotFlow
import eu.kanade.tachiyomi.ui.browse.BrowseListLoad
import eu.kanade.tachiyomi.ui.browse.BrowseLoadErrorTracker
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

@Composable
internal fun BrowseLoadErrorSnackbar(
    active: Boolean,
    load: BrowseListLoad<*>,
    tracker: BrowseLoadErrorTracker,
    snackbarHost: SnackbarHostState,
    message: String,
) {
    LaunchedEffect(active, load.isLoading, load.failedMedia, snackbarHost, message) {
        if (!active) return@LaunchedEffect
        val pending = tracker.pending(load)
        if (pending.isEmpty()) return@LaunchedEffect
        val notice = object : SnackbarVisuals {
            override val message = message
            override val actionLabel: String? = null
            override val withDismissAction = false
            override val duration = SnackbarDuration.Short
        }
        coroutineScope {
            val shown = launch(start = CoroutineStart.UNDISPATCHED) {
                snapshotFlow { snackbarHost.currentSnackbarData?.visuals }.first { it === notice }
                tracker.markShown(pending)
            }
            try {
                snackbarHost.showSnackbar(notice)
                tracker.markShown(pending)
            } finally {
                shown.cancel()
            }
        }
    }
}
