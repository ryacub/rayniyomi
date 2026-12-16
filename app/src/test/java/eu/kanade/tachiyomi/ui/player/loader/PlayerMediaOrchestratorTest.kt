package eu.kanade.tachiyomi.ui.player.loader

import android.content.Context
import eu.kanade.tachiyomi.ui.player.MPVLibProxy
import eu.kanade.tachiyomi.ui.player.model.VideoTrack
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExecutorCoroutineDispatcher
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import java.util.Collections
import java.util.concurrent.Executors

@OptIn(ExperimentalCoroutinesApi::class)
class PlayerMediaOrchestratorTest {

    private val mainDispatcher = StandardTestDispatcher()
    private lateinit var mpvExecutor: ExecutorCoroutineDispatcher
    private lateinit var viewModelScope: CoroutineScope
    private val context = mockk<Context> { every { getString(any()) } returns "Off" }

    @BeforeEach
    fun setUp() {
        Dispatchers.setMain(mainDispatcher)
        mpvExecutor = Executors.newSingleThreadExecutor { Thread(it, "mpv-test") }.asCoroutineDispatcher()
        viewModelScope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    }

    @AfterEach
    fun tearDown() {
        viewModelScope.cancel()
        mpvExecutor.close()
        Dispatchers.resetMain()
    }

    @Test
    fun `track reads do not run on the main thread`() = runTest(mainDispatcher) {
        val mainThread = Thread.currentThread()
        val mpv = FakeMpv(listOf(episodeOneTracks))

        orchestrator(mpv, mpvExecutor).loadTracks().join()

        assertTrue(mpv.readThreads.isNotEmpty(), "the fake was never read")
        assertEquals(
            emptyList<String>(),
            mpv.readThreads.filter { it === mainThread }.map { "read on main thread ${it.name}" },
        )
    }

    @Test
    fun `a caller that joins loadTracks sees the loaded tracks`() = runTest(mainDispatcher) {
        val orchestrator = orchestrator(FakeMpv(listOf(episodeOneTracks)), mpvExecutor)

        orchestrator.loadTracks().join()

        assertEquals(
            listOf(VideoTrack(-1, "Off", null), VideoTrack(1, "EN audio", "eng"), VideoTrack(2, "JP audio", "jpn")),
            orchestrator.audioTracks.value,
        )
        assertEquals(
            listOf(VideoTrack(3, "JP sub", "jpn"), VideoTrack(4, "EN sub", "eng")),
            orchestrator.subtitleTracks.value,
        )
    }

    @Test
    fun `a second loadTracks cancels the first and only the second result is published`() = runTest(mainDispatcher) {
        val mpvDispatcher = StandardTestDispatcher(testScheduler)
        val mpv = FakeMpv(listOf(episodeOneTracks, episodeTwoTracks))
        val orchestrator = orchestrator(mpv, mpvDispatcher)
        val published = mutableListOf<List<VideoTrack>>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            orchestrator.subtitleTracks.collect { published += it }
        }
        var second: Job? = null
        // A second track-list event arrives while the first load reads its last property.
        mpv.onRead = { load, property ->
            if (load == 0 && property == "track-list/4/lang") second = orchestrator.loadTracks()
        }

        val first = orchestrator.loadTracks()
        advanceUntilIdle()

        assertTrue(first.isCancelled, "the first load was not cancelled")
        assertTrue(second?.isCompleted == true, "the second load did not finish")
        assertEquals(
            listOf(emptyList(), listOf(VideoTrack(7, "EP2 sub", "eng"))),
            published,
        )
    }

    private fun orchestrator(mpv: MPVLibProxy, mpvDispatcher: CoroutineDispatcher) = PlayerMediaOrchestrator(
        scope = viewModelScope,
        context = context,
        playerPreferences = mockk { every { waitingTimeIntroSkip().get() } returns 10 },
        trackSelect = mockk(),
        mpv = mpv,
        mpvDispatcher = mpvDispatcher,
    )

    private data class Track(val type: String, val id: Int, val title: String, val lang: String)

    /** Serves one track list per load, in order, and records the thread of every read. */
    private class FakeMpv(private val loads: List<List<Track>>) : MPVLibProxy {
        val readThreads: MutableList<Thread> = Collections.synchronizedList(mutableListOf())
        var onRead: (load: Int, property: String) -> Unit = { _, _ -> }
        private var load = -1

        private val tracks get() = loads[load]

        override fun getPropertyInt(property: String): Int? {
            readThreads += Thread.currentThread()
            if (property == "track-list/count") load++
            onRead(load, property)
            if (property == "track-list/count") return tracks.size
            return trackAt(property)?.id
        }

        override fun getPropertyString(property: String): String? {
            readThreads += Thread.currentThread()
            onRead(load, property)
            val track = trackAt(property) ?: return null
            return when (property.substringAfterLast('/')) {
                "type" -> track.type
                "title" -> track.title
                "lang" -> track.lang
                else -> null
            }
        }

        private fun trackAt(property: String): Track? =
            property.removePrefix("track-list/").substringBefore('/').toIntOrNull()?.let(tracks::getOrNull)

        override fun setPropertyString(property: String, value: String) = Unit

        override fun command(args: Array<out String>) = Unit
    }

    private companion object {
        val episodeOneTracks = listOf(
            Track("video", 1, "Video", "und"),
            Track("audio", 1, "EN audio", "eng"),
            Track("audio", 2, "JP audio", "jpn"),
            Track("sub", 3, "JP sub", "jpn"),
            Track("sub", 4, "EN sub", "eng"),
        )
        val episodeTwoTracks = listOf(
            Track("audio", 5, "EP2 audio", "eng"),
            Track("sub", 7, "EP2 sub", "eng"),
        )
    }
}
