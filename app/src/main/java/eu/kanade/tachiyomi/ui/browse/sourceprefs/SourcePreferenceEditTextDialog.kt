package eu.kanade.tachiyomi.ui.browse.sourceprefs

import android.text.InputType
import android.widget.EditText
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.error
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.widget.doAfterTextChanged
import eu.kanade.presentation.components.SettingsSheet
import eu.kanade.presentation.more.settings.components.SheetButtons
import eu.kanade.presentation.more.settings.components.SheetScrollBody
import eu.kanade.presentation.more.settings.components.SheetTitle
import eu.kanade.presentation.more.settings.widget.TextPreferenceWidget
import eu.kanade.tachiyomi.widget.TachiyomiTextInputEditText
import eu.kanade.tachiyomi.widget.TachiyomiTextInputEditText.Companion.setIncognito
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.i18n.stringResource

internal data class SourcePreferenceEditTextUiModel(
    val title: String,
    val subtitle: String?,
    val dialogTitle: String?,
    val currentValue: String,
    val enabled: Boolean,
    val onBindEditText: ((EditText) -> Unit)? = null,
)

@Composable
internal fun SourcePreferenceEditTextDialog(
    model: SourcePreferenceEditTextUiModel,
    onValueConfirmed: (String) -> Boolean,
    newUi: Boolean = false,
) {
    var showDialog by rememberSaveable { mutableStateOf(false) }
    var validationError by rememberSaveable { mutableStateOf<String?>(null) }
    var draft by rememberSaveable { mutableStateOf(model.currentValue) }

    val clearDescription = stringResource(MR.strings.pref_source_preference_clear_text)
    val inputDescriptionFormat = stringResource(MR.strings.pref_source_preference_input_a11y)
    val dialogTitleFallback = stringResource(MR.strings.pref_source_preference_dialog_title_fallback)
    val invalidInputMessage = stringResource(MR.strings.pref_source_preference_invalid_input)
    val noneText = stringResource(MR.strings.none)
    val scope = rememberCoroutineScope()

    TextPreferenceWidget(
        modifier = Modifier.semantics {
            contentDescription = buildString {
                append(model.title)
                append(", ")
                append(model.subtitle ?: model.currentValue)
            }
        },
        title = model.title,
        subtitle = model.subtitle,
        onPreferenceClick = {
            draft = model.currentValue
            validationError = null
            showDialog = true
        },
        enabled = model.enabled,
    )

    if (!showDialog) return

    val inputFocus = remember { FocusRequester() }
    val clearFocus = remember { FocusRequester() }
    val confirmFocus = remember { FocusRequester() }
    val cancelFocus = remember { FocusRequester() }
    var editTextRef by remember { mutableStateOf<EditText?>(null) }
    var inputFocused by remember { mutableStateOf(false) }
    val dialogTitle = model.dialogTitle
        ?.takeUnless { it.isBlank() }
        ?: model.title.takeUnless { it.isBlank() }
        ?: dialogTitleFallback

    val confirm = {
        val candidate = editTextRef?.text?.toString().orEmpty()
        if (onValueConfirmed(candidate)) {
            validationError = null
            showDialog = false
        } else {
            validationError = invalidInputMessage
        }
    }
    val dismiss = {
        validationError = null
        showDialog = false
    }
    val fields: @Composable (Modifier) -> Unit = { modifier ->
        SourceEditTextFields(
            model = model,
            draft = draft,
            validationError = validationError,
            newUi = newUi,
            inputFocus = inputFocus,
            clearFocus = clearFocus,
            confirmFocus = confirmFocus,
            onDraftChange = {
                draft = it
                validationError = null
            },
            onEditText = { editTextRef = it },
            onClear = {
                editTextRef?.setText("")
                draft = ""
                validationError = null
            },
            modifier = modifier,
            clearDescription = clearDescription,
            inputDescriptionFormat = inputDescriptionFormat,
            noneText = noneText,
            scope = scope,
            inputFocused = inputFocused,
            onInputFocusChange = { inputFocused = it },
        )
    }

    if (newUi) {
        SettingsSheet(
            onDismissRequest = dismiss,
            imeInset = true,
        ) {
            SheetScrollBody(
                title = { SheetTitle(dialogTitle) },
                buttons = {
                    SheetButtons(
                        confirmText = stringResource(MR.strings.action_ok),
                        onConfirm = confirm,
                        onCancel = dismiss,
                        confirmModifier = Modifier
                            .focusRequester(confirmFocus)
                            .focusProperties {
                                next = cancelFocus
                                down = cancelFocus
                            },
                        cancelModifier = Modifier.focusRequester(cancelFocus),
                    )
                },
            ) {
                fields(Modifier.padding(horizontal = 24.dp))
                LaunchedEffect(Unit) {
                    inputFocus.requestFocus()
                }
            }
        }
        return
    }

    AlertDialog(
        onDismissRequest = dismiss,
        title = { Text(text = dialogTitle) },
        text = { fields(Modifier) },
        confirmButton = {
            TextButton(
                modifier = Modifier
                    .focusRequester(confirmFocus)
                    .focusProperties {
                        next = cancelFocus
                        down = cancelFocus
                    },
                onClick = confirm,
            ) {
                Text(text = stringResource(MR.strings.action_ok))
            }
        },
        dismissButton = {
            TextButton(
                modifier = Modifier.focusRequester(cancelFocus),
                onClick = dismiss,
            ) {
                Text(text = stringResource(MR.strings.action_cancel))
            }
        },
    )

    LaunchedEffect(showDialog) {
        if (showDialog) inputFocus.requestFocus()
    }
}

@Composable
private fun SourceEditTextFields(
    model: SourcePreferenceEditTextUiModel,
    draft: String,
    validationError: String?,
    newUi: Boolean,
    inputFocus: FocusRequester,
    clearFocus: FocusRequester,
    confirmFocus: FocusRequester,
    onDraftChange: (String) -> Unit,
    onEditText: (EditText) -> Unit,
    onClear: () -> Unit,
    modifier: Modifier = Modifier,
    clearDescription: String,
    inputDescriptionFormat: String,
    noneText: String,
    scope: kotlinx.coroutines.CoroutineScope,
    inputFocused: Boolean,
    onInputFocusChange: (Boolean) -> Unit,
) {
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (newUi) {
            Text(
                text = model.title.ifBlank { stringResource(MR.strings.pref_source_preference_dialog_title_fallback) },
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary,
            )
        }
        AndroidView(
            modifier = Modifier
                .fillMaxWidth()
                .then(
                    if (newUi) {
                        Modifier
                            .border(
                                width = if (inputFocused) 2.dp else 1.dp,
                                color = if (inputFocused) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.outline
                                },
                                shape = RoundedCornerShape(4.dp),
                            )
                            .padding(horizontal = 12.dp, vertical = 8.dp)
                    } else {
                        Modifier
                    },
                )
                .focusRequester(inputFocus)
                .focusProperties {
                    next = clearFocus
                    down = clearFocus
                }
                .semantics {
                    contentDescription = inputDescriptionFormat.format(model.title, draft)
                    stateDescription = draft.ifBlank { noneText }
                    if (!model.enabled) disabled()
                    validationError?.let { error(it) }
                },
            factory = { context ->
                TachiyomiTextInputEditText(context).apply {
                    inputType = InputType.TYPE_CLASS_TEXT
                    setIncognito(scope)
                    if (newUi) {
                        background = null
                        setOnFocusChangeListener { _, hasFocus -> onInputFocusChange(hasFocus) }
                    }
                    model.onBindEditText?.invoke(this)
                    setText(model.currentValue)
                    setSelection(text?.length ?: 0)
                    doAfterTextChanged {
                        onDraftChange(it?.toString().orEmpty())
                    }
                    onEditText(this)
                }
            },
            update = { editText ->
                onEditText(editText)
                if (editText.text?.toString() != draft) {
                    editText.setText(draft)
                    editText.setSelection(editText.text?.length ?: 0)
                }
            },
        )
        TextButton(
            modifier = Modifier
                .fillMaxWidth()
                .focusRequester(clearFocus)
                .focusProperties {
                    next = confirmFocus
                    down = confirmFocus
                }
                .semantics { contentDescription = clearDescription },
            onClick = onClear,
        ) {
            Text(text = clearDescription)
        }
        validationError?.let {
            Text(
                text = it,
                color = MaterialTheme.colorScheme.error,
            )
        }
    }
}
