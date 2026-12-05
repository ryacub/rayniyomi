package eu.kanade.presentation.browse

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.imePadding
import androidx.compose.material3.TopAppBarScrollBehavior
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import tachiyomi.presentation.core.components.material.Scaffold

@Composable
internal fun BrowseSourceScaffold(
    newUi: Boolean,
    topBar: @Composable (TopAppBarScrollBehavior) -> Unit,
    bottomBar: @Composable () -> Unit = {},
    snackbarHost: @Composable () -> Unit = {},
    content: @Composable (PaddingValues) -> Unit,
) {
    // Consume the IME inset before Scaffold measures its content, bottom bar, and snackbar.
    Box(
        modifier = if (newUi) Modifier.imePadding() else Modifier,
        propagateMinConstraints = true,
    ) {
        Scaffold(
            topBar = topBar,
            bottomBar = bottomBar,
            snackbarHost = snackbarHost,
            content = content,
        )
    }
}
