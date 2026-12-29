package eu.kanade.tachiyomi.ui.download

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.outlined.DragIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ProgressIndicatorDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import eu.kanade.presentation.browse.BrowseGroupCard
import eu.kanade.presentation.browse.BrowseSectionHeader
import eu.kanade.presentation.browse.browseCardGap
import eu.kanade.presentation.components.AppBar
import eu.kanade.presentation.components.DropdownMenu
import eu.kanade.presentation.theme.TachiyomiPreviewTheme
import eu.kanade.presentation.theme.accentTextOn
import eu.kanade.tachiyomi.data.download.model.DownloadDisplayStatus
import eu.kanade.tachiyomi.data.download.model.DownloadRecovery
import kotlinx.coroutines.flow.MutableStateFlow
import sh.calvin.reorderable.ReorderableCollectionItemScope
import sh.calvin.reorderable.ReorderableItem
import sh.calvin.reorderable.rememberReorderableLazyListState
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.components.material.Scaffold
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.screens.EmptyScreen
import tachiyomi.presentation.core.util.plus

private data class ActiveQueueDrag(
    val sourceId: Long,
    val collapsedSourceIds: Set<Long>,
)

@Composable
fun <I : DownloadQueueEntry> DownloadQueueScreen(
    contentPadding: PaddingValues,
    screenModel: DownloadQueueActions<I>,
    downloadList: List<DownloadQueueGroup<I>>,
    nestedScrollConnection: NestedScrollConnection,
    newUi: Boolean = false,
    isDownloaderRunning: Boolean = false,
) {
    Scaffold {
        val lazyListState = rememberLazyListState()
        val listContentPadding = if (newUi) {
            contentPadding + PaddingValues(horizontal = 16.dp, vertical = 12.dp)
        } else {
            contentPadding
        }
        val reorderState = rememberReorderableLazyListState(
            lazyListState,
            listContentPadding,
        ) { from, to ->
            val fromIndex = downloadList.indexOfFirst { it.sourceId == from.key }
            val toIndex = downloadList.indexOfFirst { it.sourceId == to.key }
            if (fromIndex >= 0 && toIndex >= 0 && fromIndex != toIndex) {
                val reorderedGroups = downloadList.toMutableList()
                val movedGroup = reorderedGroups.removeAt(fromIndex)
                reorderedGroups.add(toIndex, movedGroup)
                screenModel.reorder(reorderedGroups.flatMap { group -> group.downloads.mapNotNull { it.downloadId } })
            }
        }

        var activeDrag by remember(screenModel) { mutableStateOf<ActiveQueueDrag?>(null) }
        Box(modifier = Modifier.nestedScroll(nestedScrollConnection)) {
            if (downloadList.isEmpty()) {
                EmptyScreen(
                    stringRes = MR.strings.information_no_downloads,
                    modifier = Modifier.padding(contentPadding),
                )
            }
            LazyColumn(
                state = lazyListState,
                contentPadding = listContentPadding,
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = if (newUi) {
                    Arrangement.spacedBy(browseCardGap)
                } else {
                    Arrangement.Top
                },
            ) {
                downloadList.forEach { header ->
                    item(key = header.sourceId) {
                        ReorderableItem(
                            state = reorderState,
                            key = header.sourceId,
                            animateItemModifier = Modifier.animateItem(),
                        ) { isDragging ->
                            if (newUi) {
                                RedesignedDownloadQueueHeader(
                                    header = header,
                                    isDragging = isDragging,
                                    onToggleExpanded = {
                                        if (activeDrag == null) screenModel.toggleExpanded(header.sourceId)
                                    },
                                    canToggleExpanded = activeDrag == null,
                                    dragHandleModifier = Modifier.draggableHandle(
                                        onDragStarted = {
                                            if (activeDrag == null) {
                                                activeDrag = ActiveQueueDrag(
                                                    sourceId = header.sourceId,
                                                    collapsedSourceIds = screenModel.snapshotCollapsedSources(),
                                                )
                                                screenModel.collapseAll()
                                            }
                                        },
                                        onDragStopped = {
                                            if (activeDrag?.sourceId == header.sourceId) {
                                                activeDrag?.let { drag ->
                                                    screenModel.restoreCollapsedSources(drag.collapsedSourceIds)
                                                }
                                                activeDrag = null
                                            }
                                        },
                                    ),
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            } else {
                                DownloadQueueHeader(
                                    header = header,
                                    isDragging = isDragging,
                                    onDragStart = { screenModel.collapseAll() },
                                    onDragEnd = { screenModel.expandHeader(header.sourceId) },
                                    onToggleExpanded = { screenModel.toggleExpanded(header.sourceId) },
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            }
                        }
                    }

                    if (header.isExpanded) {
                        items(
                            items = header.downloads,
                            key = { item ->
                                item.downloadId?.let { "download-$it" }
                                    ?: "download-url-${header.sourceId}-${item.key}"
                            },
                        ) { item ->
                            DownloadQueueItem(
                                item = item,
                                screenModel = screenModel,
                                isDownloaderRunning = isDownloaderRunning,
                                redesigned = newUi,
                                modifier = Modifier
                                    .animateItem()
                                    .fillMaxWidth(),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ReorderableCollectionItemScope.DownloadQueueHeader(
    header: DownloadQueueGroup<*>,
    isDragging: Boolean,
    onDragStart: () -> Unit,
    onDragEnd: () -> Unit,
    onToggleExpanded: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .padding(horizontal = 8.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = Icons.Outlined.DragIndicator,
            contentDescription = stringResource(MR.strings.action_sort),
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .draggableHandle(
                    onDragStarted = { onDragStart() },
                    onDragStopped = onDragEnd,
                ),
        )

        Text(
            text = "${header.sourceName} (${header.downloads.size})",
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = 8.dp),
        )

        IconButton(
            onClick = onToggleExpanded,
            modifier = Modifier.minimumInteractiveComponentSize(),
        ) {
            Icon(
                imageVector = if (header.isExpanded) {
                    Icons.Default.ExpandLess
                } else {
                    Icons.Default.ExpandMore
                },
                contentDescription = if (header.isExpanded) {
                    stringResource(MR.strings.action_collapse)
                } else {
                    stringResource(MR.strings.action_expand)
                },
            )
        }
    }
}

@Composable
private fun RedesignedDownloadQueueHeader(
    header: DownloadQueueGroup<*>,
    isDragging: Boolean,
    onToggleExpanded: () -> Unit,
    canToggleExpanded: Boolean,
    dragHandleModifier: Modifier,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(16.dp)
    Row(
        modifier = modifier
            .shadow(if (isDragging) 6.dp else 0.dp, shape)
            .background(
                if (isDragging) MaterialTheme.colorScheme.surfaceContainerHigh else Color.Transparent,
                shape,
            )
            .padding(horizontal = 4.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val dragDescription = stringResource(MR.strings.action_drag_to_reorder, header.sourceName)
        IconButton(
            onClick = {},
            modifier = dragHandleModifier.clearAndSetSemantics {
                contentDescription = dragDescription
            },
        ) {
            Icon(imageVector = Icons.Outlined.DragIndicator, contentDescription = null)
        }

        BrowseSectionHeader(
            title = header.sourceName,
            count = header.downloads.size,
            modifier = Modifier.weight(1f).padding(horizontal = 4.dp),
        )

        IconButton(
            onClick = onToggleExpanded,
            enabled = canToggleExpanded,
            modifier = Modifier.minimumInteractiveComponentSize(),
        ) {
            Icon(
                imageVector = if (header.isExpanded) {
                    Icons.Default.ExpandLess
                } else {
                    Icons.Default.ExpandMore
                },
                contentDescription = if (header.isExpanded) {
                    stringResource(MR.strings.action_collapse)
                } else {
                    stringResource(MR.strings.action_expand)
                },
            )
        }
    }
}

@Composable
private fun <I : DownloadQueueEntry> DownloadQueueItem(
    item: I,
    screenModel: DownloadQueueActions<I>,
    isDownloaderRunning: Boolean,
    redesigned: Boolean,
    modifier: Modifier = Modifier,
) {
    val progress = item.progress
    val animatedProgress by animateFloatAsState(
        targetValue = progress,
        animationSpec = ProgressIndicatorDefaults.ProgressAnimationSpec,
        label = "Download progress",
    )
    val recovery by item.recovery.collectAsStateWithLifecycle()
    val displayStatus by item.displayStatus.collectAsStateWithLifecycle()
    var menuExpanded by remember { mutableStateOf(false) }
    val phase = downloadQueueItemPhase(displayStatus, isDownloaderRunning, progress)

    val itemContent: @Composable () -> Unit = {
        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = item.name,
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.weight(1f),
                    overflow = TextOverflow.Ellipsis,
                    maxLines = if (redesigned) 2 else 1,
                    color = when {
                        !redesigned -> Color.Unspecified
                        phase == DownloadQueueItemPhase.STARTED || phase == DownloadQueueItemPhase.NOT_STARTED ->
                            MaterialTheme.colorScheme.onSurfaceVariant
                        else -> Color.Unspecified
                    },
                )

                Box {
                    IconButton(
                        onClick = { menuExpanded = true },
                        modifier = Modifier.minimumInteractiveComponentSize(),
                    ) {
                        Icon(
                            imageVector = Icons.Default.MoreVert,
                            contentDescription = stringResource(MR.strings.action_settings),
                        )
                    }

                    DropdownMenu(
                        expanded = menuExpanded,
                        onDismissRequest = { menuExpanded = false },
                    ) {
                        val waitingForConnection = displayStatus == DownloadDisplayStatus.WAITING_FOR_NETWORK ||
                            displayStatus == DownloadDisplayStatus.WAITING_FOR_WIFI
                        if (displayStatus == DownloadDisplayStatus.FAILED ||
                            (item.canRetryBlocked && waitingForConnection)
                        ) {
                            DropdownMenuItem(
                                text = { Text(stringResource(MR.strings.action_retry)) },
                                onClick = {
                                    screenModel.retryDownload(item)
                                    menuExpanded = false
                                },
                            )
                        }

                        DropdownMenuItem(
                            text = { Text(stringResource(MR.strings.action_move_to_top)) },
                            onClick = {
                                screenModel.moveToTop(item)
                                menuExpanded = false
                            },
                        )

                        DropdownMenuItem(
                            text = { Text(stringResource(MR.strings.action_move_to_bottom)) },
                            onClick = {
                                screenModel.moveToBottom(item)
                                menuExpanded = false
                            },
                        )

                        DropdownMenuItem(
                            text = { Text(stringResource(MR.strings.action_move_to_top_all_for_series)) },
                            onClick = {
                                screenModel.moveToTopSeries(item.entryId)
                                menuExpanded = false
                            },
                        )

                        DropdownMenuItem(
                            text = { Text(stringResource(MR.strings.action_move_to_bottom_all_for_series)) },
                            onClick = {
                                screenModel.moveToBottomSeries(item.entryId)
                                menuExpanded = false
                            },
                        )

                        DropdownMenuItem(
                            text = { Text(stringResource(MR.strings.action_cancel)) },
                            onClick = {
                                screenModel.cancelDownload(item)
                                menuExpanded = false
                            },
                        )

                        DropdownMenuItem(
                            text = { Text(stringResource(MR.strings.action_delete)) },
                            onClick = {
                                screenModel.cancelSeries(item.entryId)
                                menuExpanded = false
                            },
                        )
                    }
                }
            }

            val percentage = "${(progress * 100).toInt()}%"
            val recoveryMessage = when (displayStatus) {
                DownloadDisplayStatus.WAITING_FOR_NETWORK -> MR.strings.download_notifier_no_network
                DownloadDisplayStatus.WAITING_FOR_WIFI -> MR.strings.download_notifier_text_only_wifi
                else -> when (recovery) {
                    DownloadRecovery.RESUME -> MR.strings.download_recovery_resume
                    DownloadRecovery.REPAIR -> MR.strings.download_recovery_repair
                    DownloadRecovery.RESTART -> MR.strings.download_recovery_restart
                    null -> MR.strings.download_recovery_check.takeIf {
                        displayStatus == DownloadDisplayStatus.FAILED
                    }
                }
            }
            if (redesigned) {
                RedesignedDownloadProgress(
                    phase = phase,
                    progress = { animatedProgress },
                    percentage = percentage,
                    message = recoveryMessage?.let { stringResource(it) },
                )
            } else {
                LinearProgressIndicator(
                    progress = { animatedProgress },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp),
                )
                Text(
                    text = percentage,
                    style = MaterialTheme.typography.labelSmall,
                    modifier = Modifier.padding(top = 4.dp),
                )
                if (recoveryMessage != null) {
                    Text(
                        text = stringResource(recoveryMessage),
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(top = 4.dp),
                    )
                }
            }
        }
    }
    if (redesigned) {
        BrowseGroupCard(modifier = modifier) { itemContent() }
    } else {
        Box(modifier = modifier) { itemContent() }
    }
}

@Composable
private fun RedesignedDownloadProgress(
    phase: DownloadQueueItemPhase,
    progress: () -> Float,
    percentage: String,
    message: String?,
) {
    val colorScheme = MaterialTheme.colorScheme
    val barModifier = Modifier
        .fillMaxWidth()
        .padding(top = 8.dp)
        .height(4.dp)
    Column {
        if (phase == DownloadQueueItemPhase.NOT_STARTED) {
            Spacer(modifier = barModifier)
        } else {
            LinearProgressIndicator(
                progress = progress,
                modifier = barModifier.clip(CircleShape),
                color = when (phase) {
                    DownloadQueueItemPhase.FAILED -> colorScheme.error
                    DownloadQueueItemPhase.RUNNING -> colorScheme.primary
                    DownloadQueueItemPhase.STARTED,
                    DownloadQueueItemPhase.NOT_STARTED,
                    -> colorScheme.onSurfaceVariant
                },
                trackColor = colorScheme.outlineVariant,
            )
        }
        Row(
            modifier = Modifier.padding(top = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = percentage,
                color = when (phase) {
                    DownloadQueueItemPhase.FAILED -> Color.Unspecified
                    DownloadQueueItemPhase.RUNNING ->
                        colorScheme.accentTextOn(colorScheme.surfaceContainer, primaryShare = 1f)
                    DownloadQueueItemPhase.STARTED,
                    DownloadQueueItemPhase.NOT_STARTED,
                    -> colorScheme.onSurfaceVariant
                },
                style = MaterialTheme.typography.labelSmall,
            )
            if (message != null) {
                Text(
                    text = message,
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        }
    }
}

private val activeDownloadStatuses = setOf(
    DownloadDisplayStatus.PREPARING,
    DownloadDisplayStatus.CONNECTING,
    DownloadDisplayStatus.DOWNLOADING,
    DownloadDisplayStatus.STALLED,
    DownloadDisplayStatus.RETRYING,
    DownloadDisplayStatus.VERIFYING,
)

private enum class DownloadQueueItemPhase {
    FAILED,
    RUNNING,
    STARTED,
    NOT_STARTED,
}

private fun downloadQueueItemPhase(
    displayStatus: DownloadDisplayStatus,
    isDownloaderRunning: Boolean,
    progress: Float,
): DownloadQueueItemPhase = when {
    displayStatus == DownloadDisplayStatus.FAILED -> DownloadQueueItemPhase.FAILED
    isDownloaderRunning && displayStatus in activeDownloadStatuses -> DownloadQueueItemPhase.RUNNING
    progress > 0f -> DownloadQueueItemPhase.STARTED
    else -> DownloadQueueItemPhase.NOT_STARTED
}

@Preview
@Composable
private fun DownloadQueueScreenPreview() {
    EmptyScreen(stringRes = MR.strings.information_no_downloads)
}

@Preview(name = "Downloads anime running", widthDp = 390, heightDp = 800)
@Composable
private fun AnimeRunningQueuePreview() {
    DownloadQueuePreview(
        selectedMedia = 0,
        animeCount = 2,
        mangaCount = 0,
        isRunning = true,
        entries = listOf(
            QueuePreviewEntry("Episode 4", DownloadDisplayStatus.DOWNLOADING, progress = 0.45f),
            QueuePreviewEntry("Episode 5", DownloadDisplayStatus.WAITING_FOR_SLOT, progress = 0f),
        ),
    )
}

@Preview(name = "Downloads manga stopped", widthDp = 390, heightDp = 800)
@Composable
private fun MangaStoppedQueuePreview() {
    DownloadQueuePreview(
        selectedMedia = 1,
        animeCount = 0,
        mangaCount = 2,
        entries = listOf(
            QueuePreviewEntry("Chapter 42", DownloadDisplayStatus.PAUSED_BY_USER, progress = 0.68f),
            QueuePreviewEntry("Chapter 43", DownloadDisplayStatus.WAITING_FOR_WIFI, progress = 0f),
        ),
    )
}

@Preview(name = "Downloads failed", widthDp = 390, heightDp = 800)
@Composable
private fun FailedQueuePreview() {
    DownloadQueuePreview(
        animeCount = 1,
        isRunning = true,
        entries = listOf(QueuePreviewEntry("Episode 7", DownloadDisplayStatus.FAILED, progress = 0.3f)),
    )
}

@Preview(name = "Downloads empty", widthDp = 390, heightDp = 800)
@Composable
private fun EmptyQueuePreview() {
    DownloadQueuePreview(entries = emptyList(), animeCount = 0, mangaCount = 0)
}

@Preview(name = "Downloads dragged header", widthDp = 390, heightDp = 140)
@Composable
private fun DraggedQueueHeaderPreview() {
    val group = QueuePreviewGroup(
        sourceId = 1,
        sourceName = "Example source",
        downloads = listOf(QueuePreviewEntry("Episode 4", DownloadDisplayStatus.DOWNLOADING)),
    )
    TachiyomiPreviewTheme {
        Surface {
            RedesignedDownloadQueueHeader(
                header = group,
                isDragging = true,
                onToggleExpanded = {},
                canToggleExpanded = false,
                dragHandleModifier = Modifier,
            )
        }
    }
}

@Composable
private fun DownloadQueuePreview(
    entries: List<QueuePreviewEntry>,
    selectedMedia: Int = 0,
    animeCount: Int = 1,
    mangaCount: Int = 0,
    isRunning: Boolean = false,
) {
    TachiyomiPreviewTheme {
        Surface {
            Column {
                AppBar(title = stringResource(MR.strings.label_download_queue))
                DownloadQueueMediaChips(
                    selected = selectedMedia,
                    animeCount = animeCount,
                    mangaCount = mangaCount,
                    onSelect = {},
                )
                val groups = entries.takeIf { it.isNotEmpty() }?.let {
                    listOf(QueuePreviewGroup(sourceId = 1, sourceName = "Example source", downloads = it))
                }.orEmpty()
                DownloadQueueScreen(
                    contentPadding = PaddingValues(bottom = 24.dp),
                    screenModel = QueuePreviewActions,
                    downloadList = groups,
                    nestedScrollConnection = object : NestedScrollConnection {},
                    newUi = true,
                    isDownloaderRunning = isRunning,
                )
            }
        }
    }
}

private data class QueuePreviewEntry(
    override val name: String,
    private val status: DownloadDisplayStatus,
    override val progress: Float = 0.15f,
) : DownloadQueueEntry {
    override val downloadId = name.hashCode().toLong()
    override val entryId = 1L
    override val key = name
    override val recovery = MutableStateFlow<DownloadRecovery?>(null)
    override val displayStatus = MutableStateFlow(status)
    override val canRetryBlocked = false
}

private data class QueuePreviewGroup(
    override val sourceId: Long,
    override val sourceName: String,
    override val downloads: List<QueuePreviewEntry>,
    override val isExpanded: Boolean = true,
) : DownloadQueueGroup<QueuePreviewEntry>

private object QueuePreviewActions : DownloadQueueActions<QueuePreviewEntry> {
    override fun reorder(downloadIds: List<Long>) = Unit
    override fun collapseAll() = Unit
    override fun expandHeader(sourceId: Long) = Unit
    override fun snapshotCollapsedSources() = emptySet<Long>()
    override fun restoreCollapsedSources(sourceIds: Set<Long>) = Unit
    override fun toggleExpanded(sourceId: Long) = Unit
    override fun moveToTop(item: QueuePreviewEntry) = Unit
    override fun moveToBottom(item: QueuePreviewEntry) = Unit
    override fun moveToTopSeries(entryId: Long) = Unit
    override fun moveToBottomSeries(entryId: Long) = Unit
    override fun retryDownload(item: QueuePreviewEntry) = Unit
    override fun cancelDownload(item: QueuePreviewEntry) = Unit
    override fun cancelSeries(entryId: Long) = Unit
}
