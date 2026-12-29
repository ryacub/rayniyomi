package eu.kanade.presentation.browse

import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.rememberTransition
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.outlined.Label
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import eu.kanade.presentation.browse.anime.components.AnimeExtensionIcon
import eu.kanade.presentation.browse.manga.components.MangaExtensionIcon
import eu.kanade.presentation.theme.TachiyomiPreviewTheme
import eu.kanade.tachiyomi.extension.InstallStep
import eu.kanade.tachiyomi.extension.manga.model.MangaExtension
import eu.kanade.tachiyomi.ui.browse.BrowseExtensionActions
import eu.kanade.tachiyomi.ui.browse.BrowseExtensionGroups
import eu.kanade.tachiyomi.ui.browse.BrowseExtensionKind
import eu.kanade.tachiyomi.ui.browse.BrowseExtensionMove
import eu.kanade.tachiyomi.ui.browse.BrowseExtensionRow
import eu.kanade.tachiyomi.ui.browse.BrowseMedia
import eu.kanade.tachiyomi.ui.browse.EXTENSION_MOVE_MILLIS
import eu.kanade.tachiyomi.ui.browse.manga.extension.MangaExtensionUiModel
import eu.kanade.tachiyomi.util.system.LocaleHelper
import eu.kanade.tachiyomi.util.system.launchRequestPackageInstallsPermission
import tachiyomi.i18n.MR
import tachiyomi.i18n.aniyomi.AYMR
import tachiyomi.presentation.core.components.material.PullRefresh
import tachiyomi.presentation.core.i18n.pluralStringResource
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.screens.LoadingScreen
import tachiyomi.presentation.core.util.plus
import kotlin.math.roundToInt

@Composable
internal fun BrowseExtensionsContent(
    media: BrowseMedia,
    groups: BrowseExtensionGroups,
    query: String,
    showPermissionBanner: Boolean,
    repoCount: Int,
    contentPadding: PaddingValues,
    actions: BrowseExtensionActions,
) {
    val context = LocalContext.current
    // With animations off a leaving row is not drawn, so its card and header must not stay either.
    val shown = if (extensionMotionEnabled()) groups else groups.withoutLeavingRows()
    PullRefresh(
        refreshing = groups.isRefreshing,
        onRefresh = actions.onRefresh,
        enabled = !groups.isLoading,
    ) {
        // Each item has the gap below it, so the gap can close with its group.
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = contentPadding + PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        ) {
            if (showPermissionBanner) {
                item(key = "permission-banner") {
                    BrowsePermissionBanner(
                        onClick = { context.launchRequestPackageInstallsPermission() },
                        modifier = Modifier.padding(bottom = browseCardGap),
                    )
                }
            }
            when {
                groups.isLoading -> item(key = "loading") { LoadingScreen(Modifier.fillParentMaxHeight()) }
                shown.isEmpty -> item(key = "empty") {
                    BrowseExtensionsEmpty(query, repoCount == 0, actions.onOpenRepos)
                }
                else -> {
                    extensionGroups(media, shown, actions)
                    item(key = "repos-entry") {
                        BrowseExtensionReposCard(
                            repoCount,
                            actions.onOpenRepos,
                            Modifier.padding(bottom = browseCardGap),
                        )
                    }
                    item(key = "extensions-hint") {
                        Text(
                            text = stringResource(AYMR.strings.browse_extensions_hint),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 4.dp),
                        )
                    }
                }
            }
        }
    }
}

private fun BrowseExtensionGroups.withoutLeavingRows(): BrowseExtensionGroups {
    fun List<BrowseExtensionRow>.staying() = filter { it.move != BrowseExtensionMove.LEAVING }
    return copy(
        updates = updates.staying(),
        available = available.map { (lang, rows) -> lang to rows.staying() }.filter { it.second.isNotEmpty() },
    )
}

private fun LazyListScope.extensionGroups(
    media: BrowseMedia,
    groups: BrowseExtensionGroups,
    actions: BrowseExtensionActions,
) {
    if (groups.updates.isNotEmpty()) {
        item(key = "updates", contentType = "browse-updates") {
            BrowseUpdatesCard(media, groups.updates, actions, Modifier.extensionGroup(groups.updates))
        }
    }
    if (groups.needsAction.isNotEmpty()) {
        browseGroupedSection(
            groupKey = "needs-action",
            header = { stringResource(AYMR.strings.browse_needs_action) },
            rows = groups.needsAction,
            rowKey = BrowseExtensionRow::key,
            itemModifier = { Modifier.extensionGroup(it) },
        ) { row -> BrowseExtensionItem(row, media, actions) }
    }
    if (groups.installed.isNotEmpty()) {
        browseGroupedSection(
            groupKey = "installed",
            header = { stringResource(MR.strings.ext_installed) },
            rows = groups.installed,
            rowKey = BrowseExtensionRow::key,
            shape = BrowseSectionShape.JOINED,
            itemModifier = { Modifier.extensionGroup(it) },
        ) { row -> BrowseExtensionItem(row, media, actions) }
    }
    groups.available.forEach { (lang, rows) ->
        browseGroupedSection(
            groupKey = "available-$lang",
            header = { availableHeader(lang) },
            rows = rows,
            rowKey = BrowseExtensionRow::key,
            shape = BrowseSectionShape.JOINED,
            itemModifier = { Modifier.extensionGroup(it) },
        ) { row -> BrowseExtensionItem(row, media, actions) }
    }
}

@Composable
private fun availableHeader(lang: String): String {
    val language = LocaleHelper.getSourceDisplayName(lang, LocalContext.current)
    return stringResource(AYMR.strings.browse_available_language, language)
}

@Composable
private fun BrowseUpdatesCard(
    media: BrowseMedia,
    updates: List<BrowseExtensionRow>,
    actions: BrowseExtensionActions,
    modifier: Modifier,
) {
    // A row that leaves is done, so it no longer counts. The last one keeps its text while the card closes.
    val pendingCount = updates.count { it.move != BrowseExtensionMove.LEAVING }.coerceAtLeast(1)
    BrowseGroupCard(modifier) {
        Column {
            Row(
                modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 12.dp, top = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = pluralStringResource(AYMR.plurals.browse_updates_pending, pendingCount, pendingCount),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f),
                )
                BrowseExtensionUpdateAllButton(actions.onUpdateAll)
            }
            updates.forEach { row ->
                key(row.key) { BrowseExtensionItem(row, media, actions) }
            }
        }
    }
}

private val moveSpec = tween<Float>(EXTENSION_MOVE_MILLIS, easing = browseExtensionEasing)

/** The open share of a row or a group that has moved, from 0 to 1. */
private class BrowseExtensionSlide(
    private val visibility: MutableTransitionState<Boolean>,
    val openness: State<Float>,
) {
    val isClosed get() = visibility.isIdle && !visibility.currentState
}

/** Returns null until the first move. */
@Composable
private fun rememberExtensionSlide(move: BrowseExtensionMove): BrowseExtensionSlide? {
    // A group composes all its rows in one frame, so only what moves pays for the animation.
    val startsOpen = remember { move != BrowseExtensionMove.ENTERING }
    var hasMoved by remember { mutableStateOf(false) }
    if (move != BrowseExtensionMove.NONE) hasMoved = true
    if (!hasMoved) return null
    val animates = extensionMotionEnabled()
    val visibility = remember { MutableTransitionState(!animates || startsOpen) }
    visibility.targetState = move != BrowseExtensionMove.LEAVING
    val openness = rememberTransition(visibility, label = "extension move").animateFloat(
        transitionSpec = { if (animates) moveSpec else snap() },
        label = "extension openness",
    ) { isShown -> if (isShown) 1f else 0f }
    return BrowseExtensionSlide(visibility, openness)
}

/** A row that moves closes at its old place while it opens in its new group. */
@Composable
private fun BrowseExtensionItem(
    row: BrowseExtensionRow,
    media: BrowseMedia,
    actions: BrowseExtensionActions,
) {
    val slide = rememberExtensionSlide(row.move)
    if (slide?.isClosed == true) return
    val modifier = if (slide == null) Modifier else Modifier.openedBy(slidesUp = false) { slide.openness.value }
    BrowseExtensionItemContent(row, media, actions, modifier)
}

/** A group opens with its first row and closes with its last one. The gap below it is part of the group. */
@Composable
private fun Modifier.extensionGroup(rows: List<BrowseExtensionRow>): Modifier {
    val slide = rememberExtensionSlide(rows.sharedMove())
    val moved = if (slide == null) this else openedBy(slidesUp = true) { slide.openness.value }
    return moved.padding(bottom = browseCardGap)
}

/** A group moves only when all its rows make the same move. */
private fun List<BrowseExtensionRow>.sharedMove(): BrowseExtensionMove {
    val first = firstOrNull()?.move ?: BrowseExtensionMove.NONE
    return if (all { it.move == first }) first else BrowseExtensionMove.NONE
}

/** Shows a part of the content and fades it by the same share. With [slidesUp] it shows the lower part. */
private fun Modifier.openedBy(slidesUp: Boolean, openness: () -> Float): Modifier =
    clipToBounds().layout { measurable, constraints ->
        val placeable = measurable.measure(constraints)
        val shown = (placeable.height * openness()).roundToInt()
        layout(placeable.width, shown) {
            placeable.placeWithLayer(0, if (slidesUp) shown - placeable.height else 0) { alpha = openness() }
        }
    }

/** True for Update, Install and Trust, also while a step runs. A row with an error has only icon buttons. */
private val BrowseExtensionRow.hasFilledButton: Boolean
    get() = installStep != InstallStep.Error &&
        (isUntrusted || kind == BrowseExtensionKind.UPDATE || kind == BrowseExtensionKind.AVAILABLE)

@Composable
private fun BrowseExtensionItemContent(
    row: BrowseExtensionRow,
    media: BrowseMedia,
    actions: BrowseExtensionActions,
    modifier: Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .combinedClickable(
                enabled = row.installStep != InstallStep.Installed,
                onClick = { actions.onOpen(row) },
                onLongClick = { actions.onLongClick(row) },
            )
            .padding(start = 12.dp, top = 8.dp, bottom = 8.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        BrowseExtensionIcon(row, Modifier.size(36.dp).clip(RoundedCornerShape(11.dp)))
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(start = 12.dp, end = if (row.hasFilledButton) 8.dp else 12.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = row.name,
                    fontSize = 15.sp,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                BrowseExtensionTags(row)
            }
            BrowseExtensionStatus(row, media)
        }
        BrowseExtensionActionButtons(row, actions)
    }
}

@Composable
private fun BrowseExtensionIcon(row: BrowseExtensionRow, modifier: Modifier) {
    when (row) {
        is BrowseExtensionRow.Anime -> AnimeExtensionIcon(row.item.extension, modifier)
        is BrowseExtensionRow.Manga -> MangaExtensionIcon(row.item.extension, modifier)
    }
}

@Composable
private fun BrowseExtensionTags(row: BrowseExtensionRow) {
    val colors = MaterialTheme.colorScheme
    when {
        row.isUntrusted -> BrowseExtensionTag(stringResource(MR.strings.ext_untrusted).uppercase(), colors.error)
        row.isObsolete -> BrowseExtensionTag(stringResource(MR.strings.ext_obsolete).uppercase(), colors.error)
        row.isNsfw -> BrowseExtensionTag(
            stringResource(MR.strings.ext_nsfw_short),
            colors.outline,
            textColor = colors.onSurfaceVariant,
        )
    }
}

@Composable
private fun BrowseExtensionTag(text: String, color: Color, textColor: Color = color) {
    Surface(
        shape = RoundedCornerShape(6.dp),
        color = Color.Transparent,
        border = BorderStroke(1.dp, color),
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = textColor,
            maxLines = 1,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp),
        )
    }
}

@Composable
private fun BrowseExtensionStatus(row: BrowseExtensionRow, media: BrowseMedia) {
    val colors = MaterialTheme.colorScheme
    when {
        !row.installStep.isCompleted() -> Text(
            text = stringResource(row.installStep.labelRes()),
            style = MaterialTheme.typography.bodySmall,
            fontSize = 13.sp,
            color = colors.onSurfaceVariant,
        )
        row.installStep == InstallStep.Error -> {
            Text(
                text = stringResource(installFailureText(row.kind != BrowseExtensionKind.AVAILABLE)),
                style = MaterialTheme.typography.bodySmall,
                color = colors.error,
            )
        }
        else -> Text(
            text = browseExtensionSubtitle(row, media),
            style = MaterialTheme.typography.bodySmall,
            color = colors.onSurfaceVariant,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun browseExtensionSubtitle(row: BrowseExtensionRow, media: BrowseMedia): String {
    val context = LocalContext.current
    val isAvailable = row.kind == BrowseExtensionKind.AVAILABLE
    return listOfNotNull(
        row.media.mediaLabel().takeIf { isAvailable || media == BrowseMedia.ALL },
        row.lang?.takeIf { !isAvailable && it.isNotEmpty() }?.let { LocaleHelper.getSourceDisplayName(it, context) },
        row.versionLabel.takeIf { it.isNotEmpty() },
    ).joinToString(" · ")
}

private fun InstallStep.labelRes() = when (this) {
    InstallStep.Pending -> MR.strings.ext_pending
    InstallStep.Downloading -> MR.strings.ext_downloading
    else -> MR.strings.ext_installing
}

// An icon button has space around its icon. A filled button needs this space to end below "Update all".
private val filledButtonEndPadding = 8.dp

@Composable
private fun BrowseExtensionActionButtons(row: BrowseExtensionRow, actions: BrowseExtensionActions) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        when {
            row.installStep == InstallStep.Error -> {
                IconButton(onClick = { actions.onDismissError(row) }) {
                    Icon(Icons.Outlined.Close, stringResource(MR.strings.action_close))
                }
                if (row.isRetryable) {
                    IconButton(onClick = { actions.onRetry(row) }) {
                        Icon(Icons.Outlined.Refresh, stringResource(MR.strings.action_retry))
                    }
                }
            }
            row.kind == BrowseExtensionKind.UPDATE || row.kind == BrowseExtensionKind.AVAILABLE -> {
                if (row.installStep == InstallStep.Idle && row.hasWebView) {
                    IconButton(onClick = { actions.onWebView(row) }) {
                        Icon(Icons.Outlined.Public, stringResource(MR.strings.action_open_in_web_view))
                    }
                }
                // One call site for every step, so the button keeps its state and can animate.
                BrowseExtensionInstallButton(row, actions, Modifier.padding(end = filledButtonEndPadding))
            }
            else -> BrowseExtensionIdleActions(row, actions)
        }
    }
}

@Composable
private fun BrowseExtensionIdleActions(row: BrowseExtensionRow, actions: BrowseExtensionActions) {
    when {
        row.isUntrusted -> FilledTonalButton(
            onClick = { actions.onTrust(row) },
            modifier = Modifier.padding(end = filledButtonEndPadding),
        ) {
            Text(stringResource(MR.strings.ext_trust))
        }
        row.kind == BrowseExtensionKind.ACTION -> TextButton(onClick = { actions.onUninstall(row) }) {
            Text(stringResource(MR.strings.ext_uninstall))
        }
        else -> IconButton(onClick = { actions.onDetails(row) }) {
            Icon(Icons.Outlined.Settings, stringResource(MR.strings.action_settings))
        }
    }
}

@Composable
private fun BrowsePermissionBanner(onClick: () -> Unit, modifier: Modifier) {
    val colors = MaterialTheme.colorScheme
    Surface(
        onClick = onClick,
        modifier = modifier,
        shape = browseCardShape,
        color = colors.errorContainer,
        contentColor = colors.onErrorContainer,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Icon(Icons.Filled.Warning, contentDescription = null)
            Text(
                text = stringResource(MR.strings.ext_permission_install_apps_warning),
                style = MaterialTheme.typography.bodyMedium,
            )
        }
    }
}

@Composable
private fun BrowseExtensionsEmpty(query: String, noRepos: Boolean, onOpenRepos: () -> Unit) {
    Column(
        modifier = Modifier.fillMaxWidth().padding(vertical = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text(
            text = stringResource(if (query.isEmpty()) MR.strings.empty_screen else MR.strings.no_results_found),
            fontSize = 16.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        FilledTonalButton(onClick = onOpenRepos) {
            Icon(Icons.Outlined.Settings, contentDescription = null, modifier = Modifier.size(18.dp))
            Text(
                text = stringResource(MR.strings.label_extension_repos),
                modifier = Modifier.padding(start = 8.dp),
            )
        }
        if (noRepos) {
            Text(
                text = stringResource(AYMR.strings.browse_no_repos_for_media),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
private fun BrowseExtensionReposCard(repoCount: Int, onClick: () -> Unit, modifier: Modifier) {
    BrowseGroupCard(modifier) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 60.dp)
                .clickable(role = Role.Button, onClick = onClick)
                .semantics(mergeDescendants = true) {}
                .padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Icon(Icons.AutoMirrored.Outlined.Label, contentDescription = null)
            Column(Modifier.weight(1f)) {
                Text(stringResource(MR.strings.label_extension_repos))
                Text(
                    text = pluralStringResource(MR.plurals.num_repos, repoCount, repoCount),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, contentDescription = null)
        }
    }
}

private fun previewInstalled(name: String, hasUpdate: Boolean = false, isObsolete: Boolean = false) =
    MangaExtension.Installed(
        name = name,
        pkgName = "preview.$name",
        versionName = "1.4.2",
        versionCode = 2,
        libVersion = 1.4,
        lang = "en",
        isNsfw = false,
        pkgFactory = null,
        sources = emptyList(),
        icon = null,
        hasUpdate = hasUpdate,
        isObsolete = isObsolete,
        isShared = false,
        signatureHash = "hash",
    )

private fun previewAvailable(name: String) = MangaExtension.Available(
    name = name,
    pkgName = "preview.$name",
    versionName = "1.4.2",
    versionCode = 2,
    libVersion = 1.4,
    lang = "en",
    isNsfw = false,
    sources = emptyList(),
    apkName = "preview.apk",
    iconUrl = "",
    repoUrl = "",
    signingKeyFingerprint = "hash",
)

@PreviewLightDark
@Composable
private fun BrowseExtensionsContentPreview() {
    fun row(extension: MangaExtension, kind: BrowseExtensionKind) =
        BrowseExtensionRow.Manga(MangaExtensionUiModel.Item(extension, InstallStep.Idle), kind)

    val updatable = previewInstalled("Updatable", hasUpdate = true)
    val obsolete = previewInstalled("Obsolete", isObsolete = true)

    TachiyomiPreviewTheme {
        BrowseExtensionsContent(
            media = BrowseMedia.MANGA,
            groups = BrowseExtensionGroups(
                updates = listOf(row(updatable, BrowseExtensionKind.UPDATE)),
                needsAction = listOf(row(obsolete, BrowseExtensionKind.ACTION)),
                installed = emptyList(),
                available = listOf("en" to listOf(row(previewAvailable("Available"), BrowseExtensionKind.AVAILABLE))),
                isLoading = false,
                isRefreshing = false,
            ),
            query = "",
            showPermissionBanner = true,
            repoCount = 2,
            contentPadding = PaddingValues(),
            actions = BrowseExtensionActions(),
        )
    }
}

/** One available row in each install step. */
@PreviewLightDark
@Composable
private fun BrowseExtensionsProgressPreview() {
    val rows = listOf(
        InstallStep.Idle,
        InstallStep.Pending,
        InstallStep.Downloading,
        InstallStep.Installing,
        InstallStep.Installed,
        InstallStep.Error,
    ).map { step ->
        BrowseExtensionRow.Manga(
            MangaExtensionUiModel.Item(previewAvailable(step.name), step),
            BrowseExtensionKind.AVAILABLE,
        )
    }

    TachiyomiPreviewTheme {
        BrowseExtensionsContent(
            media = BrowseMedia.MANGA,
            groups = BrowseExtensionGroups(
                updates = emptyList(),
                needsAction = emptyList(),
                installed = emptyList(),
                available = listOf("en" to rows),
                isLoading = false,
                isRefreshing = false,
            ),
            query = "",
            showPermissionBanner = false,
            repoCount = 2,
            contentPadding = PaddingValues(),
            actions = BrowseExtensionActions(),
        )
    }
}
