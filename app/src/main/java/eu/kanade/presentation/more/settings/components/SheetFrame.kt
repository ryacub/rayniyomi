package eu.kanade.presentation.more.settings.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonColors
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import eu.kanade.presentation.components.PairLayout
import eu.kanade.presentation.components.SettingsSheetTitleRow
import eu.kanade.presentation.components.SheetRowGap
import eu.kanade.presentation.components.focusRing
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.components.ScrollbarLazyColumn
import tachiyomi.presentation.core.i18n.stringResource

@Composable
internal fun SheetTitle(title: String) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .semantics(mergeDescendants = true) { heading() },
    ) {
        SettingsSheetTitleRow(title = title, trailing = null)
    }
}

@Composable
internal fun SheetButtons(
    confirmText: String,
    onConfirm: () -> Unit,
    onCancel: () -> Unit,
    confirmEnabled: Boolean = true,
    confirmColors: ButtonColors = ButtonDefaults.buttonColors(),
    confirmModifier: Modifier = Modifier,
    cancelModifier: Modifier = Modifier,
) {
    PairLayout(
        first = {
            TextButton(
                onClick = onCancel,
                modifier = cancelModifier
                    .focusRing(CircleShape)
                    .padding(4.dp)
                    .heightIn(min = 48.dp),
                shape = CircleShape,
                contentPadding = PaddingValues(horizontal = 16.dp),
            ) {
                Text(
                    text = stringResource(MR.strings.action_cancel),
                    modifier = Modifier.fillMaxWidth(),
                    textAlign = TextAlign.Center,
                )
            }
        },
        second = {
            Button(
                onClick = onConfirm,
                enabled = confirmEnabled,
                modifier = confirmModifier
                    .focusRing(CircleShape)
                    .padding(4.dp)
                    .heightIn(min = 48.dp),
                shape = CircleShape,
                colors = confirmColors,
                contentPadding = PaddingValues(horizontal = 16.dp),
            ) {
                Text(text = confirmText, modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center)
            }
        },
        modifier = Modifier.padding(vertical = 8.dp),
    )
}

@Composable
internal fun SheetScrollBody(
    title: @Composable () -> Unit,
    buttons: @Composable () -> Unit,
    content: @Composable ColumnScope.() -> Unit,
) {
    BoxWithConstraints {
        val pinned = fitsFixedParts(maxHeight)
        Column {
            if (pinned) title()
            Column(
                Modifier
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState()),
            ) {
                if (!pinned) title()
                content()
                if (!pinned) buttons()
            }
            if (pinned) buttons()
        }
    }
}

@Composable
internal fun SheetListBody(
    title: @Composable () -> Unit,
    buttons: @Composable () -> Unit,
    rows: LazyListScope.() -> Unit,
) {
    BoxWithConstraints {
        val pinned = fitsFixedParts(maxHeight)
        Column {
            if (pinned) title()
            ScrollbarLazyColumn(
                modifier = Modifier.weight(1f, fill = false),
                contentPadding = PaddingValues(bottom = 12.dp),
                verticalArrangement = Arrangement.spacedBy(SheetRowGap),
            ) {
                if (!pinned) item { title() }
                rows()
                if (!pinned) item { buttons() }
            }
            if (pinned) buttons()
        }
    }
}

@Composable
private fun fitsFixedParts(maxHeight: Dp): Boolean = maxHeight >= 220.dp * LocalDensity.current.fontScale

@Composable
internal fun LargeTextPreviewContent(content: @Composable () -> Unit) {
    val density = LocalDensity.current
    CompositionLocalProvider(
        LocalDensity provides Density(density.density, 2f),
        content = content,
    )
}
