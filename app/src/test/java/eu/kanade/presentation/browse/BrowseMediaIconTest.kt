package eu.kanade.presentation.browse

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Book
import androidx.compose.material.icons.outlined.Layers
import androidx.compose.material.icons.outlined.PlayCircle
import eu.kanade.tachiyomi.ui.browse.BrowseMedia
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class BrowseMediaIconTest {

    @Test
    fun `each browse media uses its library icon`() {
        assertEquals(Icons.Outlined.Layers, BrowseMedia.ALL.icon())
        assertEquals(Icons.Outlined.PlayCircle, BrowseMedia.ANIME.icon())
        assertEquals(Icons.Outlined.Book, BrowseMedia.MANGA.icon())
        assertEquals(Icons.Outlined.Book, BrowseMedia.NOVELS.icon())
    }
}
