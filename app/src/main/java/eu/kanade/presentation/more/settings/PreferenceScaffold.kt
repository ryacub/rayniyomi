package eu.kanade.presentation.more.settings

import androidx.compose.foundation.layout.RowScope
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import dev.icerock.moko.resources.StringResource
import eu.kanade.presentation.components.AppBar
import tachiyomi.presentation.core.components.material.Scaffold
import tachiyomi.presentation.core.i18n.stringResource

@Composable
fun PreferenceScaffold(
    titleRes: StringResource,
    actions: @Composable RowScope.() -> Unit = {},
    onBackPressed: (() -> Unit)? = null,
    itemsProvider: @Composable () -> List<Preference>,
) {
    val hostState = remember { SnackbarHostState() }
    val snackbarHostState = if (LocalNewSettingsLook.current) hostState else null
    CompositionLocalProvider(LocalSettingsSnackbarHost provides snackbarHostState) {
        Scaffold(
            topBar = {
                AppBar(
                    title = stringResource(titleRes),
                    navigateUp = onBackPressed,
                    actions = actions,
                    scrollBehavior = it,
                )
            },
            snackbarHost = { snackbarHostState?.let { host -> SnackbarHost(host) { RestartSnackbar(it) } } },
            content = { contentPadding ->
                PreferenceScreen(
                    items = itemsProvider(),
                    contentPadding = contentPadding,
                )
            },
        )
    }
}
