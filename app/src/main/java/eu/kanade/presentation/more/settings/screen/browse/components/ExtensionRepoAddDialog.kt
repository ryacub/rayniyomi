package eu.kanade.presentation.more.settings.screen.browse.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import dev.icerock.moko.resources.StringResource
import eu.kanade.presentation.theme.TachiyomiPreviewTheme
import eu.kanade.tachiyomi.ui.browse.BrowseMedia
import tachiyomi.i18n.MR
import tachiyomi.i18n.aniyomi.AYMR
import tachiyomi.presentation.core.i18n.stringResource

private val repoMediaOptions = listOf(
    BrowseMedia.ANIME to AYMR.strings.label_anime,
    BrowseMedia.MANGA to AYMR.strings.label_manga,
)

@Composable
internal fun ExtensionRepoAddDialog(
    media: BrowseMedia,
    url: String,
    error: StringResource?,
    onMediaChange: (BrowseMedia) -> Unit,
    onUrlChange: (String) -> Unit,
    onAdd: () -> Unit,
    onDismissRequest: () -> Unit,
) {
    val focusRequester = remember { FocusRequester() }

    AlertDialog(
        onDismissRequest = onDismissRequest,
        confirmButton = {
            TextButton(enabled = url.isNotEmpty() && error == null, onClick = onAdd) {
                Text(text = stringResource(MR.strings.action_add))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismissRequest) {
                Text(text = stringResource(MR.strings.action_cancel))
            }
        },
        title = { Text(text = stringResource(MR.strings.action_add_repo)) },
        text = {
            Column {
                Text(text = stringResource(AYMR.strings.extension_repo_url_message))
                SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth().padding(vertical = 12.dp)) {
                    repoMediaOptions.forEachIndexed { index, (option, label) ->
                        SegmentedButton(
                            selected = option == media,
                            onClick = { onMediaChange(option) },
                            shape = SegmentedButtonDefaults.itemShape(index, repoMediaOptions.size),
                        ) {
                            Text(text = stringResource(label))
                        }
                    }
                }
                OutlinedTextField(
                    modifier = Modifier.focusRequester(focusRequester),
                    value = url,
                    onValueChange = onUrlChange,
                    label = { Text(text = stringResource(MR.strings.label_add_repo_input)) },
                    placeholder = { Text(text = stringResource(AYMR.strings.browse_repo_url_placeholder)) },
                    supportingText = {
                        Text(text = stringResource(error ?: MR.strings.information_required_plain))
                    },
                    isError = error != null,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                    singleLine = true,
                )
            }
        },
    )

    LaunchedEffect(focusRequester) {
        focusRequester.requestFocus()
    }
}

@PreviewLightDark
@Composable
private fun ExtensionRepoAddDialogPreview() {
    TachiyomiPreviewTheme {
        ExtensionRepoAddDialog(
            media = BrowseMedia.MANGA,
            url = "https://example.com/index.min.json",
            error = MR.strings.error_repo_exists,
            onMediaChange = {},
            onUrlChange = {},
            onAdd = {},
            onDismissRequest = {},
        )
    }
}
