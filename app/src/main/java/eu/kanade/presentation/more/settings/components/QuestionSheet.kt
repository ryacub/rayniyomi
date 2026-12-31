package eu.kanade.presentation.more.settings.components

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewLightDark
import eu.kanade.presentation.components.SettingsSheet
import eu.kanade.presentation.theme.TachiyomiPreviewTheme

@Composable
internal fun QuestionSheet(
    title: String,
    text: String,
    confirmText: String,
    onConfirm: () -> Unit,
    onDismissRequest: () -> Unit,
) {
    SettingsSheet(onDismissRequest = onDismissRequest) {
        QuestionSheetContent(
            title = title,
            text = text,
            confirmText = confirmText,
            onConfirm = {
                onConfirm()
                onDismissRequest()
            },
            onCancel = onDismissRequest,
        )
    }
}

@Composable
internal fun QuestionSheetContent(
    title: String,
    text: String,
    confirmText: String,
    onConfirm: () -> Unit,
    onCancel: () -> Unit,
) {
    SheetScrollBody(
        title = { SheetTitle(title, text) },
        buttons = {
            SheetButtons(
                confirmText = confirmText,
                onConfirm = onConfirm,
                onCancel = onCancel,
                confirmColors = redActionButtonColors(MaterialTheme.colorScheme.surfaceContainer),
            )
        },
    ) {}
}

@PreviewLightDark
@Composable
private fun QuestionSheetPreview() {
    QuestionPreviewSample()
}

@Preview(name = "Light", widthDp = 320, heightDp = 640)
@Composable
private fun QuestionSheetLargeTextPreview() {
    LargeTextPreviewContent {
        QuestionPreviewSample()
    }
}

@Composable
private fun QuestionPreviewSample() {
    TachiyomiPreviewTheme {
        Surface(color = MaterialTheme.colorScheme.surfaceContainer) {
            QuestionSheetContent(
                title = "Remove category",
                text = "The category's titles will not be deleted.",
                confirmText = "Remove",
                onConfirm = {},
                onCancel = {},
            )
        }
    }
}
