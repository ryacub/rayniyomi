package eu.kanade.tachiyomi.ui.browse

import eu.kanade.tachiyomi.extension.InstallStep
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.withTimeoutOrNull

internal const val EXTENSION_RING_CLOSE_MILLIS = 220
internal const val EXTENSION_MOVE_MILLIS = 280
private const val CHECK_MARK_HOLD_MILLIS = 800

// The screen starts to move some frames after the model. A closed row shows nothing, so a longer hold is safe.
private const val LATE_FRAMES_MILLIS = 500L
private const val LIST_CHANGE_LIMIT_MILLIS = 5_000L

/** An available row is named `package-sourceId`. An Android package name cannot contain `-`. */
internal fun extensionPackageOf(rowPkgName: String): String = rowPkgName.substringBefore('-')

sealed interface HeldExtensionPhase {
    data class Running(val step: InstallStep) : HeldExtensionPhase
    data object Finished : HeldExtensionPhase
    data object Leaving : HeldExtensionPhase
}

data class HeldExtension<out T>(val extension: T, val phase: HeldExtensionPhase) {
    val installStep: InstallStep
        get() = (phase as? HeldExtensionPhase.Running)?.step ?: InstallStep.Installed
}

/** Keeps the row of an extension install in place until the finished row can move to its new group. */
internal class HeldExtensionRows<T> {
    private class Entry<T>(val owner: Any, val held: HeldExtension<T>)

    private val entries = MutableStateFlow<Map<String, Entry<T>>>(emptyMap())

    val rows: Flow<Map<String, HeldExtension<T>>> =
        entries.map { current -> current.mapValues { (_, entry) -> entry.held } }

    fun hold(rowPkgName: String, extension: T) = Hold(rowPkgName, extension)

    /** The hold of one install. After a newer hold of the same row starts, this one changes nothing. */
    inner class Hold(private val rowPkgName: String, private val extension: T) {
        fun start() {
            entries.update { current ->
                current + (rowPkgName to entry(HeldExtensionPhase.Running(InstallStep.Idle)))
            }
        }

        fun showStep(step: InstallStep) {
            setPhase(HeldExtensionPhase.Running(step))
        }

        suspend fun finish(awaitListChange: suspend () -> Unit) {
            setPhase(HeldExtensionPhase.Finished)
            withTimeoutOrNull(LIST_CHANGE_LIMIT_MILLIS) {
                delay((EXTENSION_RING_CLOSE_MILLIS + CHECK_MARK_HOLD_MILLIS).toLong())
                awaitListChange()
            } ?: return
            setPhase(HeldExtensionPhase.Leaving)
            delay(EXTENSION_MOVE_MILLIS + LATE_FRAMES_MILLIS)
        }

        fun release() {
            entries.update { current ->
                if (current[rowPkgName]?.owner === this) current - rowPkgName else current
            }
        }

        private fun setPhase(phase: HeldExtensionPhase) {
            entries.update { current ->
                if (current[rowPkgName]?.owner === this) current + (rowPkgName to entry(phase)) else current
            }
        }

        private fun entry(phase: HeldExtensionPhase) = Entry(this, HeldExtension(extension, phase))
    }
}
