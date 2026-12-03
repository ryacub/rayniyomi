package eu.kanade.tachiyomi.ui.browse

import androidx.lifecycle.SavedStateHandle
import eu.kanade.tachiyomi.feature.novel.LightNovelPluginStateManager
import eu.kanade.tachiyomi.feature.novel.LightNovelPluginUiState
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test

@OptIn(ExperimentalCoroutinesApi::class)
class BrowseScreenModelTest {

    private val pluginState = MutableStateFlow<LightNovelPluginUiState>(LightNovelPluginUiState.Disabled)
    private val pluginStateManager = mockk<LightNovelPluginStateManager> {
        every { uiState } returns pluginState
    }
    private val savedState = SavedStateHandle()

    @BeforeEach
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
    }

    @AfterEach
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun newModel(handle: SavedStateHandle = savedState) = BrowseScreenModel(handle, pluginStateManager)

    private fun BrowseScreenModel.shown(section: BrowseSection) = state.value.shownMedia(section)

    @Test
    fun `opens on Sources with All`() {
        val state = newModel().state.value

        assertEquals(BrowseSection.SOURCES, state.section)
        assertEquals(BrowseMedia.ALL, state.selectedMedia)
        assertEquals(BrowseMedia.ALL, state.shownMedia(BrowseSection.SOURCES))
    }

    @Test
    fun `one media choice applies to all three sections`() {
        val model = newModel()

        model.selectMedia(BrowseMedia.MANGA)

        BrowseSection.entries.forEach { assertEquals(BrowseMedia.MANGA, model.shown(it)) }
    }

    @Test
    fun `Novels show on Sources only and return after a section change`() {
        pluginState.value = LightNovelPluginUiState.Ready
        val model = newModel()

        model.selectMedia(BrowseMedia.NOVELS)

        assertEquals(BrowseMedia.NOVELS, model.shown(BrowseSection.SOURCES))
        assertEquals(BrowseMedia.ALL, model.shown(BrowseSection.EXTENSIONS))
        assertEquals(BrowseMedia.ANIME, model.shown(BrowseSection.MIGRATE))
        model.selectSection(BrowseSection.EXTENSIONS)
        model.selectSection(BrowseSection.SOURCES)
        assertEquals(BrowseMedia.NOVELS, model.shown(BrowseSection.SOURCES))
    }

    @Test
    fun `Extensions offer All Anime and Manga chips and Migrate keeps Anime and Manga`() {
        assertEquals(
            listOf(BrowseMedia.ALL, BrowseMedia.ANIME, BrowseMedia.MANGA),
            chipsFor(BrowseSection.EXTENSIONS, novelsReady = true),
        )
        assertEquals(
            listOf(BrowseMedia.ANIME, BrowseMedia.MANGA),
            chipsFor(BrowseSection.MIGRATE, novelsReady = true),
        )
    }

    @Test
    fun `All stays All on Extensions and falls back to Anime on Migrate`() {
        val model = newModel()

        model.selectMedia(BrowseMedia.ALL)

        assertEquals(BrowseMedia.ALL, model.shown(BrowseSection.EXTENSIONS))
        assertEquals(BrowseMedia.ANIME, model.shown(BrowseSection.MIGRATE))
    }

    @Test
    fun `Novels fall back to Anime while the plugin is not ready and return when it is`() {
        val model = newModel()

        model.selectMedia(BrowseMedia.NOVELS)

        assertEquals(BrowseMedia.ANIME, model.shown(BrowseSection.SOURCES))
        assertFalse(BrowseMedia.NOVELS in model.state.value.chips)
        assertEquals(BrowseMedia.NOVELS, model.state.value.selectedMedia)
        pluginState.value = LightNovelPluginUiState.Ready
        assertEquals(BrowseMedia.NOVELS, model.shown(BrowseSection.SOURCES))
        assertTrue(BrowseMedia.NOVELS in model.state.value.chips)
    }

    @Test
    fun `each chip keeps its own query on a section`() {
        val model = newModel()
        model.selectSection(BrowseSection.EXTENSIONS)
        model.selectMedia(BrowseMedia.ANIME)

        model.search("a")
        model.selectMedia(BrowseMedia.MANGA)
        assertNull(model.state.value.query)
        model.search("b")
        model.selectMedia(BrowseMedia.ANIME)

        assertEquals("a", model.state.value.query)
    }

    @Test
    fun `changing section clears every query`() {
        val model = newModel()
        model.selectSection(BrowseSection.EXTENSIONS)
        model.search("a")
        model.selectMedia(BrowseMedia.MANGA)
        model.search("b")

        model.selectSection(BrowseSection.MIGRATE)

        assertTrue(model.state.value.queries.isEmpty())
        model.selectSection(BrowseSection.EXTENSIONS)
        assertNull(model.state.value.queryFor(BrowseSection.EXTENSIONS, BrowseMedia.ANIME))
        assertNull(model.state.value.queryFor(BrowseSection.EXTENSIONS, BrowseMedia.MANGA))
    }

    @Test
    fun `a restored model has the section, media and queries`() {
        val model = newModel()
        model.selectSection(BrowseSection.EXTENSIONS)
        model.selectMedia(BrowseMedia.MANGA)
        model.search("a")

        val restored = newModel().state.value

        assertEquals(BrowseSection.EXTENSIONS, restored.section)
        assertEquals(BrowseMedia.MANGA, restored.selectedMedia)
        assertEquals("a", restored.query)
    }

    @Test
    fun `a cleared query stays cleared after restore`() {
        val model = newModel()
        model.selectSection(BrowseSection.EXTENSIONS)
        model.search("a")
        model.selectSection(BrowseSection.SOURCES)

        val restored = newModel().state.value

        assertTrue(restored.queries.isEmpty())
        assertNull(restored.queryFor(BrowseSection.EXTENSIONS, BrowseMedia.ANIME))
    }

    @Test
    fun `an emptied search removes the saved key`() {
        val model = newModel()
        model.selectSection(BrowseSection.EXTENSIONS)
        model.search("a")

        model.search(null)

        assertFalse(savedState.keys().any { it.startsWith("query.") })
        assertTrue(newModel().state.value.queries.isEmpty())
    }

    @Test
    fun `selecting the current section keeps the queries`() {
        val model = newModel()
        model.selectSection(BrowseSection.EXTENSIONS)
        model.search("a")

        model.selectSection(BrowseSection.EXTENSIONS)

        assertEquals("a", model.state.value.query)
    }

    @Test
    fun `showExtensions opens Extensions with the given media`() {
        val model = newModel()

        model.showExtensions(BrowseMedia.MANGA)

        assertEquals(BrowseSection.EXTENSIONS, model.state.value.section)
        assertEquals(BrowseMedia.MANGA, model.state.value.selectedMedia)
    }

    @Test
    fun `an empty or null search leaves the query null`() {
        val model = newModel()
        model.selectSection(BrowseSection.EXTENSIONS)

        model.search("a")
        model.search("")
        assertNull(model.state.value.query)

        model.search("a")
        model.search(null)
        assertNull(model.state.value.query)
    }

    @Test
    fun `All keeps the saved Manga target after model restoration`() {
        val model = newModel()
        model.selectMedia(BrowseMedia.MANGA)
        model.selectMedia(BrowseMedia.ALL)
        model.selectSection(BrowseSection.EXTENSIONS)
        val restored = newModel()
        val resolver = BrowseReselectTargetResolver()
        resolver.updateForRedesign(restored.state.value.selectedMedia, restored.lastSearchMedia)

        assertEquals(BrowseMedia.ALL, restored.shown(BrowseSection.EXTENSIONS))
        assertEquals(BrowseMedia.ALL, restored.shown(BrowseSection.SOURCES))
        assertEquals(BrowseSearchTarget.MANGA, resolver.resolvedTarget())
    }

    @Test
    fun `All keeps a newer Manga target from the legacy Browse layout`() {
        val model = newModel()
        model.selectMedia(BrowseMedia.ANIME)
        model.selectMedia(BrowseMedia.ALL)
        val resolver = BrowseReselectTargetResolver()
        resolver.updateForPage(1)
        resolver.updateForRedesign(model.state.value.selectedMedia, model.lastSearchMedia)
        model.rememberSearchTarget(resolver.resolvedTarget())

        assertEquals(BrowseSearchTarget.MANGA, resolver.resolvedTarget())
        assertEquals(BrowseMedia.MANGA, newModel().lastSearchMedia)
    }

    @Test
    fun `unknown saved section and media names fall back to the defaults`() {
        savedState["section"] = "RENAMED"
        savedState["media"] = "RENAMED"

        val restored = runCatching { newModel().state.value }.getOrNull()

        assertEquals(BrowseSection.SOURCES, restored?.section)
        assertEquals(BrowseMedia.ANIME, restored?.selectedMedia)
    }
}
