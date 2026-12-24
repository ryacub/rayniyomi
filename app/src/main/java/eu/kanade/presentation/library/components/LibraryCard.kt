package eu.kanade.presentation.library.components

import android.content.res.Configuration
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.outlined.Book
import androidx.compose.material.icons.outlined.PlayCircle
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import eu.kanade.presentation.theme.pairedColorOrNull
import eu.kanade.presentation.util.LibraryTransitionCover
import tachiyomi.i18n.MR
import tachiyomi.i18n.aniyomi.AYMR
import tachiyomi.presentation.core.components.BadgeGroup
import tachiyomi.presentation.core.components.FastScrollLazyVerticalGrid
import tachiyomi.presentation.core.i18n.stringResource

private val CardShape = RoundedCornerShape(16.dp)
private val PillShape = RoundedCornerShape(12.dp)
private val OverlayScrim = Color.Black.copy(alpha = 0.67f)
private const val SELECTED_TRACK_ALPHA = 0.3f

@Composable
fun LibraryCard(
    model: LibraryCardModel,
    isSelected: Boolean,
    inSelectionMode: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onClickContinue: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val paired = if (isSelected) pairedColorOrNull(colors.secondaryContainer, colors.onSecondaryContainer) else null
    Column(
        modifier = modifier
            .clip(CardShape)
            .background(if (isSelected) colors.secondaryContainer else colors.surfaceContainer)
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
            .selectionState(inSelectionMode = inSelectionMode, isSelected = isSelected),
    ) {
        CardCover(model, isSelected, onClickContinue)
        ProgressBar(
            fraction = model.progressFraction,
            color = paired ?: model.media.accent(),
            trackColor = paired?.copy(alpha = SELECTED_TRACK_ALPHA) ?: colors.outlineVariant,
        )
        CardInfo(model, paired)
    }
}

@Composable
private fun CardCover(
    model: LibraryCardModel,
    isSelected: Boolean,
    onClickContinue: (() -> Unit)?,
) {
    Box(modifier = Modifier.fillMaxWidth().aspectRatio(ITEM_COVER_RATIO)) {
        LibraryTransitionCover(
            source = true,
            modifier = Modifier
                .fillMaxWidth()
                .alpha(if (isSelected) GRID_SELECTED_COVER_ALPHA else 1f),
            data = model.coverData,
        )
        Row(
            modifier = Modifier
                .align(Alignment.TopStart)
                .fillMaxWidth()
                .padding(8.dp),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Box(modifier = Modifier.weight(1f)) { MediaPill(model = model) }
            if (model.isLocal || model.language.isNotEmpty()) {
                BadgeGroup {
                    if (model.isLocal) LanguageBadge(isLocal = true, sourceLanguage = "")
                    if (model.language.isNotEmpty()) LanguageBadge(isLocal = false, sourceLanguage = model.language)
                }
            }
        }
        if (model.isDownloaded) {
            DownloadedMark(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(8.dp),
            )
        }
        if (onClickContinue != null) {
            ContinueViewingButton(
                size = ContinueViewingButtonSizeLarge,
                iconSize = ContinueViewingButtonIconSizeLarge,
                onClick = onClickContinue,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(
                        start = ContinueViewingButtonGridPadding,
                        top = ContinueViewingButtonGridPadding,
                        end = ContinueViewingButtonGridPadding,
                        bottom = if (model.isDownloaded) DownloadedMarkClearance else ContinueViewingButtonGridPadding,
                    ),
            )
        }
    }
}

private val DownloadedMarkClearance = 40.dp
private const val ITEM_COVER_RATIO = 2f / 3f

@Composable
private fun MediaPill(model: LibraryCardModel, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier
            .height(24.dp)
            .clip(PillShape)
            .background(OverlayScrim)
            .padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Icon(
            imageVector = model.media.icon(),
            contentDescription = null,
            tint = Color.White,
            modifier = Modifier.size(14.dp),
        )
        val media = pillMediaLabel(model.pill)
        val status = pillStatusLabel(model)
        if (media != null) {
            Text(
                text = media,
                color = Color.White,
                fontSize = 11.sp,
                letterSpacing = 0.sp,
                lineHeight = 16.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                softWrap = false,
            )
        }
        if (status != null) {
            Text(
                text = if (media != null) "• $status" else status,
                color = Color.White,
                fontSize = 11.sp,
                letterSpacing = 0.sp,
                lineHeight = 16.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false),
            )
        }
    }
}

@Composable
private fun DownloadedMark(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .size(24.dp)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.tertiaryContainer),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = Icons.Filled.Check,
            contentDescription = stringResource(MR.strings.label_downloaded),
            tint = MaterialTheme.colorScheme.onTertiaryContainer,
            modifier = Modifier.size(14.dp),
        )
    }
}

@Composable
private fun ProgressBar(fraction: Float, color: Color, trackColor: Color) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(3.dp)
            .background(trackColor),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth(fraction.coerceIn(0f, 1f))
                .height(3.dp)
                .background(color),
        )
    }
}

@Composable
private fun CardInfo(model: LibraryCardModel, paired: Color?) {
    val colors = MaterialTheme.colorScheme
    Column(modifier = Modifier.padding(start = 12.dp, top = 10.dp, end = 12.dp, bottom = 12.dp)) {
        Text(
            text = model.title,
            color = paired ?: colors.onSurface,
            fontSize = 14.sp,
            letterSpacing = 0.sp,
            lineHeight = 20.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        val subLine = subLineText(model)
        if (subLine.isNotEmpty()) {
            Text(
                text = subLine,
                color = paired ?: colors.onSurfaceVariant,
                fontSize = 12.sp,
                letterSpacing = 0.sp,
                lineHeight = 16.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 2.dp),
            )
        }
        HorizontalDivider(
            modifier = Modifier.padding(vertical = 8.dp),
            thickness = 1.dp,
            color = paired?.copy(alpha = SELECTED_TRACK_ALPHA) ?: colors.outlineVariant,
        )
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = model.source,
                color = paired ?: colors.onSurfaceVariant,
                fontSize = 12.sp,
                letterSpacing = 0.sp,
                lineHeight = 16.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            Text(
                text = progressText(model.progress),
                color = paired ?: if (model.isCompleted) colors.tertiary else model.media.accent(),
                fontSize = 12.sp,
                letterSpacing = 0.sp,
                lineHeight = 16.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun PillMedia.accent(): Color = when (this) {
    PillMedia.ANIME -> MaterialTheme.colorScheme.primary
    PillMedia.MANGA -> MaterialTheme.colorScheme.tertiary
}

private fun PillMedia.icon(): ImageVector = when (this) {
    PillMedia.ANIME -> Icons.Outlined.PlayCircle
    PillMedia.MANGA -> Icons.Outlined.Book
}

@Composable
private fun pillMediaLabel(pill: LibraryPillText): String? = when (pill.media) {
    PillMedia.ANIME -> stringResource(AYMR.strings.label_anime)
    PillMedia.MANGA -> stringResource(AYMR.strings.label_manga)
    null -> null
}

@Composable
private fun pillStatusLabel(model: LibraryCardModel): String? = when (val status = model.pill.status) {
    is PillStatus.Unviewed -> when (model.media) {
        PillMedia.MANGA -> stringResource(AYMR.strings.library_card_unread, status.count)
        PillMedia.ANIME -> stringResource(AYMR.strings.library_card_unwatched, status.count)
    }
    is PillStatus.SeasonsLeft -> stringResource(AYMR.strings.library_card_seasons_left, status.count)
    PillStatus.Completed -> stringResource(MR.strings.completed)
    PillStatus.UpToDate -> stringResource(AYMR.strings.library_card_up_to_date)
    null -> null
}

@Composable
private fun subLineText(model: LibraryCardModel): String {
    val started = model.startedCount?.let {
        when (model.media) {
            PillMedia.ANIME -> stringResource(AYMR.strings.library_card_episode, it)
            PillMedia.MANGA -> stringResource(AYMR.strings.library_card_chapter, it)
        }
    }
    return cardSubLine(started, model.author, model.source)
}

@Composable
private fun progressText(progress: CardProgress): String = when (progress) {
    is CardProgress.Episodes -> stringResource(
        AYMR.strings.library_card_episode_progress,
        progress.seen,
        progress.total,
    )
    is CardProgress.Chapters -> stringResource(AYMR.strings.library_card_chapter, progress.read)
    CardProgress.Complete -> stringResource(AYMR.strings.library_card_complete)
}

@Composable
fun <T> LibraryCardGrid(
    items: List<T>,
    columnsPref: Int,
    itemKey: (T) -> Any,
    modifier: Modifier = Modifier,
    state: LazyGridState = rememberLazyGridState(),
    contentPadding: PaddingValues = PaddingValues(0.dp),
    leading: LazyGridScope.() -> Unit = {},
    autoColumns: ((widthDp: Int) -> Int)? = null,
    content: @Composable (T) -> Unit,
) {
    val configuration = LocalConfiguration.current
    val columns = if (columnsPref == 0 && autoColumns != null) {
        autoColumns(configuration.screenWidthDp)
    } else {
        cardGridColumns(
            columnsPref = columnsPref,
            widthDp = configuration.screenWidthDp,
            isLandscape = configuration.orientation == Configuration.ORIENTATION_LANDSCAPE,
        )
    }
    FastScrollLazyVerticalGrid(
        columns = GridCells.Fixed(columns),
        modifier = modifier,
        state = state,
        contentPadding = PaddingValues(
            start = 16.dp + contentPadding.calculateLeftPadding(LocalLayoutDirection.current),
            top = contentPadding.calculateTopPadding(),
            end = 16.dp + contentPadding.calculateRightPadding(LocalLayoutDirection.current),
            bottom = contentPadding.calculateBottomPadding(),
        ),
        topContentPadding = contentPadding.calculateTopPadding(),
        bottomContentPadding = contentPadding.calculateBottomPadding(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        leading()
        items(items = items, key = itemKey) { content(it) }
    }
}
