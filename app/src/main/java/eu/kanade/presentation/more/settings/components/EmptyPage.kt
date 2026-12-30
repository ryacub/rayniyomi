package eu.kanade.presentation.more.settings.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector

@Immutable
data class EmptyPageAction(val label: String, val onClick: () -> Unit)

@Composable
fun EmptyPage(icon: ImageVector, text: String, modifier: Modifier = Modifier, action: EmptyPageAction? = null) {
}

@Composable
fun ErrorPage(text: String, onRetry: () -> Unit, modifier: Modifier = Modifier) {
}
