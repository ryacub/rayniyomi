package eu.kanade.tachiyomi.ui.deeplink

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect

@Composable
internal fun DeepLinkNoResults(onNoResults: () -> Unit) {
    LaunchedEffect(Unit) { onNoResults() }
}
