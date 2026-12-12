package eu.kanade.presentation.library.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable

@Immutable
class LibraryNewLayout(
    val hero: @Composable () -> Unit,
    val collectionHeader: @Composable (page: Int) -> Unit,
)
