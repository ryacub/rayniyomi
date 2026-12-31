package eu.kanade.presentation.library.components

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.FileDownload
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material.icons.outlined.Update
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.vector.ImageVector
import dev.icerock.moko.resources.StringResource
import eu.kanade.presentation.components.SheetRowIcon
import eu.kanade.presentation.entries.components.chosenWord
import tachiyomi.core.common.preference.TriState
import tachiyomi.i18n.MR
import tachiyomi.i18n.aniyomi.AYMR
import tachiyomi.presentation.core.i18n.stringResource

/** One filter row. A null [onToggle] locks the row. A null [word] is a filter without a reason word. */
internal data class LibraryFilterItem(
    val icon: ImageVector,
    val oppositeIcon: ImageVector?,
    val offName: String,
    val onName: String,
    val oppositeName: String,
    val state: TriState,
    val word: StringResource?,
    val onToggle: (() -> Unit)?,
    val mixedLine: String? = null,
    val reservedMixedLine: String? = null,
)

internal enum class LibraryFilterKind(
    val icon: ImageVector,
    val onName: StringResource,
    val oppositeName: StringResource,
    val onWord: StringResource,
    val oppositeWord: StringResource,
    val oppositeIcon: ImageVector? = null,
) {
    UNREAD(
        icon = Icons.Outlined.VisibilityOff,
        onName = MR.strings.action_filter_unread,
        oppositeName = MR.strings.label_read_chapters,
        onWord = AYMR.strings.entry_sheet_word_unread,
        oppositeWord = AYMR.strings.entry_sheet_word_read,
        oppositeIcon = Icons.Outlined.Visibility,
    ),
    UNSEEN(
        icon = Icons.Outlined.VisibilityOff,
        onName = AYMR.strings.action_filter_unseen,
        oppositeName = AYMR.strings.entry_sheet_seen,
        onWord = AYMR.strings.entry_sheet_word_unseen,
        oppositeWord = AYMR.strings.entry_sheet_word_seen,
        oppositeIcon = Icons.Outlined.Visibility,
    ),
    DOWNLOADED(
        icon = Icons.Outlined.FileDownload,
        onName = MR.strings.label_downloaded,
        oppositeName = AYMR.strings.entry_sheet_not_downloaded,
        onWord = AYMR.strings.entry_sheet_word_downloaded,
        oppositeWord = AYMR.strings.entry_sheet_word_not_downloaded,
    ),
    STARTED(
        icon = Icons.Outlined.PlayArrow,
        onName = MR.strings.label_started,
        oppositeName = AYMR.strings.entry_sheet_not_started,
        onWord = AYMR.strings.entry_sheet_word_started,
        oppositeWord = AYMR.strings.entry_sheet_word_not_started,
    ),
    COMPLETED(
        icon = Icons.Outlined.CheckCircle,
        onName = MR.strings.completed,
        oppositeName = AYMR.strings.entry_sheet_not_completed,
        onWord = AYMR.strings.entry_sheet_word_completed,
        oppositeWord = AYMR.strings.entry_sheet_word_not_completed,
    ),
    BOOKMARKED(
        icon = Icons.Outlined.BookmarkBorder,
        onName = MR.strings.action_filter_bookmarked,
        oppositeName = AYMR.strings.entry_sheet_not_bookmarked,
        onWord = AYMR.strings.entry_sheet_word_bookmarked,
        oppositeWord = AYMR.strings.entry_sheet_word_not_bookmarked,
    ),
    SCHEDULE(
        icon = Icons.Outlined.Update,
        onName = AYMR.strings.library_sheet_custom_schedule,
        oppositeName = AYMR.strings.library_sheet_auto_schedule,
        onWord = AYMR.strings.library_sheet_word_custom_schedule,
        oppositeWord = AYMR.strings.library_sheet_word_auto_schedule,
    ),
    UNVIEWED(
        icon = Icons.Outlined.VisibilityOff,
        onName = AYMR.strings.all_filter_unviewed,
        oppositeName = AYMR.strings.all_filter_viewed,
        onWord = AYMR.strings.all_word_unviewed,
        oppositeWord = AYMR.strings.all_word_viewed,
        oppositeIcon = Icons.Outlined.Visibility,
    ),
}

@Composable
internal fun libraryFilterItem(kind: LibraryFilterKind, state: TriState, onToggle: () -> Unit): LibraryFilterItem {
    val name = stringResource(kind.onName)
    return LibraryFilterItem(
        icon = kind.icon,
        oppositeIcon = kind.oppositeIcon,
        offName = name,
        onName = name,
        oppositeName = stringResource(kind.oppositeName),
        state = state,
        word = chosenWord(state, kind.onWord, kind.oppositeWord),
        onToggle = onToggle,
    )
}

@Composable
internal fun libraryTrackerItem(name: String, state: TriState, onToggle: () -> Unit) = LibraryFilterItem(
    icon = Icons.Outlined.StarOutline,
    oppositeIcon = null,
    offName = name,
    onName = stringResource(AYMR.strings.library_sheet_on_tracker, name),
    oppositeName = stringResource(AYMR.strings.library_sheet_not_on_tracker, name),
    state = state,
    word = null,
    onToggle = onToggle,
)

internal fun LibraryFilterItem.shownIcon(): SheetRowIcon = when {
    state == TriState.ENABLED_NOT && oppositeIcon != null -> SheetRowIcon(oppositeIcon)
    state == TriState.ENABLED_NOT -> SheetRowIcon(icon, crossedOut = true)
    else -> SheetRowIcon(icon)
}

/** "Downloaded only" shows the download filter as on and takes no tap. */
internal fun LibraryFilterItem.lockedByDownloadedOnly(): LibraryFilterItem = copy(
    icon = Icons.Outlined.Lock,
    state = TriState.ENABLED_IS,
    word = AYMR.strings.entry_sheet_word_downloaded,
    onToggle = null,
)
