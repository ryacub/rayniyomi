package eu.kanade.presentation.library.all

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.outlined.ViewList
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.outlined.Book
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.SwapVert
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PrimaryScrollableTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import eu.kanade.presentation.entries.components.ItemCover
import eu.kanade.presentation.library.components.PillMedia
import kotlinx.coroutines.launch
import tachiyomi.domain.entries.EntryCover
import tachiyomi.i18n.MR
import tachiyomi.i18n.aniyomi.AYMR
import tachiyomi.presentation.core.i18n.stringResource
import kotlin.math.absoluteValue

data class ContinueCardModel(
    val key: String,
    val coverData: EntryCover,
    val title: String,
    val media: PillMedia,
    val seen: Long,
    val fraction: Float,
)

private val ContinueCardWidth = 264.dp
private val ContinueCardGap = 12.dp
private val ContinueRowPadding = 16.dp
private val MaxFadeWidth = 45.dp
private const val MAX_FADE_FRACTION = 0.12f

internal data class ContinueRowFade(val start: Dp, val end: Dp) {
    val isVisible: Boolean
        get() = start > 0.dp || end > 0.dp

    companion object {
        val None = ContinueRowFade(start = 0.dp, end = 0.dp)
    }
}

internal fun continueRowFade(scroll: Dp, maxScroll: Dp, rowWidth: Dp, cardCount: Int): ContinueRowFade {
    if (maxScroll <= 0.dp) return ContinueRowFade.None
    val widest = minOf(rowWidth * MAX_FADE_FRACTION, MaxFadeWidth)
    val cardStarts = List(cardCount) { ContinueRowPadding + (ContinueCardWidth + ContinueCardGap) * it - scroll }
    val startGap = cardStarts.minOf { (it - ContinueRowPadding).value.absoluteValue }.dp
    val endGap = cardStarts.minOf { (rowWidth - ContinueRowPadding - it - ContinueCardWidth).value.absoluteValue }.dp
    return ContinueRowFade(
        start = minOf(widest, scroll, ContinueRowPadding + startGap),
        end = minOf(widest, maxScroll - scroll, ContinueRowPadding + endGap),
    )
}

@Composable
fun ContinueRow(
    items: List<ContinueCardModel>,
    onOpen: (ContinueCardModel) -> Unit,
    onResume: (ContinueCardModel) -> Unit,
    onOpenHistory: () -> Unit,
    scrollState: ScrollState = rememberScrollState(),
) {
    var cardHasFocus by remember { mutableStateOf(false) }
    Column {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = Icons.Filled.PlayArrow,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(20.dp),
            )
            Text(
                text = stringResource(AYMR.strings.all_continue),
                color = MaterialTheme.colorScheme.onSurface,
                fontSize = 16.sp,
                fontWeight = FontWeight.Medium,
                modifier = Modifier
                    .weight(1f)
                    .padding(start = 8.dp),
            )
            TextButton(
                onClick = onOpenHistory,
                modifier = Modifier.height(44.dp),
            ) {
                Text(stringResource(AYMR.strings.all_history))
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
        Row(
            modifier = Modifier
                .onFocusChanged { cardHasFocus = it.hasFocus }
                .fadeWhereMoreCardsFollow(scrollState, items.size) { cardHasFocus }
                .horizontalScroll(scrollState)
                .padding(start = ContinueRowPadding, end = ContinueRowPadding, top = 4.dp, bottom = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(ContinueCardGap),
        ) {
            items.forEach { model ->
                ContinueCard(
                    model = model,
                    onOpen = { onOpen(model) },
                    onResume = { onResume(model) },
                    modifier = Modifier.showWholeCardOnFocus(),
                )
            }
        }
    }
}

private fun Modifier.fadeWhereMoreCardsFollow(
    scrollState: ScrollState,
    cardCount: Int,
    cardHasFocus: () -> Boolean,
): Modifier {
    fun Density.currentFade() = if (cardHasFocus()) {
        ContinueRowFade.None
    } else {
        continueRowFade(
            scroll = scrollState.value.toDp(),
            maxScroll = scrollState.maxValue.toDp(),
            rowWidth = scrollState.viewportSize.toDp(),
            cardCount = cardCount,
        )
    }
    return graphicsLayer {
        compositingStrategy =
            if (currentFade().isVisible) CompositingStrategy.Offscreen else CompositingStrategy.Auto
    }.drawWithContent {
        drawContent()
        val fade = currentFade()
        val isLtr = layoutDirection == LayoutDirection.Ltr
        val leftWidth = if (isLtr) fade.start else fade.end
        val rightWidth = if (isLtr) fade.end else fade.start
        eraseTowards(edgeX = 0f, innerX = leftWidth.toPx())
        eraseTowards(edgeX = size.width, innerX = size.width - rightWidth.toPx())
    }
}

private fun DrawScope.eraseTowards(edgeX: Float, innerX: Float) {
    if (edgeX == innerX) return
    drawRect(
        brush = Brush.horizontalGradient(listOf(Color.Transparent, Color.Black), startX = edgeX, endX = innerX),
        topLeft = Offset(minOf(edgeX, innerX), 0f),
        size = Size((innerX - edgeX).absoluteValue, size.height),
        blendMode = BlendMode.DstIn,
    )
}

@Composable
private fun Modifier.showWholeCardOnFocus(): Modifier {
    val requester = remember { BringIntoViewRequester() }
    val scope = rememberCoroutineScope()
    return bringIntoViewRequester(requester)
        .onFocusChanged { if (it.hasFocus) scope.launch { requester.bringIntoView() } }
}

@Composable
fun ContinueCard(
    model: ContinueCardModel,
    onOpen: () -> Unit,
    onResume: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val isAnime = model.media == PillMedia.ANIME
    val accent = if (isAnime) colors.primary else colors.tertiary
    Row(
        modifier = modifier
            .width(ContinueCardWidth)
            .clip(RoundedCornerShape(16.dp))
            .background(colors.surfaceContainer)
            .padding(10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(
            modifier = Modifier
                .weight(1f)
                .clickable(onClick = onOpen),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            ItemCover.Book(
                data = model.coverData,
                modifier = Modifier
                    .width(44.dp)
                    .height(64.dp),
                shape = RoundedCornerShape(8.dp),
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = stringResource(
                            if (isAnime) AYMR.strings.label_anime else AYMR.strings.label_manga,
                        ).uppercase(),
                        color = if (isAnime) colors.onPrimaryContainer else colors.onTertiaryContainer,
                        fontSize = 9.sp,
                        lineHeight = 12.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.5.sp,
                        maxLines = 1,
                        modifier = Modifier
                            .clip(RoundedCornerShape(4.dp))
                            .background(if (isAnime) colors.primaryContainer else colors.tertiaryContainer)
                            .padding(horizontal = 6.dp, vertical = 2.dp),
                    )
                    Text(
                        text = stringResource(
                            if (isAnime) AYMR.strings.library_card_episode else AYMR.strings.library_card_chapter,
                            model.seen,
                        ),
                        color = colors.onSurfaceVariant,
                        fontSize = 11.sp,
                        lineHeight = 16.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Text(
                    text = model.title,
                    color = colors.onSurface,
                    fontSize = 13.sp,
                    lineHeight = 18.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(3.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(colors.outlineVariant),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(model.fraction.coerceIn(0f, 1f))
                            .height(3.dp)
                            .background(accent),
                    )
                }
            }
        }
        IconButton(
            onClick = onResume,
            modifier = Modifier
                .size(44.dp)
                .background(if (isAnime) colors.primaryContainer else colors.tertiaryContainer, CircleShape),
        ) {
            Icon(
                imageVector = if (isAnime) Icons.Filled.PlayArrow else Icons.Outlined.Book,
                contentDescription = stringResource(MR.strings.action_resume),
                tint = if (isAnime) colors.onPrimaryContainer else colors.onTertiaryContainer,
            )
        }
    }
}

@Composable
fun CatalogHeader(
    title: String?,
    count: Int?,
    sortLabel: String,
    showsListIcon: Boolean,
    onClickSort: () -> Unit,
    onClickLayout: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 8.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = title ?: stringResource(AYMR.strings.all_library_catalog),
                color = colors.onSurface,
                fontSize = 16.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.widthIn(max = 200.dp),
            )
            if (count != null) {
                AllCountPill(count = count)
            }
        }
        Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterEnd) {
            TextButton(
                onClick = onClickSort,
                modifier = Modifier.height(44.dp),
            ) {
                Text(
                    text = sortLabel,
                    color = colors.onSurfaceVariant,
                    fontSize = 13.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                Icon(
                    imageVector = Icons.Outlined.SwapVert,
                    contentDescription = null,
                    tint = colors.onSurfaceVariant,
                    modifier = Modifier
                        .padding(start = 4.dp)
                        .size(18.dp),
                )
            }
        }
        IconButton(onClick = onClickLayout, modifier = Modifier.size(44.dp)) {
            Icon(
                imageVector = if (showsListIcon) Icons.AutoMirrored.Outlined.ViewList else Icons.Outlined.GridView,
                contentDescription = stringResource(
                    if (showsListIcon) AYMR.strings.all_switch_to_list else AYMR.strings.all_switch_to_grid,
                ),
            )
        }
    }
}

data class AllTab(val name: String, val count: Int?)

@Composable
fun AllLibraryTabs(
    tabs: List<AllTab>,
    selectedIndex: Int,
    onClickTab: (Int) -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val selected = selectedIndex.coerceIn(0, tabs.lastIndex)
    Column {
        PrimaryScrollableTabRow(
            selectedTabIndex = selected,
            edgePadding = 0.dp,
            divider = {},
            indicator = {
                Box(
                    modifier = Modifier
                        .tabIndicatorOffset(selected, matchContentSize = false)
                        .height(3.dp)
                        .background(colors.primary),
                )
            },
            modifier = Modifier.height(48.dp),
        ) {
            tabs.forEachIndexed { index, tab ->
                Tab(
                    selected = selectedIndex == index,
                    onClick = { onClickTab(index) },
                    text = { AllTabLabel(tab) },
                    unselectedContentColor = colors.onSurfaceVariant,
                )
            }
        }
        HorizontalDivider(color = colors.outlineVariant)
    }
}

@Composable
private fun AllTabLabel(tab: AllTab) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text(
            text = tab.name,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (tab.count != null) AllCountPill(count = tab.count)
    }
}
