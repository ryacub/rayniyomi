package eu.kanade.presentation.library.all

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.HelpOutline
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.i18n.stringResource

internal const val EMPTY_LIBRARY_FACE = "(╯°□°)╯"
internal const val NO_ITEMS_FACE = "(´･_･`)"

internal val EmptyLibraryTopPadding = 140.dp
internal val NoItemsTopPadding = 110.dp

@Composable
internal fun AllEmptyState(
    face: String,
    message: String,
    topPadding: Dp,
    modifier: Modifier = Modifier,
    onClickGuide: (() -> Unit)? = null,
) {
    val colors = MaterialTheme.colorScheme
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(start = 24.dp, top = topPadding, end = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
            Text(
                text = face,
                color = colors.outline,
                fontSize = 36.sp,
                letterSpacing = 1.sp,
                maxLines = 1,
                softWrap = false,
                modifier = Modifier.padding(bottom = 12.dp),
            )
        }
        Text(
            text = message,
            color = colors.onSurfaceVariant,
            fontSize = 16.sp,
            textAlign = TextAlign.Center,
        )
        if (onClickGuide != null) {
            OutlinedButton(
                onClick = onClickGuide,
                modifier = Modifier.padding(top = 20.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Outlined.HelpOutline,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Text(text = stringResource(MR.strings.getting_started_guide))
                }
            }
        }
    }
}
