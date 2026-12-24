package eu.kanade.presentation.entries.components

import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color

@Composable
fun DotSeparatorText(
    modifier: Modifier = Modifier,
    color: Color = Color.Unspecified,
) {
    Text(
        text = " • ",
        modifier = modifier,
        color = color,
    )
}

@Composable
fun DotSeparatorNoSpaceText(
    modifier: Modifier = Modifier,
) {
    Text(
        text = "•",
        modifier = modifier,
    )
}
