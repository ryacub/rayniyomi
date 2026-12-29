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
import eu.kanade.domain.extension.anime.model.AnimeExtensions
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
import eu.kanade.tachiyomi.ui.browse.HeldExtensionRows
import eu.kanade.tachiyomi.ui.browse.extensionPackageOf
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
import kotlinx.coroutines.flow.first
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
    private val heldExtensions = HeldExtensionRows<AnimeExtension>()
    private val shownLists = MutableStateFlow<AnimeExtensions?>(null)

    private data class ExtensionListing(
        val items: ItemGroups,
        val heldRows: Map<String, HeldExtension<AnimeExtension>>,
        val lists: AnimeExtensions,
    )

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

        viewModelScope.launch(installDispatcher) {
            combine(
                state.map { it.searchQuery }.distinctUntilChanged().debounce(SEARCH_DEBOUNCE_MILLIS),
                currentDownloads,
                heldExtensions.rows,
                getExtensions.subscribe(),
            ) { query, downloads, held, lists ->
                val (_updates, _installed, _available, _untrusted) = lists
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

                ExtensionListing(itemsGroups, held.filterValues { queryFilter(searchQuery)(it.extension) }, lists)
            }
                .collectLatest { listing ->
                    mutableState.update { state ->
                        state.copy(
                            isLoading = false,
                            items = listing.items,
                            heldRows = listing.heldRows,
                            availableVersions = listing.lists.availableVersions,
                        )
                    }
                    shownLists.value = listing.lists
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
        viewModelScope.launch(installDispatcher) {
            val current = state.value
            current.items.values.flatten()
                .map { it.extension }
                .filterIsInstance<AnimeExtension.Installed>()
                // A finished update stays in the list until the manager reports the new version.
                .filter { it.hasUpdate && it.pkgName !in current.heldRows }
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
        val hold = heldExtensions.hold(extension.pkgName, extension)
        val job = viewModelScope.launch(installDispatcher, CoroutineStart.LAZY) {
            val isInstalled = try {
                flow().collectToInstallUpdate(extension, hold)
            } finally {
                synchronized(activeInstallations) {
                    activeInstallations.remove(extension.pkgName, coroutineContext[Job])
                }
            }
            if (isInstalled) hold.finish { shownLists.first { it?.showsInstallOf(extension) == true } }
        }
        synchronized(activeInstallations) {
            if (activeInstallations.putIfAbsent(extension.pkgName, job) == null) {
                hold.start()
                job.invokeOnCompletion { hold.release() }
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

    private suspend fun Flow<InstallStep>.collectToInstallUpdate(
        extension: AnimeExtension,
        hold: HeldExtensionRows<AnimeExtension>.Hold,
    ): Boolean {
        val job = currentCoroutineContext()[Job]
        var lastInstallStep: InstallStep? = null
        onEach { installStep ->
            synchronized(activeInstallations) {
                if (activeInstallations[extension.pkgName] !== job) return@onEach
                lastInstallStep = installStep
                if (installStep != InstallStep.Error) {
                    addDownloadState(extension, installStep)
                    if (installStep != InstallStep.Installed) hold.showStep(installStep)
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
        return lastInstallStep == InstallStep.Installed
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

private fun AnimeExtensions.showsInstallOf(started: AnimeExtension): Boolean {
    val pkgName = extensionPackageOf(started.pkgName)
    return untrusted.any { it.pkgName == pkgName } ||
        (updates + installed).any { it.pkgName == pkgName && it.isResultOf(started) }
}

private fun AnimeExtension.Installed.isResultOf(started: AnimeExtension): Boolean =
    started !is AnimeExtension.Installed || versionCode != started.versionCode || !hasUpdate
