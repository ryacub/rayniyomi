package eu.kanade.tachiyomi.ui.browse.anime.extension

import android.app.Application
import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.icerock.moko.resources.StringResource
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesIntoMap
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.binding
import dev.zacsweers.metrox.viewmodel.ViewModelKey
import eu.kanade.domain.base.BasePreferences
import eu.kanade.domain.extension.anime.interactor.GetAnimeExtensionsByType
import eu.kanade.domain.source.service.SourcePreferences
import eu.kanade.presentation.components.SEARCH_DEBOUNCE_MILLIS
import eu.kanade.presentation.util.StateViewModel
import eu.kanade.tachiyomi.animesource.online.AnimeHttpSource
import eu.kanade.tachiyomi.di.ViewModelIoDispatcher
import eu.kanade.tachiyomi.extension.InstallStep
import eu.kanade.tachiyomi.extension.anime.AnimeExtensionManager
import eu.kanade.tachiyomi.extension.anime.model.AnimeExtension
import eu.kanade.tachiyomi.extension.completeInstall
import eu.kanade.tachiyomi.extension.dismissInstallError
import eu.kanade.tachiyomi.extension.withInstallStep
import eu.kanade.tachiyomi.ui.browse.HeldExtension
import eu.kanade.tachiyomi.util.system.LocaleHelper
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onCompletion
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import tachiyomi.core.common.util.lang.launchIO
import tachiyomi.i18n.MR
import java.util.concurrent.ConcurrentHashMap
import kotlin.coroutines.cancellation.CancellationException
import kotlin.time.Duration.Companion.seconds

@Inject
@ViewModelKey
@ContributesIntoMap(AppScope::class, binding<ViewModel>())
class AnimeExtensionsScreenModel(
    preferences: SourcePreferences,
    basePreferences: BasePreferences,
    private val extensionManager: AnimeExtensionManager,
    private val getExtensions: GetAnimeExtensionsByType,
    private val application: Application,
    @ViewModelIoDispatcher private val installDispatcher: CoroutineDispatcher = Dispatchers.IO,
) : StateViewModel<AnimeExtensionsScreenModel.State>(State()) {

    private val currentDownloads = MutableStateFlow<Map<String, InstallStep>>(hashMapOf())
    private val activeInstallations = ConcurrentHashMap<String, Job>()

    init {
        val extensionMapper: (Map<String, InstallStep>) -> ((AnimeExtension) -> AnimeExtensionUiModel.Item) = { map ->
            {
                AnimeExtensionUiModel.Item(it, map[it.pkgName] ?: InstallStep.Idle)
            }
        }
        val queryFilter: (String) -> ((AnimeExtension) -> Boolean) = { query ->
            filter@{ extension ->
                if (query.isEmpty()) return@filter true
                query.split(",").any { _input ->
                    val input = _input.trim()
                    if (input.isEmpty()) return@any false
                    when (extension) {
                        is AnimeExtension.Available -> {
                            extension.sources.any {
                                it.name.contains(input, ignoreCase = true) ||
                                    it.baseUrl.contains(input, ignoreCase = true) ||
                                    it.id == input.toLongOrNull()
                            } ||
                                extension.name.contains(input, ignoreCase = true)
                        }
                        is AnimeExtension.Installed -> {
                            extension.sources.any {
                                it.name.contains(input, ignoreCase = true) ||
                                    it.id == input.toLongOrNull() ||
                                    if (it is AnimeHttpSource) {
                                        it.baseUrl.contains(
                                            input,
                                            ignoreCase = true,
                                        )
                                    } else {
                                        false
                                    }
                            } ||
                                extension.name.contains(input, ignoreCase = true)
                        }
                        is AnimeExtension.Untrusted -> extension.name.contains(
                            input,
                            ignoreCase = true,
                        )
                    }
                }
            }
        }

        viewModelScope.launchIO {
            combine(
                state.map { it.searchQuery }.distinctUntilChanged().debounce(SEARCH_DEBOUNCE_MILLIS),
                currentDownloads,
                getExtensions.subscribe(),
            ) { query, downloads, (_updates, _installed, _available, _untrusted, _versions) ->
                val searchQuery = query ?: ""

                val itemsGroups: ItemGroups = mutableMapOf()

                val updates = _updates.filter(queryFilter(searchQuery)).map(
                    extensionMapper(downloads),
                )
                if (updates.isNotEmpty()) {
                    itemsGroups[AnimeExtensionUiModel.Header.Resource(MR.strings.ext_updates_pending)] = updates
                }

                val installed = _installed.filter(queryFilter(searchQuery)).map(
                    extensionMapper(downloads),
                )
                val untrusted = _untrusted.filter(queryFilter(searchQuery)).map(
                    extensionMapper(downloads),
                )
                if (installed.isNotEmpty() || untrusted.isNotEmpty()) {
                    itemsGroups[AnimeExtensionUiModel.Header.Resource(MR.strings.ext_installed)] = installed + untrusted
                }

                val languagesWithExtensions = _available
                    .filter(queryFilter(searchQuery))
                    .groupBy { it.lang }
                    .toSortedMap(LocaleHelper.comparator)
                    .map { (lang, exts) ->
                        AnimeExtensionUiModel.Header.Text(
                            LocaleHelper.getSourceDisplayName(lang, application),
                        ) to exts.map(extensionMapper(downloads))
                    }

                if (languagesWithExtensions.isNotEmpty()) {
                    itemsGroups.putAll(languagesWithExtensions)
                }

                itemsGroups to _versions
            }
                .collectLatest { (groups, versions) ->
                    mutableState.update { state ->
                        state.copy(
                            isLoading = false,
                            items = groups,
                            availableVersions = versions,
                        )
                    }
                }
        }
        viewModelScope.launchIO { findAvailableExtensions() }

        preferences.animeExtensionUpdatesCount().changes()
            .onEach { mutableState.update { state -> state.copy(updates = it) } }
            .launchIn(viewModelScope)

        basePreferences.extensionInstaller().changes()
            .onEach { mutableState.update { state -> state.copy(installer = it) } }
            .launchIn(viewModelScope)
    }

    fun search(query: String?) {
        mutableState.update {
            it.copy(searchQuery = query)
        }
    }

    fun updateAllExtensions() {
        viewModelScope.launchIO {
            state.value.items.values.flatten()
                .map { it.extension }
                .filterIsInstance<AnimeExtension.Installed>()
                .filter { it.hasUpdate }
                .forEach(::updateExtension)
        }
    }

    fun installExtension(extension: AnimeExtension.Available) {
        startInstall(extension) { extensionManager.installExtension(extension) }
    }

    fun updateExtension(extension: AnimeExtension.Installed) {
        startInstall(extension) { extensionManager.updateExtension(extension) }
    }

    private fun startInstall(extension: AnimeExtension, flow: () -> Flow<InstallStep>) {
        val job = viewModelScope.launch(installDispatcher, CoroutineStart.LAZY) {
            try {
                flow().collectToInstallUpdate(extension)
            } finally {
                synchronized(activeInstallations) {
                    activeInstallations.remove(extension.pkgName, coroutineContext[Job])
                }
            }
        }
        synchronized(activeInstallations) {
            if (activeInstallations.putIfAbsent(extension.pkgName, job) == null) {
                job.start()
            } else {
                job.cancel()
            }
        }
    }

    fun retryInstallUpdateExtension(extension: AnimeExtension) {
        when (extension) {
            is AnimeExtension.Available -> installExtension(extension)
            is AnimeExtension.Installed -> if (extension.hasUpdate) updateExtension(extension)
            is AnimeExtension.Untrusted -> Unit
        }
    }

    fun cancelInstallUpdateExtension(extension: AnimeExtension) {
        synchronized(activeInstallations) {
            val job = activeInstallations[extension.pkgName] ?: return@synchronized
            extensionManager.cancelInstallUpdateExtension(extension)
            if (activeInstallations.remove(extension.pkgName, job)) {
                currentDownloads.update { it - extension.pkgName }
                job.cancel()
            }
        }
    }

    private fun addDownloadState(extension: AnimeExtension, installStep: InstallStep) {
        currentDownloads.update { it.withInstallStep(extension.pkgName, installStep) }
    }

    private fun removeDownloadState(extension: AnimeExtension) {
        currentDownloads.update { it.completeInstall(extension.pkgName) }
    }

    fun dismissInstallError(extension: AnimeExtension) {
        currentDownloads.update { it.dismissInstallError(extension.pkgName) }
    }

    private suspend fun Flow<InstallStep>.collectToInstallUpdate(extension: AnimeExtension) {
        val job = currentCoroutineContext()[Job]
        var lastInstallStep: InstallStep? = null
        onEach { installStep ->
            synchronized(activeInstallations) {
                if (activeInstallations[extension.pkgName] !== job) return@onEach
                lastInstallStep = installStep
                if (installStep != InstallStep.Error) {
                    addDownloadState(extension, installStep)
                }
            }
        }
            .onCompletion { cause ->
                synchronized(activeInstallations) {
                    if (!activeInstallations.remove(extension.pkgName, job)) return@onCompletion
                    when {
                        lastInstallStep == InstallStep.Error && cause !is CancellationException -> {
                            addDownloadState(extension, InstallStep.Error)
                        }
                        lastInstallStep != null -> removeDownloadState(extension)
                    }
                }
            }
            .collect()
    }

    fun uninstallExtension(extension: AnimeExtension) {
        extensionManager.uninstallExtension(extension)
    }

    fun uninstallExtension(pkgName: String) {
        extensionManager.uninstallExtension(pkgName)
    }

    fun findAvailableExtensions() {
        viewModelScope.launchIO {
            mutableState.update { it.copy(isRefreshing = true) }
            extensionManager.findAvailableExtensions()

            // Fake slower refresh so it doesn't seem like it's not doing anything
            delay(1.seconds)

            mutableState.update { it.copy(isRefreshing = false) }
        }
    }

    fun trustExtension(extension: AnimeExtension.Untrusted) {
        viewModelScope.launch {
            extensionManager.trust(extension)
        }
    }

    @Immutable
    data class State(
        val isLoading: Boolean = true,
        val isRefreshing: Boolean = false,
        val items: ItemGroups = mutableMapOf(),
        val updates: Int = 0,
        val installer: BasePreferences.ExtensionInstaller? = null,
        val searchQuery: String? = null,
        val availableVersions: Map<String, String> = emptyMap(),
        val heldRows: Map<String, HeldExtension<AnimeExtension>> = emptyMap(),
    ) {
        val isEmpty = items.isEmpty()
    }
}

typealias ItemGroups = MutableMap<AnimeExtensionUiModel.Header, List<AnimeExtensionUiModel.Item>>

object AnimeExtensionUiModel {
    sealed interface Header {
        data class Resource(val textRes: StringResource) : Header
        data class Text(val text: String) : Header
    }
    data class Item(
        val extension: AnimeExtension,
        val installStep: InstallStep,
    )
}
