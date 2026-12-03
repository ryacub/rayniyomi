package eu.kanade.presentation.more.settings.screen.browse

import eu.kanade.tachiyomi.ui.browse.BrowseMedia
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import tachiyomi.i18n.MR
import tachiyomi.i18n.aniyomi.AYMR

class ExtensionReposSectionsTest {

    @Test
    fun `the aniyomi scheme opens anime and the tachiyomi scheme opens manga`() {
        assertEquals(BrowseMedia.ANIME, addRepoMedia("aniyomi", type = null))
        assertEquals(BrowseMedia.ANIME, addRepoMedia("aniyomi", type = "manga"))
        assertEquals(BrowseMedia.MANGA, addRepoMedia("tachiyomi", type = null))
        assertEquals(BrowseMedia.MANGA, addRepoMedia("tachiyomi", type = "anime"))
    }

    @Test
    fun `the rayniyomi scheme reads the type case insensitively and defaults to manga`() {
        assertEquals(BrowseMedia.ANIME, addRepoMedia("rayniyomi", type = "anime"))
        assertEquals(BrowseMedia.ANIME, addRepoMedia("rayniyomi", type = "ANIME"))
        assertEquals(BrowseMedia.MANGA, addRepoMedia("rayniyomi", type = "manga"))
        assertEquals(BrowseMedia.MANGA, addRepoMedia("rayniyomi", type = null))
    }

    @Test
    fun `All shows both sections and a media shows its own`() {
        assertEquals(listOf(BrowseMedia.ANIME, BrowseMedia.MANGA), reposSectionsFor(BrowseMedia.ALL))
        assertEquals(listOf(BrowseMedia.ANIME), reposSectionsFor(BrowseMedia.ANIME))
        assertEquals(listOf(BrowseMedia.MANGA), reposSectionsFor(BrowseMedia.MANGA))
    }

    @Test
    fun `the Add dialog selects the media of the screen and Manga under All`() {
        assertEquals(BrowseMedia.ANIME, addRepoDefaultMedia(BrowseMedia.ANIME))
        assertEquals(BrowseMedia.MANGA, addRepoDefaultMedia(BrowseMedia.MANGA))
        assertEquals(BrowseMedia.MANGA, addRepoDefaultMedia(BrowseMedia.ALL))
    }

    @Test
    fun `a created repo closes the Add dialog and each failure shows in the field`() {
        assertEquals(AddRepoOutcome.Close, addRepoOutcome(RepoEvent.Created))
        assertEquals(AddRepoOutcome.ShowError(MR.strings.invalid_repo_name), addRepoOutcome(RepoEvent.InvalidUrl))
        assertEquals(
            AddRepoOutcome.ShowError(MR.strings.error_repo_exists),
            addRepoOutcome(RepoEvent.RepoAlreadyExists),
        )
        assertEquals(
            AddRepoOutcome.ShowError(AYMR.strings.browse_repo_create_failed),
            addRepoOutcome(RepoEvent.CreateFailed),
        )
    }

    @Test
    fun `only the three schemes with the add-repo host are repo links`() {
        assertTrue(isAddRepoLink("aniyomi", "add-repo"))
        assertTrue(isAddRepoLink("tachiyomi", "add-repo"))
        assertTrue(isAddRepoLink("rayniyomi", "add-repo"))
        assertFalse(isAddRepoLink("aniyomi", "other"))
        assertFalse(isAddRepoLink("https", "add-repo"))
        assertFalse(isAddRepoLink(null, "add-repo"))
        assertFalse(isAddRepoLink("aniyomi", null))
    }
}
