package eu.kanade.presentation.library.components

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.FileDownload
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Update
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import eu.kanade.presentation.components.SheetRowIcon
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import tachiyomi.core.common.preference.TriState

class LibraryFilterItemsTest {

    @Test
    fun `each filter has the icons of the design`() {
        val expected = mapOf(
            LibraryFilterKind.UNREAD to (Icons.Outlined.VisibilityOff to Icons.Outlined.Visibility),
            LibraryFilterKind.UNSEEN to (Icons.Outlined.VisibilityOff to Icons.Outlined.Visibility),
            LibraryFilterKind.UNVIEWED to (Icons.Outlined.VisibilityOff to Icons.Outlined.Visibility),
            LibraryFilterKind.DOWNLOADED to (Icons.Outlined.FileDownload to null),
            LibraryFilterKind.STARTED to (Icons.Outlined.PlayArrow to null),
            LibraryFilterKind.COMPLETED to (Icons.Outlined.CheckCircle to null),
            LibraryFilterKind.BOOKMARKED to (Icons.Outlined.BookmarkBorder to null),
            LibraryFilterKind.SCHEDULE to (Icons.Outlined.Update to null),
        )

        assertEquals(LibraryFilterKind.entries.toSet(), expected.keys)
        expected.forEach { (kind, icons) ->
            assertEquals(icons.first, kind.icon, "$kind icon")
            assertEquals(icons.second, kind.oppositeIcon, "$kind opposite icon")
        }
    }

    private fun item(kind: LibraryFilterKind) = LibraryFilterItem(
        icon = kind.icon,
        oppositeIcon = kind.oppositeIcon,
        offName = "off",
        onName = "on",
        oppositeName = "opposite",
        state = TriState.DISABLED,
        word = null,
        onToggle = {},
    )

    @Test
    fun `the opposite is crossed out unless it has its own icon`() {
        LibraryFilterKind.entries.forEach { kind ->
            val base = item(kind)
            assertEquals(SheetRowIcon(kind.icon, crossedOut = false), base.shownIcon(), "$kind off")
            assertEquals(
                SheetRowIcon(kind.icon, crossedOut = false),
                base.copy(state = TriState.ENABLED_IS).shownIcon(),
                "$kind on",
            )
            val opposite = base.copy(state = TriState.ENABLED_NOT).shownIcon()
            if (kind.oppositeIcon != null) {
                assertEquals(SheetRowIcon(requireNotNull(kind.oppositeIcon)), opposite, "$kind opposite")
            } else {
                assertEquals(SheetRowIcon(kind.icon, crossedOut = true), opposite, "$kind opposite")
            }
        }
    }

    @Test
    fun `the locked row shows the lock and is not crossed out`() {
        val item = LibraryFilterItem(
            icon = Icons.Outlined.FileDownload,
            oppositeIcon = null,
            offName = "Downloaded",
            onName = "Downloaded",
            oppositeName = "Not downloaded",
            state = TriState.ENABLED_NOT,
            word = null,
            onToggle = {},
        )

        val locked = item.lockedByDownloadedOnly()

        assertEquals(Icons.Outlined.FileDownload, item.shownIcon().image)
        assertEquals(SheetRowIcon(Icons.Outlined.Lock, crossedOut = false), locked.shownIcon())
    }
}
