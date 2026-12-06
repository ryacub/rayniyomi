package eu.kanade.tachiyomi.ui.browse.manga.migration.search

import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.toMutableStateList
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesIntoMap
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.binding
import dev.zacsweers.metrox.viewmodel.ViewModelKey
import eu.kanade.presentation.browse.migration.MigrationDialogRedesign
import eu.kanade.presentation.browse.migration.MigrationFlagRow
import eu.kanade.presentation.browse.migration.migrationProgressKind
import eu.kanade.presentation.browse.migration.migrationProgressText
import eu.kanade.tachiyomi.data.migration.MigrationJobRequest
import eu.kanade.tachiyomi.data.migration.MigrationJobScheduler
import eu.kanade.tachiyomi.data.migration.MigrationMedia
import eu.kanade.tachiyomi.data.migration.MigrationNotifier
import eu.kanade.tachiyomi.di.appGraph
import eu.kanade.tachiyomi.ui.browse.common.migration.MigrationDialogScreenModel
import eu.kanade.tachiyomi.ui.browse.manga.migration.MangaMigrationFlags
import eu.kanade.tachiyomi.util.system.toast
import tachiyomi.core.common.preference.PreferenceStore
import tachiyomi.domain.entries.manga.model.Manga
import tachiyomi.domain.entries.manga.repository.MangaSourceLinkRepository
import tachiyomi.i18n.MR
import tachiyomi.i18n.aniyomi.AYMR
import tachiyomi.presentation.core.components.LabeledCheckbox
import tachiyomi.presentation.core.components.material.padding
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.screens.LoadingScreen
import java.time.Instant

@Composable
internal fun MigrateMangaDialog(
    oldManga: Manga,
    newManga: Manga,
    screenModel: MigrateMangaDialogScreenModel,
    onDismissRequest: () -> Unit,
    onClickTitle: () -> Unit,
    onPopScreen: () -> Unit,
) {
    val context = LocalContext.current
    val state by screenModel.state.collectAsStateWithLifecycle()
    val newUiPreference = remember { appGraph.uiPreferences.newUi().changes() }
    val newUi by newUiPreference.collectAsStateWithLifecycle(initialValue = null)

    val flags = remember { MangaMigrationFlags.getFlags(oldManga, screenModel.migrateFlags.get()) }
    val selectedFlags = remember { flags.map { it.isDefaultSelected }.toMutableStateList() }

    val activity = LocalActivity.current
    val currentNewUi by rememberUpdatedState(newUi)
    DisposableEffect(oldManga.id, newManga.id) {
        screenModel.open(oldManga, newManga)
        onDispose {
            screenModel.close(keepFailure = currentNewUi == true && activity?.isChangingConfigurations == true)
        }
    }
    val currentOnPopScreen by rememberUpdatedState(onPopScreen)
    LaunchedEffect(screenModel) {
        screenModel.events.collect { currentOnPopScreen() }
    }
    LaunchedEffect(state.failed, newUi) {
        if (state.failed && newUi == false) context.toast(AYMR.strings.migration_failed)
    }
    LaunchedEffect(state.refused) {
        if (state.refused) context.toast(AYMR.strings.migration_already_running)
    }

    fun migrate(replace: Boolean) {
        val selected = MangaMigrationFlags.getSelectedFlagsBitMap(selectedFlags, flags)
        screenModel.migrateManga(
            oldManga,
            newManga,
            replace,
            selected,
            MangaMigrationFlags.savedFlagsBitMap(screenModel.migrateFlags.get(), selected, flags),
        )
    }

    if (newUi == null) return

    if (newUi == true) {
        val newSourceName = remember(newManga.source) { appGraph.mangaSourceManager.getOrStub(newManga.source).name }
        val progressKind = migrationProgressKind(state.job, state.runningReplace)
        MigrationDialogRedesign(
            flags = flags.mapIndexed { index, flag ->
                MigrationFlagRow(stringResource(flag.titleId), selectedFlags[index])
            },
            onToggleFlag = { selectedFlags[it] = !selectedFlags[it] },
            showLinkedSource = state.hasLink,
            failed = state.failed,
            progressText = progressKind?.let { migrationProgressText(it, oldManga.title, newSourceName) },
            mismatchMessage = null,
            showEntryLabel = stringResource(AYMR.strings.action_show_manga),
            onShowEntry = {
                onDismissRequest()
                onClickTitle()
            },
            onShowSeasons = null,
            onCopy = { migrate(replace = false) },
            onMigrate = { migrate(replace = true) },
            onDismissRequest = onDismissRequest,
        )
    } else if (state.isMigrating) {
        LoadingScreen(
            modifier = Modifier
                .background(MaterialTheme.colorScheme.background.copy(alpha = 0.7f)),
        )
    } else {
        AlertDialog(
            onDismissRequest = onDismissRequest,
            title = {
                Text(text = stringResource(MR.strings.migration_dialog_what_to_include))
            },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                ) {
                    flags.forEachIndexed { index, flag ->
                        LabeledCheckbox(
                            label = stringResource(flag.titleId),
                            checked = selectedFlags[index],
                            onCheckedChange = { selectedFlags[index] = it },
                        )
                    }
                    if (state.hasLink) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(MaterialTheme.padding.small),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Check,
                                contentDescription = null,
                                modifier = Modifier.padding(horizontal = 12.dp),
                            )
                            Text(text = stringResource(AYMR.strings.migration_linked_source))
                        }
                    }
                }
            },
            confirmButton = {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(MaterialTheme.padding.extraSmall),
                ) {
                    TextButton(
                        onClick = {
                            onDismissRequest()
                            onClickTitle()
                        },
                    ) {
                        Text(text = stringResource(AYMR.strings.action_show_manga))
                    }

                    Spacer(modifier = Modifier.weight(1f))

                    TextButton(onClick = { migrate(replace = false) }) {
                        Text(text = stringResource(MR.strings.copy))
                    }
                    TextButton(onClick = { migrate(replace = true) }) {
                        Text(text = stringResource(MR.strings.migrate))
                    }
                }
            },
        )
    }
}

@Inject
@ViewModelKey
@ContributesIntoMap(AppScope::class, binding<ViewModel>())
internal class MigrateMangaDialogScreenModel(
    scheduler: MigrationJobScheduler,
    notifier: MigrationNotifier,
    private val sourceLinkRepository: MangaSourceLinkRepository,
    preferenceStore: PreferenceStore,
) : MigrationDialogScreenModel(MigrationMedia.Manga, scheduler, notifier, preferenceStore) {

    override suspend fun hasLink(oldId: Long): Boolean = sourceLinkRepository.getForManga(oldId) != null

    fun open(old: Manga, new: Manga) = openDialog(old.id, new.id)

    fun migrateManga(
        oldManga: Manga,
        newManga: Manga,
        replace: Boolean,
        flags: Int,
        savedFlags: Int,
    ) {
        enqueue(newManga.id, replace, savedFlags) {
            val linkOtherId = if (replace) {
                sourceLinkRepository.getForManga(oldManga.id)?.let {
                    if (it.firstMangaId == oldManga.id) it.secondMangaId else it.firstMangaId
                }
            } else {
                null
            }
            MigrationJobRequest(
                media = MigrationMedia.Manga,
                oldId = oldManga.id,
                newId = newManga.id,
                title = oldManga.title,
                replace = replace,
                flags = flags,
                oldItemFlags = oldManga.chapterFlags,
                oldViewerFlags = oldManga.viewerFlags,
                newDateAdded = if (replace) oldManga.dateAdded else Instant.now().toEpochMilli(),
                linkOtherId = linkOtherId,
            )
        }
    }
}
