package eu.kanade.presentation.library.all

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import eu.kanade.presentation.library.components.LibraryToolbarProgress
import eu.kanade.presentation.library.components.LibraryUpdateProgressRow
import eu.kanade.presentation.library.components.LibraryUpdateSummaryRow
import eu.kanade.tachiyomi.data.library.LibraryUpdateSummary

@Composable
internal fun AllUpdateStatus(
    progress: LibraryToolbarProgress?,
    summary: LibraryUpdateSummary?,
    onClickCancelUpdate: () -> Unit,
    onClickSummaryInfo: () -> Unit,
    onClickCloseSummary: () -> Unit,
) {
    if (progress == null && summary == null) return
    val fill = MaterialTheme.colorScheme.surfaceContainer
    Column(modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 8.dp)) {
        Box(modifier = Modifier.clip(RoundedCornerShape(20.dp)).background(fill)) {
            if (progress != null) {
                LibraryUpdateProgressRow(progress = progress, onClickCancelUpdate = onClickCancelUpdate)
            } else if (summary != null) {
                LibraryUpdateSummaryRow(
                    summary = summary,
                    onClickInfo = onClickSummaryInfo,
                    onClickClose = onClickCloseSummary,
                    containerColor = fill,
                )
            }
        }
    }
}
