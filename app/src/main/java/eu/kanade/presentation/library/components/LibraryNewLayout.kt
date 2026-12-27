package eu.kanade.presentation.library.components

import androidx.compose.runtime.Composable

class LibraryNewLayout(
    val hero: @Composable () -> Unit,
    val categoryNameLine: @Composable (page: Int) -> Unit,
    val toolsRow: @Composable (page: Int, isListScrolled: Boolean) -> Unit,
)
