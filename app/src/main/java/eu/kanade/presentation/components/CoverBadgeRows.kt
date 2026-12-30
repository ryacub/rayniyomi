package eu.kanade.presentation.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import eu.kanade.presentation.library.components.DownloadsBadge
import eu.kanade.presentation.library.components.LanguageBadge
import eu.kanade.presentation.library.components.UnviewedBadge

// The card shows these numbers because a real count can be 0, and a badge at 0 draws nothing.
private const val SAMPLE_DOWNLOADS = 3L
private const val SAMPLE_UNVIEWED = 12L

internal data class CoverBadge(val name: String, val shown: Boolean, val onChange: (Boolean) -> Unit)

/** A cover with its badges. */
@Composable
internal fun BadgedCover(
    cover: Any?,
    downloaded: CoverBadge,
    unviewed: CoverBadge,
    local: CoverBadge,
    language: CoverBadge,
    continueButton: CoverBadge,
    width: Dp = 104.dp,
    height: Dp = 140.dp,
    shape: Shape = MaterialTheme.shapes.medium,
) {
    val sourceLanguage = LocalConfiguration.current.locales[0].language
    CoverCard(
        cover = cover,
        width = width,
        height = height,
        shape = shape,
        startBadges = if (downloaded.shown || unviewed.shown) {
            {
                if (downloaded.shown) {
                    CoverCardMark(downloaded.name) { DownloadsBadge(SAMPLE_DOWNLOADS) }
                }
                if (unviewed.shown) {
                    CoverCardMark(unviewed.name) { UnviewedBadge(SAMPLE_UNVIEWED) }
                }
            }
        } else {
            null
        },
        endBadges = if (local.shown || language.shown) {
            {
                if (local.shown) {
                    CoverCardMark(local.name) { LanguageBadge(isLocal = true, sourceLanguage = "") }
                }
                if (language.shown) {
                    CoverCardMark(language.name) {
                        LanguageBadge(isLocal = false, sourceLanguage = sourceLanguage)
                    }
                }
            }
        } else {
            null
        },
        action = if (continueButton.shown) {
            { CoverCardMark(continueButton.name) { ContinueMark() } }
        } else {
            null
        },
    )
}

/** The example cover with its badges, and one switch for each badge. */
@Composable
internal fun CoverBadgeRows(
    cover: Any?,
    downloaded: CoverBadge,
    unviewed: CoverBadge,
    local: CoverBadge,
    language: CoverBadge,
    continueButton: CoverBadge,
) {
    CoverCardRow(
        modifier = Modifier.padding(horizontal = 12.dp),
        card = {
            BadgedCover(
                cover = cover,
                downloaded = downloaded,
                unviewed = unviewed,
                local = local,
                language = language,
                continueButton = continueButton,
            )
        },
    ) {
        BadgeRow(downloaded)
        BadgeRow(unviewed)
        BadgeRow(local)
        BadgeRow(language)
        BadgeRow(continueButton)
    }
}

@Composable
private fun BadgeRow(badge: CoverBadge) {
    SheetSwitchRow(
        name = badge.name,
        icon = null,
        checked = badge.shown,
        onToggle = { badge.onChange(!badge.shown) },
        modifier = Modifier.fillMaxWidth(),
        minHeight = 48.dp,
    )
}

/** The continue button of a library cover, drawn without a tap action. */
@Composable
private fun ContinueMark() {
    Box(
        modifier = Modifier
            .size(32.dp)
            .background(MaterialTheme.colorScheme.primaryContainer, MaterialTheme.shapes.small),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = Icons.Filled.PlayArrow,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onPrimaryContainer,
            modifier = Modifier.size(20.dp),
        )
    }
}
