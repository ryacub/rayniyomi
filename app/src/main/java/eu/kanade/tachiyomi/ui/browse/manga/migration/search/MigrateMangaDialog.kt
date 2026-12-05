package eu.kanade.tachiyomi.ui.browse.manga.migration.search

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
import eu.kanade.domain.entries.manga.interactor.UpdateManga
import eu.kanade.domain.entries.manga.model.hasCustomCover
import eu.kanade.domain.source.manga.interactor.UpdateMangaFromRemote
import eu.kanade.presentation.browse.migration.MigrationDialogRedesign
import eu.kanade.presentation.browse.migration.MigrationFlagRow
import eu.kanade.presentation.browse.migration.migrationProgressKind
import eu.kanade.presentation.browse.migration.migrationProgressText
import eu.kanade.presentation.util.StateViewModel
import eu.kanade.tachiyomi.data.cache.MangaCoverCache
import eu.kanade.tachiyomi.data.download.manga.MangaDownloadManager
import eu.kanade.tachiyomi.data.migration.EnqueueResult
import eu.kanade.tachiyomi.data.migration.MigrationJobRequest
import eu.kanade.tachiyomi.data.migration.MigrationJobScheduler
import eu.kanade.tachiyomi.data.migration.MigrationJobState
import eu.kanade.tachiyomi.data.migration.MigrationMedia
import eu.kanade.tachiyomi.data.migration.MigrationNotifier
import eu.kanade.tachiyomi.data.track.EnhancedMangaTracker
import eu.kanade.tachiyomi.data.track.TrackerManager
import eu.kanade.tachiyomi.di.appGraph
import eu.kanade.tachiyomi.source.MangaSource
import eu.kanade.tachiyomi.ui.browse.manga.migration.MangaMigrationFlags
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
import tachiyomi.domain.category.manga.interactor.GetMangaCategories
import tachiyomi.domain.category.manga.interactor.SetMangaCategories
import tachiyomi.domain.entries.manga.model.Manga
import tachiyomi.domain.entries.manga.model.MangaUpdate
import tachiyomi.domain.entries.manga.repository.MangaSourceLinkRepository
import tachiyomi.domain.items.chapter.interactor.GetChaptersByMangaId
import tachiyomi.domain.items.chapter.interactor.UpdateChapter
import tachiyomi.domain.items.chapter.model.toChapterUpdate
import tachiyomi.domain.source.manga.service.MangaSourceManager
import tachiyomi.domain.track.manga.interactor.GetMangaTracks
import tachiyomi.domain.track.manga.interactor.InsertMangaTrack
import tachiyomi.i18n.MR
import tachiyomi.i18n.aniyomi.AYMR
import tachiyomi.presentation.core.components.LabeledCheckbox
import tachiyomi.presentation.core.components.material.padding
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.screens.LoadingScreen
import java.time.Instant
import java.util.UUID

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

    val flags = remember { MangaMigrationFlags.getFlags(oldManga, screenModel.migrateFlags.get()) }
    val selectedFlags = remember { flags.map { it.isDefaultSelected }.toMutableStateList() }

    DisposableEffect(oldManga.id, newManga.id) {
        screenModel.open(oldManga, newManga)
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
        val selected = MangaMigrationFlags.getSelectedFlagsBitMap(selectedFlags, flags)
        screenModel.migrateManga(
            oldManga,
            newManga,
            replace,
            selected,
            MangaMigrationFlags.savedFlagsBitMap(screenModel.migrateFlags.get(), selected, flags),
        )
    }

    val newUiPreference = remember { appGraph.uiPreferences.newUi().changes() }
    val newUi by newUiPreference.collectAsStateWithLifecycle(initialValue = null)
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
            progressText = progressKind?.let { migrationProgressText(it, newManga.title, newSourceName) },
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
    private val scheduler: MigrationJobScheduler,
    private val notifier: MigrationNotifier,
    private val sourceLinkRepository: MangaSourceLinkRepository,
    private val preferenceStore: PreferenceStore,
) : StateViewModel<MigrateMangaDialogScreenModel.State>(State()) {

    val migrateFlags: Preference<Int> by lazy {
        preferenceStore.getInt("migrate_flags", Int.MAX_VALUE)
    }

    private val eventChannel = Channel<Event>(Channel.CONFLATED)
    val events: Flow<Event> = eventChannel.receiveAsFlow()

    private var watching: Job? = null
    private var isOpen = false
    private var session = 0

    fun open(old: Manga, new: Manga) {
        isOpen = true
        session++
        watching?.cancel()
        eventChannel.tryReceive()
        mutableState.value = State()
        watching = viewModelScope.launch {
            val hasLink = sourceLinkRepository.getForManga(old.id) != null
            mutableState.update { it.copy(hasLink = hasLink) }
            scheduler.findActive(MigrationMedia.Manga, old.id, new.id)?.let {
                mutableState.update { state -> state.copy(runningReplace = it.replace) }
                watch(it.jobId, new.id)
            }
        }
    }

    fun close() {
        isOpen = false
        watching?.cancel()
    }

    fun migrateManga(
        oldManga: Manga,
        newManga: Manga,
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
                val linkOtherId = if (replace) {
                    sourceLinkRepository.getForManga(oldManga.id)?.let {
                        if (it.firstMangaId == oldManga.id) it.secondMangaId else it.firstMangaId
                    }
                } else {
                    null
                }
                scheduler.enqueue(
                    MigrationJobRequest(
                        media = MigrationMedia.Manga,
                        oldId = oldManga.id,
                        newId = newManga.id,
                        title = newManga.title,
                        replace = replace,
                        flags = flags,
                        oldDateAdded = oldManga.dateAdded,
                        oldItemFlags = oldManga.chapterFlags,
                        oldViewerFlags = oldManga.viewerFlags,
                        newDateAdded = if (replace) oldManga.dateAdded else Instant.now().toEpochMilli(),
                        linkOtherId = linkOtherId,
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
                    watching = viewModelScope.launch { watch(result.jobId, newManga.id) }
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
                notifier.cancelResult(MigrationMedia.Manga, newId)
            }
            is MigrationJobState.Succeeded -> {
                mutableState.update { it.copy(job = null) }
                notifier.cancelResult(MigrationMedia.Manga, newId)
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
        val hasLink: Boolean = false,
    ) {
        val isMigrating: Boolean
            get() = job is MigrationJobState.Waiting || job is MigrationJobState.Running
    }
}
