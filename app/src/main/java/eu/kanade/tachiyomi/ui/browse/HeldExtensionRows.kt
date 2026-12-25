package eu.kanade.tachiyomi.ui.browse

import eu.kanade.tachiyomi.extension.InstallStep

sealed interface HeldExtensionPhase {
    data class Running(val step: InstallStep) : HeldExtensionPhase
    data object Finished : HeldExtensionPhase
    data object Leaving : HeldExtensionPhase
}

data class HeldExtension<out T>(val extension: T, val phase: HeldExtensionPhase) {
    val installStep: InstallStep
        get() = (phase as? HeldExtensionPhase.Running)?.step ?: InstallStep.Installed
}
