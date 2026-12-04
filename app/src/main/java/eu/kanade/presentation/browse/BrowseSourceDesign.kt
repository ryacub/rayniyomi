package eu.kanade.presentation.browse

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.SentimentDissatisfied
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import eu.kanade.presentation.library.components.CommonEntryItemDefaults
import eu.kanade.presentation.theme.TachiyomiPreviewTheme
import tachiyomi.domain.library.model.LibraryDisplayMode
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.screens.EmptyScreenAction

@Composable
internal fun BrowseSourceDesignGridItem(
    title: String,
    cover: @Composable (Modifier) -> Unit,
    inLibrary: Boolean,
    displayMode: LibraryDisplayMode,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
) {
    val inLibraryLabel = if (inLibrary) stringResource(MR.strings.in_library) else null
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.medium)
            .semantics {
                if (displayMode == LibraryDisplayMode.CoverOnlyGrid) contentDescription = title
                if (inLibraryLabel != null) stateDescription = inLibraryLabel
            }
            .combinedClickable(role = Role.Button, onClick = onClick, onLongClick = onLongClick),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        BrowseSourceGridCover(
            cover = cover,
            inLibraryLabel = inLibraryLabel,
            overlayTitle = title.takeIf { displayMode == LibraryDisplayMode.CompactGrid },
        )
        if (displayMode == LibraryDisplayMode.ComfortableGrid) {
            Text(
                text = title,
                modifier = Modifier.padding(horizontal = 2.dp),
                color = MaterialTheme.colorScheme.onSurface,
                style = MaterialTheme.typography.labelMedium,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun BrowseSourceGridCover(
    cover: @Composable (Modifier) -> Unit,
    inLibraryLabel: String?,
    overlayTitle: String?,
) {
    val shape = MaterialTheme.shapes.medium
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(2f / 3f)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, shape)
            .clip(shape)
            .background(MaterialTheme.colorScheme.surfaceContainer),
    ) {
        cover(Modifier.matchParentSize().browseSourceArtwork(inLibraryLabel != null))
        if (overlayTitle != null) {
            BrowseSourceOverlayTitle(overlayTitle, Modifier.align(Alignment.BottomStart))
        }
        if (inLibraryLabel != null) {
            BrowseSourceLibraryBadge(
                label = inLibraryLabel,
                shape = CircleShape,
                contentPadding = PaddingValues(horizontal = 8.dp),
                modifier = Modifier.align(Alignment.TopStart).padding(6.dp),
            )
        }
    }
}

@Composable
private fun BrowseSourceOverlayTitle(title: String, modifier: Modifier) {
    val scrim = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f)
    Column(modifier = modifier) {
        Spacer(
            modifier = Modifier
                .fillMaxWidth()
                .height(24.dp)
                .background(Brush.verticalGradient(listOf(Color.Transparent, scrim))),
        )
        Text(
            text = title,
            modifier = Modifier.fillMaxWidth().background(scrim).padding(start = 6.dp, end = 6.dp, bottom = 6.dp),
            color = MaterialTheme.colorScheme.onSurface,
            style = MaterialTheme.typography.labelMedium,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
internal fun BrowseSourceDesignListItem(
    title: String,
    cover: @Composable (Modifier) -> Unit,
    inLibrary: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
) {
    val inLibraryLabel = if (inLibrary) stringResource(MR.strings.in_library) else null
    val rowShape = MaterialTheme.shapes.large
    val coverShape = RoundedCornerShape(10.dp)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 72.dp)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, rowShape)
            .clip(rowShape)
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .semantics {
                if (inLibraryLabel != null) stateDescription = inLibraryLabel
            }
            .combinedClickable(role = Role.Button, onClick = onClick, onLongClick = onLongClick)
            .padding(horizontal = 16.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(width = 40.dp, height = 56.dp)
                .border(1.dp, MaterialTheme.colorScheme.outlineVariant, coverShape)
                .clip(coverShape)
                .background(MaterialTheme.colorScheme.surfaceContainerHigh),
        ) {
            cover(Modifier.matchParentSize().browseSourceArtwork(inLibrary))
        }
        Text(
            text = title,
            modifier = Modifier.weight(1f),
            color = MaterialTheme.colorScheme.onSurface,
            style = MaterialTheme.typography.bodyLarge,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (inLibraryLabel != null) {
            BrowseSourceLibraryBadge(
                label = inLibraryLabel,
                shape = MaterialTheme.shapes.extraSmall,
                contentPadding = PaddingValues(horizontal = 6.dp),
                modifier = Modifier.widthIn(max = 112.dp),
            )
        }
    }
}

private fun Modifier.browseSourceArtwork(inLibrary: Boolean): Modifier =
    alpha(if (inLibrary) CommonEntryItemDefaults.BrowseFavoriteCoverAlpha else 1f)
        .clearAndSetSemantics { }

@Composable
private fun BrowseSourceLibraryBadge(
    label: String,
    shape: Shape,
    contentPadding: PaddingValues,
    modifier: Modifier = Modifier,
) {
    Text(
        text = label,
        modifier = modifier
            .background(MaterialTheme.colorScheme.primary, shape)
            .clearAndSetSemantics { }
            .padding(contentPadding),
        color = MaterialTheme.colorScheme.onPrimary,
        style = MaterialTheme.typography.labelSmall,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
    )
}

@Composable
internal fun BrowseSourceMissingMessage(message: String, modifier: Modifier = Modifier) {
    Text(
        text = message,
        modifier = modifier.fillMaxWidth().padding(horizontal = 32.dp, vertical = 48.dp),
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        style = MaterialTheme.typography.bodyLarge,
        textAlign = TextAlign.Center,
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun BrowseSourceDesignError(
    message: String,
    actions: List<EmptyScreenAction>,
    footer: String?,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp, vertical = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
    ) {
        Icon(
            imageVector = Icons.Outlined.SentimentDissatisfied,
            contentDescription = null,
            modifier = Modifier.size(48.dp),
            tint = MaterialTheme.colorScheme.outline,
        )
        Text(
            text = message,
            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            color = MaterialTheme.colorScheme.onSurface,
            style = MaterialTheme.typography.bodyLarge,
            textAlign = TextAlign.Center,
        )
        if (actions.isNotEmpty()) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
            ) {
                actions.forEach { action ->
                    FilledTonalButton(
                        onClick = action.onClick,
                        colors = ButtonDefaults.filledTonalButtonColors(
                            containerColor = MaterialTheme.colorScheme.primaryContainer,
                            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                        ),
                        contentPadding = PaddingValues(horizontal = 20.dp),
                    ) {
                        Text(stringResource(action.stringRes))
                    }
                }
            }
        }
        if (footer != null) {
            Text(
                text = footer,
                modifier = Modifier.widthIn(max = 280.dp),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodyMedium,
                textAlign = TextAlign.Center,
            )
        }
    }
}

@PreviewLightDark
@Composable
private fun BrowseSourceDesignItemsPreview() {
    TachiyomiPreviewTheme {
        val cover: @Composable (Modifier) -> Unit = {
            Box(it.background(MaterialTheme.colorScheme.secondaryContainer))
        }
        Column(
            modifier = Modifier.widthIn(max = 360.dp).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                val modes = listOf(
                    LibraryDisplayMode.ComfortableGrid,
                    LibraryDisplayMode.CompactGrid,
                    LibraryDisplayMode.CoverOnlyGrid,
                )
                modes.forEach { mode ->
                    Box(Modifier.weight(1f)) {
                        BrowseSourceDesignGridItem("Example title", cover, true, mode, {}, {})
                    }
                }
            }
            BrowseSourceDesignListItem("Example title", cover, true, {}, {})
        }
    }
}

@PreviewLightDark
@Composable
private fun BrowseSourceDesignErrorPreview() {
    TachiyomiPreviewTheme {
        BrowseSourceDesignError(
            message = stringResource(MR.strings.no_results_found),
            actions = listOf(EmptyScreenAction(MR.strings.action_retry, Icons.Outlined.Refresh) {}),
            footer = null,
        )
    }
}
