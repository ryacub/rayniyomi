package eu.kanade.tachiyomi.ui.browse.common.migration

import androidx.compose.runtime.Immutable
import androidx.lifecycle.viewModelScope
import eu.kanade.presentation.util.StateViewModel
import eu.kanade.tachiyomi.data.migration.EnqueueResult
import eu.kanade.tachiyomi.data.migration.MigrationJobRequest
import eu.kanade.tachiyomi.data.migration.MigrationJobScheduler
import eu.kanade.tachiyomi.data.migration.MigrationJobState
import eu.kanade.tachiyomi.data.migration.MigrationMedia
import eu.kanade.tachiyomi.data.migration.MigrationNotifier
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
import java.util.UUID

internal abstract class MigrationDialogScreenModel(
    private val media: MigrationMedia,
    private val scheduler: MigrationJobScheduler,
    private val notifier: MigrationNotifier,
    private val preferenceStore: PreferenceStore,
) : StateViewModel<MigrationDialogState>(MigrationDialogState()) {

    val migrateFlags: Preference<Int> by lazy {
        preferenceStore.getInt("migrate_flags", Int.MAX_VALUE)
    }

    private val eventChannel = Channel<MigrationDialogEvent>(Channel.CONFLATED)
    val events: Flow<MigrationDialogEvent> = eventChannel.receiveAsFlow()

    private var watching: Job? = null
    private var isOpen = false
    private var session = 0
    private var openPair: Pair<Long, Long>? = null
    private var keepFailure = false

    protected open suspend fun hasLink(oldId: Long): Boolean = false

    protected fun openDialog(oldId: Long, newId: Long) {
        val pair = oldId to newId
        val failed = keepFailure && openPair == pair && state.value.failed
        keepFailure = false
        openPair = pair
        isOpen = true
        session++
        watching?.cancel()
        eventChannel.tryReceive()
        mutableState.value = MigrationDialogState(failed = failed)
        watching = viewModelScope.launch {
            val hasLink = hasLink(oldId)
            mutableState.update { it.copy(hasLink = hasLink) }
            scheduler.findActive(media, oldId, newId)?.let {
                mutableState.update { state -> state.copy(runningReplace = it.replace) }
                watch(it.jobId, newId)
            }
        }
    }

    fun close(keepFailure: Boolean = false) {
        isOpen = false
        this.keepFailure = keepFailure
        watching?.cancel()
    }

    protected fun enqueue(
        newId: Long,
        replace: Boolean,
        savedFlags: Int,
        buildRequest: suspend () -> MigrationJobRequest,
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
        fun isStale() = !isOpen || session != startedIn

        viewModelScope.launch {
            val result = try {
                scheduler.enqueue(buildRequest())
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                logcat(LogPriority.ERROR, e)
                if (!isStale()) mutableState.update { it.copy(job = null, failed = true) }
                return@launch
            }

            if (isStale()) return@launch

            when (result) {
                EnqueueResult.Refused -> mutableState.update { it.copy(job = null, refused = true) }
                is EnqueueResult.Enqueued -> {
                    watching?.cancel()
                    watching = viewModelScope.launch { watch(result.jobId, newId) }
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
                notifier.cancelResult(media, newId)
            }
            is MigrationJobState.Succeeded -> {
                mutableState.update { it.copy(job = null) }
                notifier.cancelResult(media, newId)
                eventChannel.trySend(MigrationDialogEvent.Succeeded)
            }
        }
    }
}

sealed interface MigrationDialogEvent {
    data object Succeeded : MigrationDialogEvent
}

@Immutable
data class MigrationDialogState(
    val job: MigrationJobState? = null,
    val refused: Boolean = false,
    val failed: Boolean = false,
    val runningReplace: Boolean? = null,
    val hasLink: Boolean = false,
) {
    val isMigrating: Boolean
        get() = job is MigrationJobState.Waiting || job is MigrationJobState.Running
}
