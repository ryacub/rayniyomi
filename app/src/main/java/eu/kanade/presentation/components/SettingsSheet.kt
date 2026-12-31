package eu.kanade.presentation.components

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.layout.imePadding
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
import androidx.compose.material3.ModalBottomSheetDefaults
import androidx.compose.material3.ModalBottomSheetProperties
import androidx.compose.material3.PrimaryScrollableTabRow
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.focusTarget
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.takeOrElse
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.fastForEachIndexed
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.launch
import tachiyomi.presentation.core.components.material.TabText

internal const val LARGE_TEXT_SCALE = 1.5f

@OptIn(ExperimentalMaterial3Api::class)
private val NoBackDismissProperties = ModalBottomSheetProperties(shouldDismissOnBackPress = false)

/** Large text moves the footer into the page and lets the tabs scroll sideways. */
@Composable
internal fun isLargeTextSheet(): Boolean = LocalDensity.current.fontScale >= LARGE_TEXT_SCALE

/**
 * The title row's [trailing] slot is for actions that sit next to the title, such as "Set as default".
 * The [footer] is drawn below [content], outside of any scrolling, so it stays visible.
 * The [coverPage] draws over the body at the size of the body while [coverPageVisible] is true.
 * An [onBack] that returns false closes the sheet.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsSheet(
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    title: String? = null,
    trailing: (@Composable RowScope.() -> Unit)? = null,
    footer: (@Composable () -> Unit)? = null,
    coverPage: (@Composable () -> Unit)? = null,
    coverPageVisible: Boolean = false,
    onBack: (() -> Boolean)? = null,
    imeInset: Boolean = false,
    content: @Composable ColumnScope.() -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()
    ModalBottomSheet(
        onDismissRequest = onDismissRequest,
        modifier = modifier,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
        contentWindowInsets = { WindowInsets(0) },
        dragHandle = null,
        properties = if (onBack == null) ModalBottomSheetDefaults.properties else NoBackDismissProperties,
    ) {
        val focusRequester = remember { FocusRequester() }
        LaunchedEffect(Unit) {
            focusRequester.requestFocus()
        }
        if (onBack != null) {
            BackHandler {
                if (!onBack()) {
                    scope.launch {
                        sheetState.hide()
                        onDismissRequest()
                    }
                }
            }
        }
        // The cap sits on this column: a heightIn on the sheet itself leaves the sheet pinned to the top.
        Column(
            Modifier
                .onPreviewKeyEvent { event ->
                    if (event.key != Key.Escape) return@onPreviewKeyEvent false
                    if (event.nativeKeyEvent.repeatCount != 0) return@onPreviewKeyEvent true
                    if (event.type == KeyEventType.KeyDown) {
                        if (onBack == null || !onBack()) {
                            scope.launch {
                                sheetState.hide()
                                onDismissRequest()
                            }
                        }
                    }
                    true
                }
                .focusRequester(focusRequester)
                .focusTarget()
                .then(if (imeInset) Modifier.imePadding() else Modifier)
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
            val titleRow: (@Composable () -> Unit)? = if (title != null || trailing != null) {
                { SettingsSheetTitleRow(title = title, trailing = trailing) }
            } else {
                null
            }
            if (coverPage == null) {
                titleRow?.invoke()
                SettingsSheetBody(
                    footer = footer,
                    coverPage = coverPage,
                    coverPageVisible = coverPageVisible,
                    content = content,
                )
            } else {
                SettingsSheetBody(
                    titleRow = titleRow,
                    footer = footer,
                    coverPage = coverPage,
                    coverPageVisible = coverPageVisible,
                    content = content,
                )
            }
        }
    }
}

@Composable
internal fun ColumnScope.SettingsSheetBody(
    footer: (@Composable () -> Unit)?,
    coverPage: (@Composable () -> Unit)?,
    coverPageVisible: Boolean,
    titleRow: (@Composable () -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    if (coverPage == null) {
        if (titleRow != null) {
            titleRow()
            Column(Modifier.weight(1f, fill = false)) { content() }
            footer?.invoke()
        } else {
            FooterBelowContent(footer = footer, content = content)
        }
        return
    }
    Layout(
        content = {
            Column(if (coverPageVisible) Modifier.clearAndSetSemantics {} else Modifier) {
                titleRow?.invoke()
                FooterBelowContent(footer = footer, content = content)
            }
            if (coverPageVisible) {
                Box { coverPage() }
            }
        },
    ) { measurables, constraints ->
        // The body is always measured, so the page takes its height and the tabs keep their state.
        val body = measurables[0].measure(constraints)
        val page = measurables.getOrNull(1)?.measure(Constraints.fixed(body.width, body.height))
        layout(body.width, body.height) {
            (page ?: body).placeRelative(0, 0)
        }
    }
}

@Composable
private fun ColumnScope.FooterBelowContent(
    footer: (@Composable () -> Unit)?,
    content: @Composable ColumnScope.() -> Unit,
) {
    if (footer != null) {
        // The content shrinks to leave room for the footer.
        Column(Modifier.weight(1f, fill = false)) { content() }
        footer()
    } else {
        content()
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
    coverPage: (@Composable () -> Unit)? = null,
    coverPageVisible: Boolean = false,
    onBack: (() -> Boolean)? = null,
    largeTextLayout: Boolean = false,
    content: @Composable (page: Int) -> Unit,
) {
    val fixedFooter = footer.takeUnless { largeTextLayout && isLargeTextSheet() }
    SettingsSheet(
        onDismissRequest = onDismissRequest,
        modifier = modifier,
        title = title,
        trailing = trailing,
        footer = fixedFooter,
        coverPage = coverPage,
        coverPageVisible = coverPageVisible,
        onBack = onBack,
    ) {
        TabbedSettingsSheetContent(
            tabTitles = tabTitles,
            pagerState = pagerState,
            hasFooter = fixedFooter != null,
            tabBadgeCounts = tabBadgeCounts,
            unselectedTabColor = unselectedTabColor,
            fixedHeight = fixedHeight,
            largeTextLayout = largeTextLayout,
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
    largeTextLayout: Boolean = false,
    content: @Composable (page: Int) -> Unit,
) {
    val scope = rememberCoroutineScope()

    Column {
        val tabs: @Composable () -> Unit = {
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
        if (largeTextLayout && isLargeTextSheet()) {
            PrimaryScrollableTabRow(
                selectedTabIndex = pagerState.currentPage,
                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                edgePadding = 0.dp,
                divider = {},
                tabs = tabs,
            )
        } else {
            PrimaryTabRow(
                selectedTabIndex = pagerState.currentPage,
                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                divider = {},
                tabs = tabs,
            )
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
