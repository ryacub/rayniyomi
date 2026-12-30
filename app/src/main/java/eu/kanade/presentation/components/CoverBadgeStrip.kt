package eu.kanade.presentation.components

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import coil3.ColorImage
import coil3.compose.AsyncImagePreviewHandler
import coil3.compose.LocalAsyncImagePreviewHandler
import eu.kanade.presentation.theme.TachiyomiPreviewTheme
import tachiyomi.i18n.MR
import tachiyomi.i18n.aniyomi.AYMR
import tachiyomi.presentation.core.i18n.stringResource

private const val STRIP_MAX_FONT_SCALE = 1.3f

/** The first covers of the library with their badges. The row scrolls sideways. */
@Composable
internal fun CoverBadgeStrip(
    covers: List<Any?>,
    downloaded: CoverBadge,
    unviewed: CoverBadge,
    local: CoverBadge,
    language: CoverBadge,
    continueButton: CoverBadge,
) {
    val density = LocalDensity.current
    CompositionLocalProvider(
        LocalDensity provides Density(
            density = density.density,
            fontScale = density.fontScale.coerceAtMost(STRIP_MAX_FONT_SCALE),
        ),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(start = 24.dp, end = 24.dp, bottom = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            covers.ifEmpty { listOf(null) }.forEach { cover ->
                Box(Modifier.clearAndSetSemantics {}) {
                    BadgedCover(
                        cover = cover,
                        downloaded = downloaded,
                        unviewed = unviewed,
                        local = local,
                        language = language,
                        continueButton = continueButton,
                        width = 72.dp,
                        height = 97.dp,
                        shape = RoundedCornerShape(8.dp),
                    )
                }
            }
        }
    }
}

private const val PREVIEW_COVER = "preview-cover"

@PreviewLightDark
@Composable
private fun CoverBadgeStripPreview() {
    TachiyomiPreviewTheme {
        val coverColor = MaterialTheme.colorScheme.tertiaryContainer.toArgb()
        CompositionLocalProvider(
            LocalInspectionMode provides true,
            LocalAsyncImagePreviewHandler provides AsyncImagePreviewHandler { ColorImage(coverColor) },
        ) {
            Surface(color = MaterialTheme.colorScheme.surfaceContainer) {
                Column {
                    val badges = previewBadges()
                    CoverBadgeStrip(
                        covers = List(5) { PREVIEW_COVER },
                        downloaded = badges[0],
                        unviewed = badges[1],
                        local = badges[2],
                        language = badges[3],
                        continueButton = badges[4],
                    )
                    CoverBadgeStrip(
                        covers = emptyList(),
                        downloaded = badges[0],
                        unviewed = badges[1],
                        local = badges[2],
                        language = badges[3],
                        continueButton = badges[4],
                    )
                }
            }
        }
    }
}

@Composable
private fun previewBadges(): List<CoverBadge> = listOf(
    CoverBadge(stringResource(MR.strings.label_downloaded), true, {}),
    CoverBadge(stringResource(MR.strings.action_filter_unread), true, {}),
    CoverBadge(stringResource(MR.strings.label_local), true, {}),
    CoverBadge(stringResource(MR.strings.action_display_language_badge), true, {}),
    CoverBadge(stringResource(AYMR.strings.entry_sheet_continue_button), true, {}),
)
