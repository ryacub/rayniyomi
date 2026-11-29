package eu.kanade.tachiyomi.extension.manga

import android.content.Context
import android.graphics.drawable.Drawable
import eu.kanade.domain.extension.manga.interactor.TrustMangaExtension
import eu.kanade.domain.source.service.SourcePreferences
import eu.kanade.tachiyomi.di.appGraph
import eu.kanade.tachiyomi.extension.ExtensionCatalog
import eu.kanade.tachiyomi.extension.ExtensionUpdateNotifier
import eu.kanade.tachiyomi.extension.InstallStep
import eu.kanade.tachiyomi.extension.manga.api.MangaExtensionApi
import eu.kanade.tachiyomi.extension.manga.model.MangaExtension
import eu.kanade.tachiyomi.extension.manga.model.MangaLoadResult
import eu.kanade.tachiyomi.extension.manga.util.MangaExtensionInstallReceiver
import eu.kanade.tachiyomi.extension.manga.util.MangaExtensionInstaller
import eu.kanade.tachiyomi.extension.manga.util.MangaExtensionLoader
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
import logcat.LogPriority
import tachiyomi.core.common.i18n.stringResource
import tachiyomi.core.common.util.lang.withUIContext
import tachiyomi.core.common.util.system.logcat
import tachiyomi.domain.source.manga.model.StubMangaSource
import tachiyomi.i18n.MR
import tachiyomi.i18n.aniyomi.AYMR
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import kotlin.coroutines.cancellation.CancellationException

/**
 * The manager of extensions installed as another apk which extend the available sources. It handles
 * the retrieval of remotely available extensions as well as installing, updating and removing them.
 * To avoid malicious distribution, every extension must be signed and it will only be loaded if its
 * signature is trusted, otherwise the user will be prompted with a warning to trust it before being
 * loaded.
 */
class MangaExtensionManager(
    private val context: Context,
    private val preferences: SourcePreferences = appGraph.sourcePreferences,
    private val trustExtension: TrustMangaExtension = appGraph.trustMangaExtension,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
    private val scopeDispatcher: CoroutineDispatcher = Dispatchers.Default,
) {

    private val exceptionHandler = CoroutineExceptionHandler { _, throwable ->
        logcat(LogPriority.ERROR, throwable) { "Unhandled exception in MangaExtensionManager scope" }
    }

    val scope = CoroutineScope(SupervisorJob() + exceptionHandler + scopeDispatcher)

    private val _isInitialized = MutableStateFlow(false)
    val isInitialized: StateFlow<Boolean> = _isInitialized.asStateFlow()

    /**
     * API where all the available extensions can be found.
     */
    private val api = MangaExtensionApi()

    /**
     * The installer which installs, updates and uninstalls the extensions.
     */
    private val installer by lazy { MangaExtensionInstaller(context) }

    private val iconMap = ConcurrentHashMap<String, Drawable>()

    private val installedExtensionsMapFlow = MutableStateFlow(emptyMap<String, MangaExtension.Installed>())
    val installedExtensionsFlow = installedExtensionsMapFlow.mapExtensions(scope)

    internal val sourceExtensionsFlow = flow {
        isInitialized.first { it }
        emitAll(
            installedExtensionsFlow.dropWhile { extensions ->
                extensions != installedExtensionsMapFlow.value.values.toList()
            },
        )
    }

    private val availableExtensionsMapFlow = MutableStateFlow(emptyMap<String, MangaExtension.Available>())
    val availableExtensionsFlow = availableExtensionsMapFlow.mapExtensions(scope)

    private val untrustedExtensionsMapFlow = MutableStateFlow(emptyMap<String, MangaExtension.Untrusted>())
    val untrustedExtensionsFlow = untrustedExtensionsMapFlow.mapExtensions(scope)

    private val loadMutex = Mutex()

    private val installReceiver = MangaExtensionInstallReceiver(InstallationListener())

    init {
        scope.launch(ioDispatcher) {
            runCatching { installReceiver.register(context) }
                .onFailure {
                    if (it is CancellationException) throw it
                    logcat(LogPriority.WARN, it) {
                        "Failed to register manga extension install receiver"
                    }
                }
            initExtensions()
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
        val appInfo = MangaExtensionLoader.getMangaExtensionPackageInfoFromPkgName(context, pkgName)
            ?.applicationInfo
            ?: return null
        return iconMap.getOrPut(pkgName) {
            appInfo.loadIcon(context.packageManager)
        }
    }

    private var availableExtensionsSourcesData: Map<Long, StubMangaSource> = emptyMap()

    private fun setupAvailableExtensionsSourcesDataMap(extensions: List<MangaExtension.Available>) {
        if (extensions.isEmpty()) return
        availableExtensionsSourcesData = extensions
            .flatMap { ext -> ext.sources.map { it.toStubSource() } }
            .associateBy { it.id }
    }

    fun getSourceData(id: Long) = availableExtensionsSourcesData[id]

    /**
     * Loads and registers the installed extensions.
     */
    private suspend fun initExtensions() {
        try {
            val extensions = loadMutex.withLock {
                MangaExtensionLoader.loadMangaExtensions(context).also { loaded ->
                    installedExtensionsMapFlow.value = loaded
                        .filterIsInstance<MangaLoadResult.Success>()
                        .associate { it.extension.pkgName to it.extension }

                    untrustedExtensionsMapFlow.value = loaded
                        .filterIsInstance<MangaLoadResult.Untrusted>()
                        .associate { it.extension.pkgName to it.extension }
                }
            }

            extensions
                .filterIsInstance<MangaLoadResult.Error>()
                .forEach { reportLoadError(it.message) }
        } finally {
            _isInitialized.value = true
        }
    }

    /**
     * Finds the available extensions in the [api] and updates [availableExtensionsMapFlow].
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
                    candidateSignatureHash = MangaExtension.Available::signingKeyFingerprint,
                    candidateRepoUrl = MangaExtension.Available::repoUrl,
                )
            }

        availableExtensionsMapFlow.value = selectedAvailableExtensions
        updatedInstalledExtensionsStatuses(selectedAvailableExtensions, catalog)
        setupAvailableExtensionsSourcesDataMap(selectedAvailableExtensions.values.toList())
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
    private fun enableAdditionalSubLanguages(extensions: List<MangaExtension.Available>) {
        if (subLanguagesEnabledOnFirstRun || extensions.isEmpty()) {
            return
        }

        // Use the source lang as some aren't present on the extension level.
        val availableLanguages = extensions
            .flatMap(MangaExtension.Available::sources)
            .distinctBy(MangaExtension.Available.MangaSource::lang)
            .map(MangaExtension.Available.MangaSource::lang)

        val deviceLanguage = Locale.getDefault().language
        val defaultLanguages = preferences.enabledLanguages().defaultValue()
        val languagesToEnable = availableLanguages.filter {
            it != deviceLanguage && it.startsWith(deviceLanguage)
        }

        preferences.enabledLanguages().set(defaultLanguages + languagesToEnable)
        subLanguagesEnabledOnFirstRun = true
    }

    /**
     * Sets the update field of the installed extensions with the given [availableExtensions].
     *
     * @param availableExtensions The list of extensions given by the [api].
     */
    private fun updatedInstalledExtensionsStatuses(
        availableExtensions: Map<String, MangaExtension.Available>,
        catalog: ExtensionCatalog<MangaExtension.Available>,
    ) {
        if (availableExtensions.isEmpty()) {
            preferences.mangaExtensionUpdatesCount().set(0)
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
     * Returns a flow of the installation process for the given extension. It will complete
     * once the extension is installed or throws an error. The process will be canceled if
     * unsubscribed before its completion.
     *
     * @param extension The extension to be installed.
     */
    fun installExtension(extension: MangaExtension.Available): Flow<InstallStep> {
        return installer.downloadAndInstall(api.getApkUrl(extension), extension)
    }

    /**
     * Returns a flow of the installation process for the given extension. It will complete
     * once the extension is updated or throws an error. The process will be canceled if
     * unsubscribed before its completion.
     *
     * @param extension The extension to be updated.
     */
    fun updateExtension(extension: MangaExtension.Installed): Flow<InstallStep> {
        val availableExt = availableExtensionsMapFlow.value[extension.pkgName] ?: return emptyFlow()
        return installExtension(availableExt)
    }

    fun cancelInstallUpdateExtension(extension: MangaExtension) {
        installer.cancelInstall(extension.pkgName)
    }

    /**
     * Sets to "installing" status of an extension installation.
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
     * Uninstalls the extension that matches the given package name.
     *
     * @param extension The extension to uninstall.
     */
    fun uninstallExtension(extension: MangaExtension) {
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
    suspend fun trust(extension: MangaExtension.Untrusted) {
        untrustedExtensionsMapFlow.value[extension.pkgName] ?: return

        trustExtension.trust(extension.pkgName, extension.versionCode, extension.signatureHash)

        untrustedExtensionsMapFlow.update { it - extension.pkgName }

        when (val result = MangaExtensionLoader.loadMangaExtensionFromPkgName(context, extension.pkgName)) {
            is MangaLoadResult.Success -> registerNewExtension(result.extension)
            is MangaLoadResult.Error -> reportLoadError(result.message)
            is MangaLoadResult.NsfwHidden ->
                reportLoadError(context.stringResource(AYMR.strings.ext_nsfw_hidden, result.name))
            is MangaLoadResult.Untrusted, null -> Unit
        }
    }

    /**
     * Registers the given extension in this and the source managers.
     *
     * @param extension The extension to be registered.
     */
    private fun registerNewExtension(extension: MangaExtension.Installed) {
        installedExtensionsMapFlow.update { it + extension }
    }

    /**
     * Registers the given updated extension in this and the source managers previously removing
     * the outdated ones.
     *
     * @param extension The extension to be registered.
     */
    private fun registerUpdatedExtension(extension: MangaExtension.Installed) {
        iconMap.remove(extension.pkgName)
        installedExtensionsMapFlow.update { it + extension }
    }

    /**
     * Unregisters the extension in this and the source managers given its package name. Note this
     * method is called for every uninstalled application in the system.
     *
     * @param pkgName The package name of the uninstalled application.
     */
    private fun unregisterExtension(pkgName: String) {
        iconMap.remove(pkgName)
        installedExtensionsMapFlow.update { it - pkgName }
        untrustedExtensionsMapFlow.update { it - pkgName }
    }

    /**
     * Listener which receives events of the extensions being installed, updated or removed.
     */
    private inner class InstallationListener : MangaExtensionInstallReceiver.Listener {

        override fun onExtensionInstalled(extension: MangaExtension.Installed) = applyInLoadOrder {
            registerNewExtension(extension.withUpdateCheck())
            updatePendingUpdatesCount()
        }

        override fun onExtensionUpdated(extension: MangaExtension.Installed) = applyInLoadOrder {
            registerUpdatedExtension(extension.withUpdateCheck())
            updatePendingUpdatesCount()
        }

        override fun onExtensionUntrusted(extension: MangaExtension.Untrusted) = applyInLoadOrder {
            iconMap.remove(extension.pkgName)
            installedExtensionsMapFlow.update { it - extension.pkgName }
            untrustedExtensionsMapFlow.update { it + extension }
            updatePendingUpdatesCount()
        }

        override fun onExtensionLoadError(message: String) {
            scope.launch { reportLoadError(message) }
        }

        override fun onPackageUninstalled(pkgName: String) = applyInLoadOrder {
            MangaExtensionLoader.uninstallPrivateExtension(context, pkgName)
            unregisterExtension(pkgName)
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
     * Extension method to set the update field of an installed extension.
     */
    private fun MangaExtension.Installed.withUpdateCheck(): MangaExtension.Installed {
        return if (updateExists()) {
            copy(hasUpdate = true)
        } else {
            this
        }
    }

    private fun MangaExtension.Installed.updateExists(
        availableExtension: MangaExtension.Available? = null,
    ): Boolean {
        val availableExt = availableExtension
            ?: availableExtensionsMapFlow.value[pkgName]
            ?: return false

        return (availableExt.versionCode > versionCode || availableExt.libVersion > libVersion)
    }

    private fun updatePendingUpdatesCount() {
        val pendingUpdateCount = installedExtensionsMapFlow.value.values.count { it.hasUpdate }
        preferences.mangaExtensionUpdatesCount().set(pendingUpdateCount)
        if (pendingUpdateCount == 0) {
            ExtensionUpdateNotifier(context).dismiss()
        }
    }

    private operator fun <T : MangaExtension> Map<String, T>.plus(extension: T) = plus(extension.pkgName to extension)

    private fun MangaExtension.Installed.hasSourceId(sourceId: Long): Boolean {
        return sources.any { source -> runCatching { source.id }.getOrNull() == sourceId }
    }
}

internal fun <T : MangaExtension> StateFlow<Map<String, T>>.mapExtensions(
    scope: CoroutineScope,
    dispatcher: CoroutineDispatcher = Dispatchers.Default,
): StateFlow<List<T>> {
    return map { it.values.toList() }
        .flowOn(dispatcher)
        .stateIn(scope, SharingStarted.Lazily, value.values.toList())
}
