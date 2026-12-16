package eu.kanade.tachiyomi.ui.player.loader

import android.content.Context
import android.net.Uri
import eu.kanade.tachiyomi.animesource.model.ChapterType
import eu.kanade.tachiyomi.ui.player.MPVLibProxy
import eu.kanade.tachiyomi.ui.player.RealMPVLibProxy
import eu.kanade.tachiyomi.ui.player.controls.components.IndexedSegment
import eu.kanade.tachiyomi.ui.player.getFileName
import eu.kanade.tachiyomi.ui.player.model.VideoTrack
import eu.kanade.tachiyomi.ui.player.openContentFd
import eu.kanade.tachiyomi.ui.player.settings.PlayerPreferences
import eu.kanade.tachiyomi.ui.player.utils.ChapterUtils
import eu.kanade.tachiyomi.ui.player.utils.TrackSelect
import eu.kanade.tachiyomi.ui.player.utils.shouldAutoSkipSegment
import `is`.xyz.mpv.MPVLib
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import logcat.LogPriority
import logcat.logcat
import tachiyomi.i18n.MR
import tachiyomi.i18n.aniyomi.AYMR

/**
 * @param mpvDispatcher runs every mpv read of [loadTracks] and [loadChapters]. mpv JNI calls
 * block, so they must stay off the main thread; one-at-a-time keeps them in call order.
 */
class PlayerMediaOrchestrator internal constructor(
    private val scope: CoroutineScope,
    private val context: Context,
    private val playerPreferences: PlayerPreferences,
    private val trackSelect: TrackSelect,
    private val mpv: MPVLibProxy = RealMPVLibProxy(),
    private val mpvDispatcher: CoroutineDispatcher = Dispatchers.IO.limitedParallelism(1),
) {
    private val _audioTracks = MutableStateFlow<List<VideoTrack>>(emptyList())
    val audioTracks: StateFlow<List<VideoTrack>> = _audioTracks.asStateFlow()

    private val _subtitleTracks = MutableStateFlow<List<VideoTrack>>(emptyList())
    val subtitleTracks: StateFlow<List<VideoTrack>> = _subtitleTracks.asStateFlow()

    private val _selectedAudio = MutableStateFlow(-1)
    val selectedAudio: StateFlow<Int> = _selectedAudio.asStateFlow()

    private val _selectedSubtitles = MutableStateFlow(Pair(-1, -1))
    val selectedSubtitles: StateFlow<Pair<Int, Int>> = _selectedSubtitles.asStateFlow()

    private val _chapters = MutableStateFlow<List<IndexedSegment>>(emptyList())
    val chapters: StateFlow<List<IndexedSegment>> = _chapters.asStateFlow()

    private val _currentChapter = MutableStateFlow<IndexedSegment?>(null)
    val currentChapter: StateFlow<IndexedSegment?> = _currentChapter.asStateFlow()

    private val _skipIntroText = MutableStateFlow<String?>(null)
    val skipIntroText: StateFlow<String?> = _skipIntroText.asStateFlow()

    private var trackLoadingJob: Job? = null

    /**
     * Reads the track list on [mpvDispatcher] and publishes it. Cancels a load still running,
     * so only the newest load publishes. Must be called on the main thread.
     * Join the returned job before reading [audioTracks] or [subtitleTracks].
     */
    fun loadTracks(): Job {
        trackLoadingJob?.cancel()
        return scope.launch(mpvDispatcher) {
            val supportedTrackTypes = listOf("audio", "sub")
            val subtitleTracks = mutableListOf<VideoTrack>()
            val audioTracks = mutableListOf(
                VideoTrack(-1, context.getString(MR.strings.off.resourceId), null),
            )

            try {
                val totalTracks = mpv.getPropertyInt("track-list/count") ?: 0

                for (trackIndex in 0..<totalTracks) {
                    // Stop reading once a newer load or the player's teardown cancelled this one.
                    ensureActive()
                    val trackType = mpv.getPropertyString("track-list/$trackIndex/type")
                    if (trackType == null || trackType !in supportedTrackTypes) continue

                    val trackId = mpv.getPropertyInt("track-list/$trackIndex/id") ?: continue
                    val trackTitle = mpv.getPropertyString("track-list/$trackIndex/title") ?: ""
                    val trackLanguage = mpv.getPropertyString("track-list/$trackIndex/lang")

                    val videoTrack = VideoTrack(trackId, trackTitle, trackLanguage)
                    when (trackType) {
                        "sub" -> subtitleTracks.add(videoTrack)
                        "audio" -> audioTracks.add(videoTrack)
                    }
                }
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                logcat(LogPriority.ERROR) { "Couldn't load tracks: ${e.message}" }
                return@launch
            }

            ensureActive() // a load cancelled during its last read must not overwrite a newer load
            _subtitleTracks.update { subtitleTracks }
            _audioTracks.update { audioTracks }
        }.also { trackLoadingJob = it }
    }

    fun selectAudio(id: Int) {
        MPVLib.setPropertyInt("aid", id)
        _selectedAudio.update { id }
    }

    fun selectSub(id: Int) {
        val selectedSubs = _selectedSubtitles.value
        val newPair = when (id) {
            selectedSubs.first -> Pair(selectedSubs.second, -1)
            selectedSubs.second -> Pair(selectedSubs.first, -1)
            else -> {
                if (selectedSubs.first != -1) {
                    Pair(selectedSubs.first, id)
                } else {
                    Pair(id, -1)
                }
            }
        }
        _selectedSubtitles.update { newPair }
        MPVLib.setPropertyInt("sid", newPair.first)
        MPVLib.setPropertyInt("secondary-sid", newPair.second)
    }

    fun addAudio(uri: Uri) {
        val url = uri.toString()
        val isContentUri = url.startsWith("content://")
        val path = (if (isContentUri) uri.openContentFd(context) else url)
            ?: return
        val name = if (isContentUri) uri.getFileName(context) else null
        if (name == null) {
            MPVLib.command(arrayOf("audio-add", path, "cached"))
        } else {
            MPVLib.command(arrayOf("audio-add", path, "cached", name))
        }
    }

    fun addSubtitle(uri: Uri) {
        val url = uri.toString()
        val isContentUri = url.startsWith("content://")
        val path = (if (isContentUri) uri.openContentFd(context) else url)
            ?: return
        val name = if (isContentUri) uri.getFileName(context) else null
        if (name == null) {
            MPVLib.command(arrayOf("sub-add", path, "cached"))
        } else {
            MPVLib.command(arrayOf("sub-add", path, "cached", name))
        }
    }

    /**
     * Reads the chapter list on [mpvDispatcher] and publishes it.
     * Join the returned job before reading [chapters].
     */
    fun loadChapters(): Job = scope.launch(mpvDispatcher) {
        val chapters = mutableListOf<IndexedSegment>()
        val count = mpv.getPropertyInt("chapter-list/count") ?: 0
        for (i in 0 until count) {
            ensureActive()
            val title = mpv.getPropertyString("chapter-list/$i/title").orEmpty()
            val time = mpv.getPropertyInt("chapter-list/$i/time") ?: 0
            chapters.add(
                IndexedSegment(
                    name = title,
                    start = time.toFloat(),
                    index = i,
                ),
            )
        }
        _chapters.update { chapters.sortedBy { it.start } }
    }

    fun updateChapters(chapters: List<IndexedSegment>) {
        _chapters.update { chapters }
    }

    private val introSkipEnabled get() = playerPreferences.enableSkipIntro().get()
    private val autoSkipOpening get() = playerPreferences.autoSkipOpening().get()
    private val autoSkipEnding get() = playerPreferences.autoSkipEnding().get()
    private val netflixStyle get() = playerPreferences.enableNetflixStyleIntroSkip().get()
    private val defaultWaitingTime get() = playerPreferences.waitingTimeIntroSkip().get()
    private var waitingSkipIntro = defaultWaitingTime

    var onSeekRequested: ((Int, String?) -> Unit)? = null
    var onToastRequested: ((String) -> Unit)? = null

    fun setChapter(position: Float) {
        getCurrentChapter(position)?.let { (chapterIndex, chapter) ->
            if (_currentChapter.value != chapter) {
                _currentChapter.update { chapter }
            }

            if (!introSkipEnabled) {
                return
            }

            if (chapter.chapterType == ChapterType.Other) {
                _skipIntroText.update { null }
                waitingSkipIntro = defaultWaitingTime
            } else {
                val nextChapterPos = _chapters.value.getOrNull(chapterIndex + 1)?.start ?: position
                val autoSkipEnabledForSegment = shouldAutoSkipSegment(
                    chapterType = chapter.chapterType,
                    autoSkipOpening = autoSkipOpening,
                    autoSkipEnding = autoSkipEnding,
                )

                if (netflixStyle && autoSkipEnabledForSegment) {
                    // show a toast with the seconds before the skip
                    if (waitingSkipIntro == defaultWaitingTime) {
                        onToastRequested?.invoke(
                            "Skip Intro: ${context.getString(
                                AYMR.strings.player_aniskip_dontskip_toast.resourceId,
                                chapter.name,
                                waitingSkipIntro,
                            )}",
                        )
                    }
                    showSkipIntroButton(chapter, nextChapterPos, waitingSkipIntro)
                    waitingSkipIntro--
                } else if (autoSkipEnabledForSegment) {
                    onSeekRequested?.invoke(
                        nextChapterPos.toInt(),
                        context.getString(
                            AYMR.strings.player_intro_skipped.resourceId,
                            chapter.name,
                        ),
                    )
                } else {
                    updateSkipIntroButton(chapter.chapterType)
                }
            }
        }
    }

    private fun updateSkipIntroButton(chapterType: ChapterType) {
        val skipButtonString = with(ChapterUtils.Companion) {
            chapterType.getStringRes()
        }

        _skipIntroText.update {
            skipButtonString?.let {
                context.getString(
                    AYMR.strings.player_skip_action.resourceId,
                    context.getString(it.resourceId),
                )
            }
        }
    }

    private fun showSkipIntroButton(chapter: IndexedSegment, nextChapterPos: Float, waitingTime: Int) {
        if (waitingTime > -1) {
            if (waitingTime > 0) {
                _skipIntroText.update {
                    context.getString(AYMR.strings.player_aniskip_dontskip.resourceId)
                }
            } else {
                onSeekRequested?.invoke(
                    nextChapterPos.toInt(),
                    context.getString(
                        AYMR.strings.player_aniskip_skip.resourceId,
                        chapter.name,
                    ),
                )
            }
        } else {
            // when waitingTime is -1, it means that the user cancelled the skip
            updateSkipIntroButton(chapter.chapterType)
        }
    }

    fun onSkipIntro(position: Float) {
        getCurrentChapter(position)?.let { (chapterIndex, chapter) ->
            // this stops the counter
            if (waitingSkipIntro > 0 && netflixStyle) {
                waitingSkipIntro = -1
                return
            }

            val nextChapterPos = _chapters.value.getOrNull(chapterIndex + 1)?.start ?: position

            onSeekRequested?.invoke(
                nextChapterPos.toInt(),
                context.getString(
                    AYMR.strings.player_aniskip_skip.resourceId,
                    chapter.name,
                ),
            )
        }
    }

    private fun getCurrentChapter(position: Float): IndexedValue<IndexedSegment>? {
        return _chapters.value.withIndex()
            .filter { it.value.start <= position }
            .maxByOrNull { it.value.start }
    }

    fun updateSubtitleState(sid: Int, secondarySid: Int) {
        _selectedSubtitles.update { Pair(sid, secondarySid) }
    }

    fun updateAudioState(aid: Int) {
        _selectedAudio.update { aid }
    }
}
