package eu.kanade.presentation.more.settings.components

import android.content.res.Configuration
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.error
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import eu.kanade.presentation.components.focusRing
import eu.kanade.presentation.theme.TachiyomiPreviewTheme
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.i18n.stringResource

/** The page passes `enabled = errorMessage == null` to its save button. */
@Composable
fun SettingsTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    isSecret: Boolean = false,
    onClear: (() -> Unit)? = null,
    errorMessage: String? = null,
    helpText: String? = null,
    placeholder: String? = null,
    visualTransformation: VisualTransformation = VisualTransformation.None,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
    singleLine: Boolean = false,
    maxLines: Int = if (singleLine) 1 else Int.MAX_VALUE,
    minLines: Int = 1,
) {
    var shown by rememberSaveable { mutableStateOf(false) }
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier.errorSemantics(errorMessage),
        enabled = enabled,
        label = { Text(label) },
        placeholder = textOrNull(placeholder),
        trailingIcon = trailingIcons(
            onClear = onClear.takeIf { value.isNotEmpty() && enabled },
            shown = shown.takeIf { isSecret },
            onToggleShown = { shown = !shown },
        ),
        supportingText = textOrNull(errorMessage ?: helpText),
        isError = errorMessage != null,
        visualTransformation = transformation(isSecret && !shown, visualTransformation),
        keyboardOptions = keyboard(isSecret, keyboardOptions),
        keyboardActions = keyboardActions,
        singleLine = singleLine,
        maxLines = maxLines,
        minLines = minLines,
    )
}

/** The page passes `enabled = errorMessage == null` to its save button. */
@Composable
fun SettingsTextField(
    value: TextFieldValue,
    onValueChange: (TextFieldValue) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    isSecret: Boolean = false,
    onClear: (() -> Unit)? = null,
    errorMessage: String? = null,
    helpText: String? = null,
    placeholder: String? = null,
    visualTransformation: VisualTransformation = VisualTransformation.None,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
    singleLine: Boolean = false,
    maxLines: Int = if (singleLine) 1 else Int.MAX_VALUE,
    minLines: Int = 1,
) {
    var shown by rememberSaveable { mutableStateOf(false) }
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier.errorSemantics(errorMessage),
        enabled = enabled,
        label = { Text(label) },
        placeholder = textOrNull(placeholder),
        trailingIcon = trailingIcons(
            onClear = onClear.takeIf { value.text.isNotEmpty() && enabled },
            shown = shown.takeIf { isSecret },
            onToggleShown = { shown = !shown },
        ),
        supportingText = textOrNull(errorMessage ?: helpText),
        isError = errorMessage != null,
        visualTransformation = transformation(isSecret && !shown, visualTransformation),
        keyboardOptions = keyboard(isSecret, keyboardOptions),
        keyboardActions = keyboardActions,
        singleLine = singleLine,
        maxLines = maxLines,
        minLines = minLines,
    )
}

private fun Modifier.errorSemantics(errorMessage: String?): Modifier =
    if (errorMessage == null) this else semantics { error(errorMessage) }

private fun textOrNull(text: String?): (@Composable () -> Unit)? = text?.let { { Text(it) } }

private fun transformation(hidden: Boolean, otherwise: VisualTransformation): VisualTransformation =
    if (hidden) PasswordVisualTransformation() else otherwise

private fun keyboard(isSecret: Boolean, options: KeyboardOptions): KeyboardOptions =
    if (isSecret) options.copy(keyboardType = KeyboardType.Password) else options

// A null `shown` means that the field is not secret.
private fun trailingIcons(
    onClear: (() -> Unit)?,
    shown: Boolean?,
    onToggleShown: () -> Unit,
): (@Composable () -> Unit)? {
    if (onClear == null && shown == null) return null
    val button = Modifier.size(48.dp)
    return {
        Row {
            if (onClear != null) {
                IconButton(onClick = onClear, modifier = button.focusRing(CircleShape)) {
                    Icon(
                        imageVector = Icons.Outlined.Close,
                        contentDescription = stringResource(MR.strings.pref_source_preference_clear_text),
                    )
                }
            }
            if (shown != null) {
                IconButton(onClick = onToggleShown, modifier = button.focusRing(CircleShape)) {
                    Icon(
                        imageVector = if (shown) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                        contentDescription = stringResource(
                            if (shown) MR.strings.action_hide_text else MR.strings.action_show_text,
                        ),
                    )
                }
            }
        }
    }
}

@Composable
private fun SettingsTextFieldSample() {
    val field = Modifier.fillMaxWidth()
    Column(
        modifier = Modifier.padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        SettingsTextField(value = "My library", onValueChange = {}, label = "Name", modifier = field, onClear = {})
        SettingsTextField(
            value = "abc",
            onValueChange = {},
            label = "Port",
            modifier = field,
            errorMessage = "Use a number",
        )
        SettingsTextField(value = "secret", onValueChange = {}, label = "Password", modifier = field, isSecret = true)
        SettingsTextField(value = "", onValueChange = {}, label = "Folder", modifier = field, helpText = "Optional")
    }
}

@PreviewLightDark
@Composable
private fun SettingsTextFieldPreview() {
    TachiyomiPreviewTheme {
        Surface {
            Column { SettingsTextFieldSample() }
        }
    }
}

@Preview(name = "Light", widthDp = 320, heightDp = 640)
@Preview(
    name = "Dark",
    widthDp = 320,
    heightDp = 640,
    uiMode = Configuration.UI_MODE_NIGHT_YES or Configuration.UI_MODE_TYPE_NORMAL,
)
@Composable
private fun SettingsTextFieldLargeTextPreview() {
    TachiyomiPreviewTheme {
        CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, 2f)) {
            Surface {
                Column(modifier = Modifier.width(320.dp)) { SettingsTextFieldSample() }
            }
        }
    }
}
