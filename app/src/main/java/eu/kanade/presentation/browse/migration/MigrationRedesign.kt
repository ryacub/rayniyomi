package eu.kanade.presentation.browse.migration

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.SwapVert
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import eu.kanade.presentation.browse.browseCardShape
import eu.kanade.presentation.components.AppBar
import eu.kanade.presentation.entries.components.ItemCover
import eu.kanade.presentation.theme.TachiyomiPreviewTheme
import eu.kanade.tachiyomi.data.migration.MigrationJobState
import tachiyomi.i18n.MR
import tachiyomi.i18n.aniyomi.AYMR
import tachiyomi.presentation.core.components.material.Scaffold
import tachiyomi.presentation.core.i18n.stringResource

data class MigrationTitleItem(val id: Long, val title: String, val cover: Any?)

@Composable
fun MigrationTitleListRedesign(
    title: String?,
    titles: List<MigrationTitleItem>,
    navigateUp: () -> Unit,
    onClickItem: (Long) -> Unit,
    onClickCover: (Long) -> Unit,
    onClickRecover: () -> Unit,
) {
    Scaffold(
        topBar = { scrollBehavior ->
            AppBar(
                titleContent = {
                    Text(
                        text = title.orEmpty(),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Normal,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
                backgroundColor = MaterialTheme.colorScheme.background,
                navigateUp = navigateUp,
                actions = {
                    if (titles.isNotEmpty()) {
                        IconButton(onClick = onClickRecover) {
                            Icon(
                                imageVector = Icons.Outlined.SwapVert,
                                contentDescription = stringResource(MR.strings.recovery_title),
                            )
                        }
                    }
                },
                scrollBehavior = scrollBehavior,
            )
        },
    ) { contentPadding ->
        if (titles.isEmpty()) {
            Box(
                modifier = Modifier.fillMaxSize().padding(
                    contentPadding,
                ).padding(top = 96.dp, start = 24.dp, end = 24.dp),
                contentAlignment = Alignment.TopCenter,
            ) {
                Text(
                    text = stringResource(MR.strings.empty_screen),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            return@Scaffold
        }
        LazyColumn(
            modifier = Modifier.windowInsetsPadding(
                WindowInsets.displayCutout.only(WindowInsetsSides.Horizontal),
            ),
            contentPadding = contentPadding,
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            items(titles, key = { it.id }) { item ->
                MigrationTitleRow(
                    item = item,
                    onClickItem = { onClickItem(item.id) },
                    onClickCover = { onClickCover(item.id) },
                )
            }
        }
    }
}

@Composable
private fun MigrationTitleRow(
    item: MigrationTitleItem,
    onClickItem: () -> Unit,
    onClickCover: () -> Unit,
) {
    Surface(
        onClick = onClickItem,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
        shape = browseCardShape,
        color = MaterialTheme.colorScheme.surfaceContainer,
    ) {
        Row(
            modifier = Modifier.padding(8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(modifier = Modifier.size(width = 40.dp, height = 56.dp).clip(RoundedCornerShape(8.dp))) {
                ItemCover.Book(
                    data = item.cover,
                    modifier = Modifier.fillMaxSize(),
                    shape = RoundedCornerShape(8.dp),
                    onClick = onClickCover,
                )
            }
            Text(
                text = item.title,
                modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.bodyLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

data class MigrationFlagRow(val label: String, val checked: Boolean)

enum class MigrationProgressKind { Migrating, Copying, WaitingToMigrate, WaitingToCopy }

fun migrationProgressKind(job: MigrationJobState?, replace: Boolean?): MigrationProgressKind? {
    val migrate = replace != false
    return when (job) {
        is MigrationJobState.Waiting -> when {
            job.position > 0 && migrate -> MigrationProgressKind.WaitingToMigrate
            job.position > 0 -> MigrationProgressKind.WaitingToCopy
            migrate -> MigrationProgressKind.Migrating
            else -> MigrationProgressKind.Copying
        }
        MigrationJobState.Running -> if (migrate) MigrationProgressKind.Migrating else MigrationProgressKind.Copying
        else -> null
    }
}

@Composable
fun migrationProgressText(kind: MigrationProgressKind, title: String, newSourceName: String): String {
    val resource = when (kind) {
        MigrationProgressKind.Migrating -> AYMR.strings.migration_progress_migrating
        MigrationProgressKind.Copying -> AYMR.strings.migration_progress_copying
        MigrationProgressKind.WaitingToMigrate -> AYMR.strings.migration_progress_waiting_migrate
        MigrationProgressKind.WaitingToCopy -> AYMR.strings.migration_progress_waiting_copy
    }
    return stringResource(resource, title, newSourceName)
}

@Composable
fun MigrationDialogRedesign(
    flags: List<MigrationFlagRow>,
    onToggleFlag: (Int) -> Unit,
    showLinkedSource: Boolean,
    failed: Boolean,
    progressText: String?,
    mismatchMessage: String?,
    showEntryLabel: String,
    onShowEntry: () -> Unit,
    onShowSeasons: (() -> Unit)?,
    onCopy: () -> Unit,
    onMigrate: () -> Unit,
    onDismissRequest: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismissRequest,
        title = {
            Column {
                if (failed) {
                    Text(
                        text = stringResource(AYMR.strings.migration_failed),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.padding(bottom = 8.dp),
                    )
                }
                Text(text = stringResource(MR.strings.migration_dialog_what_to_include))
            }
        },
        text = {
            when {
                progressText != null -> Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    CircularProgressIndicator(modifier = Modifier.size(32.dp), strokeWidth = 3.dp)
                    Text(text = progressText, style = MaterialTheme.typography.bodyMedium)
                }
                mismatchMessage != null -> Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = Icons.Outlined.ErrorOutline,
                        contentDescription = null,
                        modifier = Modifier.size(24.dp),
                        tint = MaterialTheme.colorScheme.error,
                    )
                    Text(
                        text = mismatchMessage,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
                else -> Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    flags.forEachIndexed { index, flag ->
                        MigrationFlagCheckRow(flag = flag, onToggle = { onToggleFlag(index) })
                    }
                    if (showLinkedSource) {
                        MigrationLinkedSourceRow()
                    }
                }
            }
        },
        confirmButton = {
            if (progressText == null) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    TextButton(onClick = onShowEntry) { Text(text = showEntryLabel) }
                    if (onShowSeasons != null) {
                        TextButton(onClick = onShowSeasons) {
                            Text(text = stringResource(AYMR.strings.label_show_seasons))
                        }
                    }
                    Spacer(modifier = Modifier.weight(1f))
                    if (mismatchMessage == null) {
                        TextButton(onClick = onCopy) { Text(text = stringResource(MR.strings.copy)) }
                        TextButton(onClick = onMigrate) { Text(text = stringResource(MR.strings.migrate)) }
                    }
                }
            }
        },
    )
}

@Composable
private fun MigrationFlagCheckRow(flag: MigrationFlagRow, onToggle: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .toggleable(value = flag.checked, role = Role.Checkbox, onValueChange = { onToggle() }),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Checkbox(checked = flag.checked, onCheckedChange = null)
        Text(text = flag.label, style = MaterialTheme.typography.bodyLarge)
    }
}

@Composable
private fun MigrationLinkedSourceRow() {
    Row(
        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Icon(
            imageVector = Icons.Outlined.Check,
            contentDescription = null,
            modifier = Modifier.width(48.dp).padding(horizontal = 12.dp),
            tint = MaterialTheme.colorScheme.primary,
        )
        Text(text = stringResource(AYMR.strings.migration_linked_source), style = MaterialTheme.typography.bodyLarge)
    }
}

@PreviewLightDark
@Composable
private fun MigrationTitleListPreview() {
    TachiyomiPreviewTheme {
        MigrationTitleListRedesign(
            title = "Source name",
            titles = listOf(MigrationTitleItem(1, "A one-line title", null), MigrationTitleItem(2, "Another", null)),
            navigateUp = {},
            onClickItem = {},
            onClickCover = {},
            onClickRecover = {},
        )
    }
}

@PreviewLightDark
@Composable
private fun MigrationTitleListEmptyPreview() {
    TachiyomiPreviewTheme {
        MigrationTitleListRedesign(
            title = "Source name",
            titles = emptyList(),
            navigateUp = {},
            onClickItem = {},
            onClickCover = {},
            onClickRecover = {},
        )
    }
}

@PreviewLightDark
@Composable
private fun MigrationDialogChoicesPreview() {
    TachiyomiPreviewTheme {
        MigrationDialogRedesign(
            flags = listOf(MigrationFlagRow("Chapters", true), MigrationFlagRow("Categories", false)),
            onToggleFlag = {},
            showLinkedSource = true,
            failed = true,
            progressText = null,
            mismatchMessage = null,
            showEntryLabel = "Show manga",
            onShowEntry = {},
            onShowSeasons = null,
            onCopy = {},
            onMigrate = {},
            onDismissRequest = {},
        )
    }
}

@PreviewLightDark
@Composable
private fun MigrationDialogProgressPreview() {
    TachiyomiPreviewTheme {
        MigrationDialogRedesign(
            flags = emptyList(),
            onToggleFlag = {},
            showLinkedSource = false,
            failed = false,
            progressText = "Migrating Title to Source",
            mismatchMessage = null,
            showEntryLabel = "Show manga",
            onShowEntry = {},
            onShowSeasons = null,
            onCopy = {},
            onMigrate = {},
            onDismissRequest = {},
        )
    }
}
