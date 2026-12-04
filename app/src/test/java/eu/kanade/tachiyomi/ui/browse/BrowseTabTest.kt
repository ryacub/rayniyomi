package eu.kanade.tachiyomi.ui.browse

import eu.kanade.tachiyomi.feature.novel.IncompatibleReason
import eu.kanade.tachiyomi.feature.novel.LightNovelPluginCompatibilityCategory
import eu.kanade.tachiyomi.feature.novel.LightNovelPluginDiagnostics
import eu.kanade.tachiyomi.feature.novel.LightNovelPluginManager
import eu.kanade.tachiyomi.feature.novel.LightNovelPluginUiState
import eu.kanade.tachiyomi.ui.browse.globalsearch.GlobalSearchMedia
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class BrowseTabTest {

    @Test
    fun `should show novel tab when plugin state is ready`() {
        assertTrue(shouldShowNovelSourcesTab(LightNovelPluginUiState.Ready))
    }

    @Test
    fun `should hide novel tab when plugin state is disabled`() {
        assertFalse(shouldShowNovelSourcesTab(LightNovelPluginUiState.Disabled))
    }

    @Test
    fun `should hide novel tab when plugin state is missing`() {
        assertFalse(shouldShowNovelSourcesTab(LightNovelPluginUiState.Missing))
    }

    @Test
    fun `should hide novel tab when plugin state is incompatible`() {
        assertFalse(
            shouldShowNovelSourcesTab(
                LightNovelPluginUiState.Incompatible(
                    reason = IncompatibleReason.API_MISMATCH,
                    diagnostics = LightNovelPluginDiagnostics(
                        packageName = LightNovelPluginManager.PLUGIN_PACKAGE_NAME,
                        installedVersionCode = 1L,
                        signedAndTrusted = true,
                        compatibility = LightNovelPluginCompatibilityCategory.API_MISMATCH,
                        pluginApiVersion = 1,
                        expectedPluginApiVersion = 2,
                        hostVersionCode = 1L,
                    ),
                ),
            ),
        )
    }

    @Test
    fun `anime pages map to anime target`() {
        assertEquals(BrowseSearchTarget.ANIME, browseSearchTargetForPage(0))
        assertEquals(BrowseSearchTarget.ANIME, browseSearchTargetForPage(2))
        assertEquals(BrowseSearchTarget.ANIME, browseSearchTargetForPage(4))
    }

    @Test
    fun `manga pages map to manga target`() {
        assertEquals(BrowseSearchTarget.MANGA, browseSearchTargetForPage(1))
        assertEquals(BrowseSearchTarget.MANGA, browseSearchTargetForPage(3))
        assertEquals(BrowseSearchTarget.MANGA, browseSearchTargetForPage(5))
    }

    @Test
    fun `unknown pages keep target unchanged for novel and absent states`() {
        assertEquals(
            BrowseSearchTarget.MANGA,
            updateBrowseSearchTarget(BrowseSearchTarget.MANGA, 6),
        )
        assertEquals(
            BrowseSearchTarget.ANIME,
            updateBrowseSearchTarget(BrowseSearchTarget.ANIME, 6),
        )
        assertEquals(
            BrowseSearchTarget.ANIME,
            updateBrowseSearchTarget(BrowseSearchTarget.ANIME, 999),
        )
    }

    @Test
    fun `unknown reselect target defaults to anime`() {
        assertEquals(BrowseSearchTarget.ANIME, resolveBrowseReselectTarget(BrowseSearchTarget.UNKNOWN))
    }

    @Test
    fun `resolver defaults to anime when unknown`() {
        val resolver = BrowseReselectTargetResolver()

        assertEquals(BrowseSearchTarget.ANIME, resolver.resolvedTarget())
    }

    @Test
    fun `resolver preserves last non novel target`() {
        val resolver = BrowseReselectTargetResolver()

        resolver.updateForPage(1)
        resolver.updateForPage(6)

        assertEquals(BrowseSearchTarget.MANGA, resolver.resolvedTarget())
    }

    @Test
    fun `resolver follows anime and manga media`() {
        val resolver = BrowseReselectTargetResolver()

        resolver.updateForMedia(BrowseMedia.MANGA)
        assertEquals(BrowseSearchTarget.MANGA, resolver.resolvedTarget())
        resolver.updateForMedia(BrowseMedia.ANIME)
        assertEquals(BrowseSearchTarget.ANIME, resolver.resolvedTarget())
    }

    @Test
    fun `resolver keeps the last target for novels media`() {
        val resolver = BrowseReselectTargetResolver()

        resolver.updateForMedia(BrowseMedia.MANGA)
        resolver.updateForMedia(BrowseMedia.NOVELS)

        assertEquals(BrowseSearchTarget.MANGA, resolver.resolvedTarget())
    }

    @Test
    fun `the extension pages map to their media`() {
        assertEquals(BrowseMedia.ANIME, browseMediaForExtensionsPage(2))
        assertEquals(BrowseMedia.MANGA, browseMediaForExtensionsPage(3))
    }

    @Test
    fun `other pages map to no media`() {
        listOf(0, 1, 4, 5, 6, -1).forEach { assertNull(browseMediaForExtensionsPage(it)) }
    }

    @Test
    fun `the global search starts on the chip that Browse shows for All Anime and Manga`() {
        BrowseSearchTarget.entries.forEach { fallback ->
            assertEquals(GlobalSearchMedia.ALL, globalSearchStartMedia(BrowseMedia.ALL, fallback))
            assertEquals(GlobalSearchMedia.ANIME, globalSearchStartMedia(BrowseMedia.ANIME, fallback))
            assertEquals(GlobalSearchMedia.MANGA, globalSearchStartMedia(BrowseMedia.MANGA, fallback))
        }
    }

    @Test
    fun `the global search starts on the last Anime or Manga target for Novels`() {
        assertEquals(
            GlobalSearchMedia.ANIME,
            globalSearchStartMedia(BrowseMedia.NOVELS, BrowseSearchTarget.ANIME),
        )
        assertEquals(
            GlobalSearchMedia.MANGA,
            globalSearchStartMedia(BrowseMedia.NOVELS, BrowseSearchTarget.MANGA),
        )
        assertEquals(
            GlobalSearchMedia.ANIME,
            globalSearchStartMedia(BrowseMedia.NOVELS, BrowseSearchTarget.UNKNOWN),
        )
    }
}
