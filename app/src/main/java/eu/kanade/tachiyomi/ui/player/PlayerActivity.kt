/*
 * Copyright 2024 Abdallah Mehiz
 * https://github.com/abdallahmehiz/mpvKt
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

/**
 * Code is a mix between PlayerActivity from mpvKt and the former
 * PlayerActivity from Aniyomi.
 */

package eu.kanade.tachiyomi.ui.player

import android.annotation.SuppressLint
import android.app.PictureInPictureParams
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.graphics.Rect
import android.media.AudioManager
import android.media.session.MediaSession
import android.media.session.PlaybackState
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.view.KeyEvent
import android.view.LayoutInflater
import android.view.View
import android.view.ViewTreeObserver
import android.view.WindowManager
import androidx.activity.OnBackPressedCallback
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.core.net.toUri
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.viewmodel.MutableCreationExtras
import androidx.media.AudioAttributesCompat
import androidx.media.AudioFocusRequestCompat
import androidx.media.AudioManagerCompat
import com.google.android.gms.cast.MediaStatus
import com.google.android.gms.cast.framework.media.RemoteMediaClient
import com.google.android.material.snackbar.Snackbar
import eu.kanade.tachiyomi.R
import eu.kanade.tachiyomi.analytics.UsageFeature
import eu.kanade.tachiyomi.animesource.AnimeSource
import eu.kanade.tachiyomi.animesource.model.Hoster
import eu.kanade.tachiyomi.animesource.model.SerializableHoster.Companion.serialize
import eu.kanade.tachiyomi.animesource.model.Video
import eu.kanade.tachiyomi.animesource.online.AnimeHttpSource
import eu.kanade.tachiyomi.data.notification.NotificationReceiver
import eu.kanade.tachiyomi.data.notification.Notifications
import eu.kanade.tachiyomi.di.appGraph
import eu.kanade.tachiyomi.network.NetworkPreferences
import eu.kanade.tachiyomi.ui.base.activity.BaseActivity
import eu.kanade.tachiyomi.ui.player.cast.CastError
import eu.kanade.tachiyomi.ui.player.cast.CastManager
import eu.kanade.tachiyomi.ui.player.cast.CastReceiverSnapshot
import eu.kanade.tachiyomi.ui.player.settings.AdvancedPlayerPreferences
import eu.kanade.tachiyomi.ui.player.settings.AudioPreferences
import eu.kanade.tachiyomi.ui.player.settings.GesturePreferences
import eu.kanade.tachiyomi.ui.player.settings.PlayerPreferences
import eu.kanade.tachiyomi.util.system.honorsOrientationRequests
import eu.kanade.tachiyomi.util.system.powerManager
import eu.kanade.tachiyomi.util.system.toShareIntent
import eu.kanade.tachiyomi.util.system.toast
import `is`.xyz.mpv.MPVLib
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import logcat.LogPriority
import tachiyomi.core.common.i18n.stringResource
import tachiyomi.core.common.util.lang.launchIO
import tachiyomi.core.common.util.lang.launchNonCancellable
import tachiyomi.core.common.util.lang.withUIContext
import tachiyomi.core.common.util.system.logcat
import tachiyomi.domain.custombuttons.model.CustomButton
import tachiyomi.domain.storage.service.StorageManager
import tachiyomi.i18n.MR
import tachiyomi.i18n.aniyomi.AYMR

internal fun resolvePlayerSourceAfterInit(
    initResult: Result<Boolean>,
    source: AnimeSource?,
): Result<AnimeSource> {
    if (!initResult.getOrDefault(false)) {
        return Result.failure(
            initResult.exceptionOrNull() ?: IllegalStateException("Unknown error"),
        )
    }
    if (source == null) {
        return Result.failure(IllegalStateException("Player source unavailable after initialization"))
    }
    return Result.success(source)
}

class PlayerActivity : BaseActivity() {
    private val viewModel by viewModels<PlayerViewModel>(
        factoryProducer = { appGraph.metroViewModelFactory },
        extrasProducer = {
            MutableCreationExtras(defaultViewModelCreationExtras).apply {
                set(ACTIVITY_KEY, this@PlayerActivity)
                set(HOST_KEY, PlayerActivityHost(this@PlayerActivity))
            }
        },
    )
    private val playerObserver by lazy { PlayerObserver(this) }
    internal val mpvLoadTracker = MpvLoadTracker<MpvVideoLoadRequest>()
    private var lastVideoLoadRequest: MpvVideoLoadRequest? = null
    private var tracksReadyRequest: MpvVideoLoadRequest? = null
    private lateinit var playerView: AniyomiMPVView
    private lateinit var rootView: View
    val player: AniyomiMPVView
        get() = playerView
    val windowInsetsController by lazy { WindowCompat.getInsetsController(window, window.decorView) }
    val audioManager by lazy { getSystemService(Context.AUDIO_SERVICE) as AudioManager }

    private var mediaSession: MediaSession? = null
    private val gesturePreferences: GesturePreferences by lazy { viewModel.gesturePreferences }
    private val playerPreferences: PlayerPreferences by lazy { viewModel.playerPreferences }
    private val audioPreferences: AudioPreferences = appGraph.audioPreferences
    private val advancedPlayerPreferences: AdvancedPlayerPreferences = appGraph.advancedPlayerPreferences
    private val networkPreferences: NetworkPreferences = appGraph.networkPreferences
    private val storageManager: StorageManager = appGraph.storageManager

    private val castManager: CastManager by lazy { appGraph.castManager }
    private val usageAnalytics by lazy { appGraph.usageAnalytics }

    private val mpvLibProxy: MPVLibProxy = RealMPVLibProxy()

    private val mpvInitializer by lazy {
        PlayerMpvInitializer(
            context = applicationContext,
            storageManager = storageManager,
            mpvLibProxy = mpvLibProxy,
        )
    }

    private val fileLoadedHandler by lazy {
        PlayerFileLoadedHandler(
            context = this,
            playerPreferences = playerPreferences,
            scope = lifecycleScope,
            mpvLibProxy = mpvLibProxy,
        )
    }

    private var audioFocusRequest: AudioFocusRequestCompat? = null
    private var restoreAudioFocus: () -> Unit = {}
    private var mpvReady = false
    private var pendingPlayerIntent: Intent? = null
    private var pendingCustomButtons: List<CustomButton>? = null

    private var pipRect: Rect? = null
    val isPipSupportedAndEnabled by lazy {
        packageManager.hasSystemFeature(PackageManager.FEATURE_PICTURE_IN_PICTURE) &&
            playerPreferences.enablePip().get()
    }

    private var pipReceiver: BroadcastReceiver? = null

    private val noisyReceiver = object : BroadcastReceiver() {
        var initialized = false
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action == AudioManager.ACTION_AUDIO_BECOMING_NOISY) {
                viewModel.pause()
                window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            }
        }
    }

    companion object {
        private const val MAX_RESUME_LAYOUT_ATTEMPTS = 5

        fun newIntent(
            context: Context,
            animeId: Long?,
            episodeId: Long?,
            hostList: List<Hoster>? = null,
            hostIndex: Int? = null,
            vidIndex: Int? = null,
        ): Intent {
            return Intent(context, PlayerActivity::class.java).apply {
                putExtra("animeId", animeId)
                putExtra("episodeId", episodeId)
                hostIndex?.let { putExtra("hostIndex", it) }
                vidIndex?.let { putExtra("vidIndex", it) }
                hostList?.let { putExtra("hostList", it.serialize()) }
                addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP)
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        usageAnalytics.logFeatureOpen(UsageFeature.VideoPlayer)
        if (!mpvReady) {
            pendingPlayerIntent = intent
            setIntent(intent)
            return
        }

        handlePlayerIntent(intent)
    }

    private fun handlePlayerIntent(intent: Intent) {
        val animeId = intent.extras?.getLong("animeId") ?: -1
        val episodeId = intent.extras?.getLong("episodeId") ?: -1
        val hostList = intent.extras?.getString("hostList") ?: ""
        val hostIndex = intent.extras?.getInt("hostIndex") ?: -1
        val vidIndex = intent.extras?.getInt("vidIndex") ?: -1
        if (animeId == -1L || episodeId == -1L) {
            finish()
            return
        }
        NotificationReceiver.dismissNotification(
            this,
            animeId.hashCode(),
            Notifications.ID_NEW_EPISODES,
        )

        viewModel.cancelEpisodeSwitch()
        viewModel.saveCurrentEpisodeWatchingProgress()

        lifecycleScope.launchNonCancellable {
            viewModel.updateIsLoadingEpisode(true)
            viewModel.updateIsLoadingHosters(true)

            val initResult = viewModel.init(animeId, episodeId, hostList, hostIndex, vidIndex)
            val sourceResult = resolvePlayerSourceAfterInit(
                initResult = initResult.second,
                source = viewModel.currentSource.value,
            )
            viewModel.updateIsLoadingHosters(false)

            val source = sourceResult.getOrElse { exception ->
                withUIContext {
                    setInitialEpisodeError(exception)
                }
                return@launchNonCancellable
            }

            lifecycleScope.launch {
                viewModel.loadHosters(
                    source = source,
                    hosterList = initResult.first.hosterList ?: emptyList(),
                    hosterIndex = initResult.first.videoIndex.first,
                    videoIndex = initResult.first.videoIndex.second,
                    rememberedServer = initResult.first.rememberedServer,
                )
            }
        }

        setIntent(intent)
    }

    @SuppressLint("ClickableViewAccessibility")
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        registerSecureActivity(this)
        castManager.resetForNewActivity()
        super.onCreate(savedInstanceState)
        if (savedInstanceState == null) usageAnalytics.logFeatureOpen(UsageFeature.VideoPlayer)
        playerView = LayoutInflater.from(this).inflate(R.layout.player_surface, null, false) as AniyomiMPVView

        lifecycleScope.launch {
            if (!setupPlayerMPV()) {
                return@launch
            }
            startPlayerAfterMpvReady()
        }
    }

    private fun startPlayerAfterMpvReady() {
        setContent {
            val showCastSubtitleWarning by castManager.subtitleWarning.collectAsState()
            PlayerHostContent(
                playerView = playerView,
                viewModel = viewModel,
                showCastSubtitleWarning = showCastSubtitleWarning,
                callbacks = PlayerHostUiCallbacks(
                    onBackPress = {
                        if (isPipSupportedAndEnabled && player.paused == false && playerPreferences.pipOnExit().get() &&
                            viewModel.serverFailure.value == ServerFailure.None
                        ) {
                            enterPictureInPictureMode(createPipParams())
                        } else {
                            finish()
                        }
                    },
                    onPipRectChanged = { rect ->
                        pipRect = rect
                    },
                    onCastSubtitleWarningConfirm = {
                        castManager.confirmSubtitleWarning()
                    },
                    onCastSubtitleWarningCancel = {
                        castManager.dismissSubtitleWarning()
                        castManager.disconnect()
                        viewModel.resumeFromCast(0L)
                    },
                ),
            )
        }
        rootView = findViewById(android.R.id.content)

        applyPlayerWindowState()
        setupPlayerAudio()
        setupMediaSession()
        setupPlayerOrientation()

        onBackPressedDispatcher.addCallback(
            this,
            object : OnBackPressedCallback(true) {
                override fun handleOnBackPressed() {
                    if (isPipSupportedAndEnabled && player.paused == false &&
                        playerPreferences.pipOnExit().get() &&
                        viewModel.serverFailure.value == ServerFailure.None &&
                        viewModel.sheetShown.value == Sheets.None &&
                        viewModel.panelShown.value == Panels.None &&
                        viewModel.dialogShown.value == Dialogs.None
                    ) {
                        enterPictureInPictureMode(PictureInPictureParams.Builder().build())
                    } else {
                        isEnabled = false
                        onBackPressedDispatcher.onBackPressed()
                        isEnabled = true
                    }
                }
            },
        )

        lifecycleScope.launch {
            castManager.castError.collect { error ->
                when (error) {
                    is CastError.LoadFailed -> {
                        Snackbar.make(
                            rootView,
                            error.reason.ifBlank { stringResource(AYMR.strings.cast_error_load_failed) },
                            Snackbar.LENGTH_LONG,
                        ).setAction(stringResource(AYMR.strings.cast_watch_locally)) {
                            castManager.disconnect()
                            viewModel.resumeFromCast(0L)
                        }.show()
                    }
                    is CastError.ConnectionLost -> {
                        // session ended, MPV resumes automatically
                    }
                }
            }
        }

        viewModel.eventFlow
            .onEach { event ->
                when (event) {
                    is PlayerViewModel.Event.SavedImage -> {
                        onSaveImageResult(event.result)
                    }
                    is PlayerViewModel.Event.ShareImage -> {
                        onShareImageResult(event.uri, event.seconds)
                    }
                    is PlayerViewModel.Event.SetArtResult -> {
                        onSetAsArtResult(event.result, event.artType)
                    }
                }
            }
            .launchIn(lifecycleScope)

        handlePlayerIntent(pendingPlayerIntent ?: this.intent)
        pendingPlayerIntent = null
    }

    override fun onDestroy() {
        if (::playerView.isInitialized) {
            player.isExiting = true
        }
        mpvLoadTracker.close()
        lastVideoLoadRequest = null
        tracksReadyRequest = null

        audioFocusRequest?.let {
            AudioManagerCompat.abandonAudioFocusRequest(audioManager, it)
        }
        audioFocusRequest = null

        mediaSession?.let {
            it.isActive = false
            it.release()
        }

        if (noisyReceiver.initialized) {
            unregisterReceiver(noisyReceiver)
            noisyReceiver.initialized = false
        }

        if (mpvReady) {
            MPVLib.removeLogObserver(playerObserver)
            MPVLib.removeObserver(playerObserver)
            player.destroy()
        }

        castManager.cleanup()

        super.onDestroy()
    }

    override fun onPause() {
        if (!mpvReady) {
            super.onPause()
            return
        }

        viewModel.saveCurrentEpisodeWatchingProgress()

        if (isInPictureInPictureMode) {
            super.onPause()
            return
        }

        player.isExiting = true
        if (isFinishing) {
            viewModel.deletePendingEpisodes()
            MPVLib.command(arrayOf("stop"))
        } else {
            viewModel.pause()
        }

        super.onPause()
    }

    override fun onStop() {
        if (!mpvReady) {
            super.onStop()
            return
        }

        window.attributes.screenBrightness.let {
            if (playerPreferences.rememberPlayerBrightness().get() && it != -1f) {
                playerPreferences.playerBrightnessValue().set(it)
            }
        }

        if (mpvReady && isInPictureInPictureMode && powerManager.isInteractive) {
            viewModel.deletePendingEpisodes()
        }

        castManager.getRemoteMediaClient()?.unregisterCallback(castClientCallback)
        castManager.unregisterActivity()

        super.onStop()
    }

    override fun onUserLeaveHint() {
        if (!mpvReady) return

        if (isPipSupportedAndEnabled && player.paused == false && playerPreferences.pipOnExit().get()) {
            enterPictureInPictureMode(PictureInPictureParams.Builder().build())
        }
        super.onUserLeaveHint()
    }

    override fun onStart() {
        super.onStart()
        if (!mpvReady || !::rootView.isInitialized) return

        applyPlayerWindowState()
    }

    private fun applyPlayerWindowState() {
        castManager.registerActivity()
        castManager.getRemoteMediaClient()?.registerCallback(castClientCallback)
        setPictureInPictureParams(createPipParams())
        WindowCompat.setDecorFitsSystemWindows(window, false)
        window.setFlags(
            WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
        )
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        rootView.systemUiVisibility =
            View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY or
            View.SYSTEM_UI_FLAG_LAYOUT_STABLE or
            View.SYSTEM_UI_FLAG_HIDE_NAVIGATION or
            View.SYSTEM_UI_FLAG_LOW_PROFILE
        windowInsetsController.hide(WindowInsetsCompat.Type.systemBars())
        windowInsetsController.hide(WindowInsetsCompat.Type.navigationBars())
        windowInsetsController.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        window.addFlags(WindowManager.LayoutParams.FLAG_DRAWS_SYSTEM_BAR_BACKGROUNDS)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            window.attributes.layoutInDisplayCutoutMode = if (playerPreferences.playerFullscreen().get()) {
                WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            } else {
                WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_NEVER
            }
        }

        if (playerPreferences.rememberPlayerBrightness().get()) {
            playerPreferences.playerBrightnessValue().get().let {
                if (it != -1f) viewModel.changeBrightnessTo(it)
            }
        }
    }

    private fun executeMPVCommand(commands: Array<String>) {
        if (mpvReady && !player.isExiting) {
            MPVLib.command(commands)
        }
    }

    private suspend fun setupPlayerMPV(): Boolean {
        val logLevel = if (networkPreferences.verboseLogging().get()) "info" else "warn"

        try {
            val setup = mpvInitializer.initialize(
                mpvConf = advancedPlayerPreferences.mpvConf().get(),
                mpvInput = advancedPlayerPreferences.mpvInput().get(),
                mpvUserFilesEnabled = advancedPlayerPreferences.mpvUserFiles().get(),
            )

            player.initialize(
                configDir = setup.configDir,
                cacheDir = applicationContext.cacheDir.path,
                logLvl = logLevel,
            )
            // mpv-lib sets idle=once inside initialize(), which lets mpv quit after a load error,
            // before the next server can be loaded. keep-open already covers the end of a file.
            MPVLib.setPropertyString("idle", "yes")
            mpvReady = true
            setup.fontsDir?.let { mpvInitializer.applyFontsDirectory(it) }
            MPVLib.addLogObserver(playerObserver)
            MPVLib.addObserver(playerObserver)
            pendingCustomButtons?.let { buttons ->
                pendingCustomButtons = null
                setupCustomButtons(buttons)
            }
            return true
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            setInitialEpisodeError(error)
            return false
        }
    }

    fun setupCustomButtons(buttons: List<CustomButton>) {
        if (!mpvReady) {
            pendingCustomButtons = buttons
            return
        }

        lifecycleScope.launchIO {
            val primaryButtonId = viewModel.primaryButton.value?.id ?: 0L
            mpvInitializer.setupCustomButtons(buttons, primaryButtonId)
        }
    }

    private fun setupPlayerAudio() {
        with(audioPreferences) {
            audioChannels().get().let { MPVLib.setPropertyString(it.property, it.value) }

            val request = AudioFocusRequestCompat.Builder(AudioManagerCompat.AUDIOFOCUS_GAIN).also {
                it.setAudioAttributes(
                    AudioAttributesCompat.Builder().setUsage(AudioAttributesCompat.USAGE_MEDIA)
                        .setContentType(AudioAttributesCompat.CONTENT_TYPE_MUSIC).build(),
                )
                it.setOnAudioFocusChangeListener(audioFocusChangeListener)
            }.build()
            AudioManagerCompat.requestAudioFocus(audioManager, request).let {
                if (it == AudioManager.AUDIOFOCUS_REQUEST_FAILED) return@let
                audioFocusRequest = request
            }
        }
    }

    private val audioFocusChangeListener = AudioManager.OnAudioFocusChangeListener {
        when (it) {
            AudioManager.AUDIOFOCUS_LOSS,
            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT,
            -> {
                val oldRestore = restoreAudioFocus
                val wasPlayerPaused = player.paused ?: false
                viewModel.pause()
                restoreAudioFocus = {
                    oldRestore()
                    if (!wasPlayerPaused) viewModel.unpause()
                }
            }

            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK -> {
                MPVLib.command(arrayOf("multiply", "volume", "0.5"))
                restoreAudioFocus = {
                    MPVLib.command(arrayOf("multiply", "volume", "2"))
                }
            }

            AudioManager.AUDIOFOCUS_GAIN -> {
                restoreAudioFocus()
                restoreAudioFocus = {}
            }

            AudioManager.AUDIOFOCUS_REQUEST_FAILED -> {
                logcat(LogPriority.DEBUG) { "didn't get audio focus" }
            }
        }
    }

    override fun onResume() {
        if (!mpvReady) {
            super.onResume()
            return
        }

        if (!player.isExiting) {
            super.onResume()
            return
        }

        player.isExiting = false
        super.onResume()
        mpvLoadTracker.reservedLoad()?.let(::issueVideoLoad)

        // A backgrounded resize (e.g. exiting split-screen) leaves mpv's surface at the
        // stale size. setFixedSize/setSizeFromLayout forces a fresh surfaceChanged at the
        // current size; toggling View.visibility instead hangs the window's draw sync.
        fun recreatePlayerSurfaceAtCurrentSize() {
            playerView.forceLayout()
            playerView.requestLayout()
            val holder = playerView.holder
            holder.setFixedSize(1, 1)
            playerView.post {
                holder.setSizeFromLayout()
            }
        }

        val windowWidth = window.decorView.width
        if (playerView.width == windowWidth) {
            // Already correct (Compose recomposed before onResume ran) — no layout pass to wait for.
            recreatePlayerSurfaceAtCurrentSize()
        } else {
            // Wait for a layout pass reporting the current width; bounded so a stuck window can't spin forever.
            playerView.viewTreeObserver.addOnGlobalLayoutListener(
                object : ViewTreeObserver.OnGlobalLayoutListener {
                    private var attempts = 0

                    override fun onGlobalLayout() {
                        attempts++
                        val sizeIsCurrent = playerView.width == window.decorView.width
                        if (sizeIsCurrent || attempts >= MAX_RESUME_LAYOUT_ATTEMPTS) {
                            playerView.viewTreeObserver.removeOnGlobalLayoutListener(this)
                            recreatePlayerSurfaceAtCurrentSize()
                        }
                    }
                },
            )
        }

        viewModel.currentVolume.update {
            audioManager.getStreamVolume(AudioManager.STREAM_MUSIC).also {
                if (it < viewModel.maxVolume) viewModel.changeMPVVolumeTo(100)
            }
        }
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        if (!mpvReady) {
            super.onConfigurationChanged(newConfig)
            return
        }

        if (!isInPictureInPictureMode) {
            viewModel.changeVideoAspect(playerPreferences.aspectState().get())
        } else {
            viewModel.hideControls()
        }
        super.onConfigurationChanged(newConfig)
    }

    fun showToast(message: String) {
        runOnUiThread { toast(message) }
    }

    // A bunch of observers

    internal fun onObserverEvent(property: String, value: Long) {
        if (player.isExiting) return
        when (property) {
            "time-pos" -> {
                viewModel.updatePlayBackPos(value.toFloat())
                viewModel.setChapter(value.toFloat())
            }
            "demuxer-cache-time" -> viewModel.updateReadAhead(value = value)
            "volume" -> viewModel.setMPVVolume(value.toInt())
            "volume-max" -> viewModel.volumeBoostCap = value.toInt() - 100
            // "chapter" -> viewModel.updateChapter(value)
            "duration" -> viewModel.duration.update { value.toFloat() }
            "user-data/current-anime/intro-length" -> viewModel.setAnimeSkipIntroLength(value)
        }
    }

    internal fun onObserverEvent(property: String) {
        if (player.isExiting) return
        when (property) {
            "chapter-list" -> lifecycleScope.launch {
                viewModel.loadChapters().join()
                viewModel.updateChapter(0)
            }
            "track-list" -> lifecycleScope.launch {
                val tracksLoad = viewModel.loadTracks()
                tracksLoad.join()
                // A newer load replaced this one and selects tracks itself.
                if (tracksLoad.isCancelled || player.isExiting) return@launch
                val request = mpvLoadTracker.loadedItem()
                if (request != null && request === tracksReadyRequest &&
                    viewModel.currentEpisode.value?.id == request.episodeId
                ) {
                    viewModel.onFinishLoadingTracks()
                }
            }
        }
    }

    internal fun onObserverEvent(property: String, value: Boolean) {
        if (player.isExiting) return
        when (property) {
            "pause" -> {
                if (value && player.paused == true) {
                    viewModel.pause()
                    viewModel.saveCurrentEpisodeWatchingProgress()
                    window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                } else if (!value && player.paused == false) {
                    viewModel.unpause()
                    window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                }

                runCatching {
                    setPictureInPictureParams(createPipParams())
                }
            }

            "paused-for-cache" -> {
                viewModel.isLoading.update { value }
            }

            "seeking" -> {
                viewModel.isLoading.update { value }
            }

            "eof-reached" -> {
                endFile(value)
            }
        }
    }

    val trackId: (String) -> Int? = {
        when (it) {
            "auto" -> null
            "no" -> -1
            else -> it.toInt()
        }
    }

    internal fun onObserverEvent(property: String, value: String) {
        if (player.isExiting) return
        when (property.substringBeforeLast("/")) {
            "aid" -> trackId(value)?.let { viewModel.updateAudio(it) }
            "sid" -> trackId(value)?.let { viewModel.updateSubtitle(it, viewModel.selectedSubtitles.value.second) }
            "secondary-sid" -> trackId(value)?.let {
                viewModel.updateSubtitle(viewModel.selectedSubtitles.value.first, it)
            }
            "hwdec", "hwdec-current" -> viewModel.getDecoder()
            "user-data/aniyomi" -> viewModel.handleLuaInvocation(property, value)
        }
    }

    @SuppressLint("NewApi")
    internal fun onObserverEvent(property: String, value: Double) {
        if (player.isExiting) return
        when (property) {
            "speed" -> viewModel.playbackSpeed.update { value.toFloat() }
            "video-params/aspect" -> if (isPipSupportedAndEnabled) createPipParams()
        }
    }

    internal fun event(eventId: Int) {
        if (player.isExiting) return
        when (eventId) {
            MPVLib.mpvEventId.MPV_EVENT_FILE_LOADED -> {
                fileLoaded()
            }
            MPVLib.mpvEventId.MPV_EVENT_SEEK -> viewModel.isLoading.update { true }
            MPVLib.mpvEventId.MPV_EVENT_PLAYBACK_RESTART -> player.isExiting = false
        }
    }

    fun createPipParams(): PictureInPictureParams {
        val builder = PictureInPictureParams.Builder()
        if (!mpvReady) {
            return builder.build()
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val anime = viewModel.currentAnime.value
            val episode = viewModel.currentEpisode.value

            if (anime != null && episode != null) {
                builder.setTitle(anime.title).setSubtitle(episode.name)
            }
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val autoEnter = playerPreferences.pipOnExit().get()
            builder.setAutoEnterEnabled(player.paused == false && autoEnter)
            builder.setSeamlessResizeEnabled(player.paused == false && autoEnter)
        }
        builder.setActions(
            createPipActions(
                context = this,
                isPaused = player.paused ?: true,
                replaceWithPrevious = playerPreferences.pipReplaceWithPrevious().get(),
                playlistCount = viewModel.currentPlaylist.value.size,
                playlistPosition = viewModel.getCurrentEpisodeIndex(),
            ),
        )
        builder.setSourceRectHint(pipRect)
        pipAspectRatio(player.videoH, player.getVideoOutAspect())?.let(builder::setAspectRatio)
        return builder.build()
    }

    @SuppressLint("UnspecifiedRegisterReceiverFlag")
    override fun onPictureInPictureModeChanged(isInPictureInPictureMode: Boolean, newConfig: Configuration) {
        if (!mpvReady) {
            super.onPictureInPictureModeChanged(isInPictureInPictureMode, newConfig)
            return
        }

        if (!isInPictureInPictureMode) {
            pipReceiver?.let {
                unregisterReceiver(pipReceiver)
                pipReceiver = null
            }
        } else {
            setPictureInPictureParams(createPipParams())
            viewModel.hideControls()
            viewModel.hideSeekBar()
            viewModel.isBrightnessSliderShown.update { false }
            viewModel.isVolumeSliderShown.update { false }
            viewModel.sheetShown.update { Sheets.None }
            pipReceiver = object : BroadcastReceiver() {
                override fun onReceive(context: Context?, intent: Intent?) {
                    if (intent == null || intent.action != PIP_INTENTS_FILTER) return
                    when (intent.getIntExtra(PIP_INTENT_ACTION, 0)) {
                        PIP_PAUSE -> viewModel.pause()
                        PIP_PLAY -> viewModel.unpause()
                        PIP_NEXT -> viewModel.changeEpisode(false)
                        PIP_PREVIOUS -> viewModel.changeEpisode(true)
                        PIP_SKIP -> viewModel.seekBy(10)
                    }
                    setPictureInPictureParams(createPipParams())
                }
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                registerReceiver(pipReceiver, IntentFilter(PIP_INTENTS_FILTER), RECEIVER_NOT_EXPORTED)
            } else {
                registerReceiver(pipReceiver, IntentFilter(PIP_INTENTS_FILTER))
            }
        }

        super.onPictureInPictureModeChanged(isInPictureInPictureMode, newConfig)
    }

    private fun setupPlayerOrientation() {
        if (player.isExiting || !honorsOrientationRequests(resources.configuration)) return
        requestedOrientation = playerPreferences.defaultPlayerOrientationType().get()
            .toActivityOrientation(player.getVideoOutAspect())
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent?): Boolean {
        if (!mpvReady) {
            return super.onKeyDown(keyCode, event)
        }

        when (keyCode) {
            KeyEvent.KEYCODE_VOLUME_UP -> {
                viewModel.changeVolumeBy(1)
                viewModel.displayVolumeSlider()
            }
            KeyEvent.KEYCODE_VOLUME_DOWN -> {
                viewModel.changeVolumeBy(-1)
                viewModel.displayVolumeSlider()
            }
            KeyEvent.KEYCODE_DPAD_LEFT -> viewModel.handleLeftDoubleTap()
            KeyEvent.KEYCODE_DPAD_RIGHT -> viewModel.handleRightDoubleTap()
            KeyEvent.KEYCODE_SPACE -> viewModel.pauseUnpause()
            KeyEvent.KEYCODE_MEDIA_STOP -> finishAndRemoveTask()

            KeyEvent.KEYCODE_MEDIA_REWIND -> viewModel.handleLeftDoubleTap()
            KeyEvent.KEYCODE_MEDIA_FAST_FORWARD -> viewModel.handleRightDoubleTap()

            // other keys should be bound by the user in input.conf ig
            else -> {
                event?.let { player.onKey(it) }
                super.onKeyDown(keyCode, event)
            }
        }
        return true
    }

    override fun onKeyUp(keyCode: Int, event: KeyEvent?): Boolean {
        if (!mpvReady || event == null) {
            return super.onKeyUp(keyCode, event)
        }

        if (player.onKey(event)) return true
        return super.onKeyUp(keyCode, event)
    }

    private val castClientCallback = object : RemoteMediaClient.Callback() {
        override fun onStatusUpdated() {
            val client = castManager.getRemoteMediaClient() ?: return
            val status = client.mediaStatus ?: return
            viewModel.onCastStatus(
                CastReceiverSnapshot(
                    contentId = status.mediaInfo?.contentId,
                    positionMs = status.streamPosition,
                    durationMs = client.streamDuration,
                    isIdleFinished = status.playerState == MediaStatus.PLAYER_STATE_IDLE &&
                        status.idleReason == MediaStatus.IDLE_REASON_FINISHED,
                ),
            )
            viewModel.playbackSpeedController.onReceiverStatus(
                rate = status.playbackRate,
                isRateSupported = castManager.isPlaybackRateSupported(),
            )
        }
    }

    private fun setupMediaSession() {
        val previousAction = gesturePreferences.mediaPreviousGesture().get()
        val playAction = gesturePreferences.mediaPlayPauseGesture().get()
        val nextAction = gesturePreferences.mediaNextGesture().get()

        mediaSession = MediaSession(this, "PlayerActivity").apply {
            setCallback(
                object : MediaSession.Callback() {
                    override fun onPlay() {
                        if (viewModel.isCasting.value) return
                        when (playAction) {
                            SingleActionGesture.None -> {}
                            SingleActionGesture.Seek -> {}
                            SingleActionGesture.PlayPause -> {
                                super.onPlay()
                                viewModel.unpause()
                                window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                            }
                            SingleActionGesture.Custom -> {
                                MPVLib.command(arrayOf("keypress", CustomKeyCodes.MediaPlay.keyCode))
                            }

                            SingleActionGesture.Switch -> {}
                        }
                    }

                    override fun onPause() {
                        if (viewModel.isCasting.value) return
                        when (playAction) {
                            SingleActionGesture.None -> {}
                            SingleActionGesture.Seek -> {}
                            SingleActionGesture.PlayPause -> {
                                super.onPause()
                                viewModel.pause()
                                window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                            }
                            SingleActionGesture.Custom -> {
                                MPVLib.command(arrayOf("keypress", CustomKeyCodes.MediaPlay.keyCode))
                            }

                            SingleActionGesture.Switch -> {}
                        }
                    }

                    override fun onSkipToPrevious() {
                        if (viewModel.isCasting.value) return
                        when (previousAction) {
                            SingleActionGesture.None -> {}
                            SingleActionGesture.Seek -> {
                                viewModel.leftSeek()
                            }
                            SingleActionGesture.PlayPause -> {
                                viewModel.pauseUnpause()
                            }
                            SingleActionGesture.Custom -> {
                                MPVLib.command(arrayOf("keypress", CustomKeyCodes.MediaPrevious.keyCode))
                            }

                            SingleActionGesture.Switch -> viewModel.changeEpisode(true)
                        }
                    }

                    override fun onSkipToNext() {
                        if (viewModel.isCasting.value) return
                        when (nextAction) {
                            SingleActionGesture.None -> {}
                            SingleActionGesture.Seek -> {
                                viewModel.rightSeek()
                            }
                            SingleActionGesture.PlayPause -> {
                                viewModel.pauseUnpause()
                            }
                            SingleActionGesture.Custom -> {
                                MPVLib.command(arrayOf("keypress", CustomKeyCodes.MediaNext.keyCode))
                            }

                            SingleActionGesture.Switch -> viewModel.changeEpisode(false)
                        }
                    }

                    override fun onStop() {
                        super.onStop()
                        isActive = false
                        this@PlayerActivity.onStop()
                    }
                },
            )
            setPlaybackState(
                PlaybackState.Builder()
                    .setActions(
                        PlaybackState.ACTION_PLAY or
                            PlaybackState.ACTION_PAUSE or
                            PlaybackState.ACTION_STOP or
                            PlaybackState.ACTION_SKIP_TO_PREVIOUS or
                            PlaybackState.ACTION_SKIP_TO_NEXT,
                    )
                    .build(),
            )
            isActive = true
        }

        val filter = IntentFilter().apply { addAction(AudioManager.ACTION_AUDIO_BECOMING_NOISY) }
        registerReceiver(noisyReceiver, filter)
        noisyReceiver.initialized = true
    }

    // ==== END MPVKT ====

    override fun onSaveInstanceState(outState: Bundle) {
        if (mpvReady && !isChangingConfigurations) {
            viewModel.onSaveInstanceStateNonConfigurationChange()
        }
        super.onSaveInstanceState(outState)
    }

    /**
     * Switches to the episode based on [episodeId],
     * @param episodeId id of the episode to switch the player to
     * @param autoPlay whether the episode is switching due to auto play
     */
    internal fun changeEpisode(episodeId: Long?, autoPlay: Boolean = false) {
        if (!autoPlay) usageAnalytics.logFeatureOpen(UsageFeature.VideoPlayer)
        viewModel.changeEpisode(
            episodeId = episodeId,
            autoPlay = autoPlay,
            isInPictureInPictureMode = isInPictureInPictureMode,
            onError = { error -> setInitialEpisodeError(error) },
        )
    }

    fun setVideo(video: Video?, position: Long? = null) {
        if (video == null) return
        val episodeId = viewModel.currentEpisode.value?.id

        runOnUiThread {
            if (player.isExiting || viewModel.currentEpisode.value?.id != episodeId) return@runOnUiThread

            if (viewModel.isCasting.value && viewModel.canCast(video)) {
                viewModel.startCastQueue(video, position ?: 0L)
                return@runOnUiThread
            }

            val episode = viewModel.currentEpisode.value
            val previous = lastVideoLoadRequest?.takeIf { it.episodeId == episode?.id }
            val loaded = mpvLoadTracker.loadedItem()
            val resumePosition = position ?: if (previous != null) {
                if (loaded === previous) {
                    MPVLib.getPropertyDouble("time-pos")?.let { (it * 1000).toLong() } ?: previous.position
                } else {
                    previous.position
                }
            } else if (episode?.seen == true && !playerPreferences.preserveWatchingPosition().get()) {
                0L
            } else {
                episode?.lastSecondSeen ?: 0L
            }
            val request = MpvVideoLoadRequest(video, resumePosition, episode?.id)
            lastVideoLoadRequest = request
            tracksReadyRequest = null
            val reservation = mpvLoadTracker.requestLoad(request) ?: return@runOnUiThread
            issueVideoLoad(reservation)
        }
    }

    internal fun issueVideoLoad(reservation: MpvLoadTracker.Reservation<MpvVideoLoadRequest>) {
        runOnUiThread {
            if (player.isExiting || !mpvLoadTracker.onLoadIssued(reservation)) return@runOnUiThread

            val video = reservation.item.video
            setHttpOptions(video)

            MPVLib.command(arrayOf("set", "start", "${reservation.item.position / 1000.0}"))

            val videoOptions = video.mpvArgs.joinToString(",") { (option, value) ->
                "$option=\"$value\""
            }

            MPVLib.command(
                arrayOf(
                    "loadfile",
                    parseVideoUrl(video.videoUrl),
                    "replace",
                    "0",
                    videoOptions,
                ),
            )
        }
    }

    internal fun onVideoLoadFailed(video: Video) {
        if (player.isExiting) return
        viewModel.onVideoLoadFailed(video)
    }

    /**
     * Called from the presenter if the initial load couldn't load the videos of the episode. In
     * this case the activity is closed and a toast is shown to the user.
     */
    internal fun setInitialEpisodeError(error: Throwable) {
        if (error is PlayerViewModel.ExceptionWithStringResource) {
            toast(error.stringResource)
        } else {
            val message = error.message?.takeIf { it.isNotBlank() } ?: stringResource(MR.strings.unknown_error)
            toast(message)
        }
        logcat(LogPriority.ERROR, error)
        finish()
    }

    fun parseVideoUrl(videoUrl: String?): String? {
        return videoUrl?.toUri()?.resolveUri(this)
            ?: videoUrl
    }

    fun setHttpOptions(video: Video) {
        if (viewModel.isEpisodeOnline() != true) return
        val source = viewModel.currentSource.value as? AnimeHttpSource ?: return

        val headers = (video.headers ?: source.headers)
            .toMultimap()
            .mapValues { it.value.firstOrNull() ?: "" }
            .toMutableMap()

        val httpHeaderString = headers.map {
            it.key + ": " + it.value.replace(",", "\\,")
        }.joinToString(",")

        MPVLib.setOptionString("http-header-fields", httpHeaderString)

        // need to fix the cache
        // MPVLib.setOptionString("cache-on-disk", "yes")
        // val cacheDir = File(applicationContext.filesDir, "media").path
        // MPVLib.setOptionString("cache-dir", cacheDir)
    }

    /**
     * Called from the presenter when a screenshot is ready to be shared. It shows Android's
     * default sharing tool.
     */
    private fun onShareImageResult(uri: Uri, seconds: String) {
        val anime = viewModel.currentAnime.value ?: return
        val episode = viewModel.currentEpisode.value ?: return

        val intent = uri.toShareIntent(
            context = applicationContext,
            message = stringResource(AYMR.strings.share_screenshot_info, anime.title, episode.name, seconds),
        )
        startActivity(Intent.createChooser(intent, stringResource(MR.strings.action_share)))
    }

    /**
     * Called from the presenter when a screenshot is saved or fails. It shows a message
     * or logs the event depending on the [result].
     */
    private fun onSaveImageResult(result: PlayerViewModel.SaveImageResult) {
        when (result) {
            is PlayerViewModel.SaveImageResult.Success -> {
                toast(MR.strings.picture_saved)
            }
            is PlayerViewModel.SaveImageResult.Error -> {
                logcat(LogPriority.ERROR, result.error)
            }
        }
    }

    /**
     * Called from the presenter when a screenshot is set as art or fails.
     * It shows a different message depending on the [result].
     */
    private fun onSetAsArtResult(result: SetAsArt, artType: ArtType) {
        toast(
            when (result) {
                SetAsArt.Success ->
                    when (artType) {
                        ArtType.Cover -> MR.strings.cover_updated
                        ArtType.Background -> AYMR.strings.background_updated
                        ArtType.Thumbnail -> AYMR.strings.thumbnail_updated
                    }
                SetAsArt.AddToLibraryFirst -> MR.strings.notification_first_add_to_library
                SetAsArt.Error -> MR.strings.notification_cover_update_failed
            },
        )
    }

    private fun fileLoaded() {
        if (player.isExiting) return
        val request = mpvLoadTracker.loadedItem()
        val video = request?.video ?: viewModel.currentVideo.value

        setupPlayerOrientation()
        viewModel.waitingSkipIntro = playerPreferences.waitingTimeIntroSkip().get()

        lifecycleScope.launchIO {
            viewModel.loadChapters().join()
            fileLoadedHandler.onFileLoaded(
                currentVideo = video,
                animeTitle = viewModel.currentAnime.value?.title,
                episodeName = viewModel.currentEpisode.value?.name,
                episodeNumber = viewModel.currentEpisode.value?.episodeNumber,
                playerDuration = player.duration,
                currentChapters = viewModel.chapters.value,
                currentPos = viewModel.pos.value,
                aniSkipEnabled = playerPreferences.aniSkipEnabled().get(),
                introSkipEnabled = viewModel.introSkipEnabled,
                disableAniSkipOnChapters = playerPreferences.disableAniSkipOnChapters().get(),
                onVideoAspectUpdate = { setupPlayerOrientation() },
                onChaptersUpdated = { chapters -> viewModel.updateChapters(chapters) },
                onSetChapter = { pos -> viewModel.setChapter(pos) },
                aniSkipFetcher = { duration -> viewModel.aniSkipResponse(duration) },
                onTracksReady = {
                    lifecycleScope.launch {
                        if (!player.isExiting && request != null && mpvLoadTracker.loadedItem() === request &&
                            viewModel.currentEpisode.value?.id == request.episodeId
                        ) {
                            tracksReadyRequest = request
                            val tracksLoad = viewModel.loadTracks()
                            tracksLoad.join()
                            // A newer load replaced this one and selects tracks itself.
                            if (!tracksLoad.isCancelled && !player.isExiting) viewModel.onFinishLoadingTracks()
                        }
                    }
                },
            )
        }
    }

    private fun endFile(eofReached: Boolean) {
        if (eofReached && playerPreferences.autoplayEnabled().get()) {
            viewModel.changeEpisode(previous = false, autoPlay = true)
        }
    }
}

internal data class MpvVideoLoadRequest(val video: Video, val position: Long, val episodeId: Long?)
