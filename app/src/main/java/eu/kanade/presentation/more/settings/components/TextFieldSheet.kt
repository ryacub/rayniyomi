package eu.kanade.presentation.more.settings.components

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import eu.kanade.presentation.components.SettingsSheet
import eu.kanade.presentation.theme.TachiyomiPreviewTheme
import kotlinx.coroutines.launch
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.i18n.stringResource

@Composable
internal fun TextFieldSheet(
    title: String,
    info: String?,
    value: String,
    isSecret: Boolean,
    singleLine: Boolean,
    canBeBlank: Boolean,
    validate: (String) -> Boolean,
    errorMessage: @Composable ((String) -> String)?,
    onConfirm: suspend (String) -> Boolean,
    onDismissRequest: () -> Unit,
) {
    var draft by remember(value, isSecret) {
        mutableStateOf(TextFieldValue(if (isSecret) "" else value))
    }
    val scope = rememberCoroutineScope()
    val text = draft.text
    val error = if (!validate(text)) errorMessage?.invoke(text) else null
    val confirmEnabled = text != value && (text.isNotBlank() || canBeBlank) && validate(text)

    SettingsSheet(
        onDismissRequest = onDismissRequest,
        imeInset = true,
    ) {
        TextFieldSheetContent(
            title = title,
            info = info,
            text = draft,
            onTextChange = { draft = it },
            isSecret = isSecret,
            singleLine = singleLine,
            error = error,
            confirmEnabled = confirmEnabled,
            onConfirm = {
                scope.launch {
                    if (onConfirm(draft.text)) onDismissRequest()
                }
            },
            onCancel = onDismissRequest,
        )
    }
}

@Composable
internal fun TextFieldSheetContent(
    title: String,
    info: String?,
    text: TextFieldValue,
    onTextChange: (TextFieldValue) -> Unit,
    isSecret: Boolean,
    singleLine: Boolean,
    error: String?,
    confirmEnabled: Boolean,
    onConfirm: () -> Unit,
    onCancel: () -> Unit,
) {
    SheetScrollBody(
        title = { SheetTitle(title) },
        buttons = {
            SheetButtons(
                confirmText = stringResource(MR.strings.action_ok),
                onConfirm = onConfirm,
                onCancel = onCancel,
                confirmEnabled = confirmEnabled,
            )
        },
    ) {
        if (info != null) {
            Text(
                text = info,
                modifier = Modifier.padding(horizontal = 24.dp).padding(bottom = 8.dp),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        SettingsTextField(
            value = text,
            onValueChange = onTextChange,
            label = title,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 8.dp),
            isSecret = isSecret,
            singleLine = singleLine,
            onClear = { onTextChange(TextFieldValue("")) },
            errorMessage = error,
        )
    }
}

@PreviewLightDark
@Composable
private fun TextFieldSheetErrorPreview() {
    TextFieldPreviewSample(error = "Enter a valid port", isSecret = false)
}

@PreviewLightDark
@Composable
private fun TextFieldSheetSecretPreview() {
    TextFieldPreviewSample(error = null, isSecret = true)
}

@Preview(name = "Light", widthDp = 320, heightDp = 640)
@Composable
private fun TextFieldSheetErrorLargeTextPreview() {
    LargeTextPreviewContent {
        TextFieldPreviewSample(error = "Enter a valid port", isSecret = false)
    }
}

@Preview(name = "Light", widthDp = 320, heightDp = 640)
@Composable
private fun TextFieldSheetSecretLargeTextPreview() {
    LargeTextPreviewContent {
        TextFieldPreviewSample(error = null, isSecret = true)
    }
}

@Composable
private fun TextFieldPreviewSample(error: String?, isSecret: Boolean) {
    TachiyomiPreviewTheme {
        Surface(color = MaterialTheme.colorScheme.surfaceContainer) {
            TextFieldSheetContent(
                title = if (isSecret) "Token" else "Port",
                info = if (isSecret) "Stored on this device" else null,
                text = TextFieldValue(if (isSecret) "" else "8080"),
                onTextChange = {},
                isSecret = isSecret,
                singleLine = true,
                error = error,
                confirmEnabled = false,
                onConfirm = {},
                onCancel = {},
            )
        }
    }
}
