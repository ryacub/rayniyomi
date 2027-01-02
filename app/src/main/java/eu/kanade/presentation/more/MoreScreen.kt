package eu.kanade.presentation.more

import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.HelpOutline
import androidx.compose.material.icons.automirrored.outlined.Label
import androidx.compose.material.icons.outlined.Book
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.GetApp
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.QueryStats
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Storage
import androidx.compose.material.icons.outlined.VideoSettings
import androidx.compose.material3.HorizontalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import eu.kanade.domain.ui.model.NavStyle
import eu.kanade.presentation.entries.components.rememberCountFormat
import eu.kanade.presentation.more.settings.LocalNewSettingsLook
import eu.kanade.presentation.more.settings.widget.SwitchPreferenceWidget
import eu.kanade.presentation.more.settings.widget.TextPreferenceWidget
import eu.kanade.tachiyomi.R
import eu.kanade.tachiyomi.core.common.Constants
import eu.kanade.tachiyomi.feature.novel.IncompatibleReason
import eu.kanade.tachiyomi.feature.novel.LightNovelPluginCompatibilityCategory
import eu.kanade.tachiyomi.feature.novel.LightNovelPluginDiagnostics
import eu.kanade.tachiyomi.feature.novel.LightNovelPluginManager
import eu.kanade.tachiyomi.feature.novel.LightNovelPluginUiState
import eu.kanade.tachiyomi.ui.more.DownloadQueueState
import tachiyomi.i18n.MR
import tachiyomi.i18n.aniyomi.AYMR
import tachiyomi.presentation.core.components.ScrollbarLazyColumn
import tachiyomi.presentation.core.components.material.Scaffold
import tachiyomi.presentation.core.i18n.pluralStringResource
import tachiyomi.presentation.core.i18n.stringResource

@Composable
fun MoreScreen(
    downloadQueueStateProvider: () -> DownloadQueueState,
    downloadedOnly: Boolean,
    onDownloadedOnlyChange: (Boolean) -> Unit,
    incognitoMode: Boolean,
    onIncognitoModeChange: (Boolean) -> Unit,
    navStyle: NavStyle?,
    altTitle: String,
    onClickAlt: () -> Unit,
    onClickDownloadQueue: () -> Unit,
    onClickCategories: () -> Unit,
    onClickStats: () -> Unit,
    onClickStorage: () -> Unit,
    onClickDataAndStorage: () -> Unit,
    onClickPlayerSettings: () -> Unit,
    onClickSettings: () -> Unit,
    onClickAbout: () -> Unit,
    lightNovelUiState: LightNovelPluginUiState = LightNovelPluginUiState.Disabled,
    onClickLightNovels: () -> Unit = {},
    onClickInstallPlugin: () -> Unit = {},
    newLook: Boolean = false,
) {
    val uriHandler = LocalUriHandler.current

    CompositionLocalProvider(LocalNewSettingsLook provides newLook) {
        Scaffold { contentPadding ->
            ScrollbarLazyColumn(
                modifier = Modifier.padding(contentPadding),
            ) {
                item {
                    LogoHeader()
                }
                item {
                    SwitchPreferenceWidget(
                        title = stringResource(MR.strings.label_downloaded_only),
                        subtitle = stringResource(MR.strings.downloaded_only_summary),
                        icon = Icons.Outlined.CloudOff,
                        checked = downloadedOnly,
                        onCheckedChanged = onDownloadedOnlyChange,
                    )
                }
                item {
                    SwitchPreferenceWidget(
                        title = stringResource(MR.strings.pref_incognito_mode),
                        subtitle = stringResource(AYMR.strings.pref_incognito_mode_summary),
                        icon = ImageVector.vectorResource(R.drawable.ic_glasses_24dp),
                        checked = incognitoMode,
                        onCheckedChanged = onIncognitoModeChange,
                    )
                }

                item { HorizontalDivider() }

                if (navStyle != null) {
                    item {
                        TextPreferenceWidget(
                            title = altTitle,
                            icon = navStyle.moreIcon,
                            onPreferenceClick = onClickAlt,
                            opensPage = true,
                        )
                    }
                }

                if (lightNovelUiState != LightNovelPluginUiState.Disabled) {
                    item {
                        LightNovelsRow(
                            state = lightNovelUiState,
                            onOpenLibrary = onClickLightNovels,
                            onInstall = onClickInstallPlugin,
                        )
                    }
                }

                item {
                    DownloadQueueRow(
                        state = downloadQueueStateProvider(),
                        onClick = onClickDownloadQueue,
                    )
                }
                item {
                    TextPreferenceWidget(
                        title = stringResource(AYMR.strings.general_categories),
                        icon = Icons.AutoMirrored.Outlined.Label,
                        onPreferenceClick = onClickCategories,
                        opensPage = true,
                    )
                }
                item {
                    TextPreferenceWidget(
                        title = stringResource(MR.strings.label_stats),
                        icon = Icons.Outlined.QueryStats,
                        onPreferenceClick = onClickStats,
                        opensPage = true,
                    )
                }
                item {
                    TextPreferenceWidget(
                        title = stringResource(MR.strings.label_data_storage),
                        icon = Icons.Outlined.Storage,
                        onPreferenceClick = onClickDataAndStorage,
                        opensPage = true,
                    )
                }

                item { HorizontalDivider() }

                item {
                    TextPreferenceWidget(
                        title = stringResource(MR.strings.label_settings),
                        icon = Icons.Outlined.Settings,
                        onPreferenceClick = onClickSettings,
                        opensPage = true,
                    )
                }
                item {
                    TextPreferenceWidget(
                        title = stringResource(AYMR.strings.label_player_settings),
                        icon = Icons.Outlined.VideoSettings,
                        onPreferenceClick = onClickPlayerSettings,
                        opensPage = true,
                    )
                }
                item {
                    TextPreferenceWidget(
                        title = stringResource(MR.strings.pref_category_about),
                        icon = Icons.Outlined.Info,
                        onPreferenceClick = onClickAbout,
                        opensPage = true,
                    )
                }
                item {
                    TextPreferenceWidget(
                        title = stringResource(MR.strings.label_help),
                        icon = Icons.AutoMirrored.Outlined.HelpOutline,
                        onPreferenceClick = { uriHandler.openUri(Constants.URL_HELP) },
                    )
                }
            }
        }
    }
}

@Composable
private fun LightNovelsRow(
    state: LightNovelPluginUiState,
    onOpenLibrary: () -> Unit,
    onInstall: () -> Unit,
) {
    val newLook = LocalNewSettingsLook.current
    val status = when (state) {
        LightNovelPluginUiState.Disabled, LightNovelPluginUiState.Ready -> null
        LightNovelPluginUiState.Missing -> stringResource(AYMR.strings.light_novel_plugin_action_install)
        LightNovelPluginUiState.Downloading -> stringResource(AYMR.strings.light_novel_plugin_status_downloading)
        LightNovelPluginUiState.Installing -> stringResource(AYMR.strings.light_novel_plugin_status_waiting_for_install)
        is LightNovelPluginUiState.Incompatible -> {
            val message = lightNovelPluginDiagnosticMessage(state)
            stringResource(message.resource, *message.arguments.toTypedArray())
        }
        is LightNovelPluginUiState.InstallFailed -> stringResource(lightNovelInstallErrorMessageRes(state.errorCode))
        is LightNovelPluginUiState.Blocked -> state.reason.ifEmpty {
            stringResource(AYMR.strings.light_novel_plugin_status_blocked)
        }
    }
    val action: (() -> Unit)? = when (state) {
        LightNovelPluginUiState.Ready -> onOpenLibrary
        LightNovelPluginUiState.Missing,
        is LightNovelPluginUiState.Incompatible,
        is LightNovelPluginUiState.InstallFailed,
        -> onInstall
        is LightNovelPluginUiState.Blocked,
        LightNovelPluginUiState.Disabled,
        LightNovelPluginUiState.Downloading,
        LightNovelPluginUiState.Installing,
        -> null
    }
    TextPreferenceWidget(
        modifier = if (newLook && action == null) Modifier.semantics { disabled() } else Modifier,
        title = stringResource(AYMR.strings.pref_category_light_novels),
        subtitle = status,
        icon = Icons.Outlined.Book,
        onPreferenceClick = if (newLook) action else action ?: {},
        opensPage = action != null && state != LightNovelPluginUiState.Ready,
    )
}

@Composable
private fun DownloadQueueRow(state: DownloadQueueState, onClick: () -> Unit) {
    val newLook = LocalNewSettingsLook.current
    val title = stringResource(MR.strings.label_download_queue)
    var modifier: Modifier = Modifier
    val status = when (state) {
        DownloadQueueState.Stopped -> null
        is DownloadQueueState.Downloading -> remainingDownloads(state.pending)
        is DownloadQueueState.Paused -> {
            val paused = stringResource(MR.strings.paused)
            if (state.pending == 0) {
                paused
            } else {
                val remaining = remainingDownloads(state.pending)
                if (newLook) {
                    val announcement = "$title, $paused, $remaining"
                    modifier = Modifier.semantics { contentDescription = announcement }
                    "$paused · ${rememberCountFormat().format(state.pending)}"
                } else {
                    "$paused • $remaining"
                }
            }
        }
    }
    TextPreferenceWidget(
        modifier = modifier,
        title = title,
        subtitle = status,
        icon = Icons.Outlined.GetApp,
        onPreferenceClick = onClick,
        opensPage = true,
    )
}

@Composable
private fun remainingDownloads(count: Int): String =
    pluralStringResource(MR.plurals.download_queue_summary, count = count, count)

@Preview
@Composable
private fun MoreScreenPreviewWithLightNovels() {
    MoreScreen(
        downloadQueueStateProvider = { DownloadQueueState.Stopped },
        downloadedOnly = false,
        onDownloadedOnlyChange = {},
        incognitoMode = false,
        onIncognitoModeChange = {},
        navStyle = NavStyle.MOVE_MANGA_TO_MORE,
        altTitle = stringResource(AYMR.strings.label_manga_library),
        onClickAlt = {},
        onClickDownloadQueue = {},
        onClickCategories = {},
        onClickStats = {},
        onClickStorage = {},
        onClickDataAndStorage = {},
        onClickPlayerSettings = {},
        onClickSettings = {},
        onClickAbout = {},
        lightNovelUiState = LightNovelPluginUiState.Ready,
        onClickLightNovels = {},
        onClickInstallPlugin = {},
    )
}

@Preview
@Composable
private fun MoreScreenPreviewWithoutLightNovels() {
    MoreScreen(
        downloadQueueStateProvider = { DownloadQueueState.Stopped },
        downloadedOnly = false,
        onDownloadedOnlyChange = {},
        incognitoMode = false,
        onIncognitoModeChange = {},
        navStyle = NavStyle.MOVE_MANGA_TO_MORE,
        altTitle = stringResource(AYMR.strings.label_manga_library),
        onClickAlt = {},
        onClickDownloadQueue = {},
        onClickCategories = {},
        onClickStats = {},
        onClickStorage = {},
        onClickDataAndStorage = {},
        onClickPlayerSettings = {},
        onClickSettings = {},
        onClickAbout = {},
        lightNovelUiState = LightNovelPluginUiState.Disabled,
        onClickLightNovels = {},
        onClickInstallPlugin = {},
    )
}

@Preview
@Composable
private fun MoreScreenPreviewMissingPlugin() {
    MoreScreen(
        downloadQueueStateProvider = { DownloadQueueState.Stopped },
        downloadedOnly = false,
        onDownloadedOnlyChange = {},
        incognitoMode = false,
        onIncognitoModeChange = {},
        navStyle = NavStyle.MOVE_MANGA_TO_MORE,
        altTitle = stringResource(AYMR.strings.label_manga_library),
        onClickAlt = {},
        onClickDownloadQueue = {},
        onClickCategories = {},
        onClickStats = {},
        onClickStorage = {},
        onClickDataAndStorage = {},
        onClickPlayerSettings = {},
        onClickSettings = {},
        onClickAbout = {},
        lightNovelUiState = LightNovelPluginUiState.Missing,
        onClickLightNovels = {},
        onClickInstallPlugin = {},
    )
}

@Preview
@Composable
private fun MoreScreenPreviewDownloadingPlugin() {
    MoreScreen(
        downloadQueueStateProvider = { DownloadQueueState.Stopped },
        downloadedOnly = false,
        onDownloadedOnlyChange = {},
        incognitoMode = false,
        onIncognitoModeChange = {},
        navStyle = NavStyle.MOVE_MANGA_TO_MORE,
        altTitle = stringResource(AYMR.strings.label_manga_library),
        onClickAlt = {},
        onClickDownloadQueue = {},
        onClickCategories = {},
        onClickStats = {},
        onClickStorage = {},
        onClickDataAndStorage = {},
        onClickPlayerSettings = {},
        onClickSettings = {},
        onClickAbout = {},
        lightNovelUiState = LightNovelPluginUiState.Downloading,
        onClickLightNovels = {},
        onClickInstallPlugin = {},
    )
}

@Preview
@Composable
private fun MoreScreenPreviewInstallingPlugin() {
    MoreScreen(
        downloadQueueStateProvider = { DownloadQueueState.Stopped },
        downloadedOnly = false,
        onDownloadedOnlyChange = {},
        incognitoMode = false,
        onIncognitoModeChange = {},
        navStyle = NavStyle.MOVE_MANGA_TO_MORE,
        altTitle = stringResource(AYMR.strings.label_manga_library),
        onClickAlt = {},
        onClickDownloadQueue = {},
        onClickCategories = {},
        onClickStats = {},
        onClickStorage = {},
        onClickDataAndStorage = {},
        onClickPlayerSettings = {},
        onClickSettings = {},
        onClickAbout = {},
        lightNovelUiState = LightNovelPluginUiState.Installing,
        onClickLightNovels = {},
        onClickInstallPlugin = {},
    )
}

@Preview
@Composable
private fun MoreScreenPreviewIncompatiblePlugin() {
    MoreScreen(
        downloadQueueStateProvider = { DownloadQueueState.Stopped },
        downloadedOnly = false,
        onDownloadedOnlyChange = {},
        incognitoMode = false,
        onIncognitoModeChange = {},
        navStyle = NavStyle.MOVE_MANGA_TO_MORE,
        altTitle = stringResource(AYMR.strings.label_manga_library),
        onClickAlt = {},
        onClickDownloadQueue = {},
        onClickCategories = {},
        onClickStats = {},
        onClickStorage = {},
        onClickDataAndStorage = {},
        onClickPlayerSettings = {},
        onClickSettings = {},
        onClickAbout = {},
        lightNovelUiState = LightNovelPluginUiState.Incompatible(
            reason = IncompatibleReason.API_MISMATCH,
            diagnostics = LightNovelPluginDiagnostics(
                packageName = LightNovelPluginManager.PLUGIN_PACKAGE_NAME,
                installedVersionCode = 42L,
                signedAndTrusted = true,
                compatibility = LightNovelPluginCompatibilityCategory.API_MISMATCH,
                pluginApiVersion = 1,
                expectedPluginApiVersion = 2,
                hostVersionCode = 343L,
            ),
        ),
        onClickLightNovels = {},
        onClickInstallPlugin = {},
    )
}

@Preview
@Composable
private fun MoreScreenPreviewBlockedPlugin() {
    MoreScreen(
        downloadQueueStateProvider = { DownloadQueueState.Stopped },
        downloadedOnly = false,
        onDownloadedOnlyChange = {},
        incognitoMode = false,
        onIncognitoModeChange = {},
        navStyle = NavStyle.MOVE_MANGA_TO_MORE,
        altTitle = stringResource(AYMR.strings.label_manga_library),
        onClickAlt = {},
        onClickDownloadQueue = {},
        onClickCategories = {},
        onClickStats = {},
        onClickStorage = {},
        onClickDataAndStorage = {},
        onClickPlayerSettings = {},
        onClickSettings = {},
        onClickAbout = {},
        lightNovelUiState = LightNovelPluginUiState.Blocked(""),
        onClickLightNovels = {},
        onClickInstallPlugin = {},
    )
}

@Preview
@Composable
private fun MoreScreenPreviewInstallFailedPlugin() {
    MoreScreen(
        downloadQueueStateProvider = { DownloadQueueState.Stopped },
        downloadedOnly = false,
        onDownloadedOnlyChange = {},
        incognitoMode = false,
        onIncognitoModeChange = {},
        navStyle = NavStyle.MOVE_MANGA_TO_MORE,
        altTitle = stringResource(AYMR.strings.label_manga_library),
        onClickAlt = {},
        onClickDownloadQueue = {},
        onClickCategories = {},
        onClickStats = {},
        onClickStorage = {},
        onClickDataAndStorage = {},
        onClickPlayerSettings = {},
        onClickSettings = {},
        onClickAbout = {},
        lightNovelUiState = LightNovelPluginUiState.InstallFailed(
            LightNovelPluginManager.InstallErrorCode.DOWNLOAD_FAILED,
        ),
        onClickLightNovels = {},
        onClickInstallPlugin = {},
    )
}
