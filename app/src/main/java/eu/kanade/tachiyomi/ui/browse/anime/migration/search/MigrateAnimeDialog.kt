package eu.kanade.tachiyomi.ui.browse.anime.migration.search

import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ErrorOutline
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
import eu.kanade.presentation.components.IndicatorSize
import eu.kanade.tachiyomi.animesource.model.FetchType
import eu.kanade.tachiyomi.data.migration.MigrationJobRequest
import eu.kanade.tachiyomi.data.migration.MigrationJobScheduler
import eu.kanade.tachiyomi.data.migration.MigrationMedia
import eu.kanade.tachiyomi.data.migration.MigrationNotifier
import eu.kanade.tachiyomi.di.appGraph
import eu.kanade.tachiyomi.ui.browse.anime.migration.AnimeMigrationFlags
import eu.kanade.tachiyomi.ui.browse.common.migration.MigrationDialogScreenModel
import eu.kanade.tachiyomi.util.system.toast
import tachiyomi.core.common.preference.PreferenceStore
import tachiyomi.domain.entries.anime.model.Anime
import tachiyomi.i18n.MR
import tachiyomi.i18n.aniyomi.AYMR
import tachiyomi.presentation.core.components.LabeledCheckbox
import tachiyomi.presentation.core.components.material.padding
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.screens.LoadingScreen
import java.time.Instant

@Composable
internal fun MigrateAnimeDialog(
    oldAnime: Anime,
    newAnime: Anime,
    screenModel: MigrateAnimeDialogScreenModel,
    onDismissRequest: () -> Unit,
    onClickTitle: () -> Unit,
    onClickSeasons: () -> Unit,
    onPopScreen: () -> Unit,
) {
    val context = LocalContext.current
    val state by screenModel.state.collectAsStateWithLifecycle()
    val newUiPreference = remember { appGraph.uiPreferences.newUi().changes() }
    val newUi by newUiPreference.collectAsStateWithLifecycle(initialValue = null)

    val flags = remember { AnimeMigrationFlags.getFlags(oldAnime, screenModel.migrateFlags.get()) }
    val selectedFlags = remember { flags.map { it.isDefaultSelected }.toMutableStateList() }

    val activity = LocalActivity.current
    val currentNewUi by rememberUpdatedState(newUi)
    DisposableEffect(oldAnime.id, newAnime.id) {
        screenModel.open(oldAnime, newAnime)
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
        val selected = AnimeMigrationFlags.getSelectedFlagsBitMap(selectedFlags, flags)
        screenModel.migrateAnime(
            oldAnime,
            newAnime,
            replace,
            selected,
            AnimeMigrationFlags.savedFlagsBitMap(screenModel.migrateFlags.get(), selected, flags),
        )
    }
    val canMigrate = remember { oldAnime.fetchType == newAnime.fetchType }

    if (newUi == null) return

    if (newUi == true) {
        val newSourceName = remember(newAnime.source) { appGraph.animeSourceManager.getOrStub(newAnime.source).name }
        val progressKind = migrationProgressKind(state.job, state.runningReplace)
        MigrationDialogRedesign(
            flags = flags.mapIndexed { index, flag ->
                MigrationFlagRow(stringResource(flag.titleId), selectedFlags[index])
            },
            onToggleFlag = { selectedFlags[it] = !selectedFlags[it] },
            showLinkedSource = false,
            failed = state.failed,
            progressText = progressKind?.let { migrationProgressText(it, oldAnime.title, newSourceName) },
            mismatchMessage = if (canMigrate) {
                null
            } else {
                stringResource(
                    if (oldAnime.fetchType == FetchType.Seasons) {
                        AYMR.strings.label_cant_migrate_season
                    } else {
                        AYMR.strings.label_cant_migrate_episode
                    },
                )
            },
            showEntryLabel = stringResource(AYMR.strings.action_show_anime),
            onShowEntry = {
                onDismissRequest()
                onClickTitle()
            },
            onShowSeasons = if (newAnime.fetchType != FetchType.Episodes) {
                {
                    onDismissRequest()
                    onClickSeasons()
                }
            } else {
                null
            },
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
                    if (canMigrate) {
                        flags.forEachIndexed { index, flag ->
                            LabeledCheckbox(
                                label = stringResource(flag.titleId),
                                checked = selectedFlags[index],
                                onCheckedChange = { selectedFlags[index] = it },
                            )
                        }
                    } else {
                        val message = if (oldAnime.fetchType == FetchType.Seasons) {
                            AYMR.strings.label_cant_migrate_season
                        } else {
                            AYMR.strings.label_cant_migrate_episode
                        }

                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.ErrorOutline,
                                contentDescription = null,
                                modifier = Modifier.size(IndicatorSize),
                                tint = MaterialTheme.colorScheme.error,
                            )
                            Text(
                                text = stringResource(message),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.error,
                            )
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
                        Text(text = stringResource(AYMR.strings.action_show_anime))
                    }

                    if (newAnime.fetchType != FetchType.Episodes) {
                        TextButton(
                            onClick = {
                                onDismissRequest()
                                onClickSeasons()
                            },
                        ) {
                            Text(text = stringResource(AYMR.strings.label_show_seasons))
                        }
                    }

                    Spacer(modifier = Modifier.weight(1f))

                    if (canMigrate) {
                        TextButton(onClick = { migrate(replace = false) }) {
                            Text(text = stringResource(MR.strings.copy))
                        }
                        TextButton(onClick = { migrate(replace = true) }) {
                            Text(text = stringResource(MR.strings.migrate))
                        }
                    }
                }
            },
        )
    }
}

@Inject
@ViewModelKey
@ContributesIntoMap(AppScope::class, binding<ViewModel>())
internal class MigrateAnimeDialogScreenModel(
    scheduler: MigrationJobScheduler,
    notifier: MigrationNotifier,
    preferenceStore: PreferenceStore,
) : MigrationDialogScreenModel(MigrationMedia.Anime, scheduler, notifier, preferenceStore) {

    fun open(old: Anime, new: Anime) = openDialog(old.id, new.id)

    fun migrateAnime(
        oldAnime: Anime,
        newAnime: Anime,
        replace: Boolean,
        flags: Int,
        savedFlags: Int,
    ) {
        enqueue(newAnime.id, replace, savedFlags) {
            MigrationJobRequest(
                media = MigrationMedia.Anime,
                oldId = oldAnime.id,
                newId = newAnime.id,
                title = oldAnime.title,
                replace = replace,
                flags = flags,
                oldItemFlags = oldAnime.episodeFlags,
                oldViewerFlags = oldAnime.viewerFlags,
                newDateAdded = if (replace) oldAnime.dateAdded else Instant.now().toEpochMilli(),
                linkOtherId = null,
            )
        }
    }
}
