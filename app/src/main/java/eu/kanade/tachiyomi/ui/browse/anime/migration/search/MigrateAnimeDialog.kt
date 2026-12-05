package eu.kanade.tachiyomi.ui.browse.anime.migration.search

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
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.toMutableStateList
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesIntoMap
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.binding
import dev.zacsweers.metrox.viewmodel.ViewModelKey
import eu.kanade.domain.entries.anime.interactor.UpdateAnime
import eu.kanade.domain.entries.anime.model.hasCustomBackground
import eu.kanade.domain.entries.anime.model.hasCustomCover
import eu.kanade.domain.entries.anime.model.toSAnime
import eu.kanade.domain.items.episode.interactor.SyncEpisodesWithSource
import eu.kanade.domain.items.episode.model.toSourceEpisodes
import eu.kanade.presentation.browse.migration.MigrationDialogRedesign
import eu.kanade.presentation.browse.migration.MigrationFlagRow
import eu.kanade.presentation.browse.migration.migrationProgressKind
import eu.kanade.presentation.browse.migration.migrationProgressText
import eu.kanade.presentation.components.IndicatorSize
import eu.kanade.presentation.util.StateViewModel
import eu.kanade.tachiyomi.animesource.AnimeSource
import eu.kanade.tachiyomi.animesource.model.FetchType
import eu.kanade.tachiyomi.animesource.model.SEpisode
import eu.kanade.tachiyomi.data.cache.AnimeBackgroundCache
import eu.kanade.tachiyomi.data.cache.AnimeCoverCache
import eu.kanade.tachiyomi.data.download.anime.AnimeDownloadManager
import eu.kanade.tachiyomi.data.migration.EnqueueResult
import eu.kanade.tachiyomi.data.migration.MigrationJobRequest
import eu.kanade.tachiyomi.data.migration.MigrationJobScheduler
import eu.kanade.tachiyomi.data.migration.MigrationJobState
import eu.kanade.tachiyomi.data.migration.MigrationMedia
import eu.kanade.tachiyomi.data.migration.MigrationNotifier
import eu.kanade.tachiyomi.data.track.EnhancedAnimeTracker
import eu.kanade.tachiyomi.data.track.TrackerManager
import eu.kanade.tachiyomi.di.appGraph
import eu.kanade.tachiyomi.ui.browse.anime.migration.AnimeMigrationFlags
import eu.kanade.tachiyomi.util.system.toast
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.transformWhile
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import logcat.LogPriority
import tachiyomi.core.common.preference.Preference
import tachiyomi.core.common.preference.PreferenceStore
import tachiyomi.core.common.util.system.logcat
import tachiyomi.data.source.anime.AnimeSourceGateway
import tachiyomi.domain.category.anime.interactor.GetAnimeCategories
import tachiyomi.domain.category.anime.interactor.SetAnimeCategories
import tachiyomi.domain.entries.anime.model.Anime
import tachiyomi.domain.entries.anime.model.AnimeUpdate
import tachiyomi.domain.items.episode.interactor.GetEpisodesByAnimeId
import tachiyomi.domain.items.episode.interactor.UpdateEpisode
import tachiyomi.domain.items.episode.model.toEpisodeUpdate
import tachiyomi.domain.source.anime.service.AnimeSourceManager
import tachiyomi.domain.track.anime.interactor.GetAnimeTracks
import tachiyomi.domain.track.anime.interactor.InsertAnimeTrack
import tachiyomi.i18n.MR
import tachiyomi.i18n.aniyomi.AYMR
import tachiyomi.presentation.core.components.LabeledCheckbox
import tachiyomi.presentation.core.components.material.padding
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.screens.LoadingScreen
import java.time.Instant
import java.util.UUID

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

    val flags = remember { AnimeMigrationFlags.getFlags(oldAnime, screenModel.migrateFlags.get()) }
    val selectedFlags = remember { flags.map { it.isDefaultSelected }.toMutableStateList() }

    DisposableEffect(oldAnime.id, newAnime.id) {
        screenModel.open(oldAnime, newAnime)
        onDispose { screenModel.close() }
    }
    LaunchedEffect(screenModel) {
        screenModel.events.collect { onPopScreen() }
    }
    LaunchedEffect(state.failed) {
        if (state.failed) context.toast(AYMR.strings.migration_failed)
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

    val newUiPreference = remember { appGraph.uiPreferences.newUi().changes() }
    val newUi by newUiPreference.collectAsStateWithLifecycle(initialValue = null)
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
            progressText = progressKind?.let { migrationProgressText(it, newAnime.title, newSourceName) },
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
    private val scheduler: MigrationJobScheduler,
    private val notifier: MigrationNotifier,
    private val preferenceStore: PreferenceStore,
) : StateViewModel<MigrateAnimeDialogScreenModel.State>(State()) {

    val migrateFlags: Preference<Int> by lazy {
        preferenceStore.getInt("migrate_flags", Int.MAX_VALUE)
    }

    private val eventChannel = Channel<Event>(Channel.CONFLATED)
    val events: Flow<Event> = eventChannel.receiveAsFlow()

    private var watching: Job? = null
    private var isOpen = false
    private var session = 0

    fun open(old: Anime, new: Anime) {
        isOpen = true
        session++
        watching?.cancel()
        eventChannel.tryReceive()
        mutableState.value = State()
        watching = viewModelScope.launch {
            scheduler.findActive(MigrationMedia.Anime, old.id, new.id)?.let {
                mutableState.update { state -> state.copy(runningReplace = it.replace) }
                watch(it.jobId, new.id)
            }
        }
    }

    fun close() {
        isOpen = false
        watching?.cancel()
    }

    fun migrateAnime(
        oldAnime: Anime,
        newAnime: Anime,
        replace: Boolean,
        flags: Int,
        savedFlags: Int,
    ) {
        if (state.value.isMigrating) return
        migrateFlags.set(savedFlags)
        mutableState.update {
            it.copy(
                job = MigrationJobState.Waiting(0),
                refused = false,
                failed = false,
                runningReplace = replace,
            )
        }

        val startedIn = session

        viewModelScope.launch {
            val result = try {
                scheduler.enqueue(
                    MigrationJobRequest(
                        media = MigrationMedia.Anime,
                        oldId = oldAnime.id,
                        newId = newAnime.id,
                        title = newAnime.title,
                        replace = replace,
                        flags = flags,
                        oldDateAdded = oldAnime.dateAdded,
                        oldItemFlags = oldAnime.episodeFlags,
                        oldViewerFlags = oldAnime.viewerFlags,
                        newDateAdded = if (replace) oldAnime.dateAdded else Instant.now().toEpochMilli(),
                        linkOtherId = null,
                    ),
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                logcat(LogPriority.ERROR, e)
                mutableState.update { it.copy(job = null, failed = true) }
                return@launch
            }

            when (result) {
                EnqueueResult.Refused -> mutableState.update { it.copy(job = null, refused = true) }
                is EnqueueResult.Enqueued -> if (isOpen && session == startedIn) {
                    watching?.cancel()
                    watching = viewModelScope.launch { watch(result.jobId, newAnime.id) }
                }
            }
        }
    }

    private suspend fun watch(jobId: UUID, newId: Long) {
        scheduler.observe(jobId, newId)
            .transformWhile {
                emit(it)
                it is MigrationJobState.Waiting || it is MigrationJobState.Running
            }
            .collect { onJobState(it, newId) }
    }

    private fun onJobState(jobState: MigrationJobState, newId: Long) {
        when (jobState) {
            is MigrationJobState.Waiting, MigrationJobState.Running -> mutableState.update { it.copy(job = jobState) }
            is MigrationJobState.Failed -> {
                mutableState.update { it.copy(job = null, failed = true) }
                notifier.cancelResult(MigrationMedia.Anime, newId)
            }
            is MigrationJobState.Succeeded -> {
                mutableState.update { it.copy(job = null) }
                notifier.cancelResult(MigrationMedia.Anime, newId)
                eventChannel.trySend(Event.Succeeded)
            }
        }
    }

    sealed interface Event {
        data object Succeeded : Event
    }

    @Immutable
    data class State(
        val job: MigrationJobState? = null,
        val refused: Boolean = false,
        val failed: Boolean = false,
        val runningReplace: Boolean? = null,
    ) {
        val isMigrating: Boolean
            get() = job is MigrationJobState.Waiting || job is MigrationJobState.Running
    }
}
