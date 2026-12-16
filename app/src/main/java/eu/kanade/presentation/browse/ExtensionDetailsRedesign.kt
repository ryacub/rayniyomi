package eu.kanade.presentation.browse

import android.content.Context
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import eu.kanade.presentation.browse.manga.NsfwWarningDialog
import eu.kanade.presentation.theme.TachiyomiPreviewTheme
import eu.kanade.tachiyomi.ui.browse.BrowseMedia
import eu.kanade.tachiyomi.util.system.toast
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.components.ScrollbarLazyColumn
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.util.plus

internal fun clearExtensionCookiesAndShowConfirmation(context: Context, onClearCookies: () -> Unit) {
    onClearCookies()
    context.toast(MR.strings.cookies_cleared)
}

internal data class ExtensionDetailsMetadata(
    val name: String,
    val packageName: String,
    val version: String,
    val language: String,
    val isNsfw: Boolean,
    val isObsolete: Boolean,
)

internal data class ExtensionDetailsSourceRow(
    val id: Long,
    val title: String,
    val enabled: Boolean,
    val configurable: Boolean,
)

internal data class ExtensionDetailsActions(
    val onClickHeader: () -> Unit,
    val onClickUninstall: () -> Unit,
    val onClickAppInfo: (() -> Unit)?,
    val onClickSourcePreferences: (Long) -> Unit,
    val onClickSource: (Long) -> Unit,
    val onClickIncognito: (Boolean) -> Unit,
)

internal fun extensionDetailsSourceTitle(
    extensionName: String,
    sourceName: String,
    language: String,
): String = if (sourceName == extensionName) language else "$sourceName ($language)"

private val extensionPackagePrefixes = listOf(
    "eu.kanade.tachiyomi.animeextension.",
    "eu.kanade.tachiyomi.extension.",
)

private fun displayPackageName(packageName: String): String {
    val prefix = extensionPackagePrefixes.firstOrNull { packageName.startsWith(it) } ?: return packageName
    return packageName.removePrefix(prefix)
}

@Composable
internal fun ExtensionDetailsRedesign(
    contentPadding: PaddingValues,
    metadata: ExtensionDetailsMetadata,
    incognitoMode: Boolean,
    sourceRows: List<ExtensionDetailsSourceRow>,
    media: BrowseMedia,
    extensionIcon: @Composable (Modifier) -> Unit,
    actions: ExtensionDetailsActions,
) {
    var showNsfwWarning by remember { mutableStateOf(false) }
    val displayPackage = displayPackageName(metadata.packageName)
    val incognitoLabel = stringResource(MR.strings.pref_incognito_mode)

    ScrollbarLazyColumn(
        contentPadding = contentPadding + PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        if (metadata.isObsolete) {
            item(key = "obsolete-extension") {
                ObsoleteExtensionBanner()
            }
        }

        item(key = "extension-header") {
            Column(
                modifier = Modifier.fillMaxWidth().clickable(onClick = actions.onClickHeader).padding(vertical = 12.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Box(modifier = Modifier.size(72.dp).clip(RoundedCornerShape(22.dp))) {
                    extensionIcon(Modifier.size(72.dp))
                }
                Text(
                    text = metadata.name,
                    modifier = Modifier.padding(top = 8.dp),
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Medium,
                    textAlign = TextAlign.Center,
                )
                Text(
                    text = displayPackage,
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        item(key = "extension-info") {
            Row(
                modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                ExtensionInfoColumn(
                    modifier = Modifier.weight(1f),
                    value = metadata.version,
                    label = stringResource(MR.strings.ext_info_version),
                )
                ExtensionInfoColumn(
                    modifier = Modifier.weight(1f),
                    value = metadata.language,
                    label = stringResource(MR.strings.ext_info_language),
                )
                if (metadata.isNsfw) {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .clickable { showNsfwWarning = true },
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        Text(
                            text = stringResource(MR.strings.ext_nsfw_short),
                            fontSize = 16.sp,
                            color = MaterialTheme.colorScheme.error,
                            fontWeight = FontWeight.Medium,
                        )
                        Text(
                            text = stringResource(MR.strings.ext_info_age_rating) + " ⓘ",
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                        )
                    }
                }
            }
        }

        item(key = "extension-actions") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedButton(
                    modifier = Modifier.weight(1f).heightIn(min = 40.dp),
                    onClick = actions.onClickUninstall,
                    contentPadding = PaddingValues(horizontal = 8.dp),
                ) {
                    Text(stringResource(MR.strings.ext_uninstall))
                }
                actions.onClickAppInfo?.let { onClickAppInfo ->
                    FilledTonalButton(
                        modifier = Modifier.weight(1f).heightIn(min = 40.dp),
                        onClick = onClickAppInfo,
                        contentPadding = PaddingValues(horizontal = 8.dp),
                    ) {
                        Text(stringResource(MR.strings.ext_app_info))
                    }
                }
            }
        }

        item(key = "extension-incognito") {
            Surface(
                shape = browseCardShape,
                color = MaterialTheme.colorScheme.surfaceContainer,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 72.dp)
                        .toggleable(
                            value = incognitoMode,
                            role = Role.Switch,
                            onValueChange = actions.onClickIncognito,
                        )
                        .semantics { contentDescription = incognitoLabel }
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(incognitoLabel, fontWeight = FontWeight.Medium)
                        Text(
                            text = stringResource(MR.strings.pref_incognito_mode_extension_summary),
                            fontSize = 13.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Switch(
                        checked = incognitoMode,
                        onCheckedChange = null,
                        modifier = Modifier.clearAndSetSemantics {},
                    )
                }
            }
        }

        if (metadata.packageName == "xyz.rayniyomi.cloudstream") {
            item(key = "cloudstream-help") {
                Surface(
                    shape = browseCardShape,
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                ) {
                    Text(
                        text = stringResource(MR.strings.browse_cloudstream_extension_help),
                        modifier = Modifier.fillMaxWidth().padding(16.dp),
                        fontSize = 14.sp,
                    )
                }
            }
        }

        browseGroupedSection(
            groupKey = "extension-sources",
            header = { stringResource(MR.strings.label_sources) },
            rows = sourceRows,
            rowKey = { "${media.name}:${it.id}" },
        ) { source ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 60.dp)
                    .toggleable(
                        value = source.enabled,
                        role = Role.Switch,
                        onValueChange = { actions.onClickSource(source.id) },
                    )
                    .padding(start = 16.dp, end = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = source.title,
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.bodyLarge,
                )
                if (source.configurable) {
                    IconButton(
                        modifier = Modifier.size(48.dp),
                        onClick = { actions.onClickSourcePreferences(source.id) },
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Settings,
                            contentDescription = stringResource(MR.strings.label_settings),
                        )
                    }
                }
                Switch(checked = source.enabled, onCheckedChange = null)
                Spacer(Modifier.size(4.dp))
            }
        }
    }

    if (showNsfwWarning) {
        NsfwWarningDialog(onClickConfirm = { showNsfwWarning = false })
    }
}

@Composable
internal fun ObsoleteExtensionBanner(modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.errorContainer,
        contentColor = MaterialTheme.colorScheme.onErrorContainer,
    ) {
        Text(
            text = stringResource(MR.strings.obsolete_extension_message),
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            style = MaterialTheme.typography.bodyMedium,
            textAlign = TextAlign.Center,
        )
    }
}

@PreviewLightDark
@Composable
private fun ObsoleteExtensionBannerPreview() {
    TachiyomiPreviewTheme {
        Surface {
            ObsoleteExtensionBanner(modifier = Modifier.padding(16.dp))
        }
    }
}

@Composable
private fun ExtensionInfoColumn(
    modifier: Modifier = Modifier,
    value: String,
    label: String,
) {
    Column(
        modifier = modifier.padding(horizontal = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(value, fontSize = 16.sp, textAlign = TextAlign.Center)
        Text(label, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
    }
}
