package eu.kanade.presentation.browse

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Badge
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRowDefaults
import androidx.compose.material3.TabRowDefaults.tabIndicatorOffset
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.window.core.layout.WindowSizeClass
import dev.icerock.moko.resources.StringResource
import eu.kanade.presentation.components.AppBar
import eu.kanade.presentation.components.AppBarActions
import eu.kanade.presentation.components.TabContent
import eu.kanade.presentation.theme.TachiyomiPreviewTheme
import eu.kanade.tachiyomi.ui.browse.BrowseMedia
import eu.kanade.tachiyomi.ui.browse.BrowseScreenModel
import eu.kanade.tachiyomi.ui.browse.BrowseSection
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.flow.drop
import tachiyomi.i18n.MR
import tachiyomi.i18n.aniyomi.AYMR
import tachiyomi.presentation.core.components.material.Scaffold
import tachiyomi.presentation.core.i18n.pluralStringResource
import tachiyomi.presentation.core.i18n.stringResource

private val TabIndicatorInset = 48.dp

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun BrowseRedesignScreen(
    state: BrowseScreenModel.State,
    page: (BrowseSection, BrowseMedia) -> TabContent,
    extensionsBadge: Int?,
    actions: ImmutableList<AppBar.AppBarAction>,
    onSelectSection: (BrowseSection) -> Unit,
    onSelectMedia: (BrowseMedia) -> Unit,
    onSearch: (String?) -> Unit,
    onRemoveRecentSearch: (String) -> Unit,
    onClearRecentSearches: () -> Unit,
) {
    val snackbarHostState = remember { SnackbarHostState() }
    val pagerState = rememberPagerState(initialPage = state.section.ordinal) { BrowseSection.entries.size }
    val stateHolder = rememberSaveableStateHolder()

    LaunchedEffect(state.section) {
        if (pagerState.currentPage != state.section.ordinal) {
            pagerState.animateScrollToPage(state.section.ordinal)
        }
    }
    LaunchedEffect(pagerState) {
        snapshotFlow { pagerState.settledPage }
            .drop(1)
            .collect { onSelectSection(BrowseSection.entries[it]) }
    }

    val focusManager = LocalFocusManager.current
    val imeVisible = WindowInsets.isImeVisible
    var recentOpen by remember { mutableStateOf(false) }
    var searchFocused by remember { mutableStateOf(false) }
    val showRecent = recentOpen && searchFocused && state.section == BrowseSection.SOURCES &&
        state.query.isNullOrEmpty() && state.recentSearches.isNotEmpty()
    val closeRecent = {
        recentOpen = false
        focusManager.clearFocus()
    }
    LaunchedEffect(imeVisible) { if (!imeVisible) recentOpen = false }
    LaunchedEffect(state.query.isNullOrEmpty()) { if (!state.query.isNullOrEmpty()) recentOpen = false }
    BackHandler(enabled = showRecent, onBack = closeRecent)

    val typingInShortWindow = imeVisible &&
        LocalConfiguration.current.screenHeightDp < WindowSizeClass.HEIGHT_DP_MEDIUM_LOWER_BOUND

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            if (typingInShortWindow) return@Scaffold
            TopAppBar(
                title = {
                    Text(
                        text = stringResource(MR.strings.browse),
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                },
                actions = { AppBarActions(actions) },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                ),
            )
        },
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
    ) { contentPadding ->
        Box(
            modifier = Modifier.padding(
                top = contentPadding.calculateTopPadding(),
                start = contentPadding.calculateStartPadding(LocalLayoutDirection.current),
                end = contentPadding.calculateEndPadding(LocalLayoutDirection.current),
            )
                .imePadding(),
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                if (state.section != BrowseSection.MIGRATE) {
                    BrowseSearchField(
                        placeholder = if (state.section == BrowseSection.SOURCES) {
                            AYMR.strings.action_search_sources
                        } else {
                            AYMR.strings.action_search_extensions
                        },
                        value = state.query.orEmpty(),
                        onValueChange = { onSearch(it.ifEmpty { null }) },
                        onTap = { recentOpen = state.section == BrowseSection.SOURCES && state.query.isNullOrEmpty() },
                        onFocusChange = { searchFocused = it },
                    )
                }
                if (!typingInShortWindow) {
                    MediaChipRow(
                        chips = state.chips,
                        selected = state.shownMedia(state.section),
                        onSelect = onSelectMedia,
                    )
                    SectionTabRow(
                        selected = state.section,
                        extensionsBadge = extensionsBadge,
                        onSelect = onSelectSection,
                    )
                }
                HorizontalPager(
                    modifier = Modifier.fillMaxSize(),
                    state = pagerState,
                    verticalAlignment = Alignment.Top,
                ) { index ->
                    val section = BrowseSection.entries[index]
                    val media = state.shownMedia(section)
                    stateHolder.SaveableStateProvider("$section-$media") {
                        page(section, media).content(
                            PaddingValues(bottom = contentPadding.calculateBottomPadding()),
                            snackbarHostState,
                        )
                    }
                }
            }
            if (showRecent) {
                BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(top = 56.dp)
                            .pointerInput(Unit) { detectTapGestures { closeRecent() } },
                    )
                    RecentSearchesPanel(
                        searches = state.recentSearches,
                        onSelect = { term ->
                            onSearch(term)
                            closeRecent()
                        },
                        onRemove = onRemoveRecentSearch,
                        onClear = onClearRecentSearches,
                        maxHeight = (maxHeight - 56.dp).coerceAtLeast(0.dp),
                        modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 56.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun BrowseSearchField(
    placeholder: StringResource,
    value: String,
    onValueChange: (String) -> Unit,
    onTap: () -> Unit,
    onFocusChange: (Boolean) -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val currentOnTap by rememberUpdatedState(onTap)
    BasicTextField(
        value = value,
        onValueChange = onValueChange,
        singleLine = true,
        textStyle = MaterialTheme.typography.bodyLarge.copy(fontSize = 16.sp, color = colors.onSurface),
        cursorBrush = SolidColor(colors.primary),
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 16.dp, bottom = 4.dp)
            .height(52.dp)
            .onFocusChanged { onFocusChange(it.isFocused) }
            .pointerInput(Unit) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                    currentOnTap()
                }
            }
            .background(colors.surfaceContainer, CircleShape)
            .border(BorderStroke(1.dp, colors.outlineVariant), CircleShape),
        decorationBox = { innerTextField ->
            Row(
                modifier = Modifier.fillMaxSize().padding(start = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Icon(
                    imageVector = Icons.Outlined.Search,
                    contentDescription = null,
                    tint = colors.onSurfaceVariant,
                )
                Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                    if (value.isEmpty()) {
                        Text(
                            text = stringResource(placeholder),
                            style = MaterialTheme.typography.bodyLarge.copy(fontSize = 16.sp),
                            color = colors.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    innerTextField()
                }
                if (value.isNotEmpty()) {
                    IconButton(onClick = { onValueChange("") }) {
                        Icon(
                            imageVector = Icons.Outlined.Close,
                            contentDescription = stringResource(AYMR.strings.action_clear_search),
                            tint = colors.onSurfaceVariant,
                        )
                    }
                }
            }
        },
    )
}

@Composable
private fun MediaChipRow(
    chips: List<BrowseMedia>,
    selected: BrowseMedia,
    onSelect: (BrowseMedia) -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        chips.forEach { media ->
            val isSelected = media == selected
            FilterChip(
                selected = isSelected,
                onClick = { onSelect(media) },
                label = { Text(text = stringResource(media.labelRes()), fontSize = 14.sp) },
                leadingIcon = if (isSelected) {
                    {
                        Icon(
                            imageVector = Icons.Outlined.Check,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                } else {
                    null
                },
                shape = CircleShape,
                colors = FilterChipDefaults.filterChipColors(
                    containerColor = colors.surfaceContainerHighest,
                    labelColor = colors.onSurfaceVariant,
                    selectedContainerColor = colors.primary,
                    selectedLabelColor = colors.onPrimary,
                    selectedLeadingIconColor = colors.onPrimary,
                ),
                border = FilterChipDefaults.filterChipBorder(
                    enabled = true,
                    selected = isSelected,
                    borderColor = colors.outlineVariant,
                    selectedBorderColor = colors.primary,
                ),
                modifier = Modifier.height(32.dp),
            )
        }
    }
}

@Composable
private fun SectionTabRow(
    selected: BrowseSection,
    extensionsBadge: Int?,
    onSelect: (BrowseSection) -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    BoxWithConstraints {
        val indicatorWidth = (maxWidth / BrowseSection.entries.size - TabIndicatorInset).coerceAtLeast(0.dp)
        PrimaryTabRow(
            selectedTabIndex = selected.ordinal,
            containerColor = colors.background,
            contentColor = colors.primary,
            indicator = {
                TabRowDefaults.PrimaryIndicator(
                    modifier = Modifier.tabIndicatorOffset(selected.ordinal),
                    width = indicatorWidth,
                    height = 3.dp,
                    color = colors.primary,
                    shape = RoundedCornerShape(topStart = 3.dp, topEnd = 3.dp),
                )
            },
            divider = { HorizontalDivider(color = colors.outlineVariant) },
        ) {
            BrowseSection.entries.forEach { section ->
                Tab(
                    selected = section == selected,
                    onClick = { onSelect(section) },
                    modifier = Modifier.height(48.dp),
                    selectedContentColor = colors.primary,
                    unselectedContentColor = colors.onSurfaceVariant,
                    text = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = stringResource(section.labelRes()),
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false),
                            )
                            if (section == BrowseSection.EXTENSIONS && extensionsBadge != null) {
                                Spacer(Modifier.width(6.dp))
                                val description = pluralStringResource(
                                    MR.plurals.update_check_notification_ext_updates,
                                    count = extensionsBadge,
                                    extensionsBadge,
                                )
                                Badge(
                                    containerColor = colors.error,
                                    contentColor = colors.onError,
                                ) {
                                    Text(
                                        text = extensionsBadge.toString(),
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.semantics { contentDescription = description },
                                    )
                                }
                            }
                        }
                    },
                )
            }
        }
    }
}

private fun BrowseSection.labelRes(): StringResource = when (this) {
    BrowseSection.SOURCES -> MR.strings.label_sources
    BrowseSection.EXTENSIONS -> MR.strings.label_extensions
    BrowseSection.MIGRATE -> MR.strings.label_migration
}

internal fun BrowseMedia.labelRes(): StringResource = when (this) {
    BrowseMedia.ALL -> AYMR.strings.label_all
    BrowseMedia.ANIME -> AYMR.strings.label_anime
    BrowseMedia.MANGA -> AYMR.strings.label_manga
    BrowseMedia.NOVELS -> AYMR.strings.label_novels
}

@PreviewLightDark
@Composable
private fun BrowseRedesignScreenPreview() {
    TachiyomiPreviewTheme {
        BrowseRedesignScreen(
            state = BrowseScreenModel.State(
                section = BrowseSection.EXTENSIONS,
                novelsReady = true,
            ),
            page = { section, _ ->
                TabContent(
                    titleRes = section.labelRes(),
                    content = { _, _ -> Text(stringResource(section.labelRes())) },
                )
            },
            extensionsBadge = 2,
            actions = persistentListOf(),
            onSelectSection = {},
            onSelectMedia = {},
            onSearch = {},
            onRemoveRecentSearch = {},
            onClearRecentSearches = {},
        )
    }
}
