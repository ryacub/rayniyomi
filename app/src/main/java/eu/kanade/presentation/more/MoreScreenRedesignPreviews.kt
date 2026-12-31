package eu.kanade.presentation.more

import android.content.res.Configuration
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Density
import eu.kanade.domain.ui.model.NavStyle
import eu.kanade.presentation.theme.TachiyomiPreviewTheme
import eu.kanade.tachiyomi.feature.novel.IncompatibleReason
import eu.kanade.tachiyomi.feature.novel.LightNovelPluginCompatibilityCategory
import eu.kanade.tachiyomi.feature.novel.LightNovelPluginDiagnostics
import eu.kanade.tachiyomi.feature.novel.LightNovelPluginManager
import eu.kanade.tachiyomi.feature.novel.LightNovelPluginUiState
import eu.kanade.tachiyomi.ui.more.DownloadQueueState
import tachiyomi.i18n.aniyomi.AYMR
import tachiyomi.presentation.core.i18n.stringResource

@Preview(name = "Light", widthDp = 390, heightDp = 1100)
@Preview(
    name = "Dark",
    widthDp = 390,
    heightDp = 1100,
    uiMode = Configuration.UI_MODE_NIGHT_YES or Configuration.UI_MODE_TYPE_NORMAL,
)
annotation class MoreRedesignPreview

@Preview(name = "Light", widthDp = 320, heightDp = 2600)
@Preview(
    name = "Dark",
    widthDp = 320,
    heightDp = 2600,
    uiMode = Configuration.UI_MODE_NIGHT_YES or Configuration.UI_MODE_TYPE_NORMAL,
)
annotation class MoreRedesignLargeTextPreviewSpec

private val incompatibleDiagnostics = LightNovelPluginDiagnostics(
    packageName = LightNovelPluginManager.PLUGIN_PACKAGE_NAME,
    installedVersionCode = 42L,
    signedAndTrusted = true,
    compatibility = LightNovelPluginCompatibilityCategory.API_MISMATCH,
    pluginApiVersion = 1,
    expectedPluginApiVersion = 2,
    hostVersionCode = 343L,
)

@Composable
private fun MoreRedesignSample(
    plugin: LightNovelPluginUiState = LightNovelPluginUiState.Disabled,
    queue: DownloadQueueState = DownloadQueueState.Stopped,
    movedTab: Boolean = true,
) {
    TachiyomiPreviewTheme {
        MoreScreen(
            downloadQueueStateProvider = { queue },
            downloadedOnly = false,
            onDownloadedOnlyChange = {},
            incognitoMode = false,
            onIncognitoModeChange = {},
            navStyle = if (movedTab) NavStyle.MOVE_MANGA_TO_MORE else null,
            altTitle = if (movedTab) stringResource(AYMR.strings.label_manga_library) else "",
            onClickAlt = {},
            onClickDownloadQueue = {},
            onClickCategories = {},
            onClickStats = {},
            onClickStorage = {},
            onClickDataAndStorage = {},
            onClickPlayerSettings = {},
            onClickSettings = {},
            onClickAbout = {},
            lightNovelUiState = plugin,
            onClickLightNovels = {},
            onClickInstallPlugin = {},
            newLook = true,
        )
    }
}

@MoreRedesignPreview
@Composable
private fun MoreRedesignDisabledPluginPreview() {
    MoreRedesignSample(plugin = LightNovelPluginUiState.Disabled)
}

@MoreRedesignPreview
@Composable
private fun MoreRedesignReadyPluginPreview() {
    MoreRedesignSample(plugin = LightNovelPluginUiState.Ready)
}

@MoreRedesignPreview
@Composable
private fun MoreRedesignMissingPluginPreview() {
    MoreRedesignSample(plugin = LightNovelPluginUiState.Missing)
}

@MoreRedesignPreview
@Composable
private fun MoreRedesignDownloadingPluginPreview() {
    MoreRedesignSample(plugin = LightNovelPluginUiState.Downloading)
}

@MoreRedesignPreview
@Composable
private fun MoreRedesignInstallingPluginPreview() {
    MoreRedesignSample(plugin = LightNovelPluginUiState.Installing)
}

@MoreRedesignPreview
@Composable
private fun MoreRedesignIncompatiblePluginPreview() {
    MoreRedesignSample(
        plugin = LightNovelPluginUiState.Incompatible(
            reason = IncompatibleReason.API_MISMATCH,
            diagnostics = incompatibleDiagnostics,
        ),
    )
}

@MoreRedesignPreview
@Composable
private fun MoreRedesignUntrustedPluginPreview() {
    MoreRedesignSample(
        plugin = LightNovelPluginUiState.Incompatible(
            reason = IncompatibleReason.UNTRUSTED,
            diagnostics = incompatibleDiagnostics.copy(
                signedAndTrusted = false,
                compatibility = LightNovelPluginCompatibilityCategory.COMPATIBLE,
            ),
        ),
    )
}

@MoreRedesignPreview
@Composable
private fun MoreRedesignInstallFailedPluginPreview() {
    MoreRedesignSample(
        plugin = LightNovelPluginUiState.InstallFailed(
            LightNovelPluginManager.InstallErrorCode.DOWNLOAD_FAILED,
        ),
    )
}

@MoreRedesignPreview
@Composable
private fun MoreRedesignBlockedPluginPreview() {
    MoreRedesignSample(plugin = LightNovelPluginUiState.Blocked(""))
}

@MoreRedesignPreview
@Composable
private fun MoreRedesignQueueDownloadingPreview() {
    MoreRedesignSample(
        queue = DownloadQueueState.Downloading(8),
        movedTab = false,
    )
}

@MoreRedesignPreview
@Composable
private fun MoreRedesignQueuePausedPreview() {
    MoreRedesignSample(
        queue = DownloadQueueState.Paused(8),
        movedTab = false,
    )
}

@MoreRedesignLargeTextPreviewSpec
@Composable
private fun MoreRedesignLargeTextPreview() {
    val density = LocalDensity.current
    CompositionLocalProvider(LocalDensity provides Density(density.density, 2f)) {
        MoreRedesignSample(
            plugin = LightNovelPluginUiState.Incompatible(
                reason = IncompatibleReason.API_MISMATCH,
                diagnostics = incompatibleDiagnostics,
            ),
            queue = DownloadQueueState.Paused(8),
            movedTab = false,
        )
    }
}
