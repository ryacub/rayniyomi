package eu.kanade.presentation.entries.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.ScrollableState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.FilterList
import androidx.compose.material.icons.outlined.FlipToBack
import androidx.compose.material.icons.outlined.SelectAll
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.surfaceColorAtElevation
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import eu.kanade.presentation.components.AppBar
import eu.kanade.presentation.components.AppBarActions
import eu.kanade.presentation.components.AppBarTitle
import eu.kanade.presentation.components.EntryDownloadDropdownMenu
import eu.kanade.presentation.components.LocalSelectionToolbarActive
import eu.kanade.presentation.components.SELECTION_TRANSITION_MILLIS
import eu.kanade.presentation.components.SelectionModeTransition
import eu.kanade.presentation.entries.DownloadAction
import eu.kanade.presentation.theme.TachiyomiPreviewTheme
import kotlinx.collections.immutable.persistentListOf
import tachiyomi.i18n.MR
import tachiyomi.i18n.aniyomi.AYMR
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.theme.active

private val SoftEdgeHeight = 20.dp

@Composable
@ReadOnlyComposable
internal fun entryToolbarColor(): Color = MaterialTheme.colorScheme.surfaceColorAtElevation(3.dp)

internal fun Modifier.paneSoftEdge(
    enabled: Boolean,
    color: Color,
    top: Dp,
    pane: ScrollableState,
    limit: () -> Float = { Float.POSITIVE_INFINITY },
): Modifier = if (enabled) {
    drawWithContent {
        drawContent()
        if (pane.canScrollBackward) {
            clipRect(bottom = limit()) {
                drawSoftEdge(color, top.toPx())
            }
        }
    }
} else {
    this
}

private fun DrawScope.drawSoftEdge(color: Color, top: Float) {
    val height = SoftEdgeHeight.toPx()
    drawRect(
        brush = Brush.verticalGradient(
            colors = listOf(color, color.copy(alpha = 0f)),
            startY = top,
            endY = top + height,
        ),
        topLeft = Offset(0f, top),
        size = Size(size.width, height),
    )
}

@Composable
fun EntryToolbar(
    title: String,
    hasFilters: Boolean,
    navigateUp: () -> Unit,
    onClickFilter: (() -> Unit)?,
    onClickShare: (() -> Unit)?,
    onClickDownload: ((DownloadAction) -> Unit)?,
    onClickEditCategory: (() -> Unit)?,
    onClickRefresh: () -> Unit,
    onClickMigrate: (() -> Unit)?,
    onClickSettings: (() -> Unit)?,
    // Anime only
    changeAnimeSkipIntro: (() -> Unit)?,
    // For action mode
    actionModeCounter: Int,
    onCancelActionMode: () -> Unit,
    onSelectAll: () -> Unit,
    onInvertSelection: () -> Unit,
    titleAlphaProvider: () -> Float,
    backgroundAlphaProvider: () -> Float,
    isManga: Boolean,
    modifier: Modifier = Modifier,
    onClickLinkSources: (() -> Unit)? = null,
    onClickUnlinkSources: (() -> Unit)? = null,
    softEdge: Boolean = false,
    onClickDisplayOptions: (() -> Unit)? = null,
    softEdgeLimit: () -> Float = { Float.POSITIVE_INFINITY },
) {
    val isActionMode = actionModeCounter > 0
    val selectionProgress by animateFloatAsState(
        targetValue = if (isActionMode) 1f else 0f,
        animationSpec = tween(durationMillis = SELECTION_TRANSITION_MILLIS),
        label = "Entry toolbar selection",
    )
    val backgroundAlpha = backgroundAlphaProvider()
    val backgroundColor = entryToolbarColor()
        .copy(alpha = backgroundAlpha + (1f - backgroundAlpha) * selectionProgress)
    AppBar(
        titleContent = {
            SelectionModeTransition(actionModeCounter) { selectedCount ->
                if (selectedCount > 0) {
                    AppBarTitle(selectedCount.toString())
                } else {
                    AppBarTitle(title, modifier = Modifier.alpha(titleAlphaProvider()))
                }
            }
        },
        // TopAppBar eases its own container color, so the fill and the fade are drawn here from one color.
        modifier = if (softEdge) {
            modifier.drawBehind {
                drawRect(backgroundColor)
                clipRect(bottom = softEdgeLimit()) {
                    drawSoftEdge(backgroundColor, size.height)
                }
            }
        } else {
            modifier
        },
        backgroundColor = if (softEdge) Color.Transparent else backgroundColor,
        navigateUp = navigateUp,
        actions = {
            SelectionModeTransition(actionModeCounter, contentAlignment = Alignment.CenterEnd) { selectedCount ->
                Row {
                    val isActive = LocalSelectionToolbarActive.current
                    var downloadExpanded by remember(isActive) { mutableStateOf(false) }
                    if (onClickDownload != null && isActive) {
                        val onDismissRequest = { downloadExpanded = false }
                        EntryDownloadDropdownMenu(
                            expanded = downloadExpanded,
                            onDismissRequest = onDismissRequest,
                            onDownloadClicked = onClickDownload,
                            isManga = isManga,
                        )
                    }

                    val filterTint = if (hasFilters) MaterialTheme.colorScheme.active else LocalContentColor.current
                    AppBarActions(
                        actions = persistentListOf<AppBar.AppBarAction>().builder().apply {
                            if (selectedCount > 0) {
                                add(
                                    AppBar.Action(
                                        title = stringResource(MR.strings.action_select_all),
                                        icon = Icons.Outlined.SelectAll,
                                        onClick = onSelectAll,
                                    ),
                                )
                                add(
                                    AppBar.Action(
                                        title = stringResource(MR.strings.action_select_inverse),
                                        icon = Icons.Outlined.FlipToBack,
                                        onClick = onInvertSelection,
                                    ),
                                )
                                return@apply
                            }
                            if (onClickDownload != null) {
                                add(
                                    AppBar.Action(
                                        title = stringResource(MR.strings.manga_download),
                                        icon = Icons.Outlined.Download,
                                        onClick = { downloadExpanded = !downloadExpanded },
                                    ),
                                )
                            }
                            if (onClickFilter != null) {
                                add(
                                    AppBar.Action(
                                        title = stringResource(MR.strings.action_filter),
                                        icon = Icons.Outlined.FilterList,
                                        iconTint = filterTint,
                                        onClick = onClickFilter,
                                    ),
                                )
                            }
                            if (onClickDisplayOptions != null) {
                                add(
                                    AppBar.OverflowAction(
                                        title = stringResource(AYMR.strings.library_sheet_display_options),
                                        onClick = onClickDisplayOptions,
                                    ),
                                )
                            }
                            if (changeAnimeSkipIntro != null) {
                                add(
                                    AppBar.OverflowAction(
                                        title = stringResource(AYMR.strings.action_change_intro_length),
                                        onClick = changeAnimeSkipIntro,
                                    ),
                                )
                            }
                            add(
                                AppBar.OverflowAction(
                                    title = stringResource(MR.strings.action_webview_refresh),
                                    onClick = onClickRefresh,
                                ),
                            )

                            if (onClickEditCategory != null) {
                                add(
                                    AppBar.OverflowAction(
                                        title = stringResource(MR.strings.action_edit_categories),
                                        onClick = onClickEditCategory,
                                    ),
                                )
                            }
                            if (onClickMigrate != null) {
                                add(
                                    AppBar.OverflowAction(
                                        title = stringResource(MR.strings.action_migrate),
                                        onClick = onClickMigrate,
                                    ),
                                )
                            }
                            if (onClickLinkSources != null) {
                                add(
                                    AppBar.OverflowAction(
                                        title = stringResource(MR.strings.link_manga_sources),
                                        onClick = onClickLinkSources,
                                    ),
                                )
                            }
                            if (onClickUnlinkSources != null) {
                                add(
                                    AppBar.OverflowAction(
                                        title = stringResource(MR.strings.unlink_manga_sources),
                                        onClick = onClickUnlinkSources,
                                    ),
                                )
                            }
                            if (onClickShare != null) {
                                add(
                                    AppBar.OverflowAction(
                                        title = stringResource(MR.strings.action_share),
                                        onClick = onClickShare,
                                    ),
                                )
                            }
                            if (onClickSettings != null) {
                                add(
                                    AppBar.OverflowAction(
                                        title = stringResource(AYMR.strings.settings),
                                        onClick = onClickSettings,
                                    ),
                                )
                            }
                        }
                            .build(),
                    )
                }
            }
        },
        isActionMode = isActionMode,
        onCancelActionMode = onCancelActionMode,
    )
}

@PreviewLightDark
@Composable
private fun EntryToolbarSoftEdgePreview() {
    EntryToolbarEdgePreviewContent(softEdge = true)
}

@PreviewLightDark
@Composable
private fun EntryToolbarHardEdgePreview() {
    EntryToolbarEdgePreviewContent(softEdge = false)
}

@Composable
private fun EntryToolbarEdgePreviewContent(softEdge: Boolean) {
    TachiyomiPreviewTheme {
        Surface {
            Box {
                Column(modifier = Modifier.padding(top = 40.dp)) {
                    repeat(4) {
                        Text(
                            text = "Chapter ${it + 1}",
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(MaterialTheme.colorScheme.surfaceContainerHighest)
                                .padding(16.dp),
                        )
                    }
                }
                EntryToolbar(
                    title = "Fixture title",
                    hasFilters = false,
                    navigateUp = {},
                    onClickFilter = {},
                    onClickShare = null,
                    onClickDownload = null,
                    onClickEditCategory = null,
                    onClickRefresh = {},
                    onClickMigrate = null,
                    onClickSettings = null,
                    changeAnimeSkipIntro = null,
                    actionModeCounter = 0,
                    onCancelActionMode = {},
                    onSelectAll = {},
                    onInvertSelection = {},
                    titleAlphaProvider = { 1f },
                    backgroundAlphaProvider = { 1f },
                    isManga = true,
                    softEdge = softEdge,
                )
            }
        }
    }
}
