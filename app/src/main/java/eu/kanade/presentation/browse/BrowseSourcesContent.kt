package eu.kanade.presentation.browse

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconToggleButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import eu.kanade.presentation.browse.anime.components.AnimeSourceIcon
import eu.kanade.presentation.browse.manga.components.MangaSourceIcon
import eu.kanade.tachiyomi.ui.browse.BrowseListLoad
import eu.kanade.tachiyomi.ui.browse.BrowseMedia
import eu.kanade.tachiyomi.ui.browse.BrowseSourceRow
import eu.kanade.tachiyomi.ui.browse.SourceGroupType
import eu.kanade.tachiyomi.ui.browse.groupBrowseSources
import eu.kanade.tachiyomi.util.system.LocaleHelper
import tachiyomi.i18n.MR
import tachiyomi.i18n.aniyomi.AYMR
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.screens.LoadingScreen
import tachiyomi.presentation.core.util.plus

@Composable
internal fun BrowseSourcesContent(
    media: BrowseMedia,
    load: BrowseListLoad<BrowseSourceRow>,
    lastUsed: BrowseSourceRow?,
    query: String,
    contentPadding: PaddingValues,
    dataSaverEnabled: Boolean,
    isCloudStream: (BrowseSourceRow) -> Boolean,
    onGlobalSearch: () -> Unit,
    onOpen: (BrowseSourceRow, Boolean) -> Unit,
    onPin: (BrowseSourceRow) -> Unit,
    onOptions: (BrowseSourceRow) -> Unit,
) {
    val context = LocalContext.current
    val groups = groupBrowseSources(load.rows, query) { language ->
        if (language.isBlank()) "" else LocaleHelper.getSourceDisplayName(language, context)
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize().imePadding(),
        contentPadding = contentPadding + PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(browseCardGap),
    ) {
        if (query.isNotEmpty()) {
            item(key = "global-search") { BrowseGlobalSearchCard(query, onGlobalSearch) }
        }
        when {
            load.isLoading -> item(key = "loading") {
                LoadingScreen(Modifier.fillParentMaxHeight())
            }
            groups.isEmpty() -> item(key = "empty") {
                Box(
                    modifier = Modifier.fillMaxWidth().heightIn(min = 96.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = stringResource(MR.strings.source_empty_screen),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            else -> {
                if (lastUsed != null && query.isEmpty()) {
                    item(key = "last-used") {
                        BrowseSourceCard(
                            source = lastUsed,
                            subtitle = if (lastUsed.language.isEmpty()) {
                                stringResource(AYMR.strings.browse_last_used)
                            } else {
                                stringResource(
                                    AYMR.strings.browse_last_used_language,
                                    LocaleHelper.getSourceDisplayName(lastUsed.language, context),
                                )
                            },
                            lastUsed = true,
                            onOpen = { onOpen(lastUsed, it) },
                            onOptions = { onOptions(lastUsed) },
                            onPin = {},
                        )
                    }
                }

                groups.forEach { (group, rows) ->
                    itemSourceGroup(
                        groupKey = "${group.type}-${group.language}",
                        title = {
                            when (group.type) {
                                SourceGroupType.PINNED -> stringResource(MR.strings.pinned_sources)
                                SourceGroupType.LOCAL -> stringResource(AYMR.strings.browse_local_sources)
                                SourceGroupType.UNSPECIFIED -> stringResource(MR.strings.other_source)
                                else -> LocaleHelper.getSourceDisplayName(group.language, context)
                            }
                        },
                        rows = rows,
                        showCount = group.type == SourceGroupType.PINNED,
                    ) { row ->
                        val subtitle = listOfNotNull(
                            row.language.takeIf { group.type == SourceGroupType.PINNED && it.isNotEmpty() }
                                ?.let { LocaleHelper.getSourceDisplayName(it, context) },
                            if (media == BrowseMedia.ALL) row.media.mediaLabel() else null,
                            "CloudStream".takeIf { isCloudStream(row) },
                            if (dataSaverEnabled && row is BrowseSourceRow.Manga &&
                                row.source.isExcludedFromDataSaver
                            ) {
                                stringResource(AYMR.strings.browse_source_data_saver_off)
                            } else {
                                null
                            },
                        ).joinToString(" · ")
                        BrowseSourceCard(
                            source = row,
                            subtitle = subtitle,
                            onOpen = { onOpen(row, it) },
                            onOptions = { onOptions(row) },
                            onPin = { onPin(row) },
                        )
                    }
                }
            }
        }
        if (!load.isLoading) {
            item(key = "source-actions-hint") {
                Text(
                    text = stringResource(AYMR.strings.browse_source_actions_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.outline,
                    modifier = Modifier.padding(horizontal = 4.dp),
                )
            }
        }
    }
}

private fun LazyListScope.itemSourceGroup(
    groupKey: String,
    title: @Composable () -> String,
    rows: List<BrowseSourceRow>,
    showCount: Boolean,
    row: @Composable (BrowseSourceRow) -> Unit,
) {
    browseGroupedSection(
        groupKey = groupKey,
        header = title,
        rows = rows,
        rowKey = BrowseSourceRow::key,
        count = rows.size.takeIf { showCount },
        row = row,
    )
}

@Composable
internal fun BrowseGlobalSearchCard(query: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    Surface(
        onClick = onClick,
        modifier = modifier.fillMaxWidth(),
        shape = browseCardShape,
        color = colors.surfaceContainerHigh,
        border = BorderStroke(1.dp, colors.primary),
    ) {
        Row(
            modifier = Modifier.heightIn(min = 64.dp).padding(horizontal = 20.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Icon(Icons.Outlined.Search, contentDescription = null)
            Column(Modifier.weight(1f)) {
                Text(stringResource(AYMR.strings.browse_search_all_sources))
                Text(
                    text = stringResource(AYMR.strings.browse_search_all_query, query),
                    style = MaterialTheme.typography.bodySmall,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, contentDescription = null)
        }
    }
}

@Composable
private fun BrowseSourceCard(
    source: BrowseSourceRow,
    subtitle: String,
    onOpen: (Boolean) -> Unit,
    onOptions: () -> Unit,
    onPin: () -> Unit,
    lastUsed: Boolean = false,
) {
    if (lastUsed) {
        Surface(
            shape = browseCardShape,
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary),
        ) {
            BrowseSourceCardRow(source, subtitle, onOpen, onOptions, onPin, lastUsed = true)
        }
    } else {
        BrowseSourceCardRow(source, subtitle, onOpen, onOptions, onPin, lastUsed = false)
    }
}

@Composable
private fun BrowseSourceCardRow(
    source: BrowseSourceRow,
    subtitle: String,
    onOpen: (Boolean) -> Unit,
    onOptions: () -> Unit,
    onPin: () -> Unit,
    lastUsed: Boolean,
) {
    val colors = MaterialTheme.colorScheme
    Row(
        modifier = Modifier.fillMaxWidth().heightIn(min = if (lastUsed) 76.dp else 64.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            modifier = Modifier.weight(1f)
                .combinedClickable(
                    onClick = { onOpen(false) },
                    onLongClick = onOptions,
                    onLongClickLabel = stringResource(AYMR.strings.browse_source_options),
                )
                .heightIn(min = if (lastUsed) 76.dp else 64.dp)
                .padding(start = 12.dp, top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            val iconModifier = Modifier.size(if (lastUsed) 48.dp else 40.dp).clip(RoundedCornerShape(12.dp))
            when (source) {
                is BrowseSourceRow.Anime -> AnimeSourceIcon(source.source, iconModifier)
                is BrowseSourceRow.Manga -> MangaSourceIcon(source.source, iconModifier)
            }
            Column {
                Text(
                    text = source.name,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = if (lastUsed) FontWeight.Bold else FontWeight.Normal,
                    color = colors.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                if (subtitle.isNotEmpty()) {
                    Text(
                        text = subtitle,
                        style = with(MaterialTheme.typography) { if (lastUsed) bodySmall else bodyMedium },
                        color = colors.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
        if (source.supportsLatest && lastUsed) {
            Button(onClick = { onOpen(true) }, modifier = Modifier.padding(end = 8.dp)) {
                Text(stringResource(MR.strings.latest))
                Icon(
                    imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                )
            }
        } else if (source.supportsLatest) {
            TextButton(onClick = { onOpen(true) }) { Text(stringResource(MR.strings.latest)) }
        }
        if (!lastUsed) {
            IconToggleButton(checked = source.isPinned, onCheckedChange = { onPin() }) {
                Icon(
                    imageVector = if (source.isPinned) Icons.Filled.PushPin else Icons.Outlined.PushPin,
                    contentDescription = stringResource(
                        if (source.isPinned) MR.strings.action_unpin else MR.strings.action_pin,
                    ),
                    tint = if (source.isPinned) colors.primary else colors.outline,
                )
            }
        }
    }
}
