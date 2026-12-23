package eu.kanade.presentation.components

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.takeOrElse
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.fastForEachIndexed
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.launch
import tachiyomi.presentation.core.components.material.TabText

/**
 * The title row's [trailing] slot is for actions that sit next to the title, such as "Set as default".
 * The [footer] is drawn below [content], outside of any scrolling, so it stays visible.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsSheet(
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    title: String? = null,
    trailing: (@Composable RowScope.() -> Unit)? = null,
    footer: (@Composable () -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    ModalBottomSheet(
        onDismissRequest = onDismissRequest,
        modifier = modifier,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
        contentWindowInsets = { WindowInsets(0) },
        dragHandle = null,
    ) {
        // The cap sits on this column: a heightIn on the sheet itself leaves the sheet pinned to the top.
        Column(
            Modifier
                .heightIn(max = LocalConfiguration.current.screenHeightDp.dp * 0.78f)
                .navigationBarsPadding(),
        ) {
            Box(
                Modifier
                    .align(Alignment.CenterHorizontally)
                    .padding(vertical = 12.dp)
                    .size(width = 32.dp, height = 4.dp)
                    .background(MaterialTheme.colorScheme.outlineVariant, CircleShape),
            )
            if (title != null || trailing != null) {
                SettingsSheetTitleRow(title = title, trailing = trailing)
            }
            if (footer != null) {
                // The content shrinks to leave room for the footer.
                Column(Modifier.weight(1f, fill = false)) { content() }
                footer()
            } else {
                content()
            }
        }
    }
}

@Composable
fun TabbedSettingsSheet(
    onDismissRequest: () -> Unit,
    tabTitles: ImmutableList<String>,
    pagerState: PagerState,
    modifier: Modifier = Modifier,
    title: String? = null,
    trailing: (@Composable RowScope.() -> Unit)? = null,
    footer: (@Composable () -> Unit)? = null,
    tabBadgeCounts: ImmutableList<Int?> = persistentListOf(),
    unselectedTabColor: Color = Color.Unspecified,
    fixedHeight: Boolean = false,
    content: @Composable (page: Int) -> Unit,
) {
    SettingsSheet(
        onDismissRequest = onDismissRequest,
        modifier = modifier,
        title = title,
        trailing = trailing,
        footer = footer,
    ) {
        TabbedSettingsSheetContent(
            tabTitles = tabTitles,
            pagerState = pagerState,
            hasFooter = footer != null,
            tabBadgeCounts = tabBadgeCounts,
            unselectedTabColor = unselectedTabColor,
            fixedHeight = fixedHeight,
            content = content,
        )
    }
}

@Composable
internal fun TabbedSettingsSheetContent(
    tabTitles: ImmutableList<String>,
    pagerState: PagerState,
    hasFooter: Boolean,
    tabBadgeCounts: ImmutableList<Int?> = persistentListOf(),
    unselectedTabColor: Color = Color.Unspecified,
    fixedHeight: Boolean = false,
    content: @Composable (page: Int) -> Unit,
) {
    val scope = rememberCoroutineScope()

    Column {
        PrimaryTabRow(
            selectedTabIndex = pagerState.currentPage,
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            divider = {},
        ) {
            tabTitles.fastForEachIndexed { index, tab ->
                Tab(
                    selected = pagerState.currentPage == index,
                    onClick = { scope.launch { pagerState.animateScrollToPage(index) } },
                    text = {
                        TabText(
                            text = tab,
                            badgeCount = tabBadgeCounts.getOrNull(index)?.takeIf { it > 0 },
                            badgeColor = MaterialTheme.colorScheme.primary,
                            badgeTextColor = MaterialTheme.colorScheme.onPrimary,
                        )
                    },
                    unselectedContentColor = unselectedTabColor.takeOrElse {
                        MaterialTheme.colorScheme.onSurface
                    },
                )
            }
        }
        HorizontalDivider()

        HorizontalPager(
            modifier = (if (hasFooter) Modifier.weight(1f, fill = false) else Modifier)
                .then(if (fixedHeight) Modifier else Modifier.animateContentSize()),
            state = pagerState,
            verticalAlignment = Alignment.Top,
            beyondViewportPageCount = if (fixedHeight) tabTitles.size - 1 else 0,
            pageContent = { page -> content(page) },
        )
    }
}

/**
 * The title row of a settings sheet. The sheet and its previews both draw this one row.
 * The title color is set here so it stays readable in dark mode, also where no Surface provides a content color.
 */
@Composable
internal fun SettingsSheetTitleRow(
    title: String?,
    trailing: (@Composable RowScope.() -> Unit)?,
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        if (title != null) {
            Text(
                text = title,
                modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
        trailing?.invoke(this)
    }
}
