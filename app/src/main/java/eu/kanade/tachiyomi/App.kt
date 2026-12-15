package eu.kanade.tachiyomi

import android.annotation.SuppressLint
import android.app.ActivityManager
import android.app.Application
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.res.Resources
import android.os.Build
import android.os.StrictMode
import android.provider.Settings
import android.webkit.WebView
import androidx.core.content.ContextCompat
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.ProcessLifecycleOwner
import androidx.lifecycle.lifecycleScope
import androidx.preference.PreferenceManager
import androidx.work.Configuration
import coil3.ImageLoader
import coil3.SingletonImageLoader
import coil3.memory.MemoryCache
import coil3.network.okhttp.OkHttpNetworkFetcherFactory
import coil3.request.allowRgb565
import coil3.request.crossfade
import coil3.util.DebugLogger
import com.google.firebase.crashlytics.FirebaseCrashlytics
import dev.zacsweers.metro.createGraphFactory
import eu.kanade.domain.base.BasePreferences
import eu.kanade.domain.track.service.ImmediateTrackerSyncJob
import eu.kanade.domain.track.service.PeriodicTrackerSyncJob
import eu.kanade.domain.track.service.TrackPreferences
import eu.kanade.domain.track.service.TrackerSyncTrigger
import eu.kanade.domain.ui.UiPreferences
import eu.kanade.domain.ui.model.setAppCompatDelegateThemeMode
import eu.kanade.tachiyomi.crash.CrashActivity
import eu.kanade.tachiyomi.crash.GlobalExceptionHandler
import eu.kanade.tachiyomi.data.coil.AnimeCoverKeyer
import eu.kanade.tachiyomi.data.coil.AnimeImageFetcher
import eu.kanade.tachiyomi.data.coil.AnimeKeyer
import eu.kanade.tachiyomi.data.coil.BufferedSourceFetcher
import eu.kanade.tachiyomi.data.coil.MangaCoverFetcher
import eu.kanade.tachiyomi.data.coil.MangaCoverKeyer
import eu.kanade.tachiyomi.data.coil.MangaKeyer
import eu.kanade.tachiyomi.data.coil.TachiyomiImageDecoder
import eu.kanade.tachiyomi.data.notification.Notifications
import eu.kanade.tachiyomi.data.translation.TranslationManager
import eu.kanade.tachiyomi.data.translation.TranslationNotifier
import eu.kanade.tachiyomi.di.AppGraph
import eu.kanade.tachiyomi.di.AppGraphHolder
import eu.kanade.tachiyomi.di.appGraph
import eu.kanade.tachiyomi.di.installExtensionInjekt
import eu.kanade.tachiyomi.network.NetworkHelper
import eu.kanade.tachiyomi.network.NetworkPreferences
import eu.kanade.tachiyomi.security.PinHashMigration
import eu.kanade.tachiyomi.security.RayniyomiSecurePrefs
import eu.kanade.tachiyomi.security.TrackerTokenMigration
import eu.kanade.tachiyomi.security.TranslationApiKeyMigration
import eu.kanade.tachiyomi.ui.base.delegate.SecureActivityDelegate
import eu.kanade.tachiyomi.util.system.CrashlyticLogger
import eu.kanade.tachiyomi.util.system.DeviceUtil
import eu.kanade.tachiyomi.util.system.GLUtil
import eu.kanade.tachiyomi.util.system.WebViewUtil
import eu.kanade.tachiyomi.util.system.animatorDurationScale
import eu.kanade.tachiyomi.util.system.cancelNotification
import eu.kanade.tachiyomi.util.system.crashIdentitySignals
import eu.kanade.tachiyomi.util.system.notify
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.launch
import logcat.AndroidLogcatLogger
import logcat.LogPriority
import logcat.LogcatLogger
import mihon.core.migration.Migrator
import mihon.core.migration.migrations.migrations
import org.conscrypt.Conscrypt
import tachiyomi.core.common.di.GraphProvider
import tachiyomi.core.common.i18n.stringResource
import tachiyomi.core.common.preference.Preference
import tachiyomi.core.common.preference.PreferenceStore
import tachiyomi.core.common.util.lang.SourceLinkageGuard
import tachiyomi.core.common.util.lang.SourceLinkageReporter
import tachiyomi.core.common.util.system.ImageUtil
import tachiyomi.core.common.util.system.logcat
import tachiyomi.i18n.MR
import tachiyomi.presentation.widget.entries.anime.AnimeWidgetManager
import tachiyomi.presentation.widget.entries.manga.MangaWidgetManager
import java.security.Security

class App :
    Application(),
    DefaultLifecycleObserver,
    SingletonImageLoader.Factory,
    Configuration.Provider,
    GraphProvider<AppGraph> {

    override val graph: AppGraph get() = appGraph

    private val basePreferences: BasePreferences by lazy { appGraph.basePreferences }
    private val networkPreferences: NetworkPreferences by lazy { appGraph.networkPreferences }

    private val disableIncognitoReceiver = DisableIncognitoReceiver()

    override val workManagerConfiguration: Configuration by lazy { buildWorkManagerConfiguration() }

    @SuppressLint("LaunchActivityFromNotification")
    override fun onCreate() {
        super<Application>.onCreate()

        // TLS 1.3 support for Android < 10 — must run in all processes
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
            Security.insertProviderAt(Conscrypt.newProvider(), 1)
        }

        // Avoid WebView data dir conflicts between processes — must run in all processes
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val process = getProcessName()
            if (packageName != process) WebView.setDataDirectorySuffix(process)
        }

        // Crash handler must be installed in all processes
        GlobalExceptionHandler.initialize(applicationContext, CrashActivity::class.java)

        // A defective extension raises LinkageError from its own code. RxJava treats it as fatal
        // and stops the process, so contain it before any source can run. A contained fault makes
        // no crash report, so record it as a non-fatal to identify the extension.
        SourceLinkageGuard.install()
        SourceLinkageReporter.onFailure = { failure ->
            CrashlyticLogger.logException(failure, "extension_linkage")
        }

        // Secondary processes (e.g. :error_handler for crash UI) only need the above.
        // WorkManager starts on first use. Call it only after the graph setup below.
        if (!isMainProcess()) return

        // Defer Firebase Crashlytics initialization to background thread to reduce cold start time
        ProcessLifecycleOwner.get().lifecycleScope.launch(Dispatchers.IO) {
            initializeCrashlytics()
        }

        // Enable StrictMode in debug builds to detect main-thread I/O violations
        // Logs violations to logcat for investigation during development
        if (BuildConfig.DEBUG) {
            try {
                StrictMode.setThreadPolicy(
                    StrictMode.ThreadPolicy.Builder()
                        .detectAll()
                        .penaltyLog()
                        .penaltyFlashScreen()
                        .build(),
                )
                StrictMode.setVmPolicy(
                    StrictMode.VmPolicy.Builder()
                        .detectAll()
                        .penaltyLog()
                        .build(),
                )
            } catch (e: Exception) {
                logcat(LogPriority.ERROR, e) { "Failed to configure StrictMode" }
            }
        }

        RayniyomiSecurePrefs.init(this)
        val defaultPrefs = PreferenceManager.getDefaultSharedPreferences(this)
        val translationProviderAtStartup = TranslationApiKeyMigration.selectedProvider(defaultPrefs)
        PinHashMigration.migrate(defaultPrefs)
        TrackerTokenMigration.migrate(defaultPrefs)
        ProcessLifecycleOwner.get().lifecycleScope.launch(Dispatchers.IO) {
            TranslationApiKeyMigration.migrate(defaultPrefs, translationProviderAtStartup)
        }

        val scope = ProcessLifecycleOwner.get().lifecycleScope
        AppGraphHolder.graph = createGraphFactory<AppGraph.Factory>().create(this)
        installExtensionInjekt(this, this)
        appGraph.warmUp(scope, TranslationNotifier(this))
        scope.launch(Dispatchers.IO) { startUsageAnalytics() }

        setupNotificationChannels()

        ProcessLifecycleOwner.get().lifecycle.addObserver(this)

        // Show notification to disable Incognito Mode when it's enabled
        basePreferences.incognitoMode().changes()
            .onEach { enabled ->
                if (enabled) {
                    disableIncognitoReceiver.register()
                    notify(
                        Notifications.ID_INCOGNITO_MODE,
                        Notifications.CHANNEL_INCOGNITO_MODE,
                    ) {
                        setContentTitle(stringResource(MR.strings.pref_incognito_mode))
                        setContentText(stringResource(MR.strings.notification_incognito_text))
                        setSmallIcon(R.drawable.ic_glasses_24dp)
                        setOngoing(true)

                        val pendingIntent = PendingIntent.getBroadcast(
                            this@App,
                            0,
                            Intent(ACTION_DISABLE_INCOGNITO_MODE),
                            PendingIntent.FLAG_ONE_SHOT or PendingIntent.FLAG_IMMUTABLE,
                        )
                        setContentIntent(pendingIntent)
                    }
                } else {
                    disableIncognitoReceiver.unregister()
                    cancelNotification(Notifications.ID_INCOGNITO_MODE)
                }
            }
            .launchIn(ProcessLifecycleOwner.get().lifecycleScope)

        basePreferences.hardwareBitmapThreshold().let { preference ->
            if (!preference.isSet()) preference.set(GLUtil.DEVICE_TEXTURE_LIMIT)
        }

        basePreferences.hardwareBitmapThreshold().changes()
            .onEach { ImageUtil.hardwareBitmapThreshold = it }
            .launchIn(scope)

        setAppCompatDelegateThemeMode(appGraph.uiPreferences.themeMode().get())

        scope.launch(Dispatchers.IO) {
            setupWidgetManagers(this@App, scope)
        }
        scope.launch(Dispatchers.IO) {
            installLogcatLoggerIfEnabled(networkPreferences)
        }
        scope.launch(Dispatchers.IO) {
            schedulePeriodicTrackerSync(this@App)
        }
        initializeMigrator()
    }

    private fun initializeMigrator() {
        val preferenceStore = appGraph.preferenceStore
        val preference = preferenceStore.getInt(Preference.appStateKey("last_version_code"), 0)
        logcat { "Migration from ${preference.get()} to ${BuildConfig.VERSION_CODE}" }
        Migrator.initialize(
            old = preference.get(),
            new = BuildConfig.VERSION_CODE,
            migrations = migrations,
            onMigrationComplete = {
                logcat { "Updating last version to ${BuildConfig.VERSION_CODE}" }
                preference.set(BuildConfig.VERSION_CODE)
            },
        )
    }

    override fun newImageLoader(context: Context): ImageLoader {
        return ImageLoader.Builder(this).apply {
            val callFactoryLazy = lazy { appGraph.networkHelper.client }
            components {
                // NetworkFetcher.Factory
                add(OkHttpNetworkFetcherFactory(callFactoryLazy::value))
                // Decoder.Factory
                add(TachiyomiImageDecoder.Factory())
                // Fetcher.Factory
                add(BufferedSourceFetcher.Factory())
                add(MangaCoverFetcher.MangaFactory(callFactoryLazy))
                add(MangaCoverFetcher.MangaCoverFactory(callFactoryLazy))
                add(AnimeImageFetcher.AnimeFactory(callFactoryLazy))
                add(AnimeImageFetcher.AnimeCoverFactory(callFactoryLazy))
                // Keyer
                add(AnimeKeyer())
                add(MangaKeyer())
                add(AnimeCoverKeyer())
                add(MangaCoverKeyer())
            }

            // Scale memory cache to device capability: 15% of app memory class
            val activityManager = getSystemService(ACTIVITY_SERVICE) as ActivityManager
            val deviceMemoryMb = activityManager.memoryClass.toLong()
            val cacheSizePercent = 15L
            val memoryCacheMb = deviceMemoryMb * cacheSizePercent / 100
            val memoryCacheBytes = memoryCacheMb * 1024L * 1024L
            memoryCache {
                MemoryCache.Builder()
                    .maxSizeBytes(memoryCacheBytes)
                    .build()
            }

            crossfade((300 * this@App.animatorDurationScale).toInt())
            allowRgb565(DeviceUtil.isLowRamDevice(this@App))
            if (networkPreferences.verboseLogging().get()) logger(DebugLogger())

            // Coil spawns a new thread for every image load by default
            fetcherCoroutineContext(Dispatchers.IO.limitedParallelism(8))
            decoderCoroutineContext(Dispatchers.IO.limitedParallelism(3))
        }
            .build()
    }

    override fun onStart(owner: LifecycleOwner) {
        SecureActivityDelegate.onApplicationStart()

        val trackPreferences = appGraph.trackPreferences
        if (!trackPreferences.trackerSyncEnabled().get() || !trackPreferences.trackerSyncOnForeground().get()) {
            return
        }

        val now = System.currentTimeMillis()
        val lastRun = trackPreferences.trackerSyncLastRunMillis().get()
        val minForegroundIntervalMillis = 5 * 60 * 1000L
        if (now - lastRun < minForegroundIntervalMillis) {
            return
        }

        ImmediateTrackerSyncJob.startNow(this, TrackerSyncTrigger.FOREGROUND)
    }

    override fun onStop(owner: LifecycleOwner) {
        SecureActivityDelegate.onApplicationStopped()
    }

    override fun getPackageName(): String {
        try {
            // Override the value passed as X-Requested-With in WebView requests
            if (WebViewUtil.isChromiumPackageNameCall(Thread.currentThread().stackTrace)) {
                return WebViewUtil.spoofedPackageName(applicationContext)
            }
        } catch (_: Exception) {
        }

        return super.getPackageName()
    }

    private suspend fun startUsageAnalytics() {
        try {
            appGraph.usageAnalytics.start { Resources.getSystem().configuration.smallestScreenWidthDp }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            logcat(LogPriority.ERROR, e) { "Failed to start usage analytics" }
        }
    }

    private fun initializeCrashlytics() {
        try {
            val deviceId = getOrCreateDeviceId()
            FirebaseCrashlytics.getInstance().apply {
                setUserId(deviceId)
                log("App.onCreate - Crashlytics initialized with device ID: $deviceId")
                setIdentityKeys(this)
            }
        } catch (e: Exception) {
            logcat(LogPriority.ERROR, e) { "Failed to initialize Firebase Crashlytics" }
            // Continue app startup even if Crashlytics initialization fails
        }
    }

    private fun setIdentityKeys(crashlytics: FirebaseCrashlytics) {
        val prefs = getSharedPreferences(CRASH_IDENTITY_PREFS, MODE_PRIVATE)
        val storedIds = prefs.getString(CRASH_IDENTITY_IDS_KEY, null)
            ?.split(',')
            ?.filter { it.isNotEmpty() }
            .orEmpty()
        val signals = crashIdentitySignals(
            storedIds = storedIds,
            currentAndroidId = Settings.Secure.getString(contentResolver, Settings.Secure.ANDROID_ID),
            isUserAMonkey = ActivityManager.isUserAMonkey(),
            testLabSetting = Settings.System.getString(contentResolver, "firebase.test.lab"),
        )
        prefs.edit().putString(CRASH_IDENTITY_IDS_KEY, signals.updatedIds.joinToString(",")).commit()
        crashlytics.setCustomKey("identity_changed", signals.identityChanged)
        crashlytics.setCustomKey("android_id_count", signals.androidIdCount)
        crashlytics.setCustomKey("user_is_monkey", signals.userIsMonkey)
        crashlytics.setCustomKey("firebase_test_lab", signals.firebaseTestLab)
    }

    private fun getOrCreateDeviceId(): String {
        return try {
            Settings.Secure.getString(contentResolver, Settings.Secure.ANDROID_ID)
                ?: "unknown_device_${System.currentTimeMillis()}"
        } catch (e: Exception) {
            logcat(LogPriority.ERROR, e) { "Failed to get device ID" }
            "unknown_device_${System.currentTimeMillis()}"
        }
    }

    private fun setupNotificationChannels() {
        try {
            Notifications.createChannels(this)
        } catch (e: Exception) {
            logcat(LogPriority.ERROR, e) { "Failed to modify notification channels" }
        }
    }

    private fun isMainProcess(): Boolean {
        val currentProcessName = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            getProcessName()
        } else {
            runCatching {
                java.io.File("/proc/self/cmdline").readText().trim { it <= ' ' }
            }.getOrDefault(packageName)
        }
        return packageName == currentProcessName
    }

    private inner class DisableIncognitoReceiver : BroadcastReceiver() {
        private var registered = false

        override fun onReceive(context: Context, intent: Intent) {
            basePreferences.incognitoMode().set(false)
        }

        fun register() {
            if (!registered) {
                ContextCompat.registerReceiver(
                    this@App,
                    this,
                    IntentFilter(ACTION_DISABLE_INCOGNITO_MODE),
                    ContextCompat.RECEIVER_NOT_EXPORTED,
                )
                registered = true
            }
        }

        fun unregister() {
            if (registered) {
                unregisterReceiver(this)
                registered = false
            }
        }
    }
}

private const val ACTION_DISABLE_INCOGNITO_MODE = "tachi.action.DISABLE_INCOGNITO_MODE"
private const val CRASH_IDENTITY_PREFS = "crash_identity"
private const val CRASH_IDENTITY_IDS_KEY = "android_ids"

internal fun AppGraph.warmUp(scope: CoroutineScope, translationNotifier: TranslationNotifier) = scope.launch(
    Dispatchers.IO,
) {
    networkHelper
    mangaSourceManager
    animeSourceManager
    database
    animeDatabase
    mangaDownloadManager
    animeDownloadManager
    lightNovelPluginManager

    val manager = translationManager
    combine(manager.translationStates, manager.chapterTitles) { states, titles -> states to titles }
        .onEach { (states, titles) -> translationNotifier.onStatesChanged(states, titles) }
        .launchIn(scope)
}
