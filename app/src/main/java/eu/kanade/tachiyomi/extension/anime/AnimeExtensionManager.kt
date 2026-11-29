package eu.kanade.tachiyomi.extension.anime

import android.content.Context
import android.graphics.drawable.Drawable
import eu.kanade.domain.extension.anime.interactor.TrustAnimeExtension
import eu.kanade.domain.source.service.SourcePreferences
import eu.kanade.tachiyomi.di.appGraph
import eu.kanade.tachiyomi.extension.ExtensionCatalog
import eu.kanade.tachiyomi.extension.ExtensionUpdateNotifier
import eu.kanade.tachiyomi.extension.InstallStep
import eu.kanade.tachiyomi.extension.anime.api.AnimeExtensionApi
import eu.kanade.tachiyomi.extension.anime.model.AnimeExtension
import eu.kanade.tachiyomi.extension.anime.model.AnimeLoadResult
import eu.kanade.tachiyomi.extension.anime.util.AnimeExtensionInstallReceiver
import eu.kanade.tachiyomi.extension.anime.util.AnimeExtensionInstaller
import eu.kanade.tachiyomi.extension.anime.util.AnimeExtensionLoader
import eu.kanade.tachiyomi.extension.selectPreferredExtensionCandidate
import eu.kanade.tachiyomi.util.system.toast
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.dropWhile
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import logcat.LogPriority
import tachiyomi.core.common.i18n.stringResource
import tachiyomi.core.common.util.lang.withUIContext
import tachiyomi.core.common.util.system.logcat
import tachiyomi.domain.source.anime.model.StubAnimeSource
import tachiyomi.i18n.MR
import tachiyomi.i18n.aniyomi.AYMR
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import kotlin.coroutines.cancellation.CancellationException

/**
 * The manager of anime extensions installed as another apk which extend the available sources. It handles
 * the retrieval of remotely available anime extensions as well as installing, updating and removing them.
 * To avoid malicious distribution, every anime extension must be signed and it will only be loaded if its
 * signature is trusted, otherwise the user will be prompted with a warning to trust it before being
 * loaded.
 *
 * @param context The application context.
 * @param preferences The application preferences.
 */
class AnimeExtensionManager(
    private val context: Context,
    private val preferences: SourcePreferences = appGraph.sourcePreferences,
    private val trustExtension: TrustAnimeExtension = appGraph.trustAnimeExtension,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
    private val scopeDispatcher: CoroutineDispatcher = Dispatchers.Default,
) {

    private val exceptionHandler = CoroutineExceptionHandler { _, throwable ->
        logcat(LogPriority.ERROR, throwable) { "Unhandled exception in AnimeExtensionManager scope" }
    }

    val scope = CoroutineScope(SupervisorJob() + exceptionHandler + scopeDispatcher)

    private val _isInitialized = MutableStateFlow(false)
    val isInitialized: StateFlow<Boolean> = _isInitialized.asStateFlow()

    /**
     * API where all the available anime extensions can be found.
     */
    private val api = AnimeExtensionApi()

    /**
     * The installer which installs, updates and uninstalls the anime extensions.
     */
    private val installer by lazy { AnimeExtensionInstaller(context) }

    private val iconMap = ConcurrentHashMap<String, Drawable>()

    private val installedExtensionsMapFlow = MutableStateFlow(emptyMap<String, AnimeExtension.Installed>())
    val installedExtensionsFlow = installedExtensionsMapFlow.mapExtensions(scope)

    internal val sourceExtensionsFlow = flow {
        isInitialized.first { it }
        emitAll(
            installedExtensionsFlow.dropWhile { extensions ->
                extensions != installedExtensionsMapFlow.value.values.toList()
            },
        )
    }

    private val availableExtensionsMapFlow = MutableStateFlow(emptyMap<String, AnimeExtension.Available>())
    val availableExtensionsFlow = availableExtensionsMapFlow.mapExtensions(scope)

    private val untrustedExtensionsMapFlow = MutableStateFlow(emptyMap<String, AnimeExtension.Untrusted>())
    val untrustedExtensionsFlow = untrustedExtensionsMapFlow.mapExtensions(scope)

    private val loadMutex = Mutex()

    private val installReceiver = AnimeExtensionInstallReceiver(AnimeInstallationListener())

    init {
        scope.launch(ioDispatcher) {
            runCatching { installReceiver.register(context) }
                .onFailure {
                    if (it is CancellationException) throw it
                    logcat(LogPriority.WARN, it) {
                        "Failed to register anime extension install receiver"
                    }
                }
            initAnimeExtensions()
        }
    }

    private var subLanguagesEnabledOnFirstRun = preferences.enabledLanguages().isSet()

    fun getExtensionPackage(sourceId: Long): String? {
        return installedExtensionsFlow.value.find { extension ->
            extension.hasSourceId(sourceId)
        }
            ?.pkgName
    }

    fun getExtensionPackageAsFlow(sourceId: Long): Flow<String?> {
        return installedExtensionsFlow.map { extensions ->
            extensions.find { extension ->
                extension.hasSourceId(sourceId)
            }
                ?.pkgName
        }
    }

    fun getAppIconForSource(sourceId: Long): Drawable? {
        val pkgName = installedExtensionsMapFlow.value.values
            .find { ext ->
                ext.hasSourceId(sourceId)
            }
            ?.pkgName
            ?: return null

        iconMap[pkgName]?.let { return it }
        val appInfo = AnimeExtensionLoader.getAnimeExtensionPackageInfoFromPkgName(context, pkgName)
            ?.applicationInfo
            ?: return null
        return iconMap.getOrPut(pkgName) {
            appInfo.loadIcon(context.packageManager)
        }
    }

    private var availableAnimeExtensionsSourcesData: Map<Long, StubAnimeSource> = emptyMap()

    private fun setupAvailableAnimeExtensionsSourcesDataMap(
        animeextensions: List<AnimeExtension.Available>,
    ) {
        if (animeextensions.isEmpty()) return
        availableAnimeExtensionsSourcesData = animeextensions
            .flatMap { ext -> ext.sources.map { it.toStubSource() } }
            .associateBy { it.id }
    }

    fun getSourceData(id: Long) = availableAnimeExtensionsSourcesData[id]

    /**
     * Loads and registers the installed animeextensions.
     */
    private suspend fun initAnimeExtensions() {
        try {
            val animeextensions = loadMutex.withLock {
                AnimeExtensionLoader.loadExtensions(context).also { loaded ->
                    installedExtensionsMapFlow.value = loaded
                        .filterIsInstance<AnimeLoadResult.Success>()
                        .associate { it.extension.pkgName to it.extension }

                    untrustedExtensionsMapFlow.value = loaded
                        .filterIsInstance<AnimeLoadResult.Untrusted>()
                        .associate { it.extension.pkgName to it.extension }
                }
            }

            animeextensions
                .filterIsInstance<AnimeLoadResult.Error>()
                .forEach { reportLoadError(it.message) }
        } finally {
            _isInitialized.value = true
        }
    }

    /**
     * Finds the available anime extensions in the [api] and updates [availableExtensionsMapFlow].
     */
    suspend fun findAvailableExtensions() {
        val catalog = try {
            api.findExtensions()
        } catch (e: Exception) {
            logcat(LogPriority.ERROR, e)
            withUIContext { context.toast(MR.strings.extension_api_error) }
            ExtensionCatalog(extensions = emptyList(), failedRepoUrls = emptySet())
        }
        val extensions = catalog.extensions

        enableAdditionalSubLanguages(extensions)

        val selectedAvailableExtensions = extensions
            .groupBy { it.pkgName }
            .mapValues { (pkgName, candidates) ->
                val installedExtension = installedExtensionsMapFlow.value[pkgName]
                selectPreferredExtensionCandidate(
                    candidates = candidates,
                    installedSignatureHash = installedExtension?.signatureHash,
                    installedRepoUrl = installedExtension?.repoUrl,
                    candidateSignatureHash = AnimeExtension.Available::signingKeyFingerprint,
                    candidateRepoUrl = AnimeExtension.Available::repoUrl,
                )
            }

        availableExtensionsMapFlow.value = selectedAvailableExtensions
        updatedInstalledAnimeExtensionsStatuses(selectedAvailableExtensions, catalog)
        setupAvailableAnimeExtensionsSourcesDataMap(selectedAvailableExtensions.values.toList())
    }

    /**
     * Enables the additional sub-languages in the app first run. This addresses
     * the issue where users still need to enable some specific languages even when
     * the device language is inside that major group. As an example, if a user
     * has a zh device language, the app will also enable zh-Hans and zh-Hant.
     *
     * If the user have already changed the enabledLanguages preference value once,
     * the new languages will not be added to respect the user enabled choices.
     */
    private fun enableAdditionalSubLanguages(animeextensions: List<AnimeExtension.Available>) {
        if (subLanguagesEnabledOnFirstRun || animeextensions.isEmpty()) {
            return
        }

        // Use the source lang as some aren't present on the animeextension level.
        val availableLanguages = animeextensions
            .flatMap(AnimeExtension.Available::sources)
            .distinctBy(AnimeExtension.Available.AnimeSource::lang)
            .map(AnimeExtension.Available.AnimeSource::lang)

        val deviceLanguage = Locale.getDefault().language
        val defaultLanguages = preferences.enabledLanguages().defaultValue()
        val languagesToEnable = availableLanguages.filter {
            it != deviceLanguage && it.startsWith(deviceLanguage)
        }

        preferences.enabledLanguages().set(defaultLanguages + languagesToEnable)
        subLanguagesEnabledOnFirstRun = true
    }

    /**
     * Sets the update field of the installed animeextensions with the given [availableExtensions].
     *
     * @param availableExtensions The list of animeextensions given by the [api].
     */
    private fun updatedInstalledAnimeExtensionsStatuses(
        availableExtensions: Map<String, AnimeExtension.Available>,
        catalog: ExtensionCatalog<AnimeExtension.Available>,
    ) {
        if (availableExtensions.isEmpty()) {
            preferences.animeExtensionUpdatesCount().set(0)
            return
        }

        installedExtensionsMapFlow.update { installedExtensions ->
            installedExtensions.mapValues { (pkgName, extension) ->
                val availableExt = availableExtensions[pkgName]
                when {
                    availableExt != null -> extension.copy(
                        hasUpdate = extension.updateExists(availableExt),
                        isObsolete = false,
                        repoUrl = availableExt.repoUrl,
                    )
                    catalog.hasCompleteListing(extension.repoUrl) -> extension.copy(isObsolete = true)
                    else -> extension
                }
            }
        }
        updatePendingUpdatesCount()
    }

    /**
     * Returns a flow of the installation process for the given anime extension. It will complete
     * once the anime extension is installed or throws an error. The process will be canceled if
     * unsubscribed before its completion.
     *
     * @param extension The anime extension to be installed.
     */
    fun installExtension(extension: AnimeExtension.Available): Flow<InstallStep> {
        return installer.downloadAndInstall(api.getApkUrl(extension), extension)
    }

    /**
     * Returns a flow of the installation process for the given anime extension. It will complete
     * once the anime extension is updated or throws an error. The process will be canceled if
     * unsubscribed before its completion.
     *
     * @param extension The anime extension to be updated.
     */
    fun updateExtension(extension: AnimeExtension.Installed): Flow<InstallStep> {
        val availableExt = availableExtensionsMapFlow.value[extension.pkgName] ?: return emptyFlow()
        return installExtension(availableExt)
    }

    fun cancelInstallUpdateExtension(extension: AnimeExtension) {
        installer.cancelInstall(extension.pkgName)
    }

    /**
     * Sets to "installing" status of an anime extension installation.
     *
     * @param downloadId The id of the download.
     */
    fun setInstalling(downloadId: Long) {
        installer.updateInstallStep(downloadId, InstallStep.Installing)
    }

    fun updateInstallStep(downloadId: Long, step: InstallStep) {
        installer.updateInstallStep(downloadId, step)
    }

    /**
     * Uninstalls the anime extension that matches the given package name.
     *
     * @param extension The extension to uninstall.
     */
    fun uninstallExtension(extension: AnimeExtension) {
        installer.uninstallApk(extension.pkgName)
    }

    fun uninstallExtension(pkgName: String) {
        installer.uninstallApk(pkgName)
    }

    /**
     * Adds the given extension to the list of trusted extensions. It also loads in background the
     * now trusted extensions.
     *
     * @param extension the extension to trust
     */
    suspend fun trust(extension: AnimeExtension.Untrusted) {
        untrustedExtensionsMapFlow.value[extension.pkgName] ?: return

        trustExtension.trust(extension.pkgName, extension.versionCode, extension.signatureHash)

        untrustedExtensionsMapFlow.update { it - extension.pkgName }

        val result = withContext(ioDispatcher) {
            AnimeExtensionLoader.loadExtensionFromPkgName(context, extension.pkgName)
        }
        when (result) {
            is AnimeLoadResult.Success -> registerNewExtension(result.extension)
            is AnimeLoadResult.Error -> reportLoadError(result.message)
            is AnimeLoadResult.NsfwHidden ->
                reportLoadError(context.stringResource(AYMR.strings.ext_nsfw_hidden, result.name))
            is AnimeLoadResult.Untrusted, null -> Unit
        }
    }

    /**
     * Registers the given anime extension in this and the source managers.
     *
     * @param extension The anime extension to be registered.
     */
    private fun registerNewExtension(extension: AnimeExtension.Installed) {
        installedExtensionsMapFlow.update { it + extension }
    }

    /**
     * Registers the given updated anime extension in this and the source managers previously removing
     * the outdated ones.
     *
     * @param extension The anime extension to be registered.
     */
    private fun registerUpdatedExtension(extension: AnimeExtension.Installed) {
        iconMap.remove(extension.pkgName)
        installedExtensionsMapFlow.update { it + extension }
    }

    /**
     * Unregisters the animeextension in this and the source managers given its package name. Note this
     * method is called for every uninstalled application in the system.
     *
     * @param pkgName The package name of the uninstalled application.
     */
    private fun unregisterAnimeExtension(pkgName: String) {
        iconMap.remove(pkgName)
        installedExtensionsMapFlow.update { it - pkgName }
        untrustedExtensionsMapFlow.update { it - pkgName }
    }

    /**
     * Listener which receives events of the anime extensions being installed, updated or removed.
     */
    private inner class AnimeInstallationListener : AnimeExtensionInstallReceiver.Listener {

        override fun onExtensionInstalled(extension: AnimeExtension.Installed) = applyInLoadOrder {
            registerNewExtension(extension.withUpdateCheck())
            updatePendingUpdatesCount()
        }

        override fun onExtensionUpdated(extension: AnimeExtension.Installed) = applyInLoadOrder {
            registerUpdatedExtension(extension.withUpdateCheck())
            updatePendingUpdatesCount()
        }

        override fun onExtensionUntrusted(extension: AnimeExtension.Untrusted) = applyInLoadOrder {
            iconMap.remove(extension.pkgName)
            installedExtensionsMapFlow.update { it - extension.pkgName }
            untrustedExtensionsMapFlow.update { it + extension }
            updatePendingUpdatesCount()
        }

        override fun onExtensionLoadError(message: String) {
            scope.launch { reportLoadError(message) }
        }

        override fun onPackageUninstalled(pkgName: String) = applyInLoadOrder {
            AnimeExtensionLoader.uninstallPrivateExtension(context, pkgName)
            unregisterAnimeExtension(pkgName)
            updatePendingUpdatesCount()
        }
    }

    private fun applyInLoadOrder(block: () -> Unit) {
        scope.launch(start = CoroutineStart.UNDISPATCHED) {
            loadMutex.withLock { block() }
        }
    }

    private suspend fun reportLoadError(message: String) {
        withUIContext { context.toast(message) }
    }

    /**
     * AnimeExtension method to set the update field of an installed anime extension.
     */
    private fun AnimeExtension.Installed.withUpdateCheck(): AnimeExtension.Installed {
        return if (updateExists()) {
            copy(hasUpdate = true)
        } else {
            this
        }
    }

    private fun AnimeExtension.Installed.updateExists(
        availableExtension: AnimeExtension.Available? = null,
    ): Boolean {
        val availableExt = availableExtension
            ?: availableExtensionsMapFlow.value[pkgName]
            ?: return false

        return (availableExt.versionCode > versionCode || availableExt.libVersion > libVersion)
    }

    private fun updatePendingUpdatesCount() {
        val pendingUpdateCount = installedExtensionsMapFlow.value.values.count { it.hasUpdate }
        preferences.animeExtensionUpdatesCount().set(pendingUpdateCount)
        if (pendingUpdateCount == 0) {
            ExtensionUpdateNotifier(context).dismiss()
        }
    }

    private operator fun <T : AnimeExtension> Map<String, T>.plus(extension: T) = plus(extension.pkgName to extension)

    private fun AnimeExtension.Installed.hasSourceId(sourceId: Long): Boolean {
        return sources.any { source -> runCatching { source.id }.getOrNull() == sourceId }
    }
}

internal fun <T : AnimeExtension> StateFlow<Map<String, T>>.mapExtensions(
    scope: CoroutineScope,
    dispatcher: CoroutineDispatcher = Dispatchers.Default,
): StateFlow<List<T>> {
    return map { it.values.toList() }
        .flowOn(dispatcher)
        .stateIn(scope, SharingStarted.Lazily, value.values.toList())
}
