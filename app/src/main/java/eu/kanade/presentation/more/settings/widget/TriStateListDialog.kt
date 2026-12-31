package eu.kanade.presentation.more.settings.widget

import android.annotation.SuppressLint
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckBox
import androidx.compose.material.icons.rounded.CheckBoxOutlineBlank
import androidx.compose.material.icons.rounded.DisabledByDefault
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.saveable.mapSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import eu.kanade.presentation.more.settings.LocalNewSettingsLook
import eu.kanade.presentation.more.settings.components.ThreeStateSheet
import tachiyomi.core.common.preference.TriState
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.i18n.stringResource

@SuppressLint("ComposeParameterOrder")
@Composable
fun <T> TriStateListDialog(
    title: String,
    message: String? = null,
    items: List<T>,
    initialChecked: List<T>,
    initialInversed: List<T>,
    itemLabel: @Composable (T) -> String,
    onDismissRequest: () -> Unit,
    onValueChanged: (newIncluded: List<T>, newExcluded: List<T>) -> Unit,
) {
    val changes = rememberSaveable(
        saver = mapSaver(
            save = { map -> map.mapKeys { it.key.toString() }.mapValues { it.value.name } },
            restore = { saved ->
                mutableStateMapOf<Int, TriState>().apply {
                    saved.forEach { (index, state) ->
                        put(index.toInt(), TriState.valueOf(state as String))
                    }
                }
            },
        ),
    ) {
        mutableStateMapOf<Int, TriState>()
    }
    fun stateAt(index: Int, item: T): TriState {
        return changes[index] ?: when (item) {
            in initialChecked -> TriState.ENABLED_IS
            in initialInversed -> TriState.ENABLED_NOT
            else -> TriState.DISABLED
        }
    }
    val states = items.mapIndexed(::stateAt)
    if (items.isEmpty()) return
    val confirm = {
        val included = items.mapIndexedNotNull { index, category ->
            if (states[index] == TriState.ENABLED_IS) category else null
        }
        val excluded = items.mapIndexedNotNull { index, category ->
            if (states[index] == TriState.ENABLED_NOT) category else null
        }
        onValueChanged(included, excluded)
    }
    if (LocalNewSettingsLook.current) {
        ThreeStateSheet(
            title = title,
            message = message,
            items = items,
            states = states,
            itemLabel = itemLabel,
            onToggle = { index -> changes[index] = states[index].next() },
            onConfirm = confirm,
            onDismissRequest = onDismissRequest,
        )
        return
    }
    AlertDialog(
        onDismissRequest = onDismissRequest,
        title = { Text(text = title) },
        text = {
            Column {
                if (message != null) {
                    Text(
                        text = message,
                        modifier = Modifier.padding(bottom = 8.dp),
                    )
                }

                Box {
                    val listState = rememberLazyListState()
                    LazyColumn(state = listState) {
                        itemsIndexed(items = items) { index, item ->
                            val state = states[index]
                            Row(
                                modifier = Modifier
                                    .clip(MaterialTheme.shapes.small)
                                    .clickable {
                                        changes[index] = state.next()
                                    }
                                    .defaultMinSize(minHeight = 48.dp)
                                    .fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(
                                    modifier = Modifier.padding(end = 20.dp),
                                    imageVector = when (state) {
                                        TriState.DISABLED -> Icons.Rounded.CheckBoxOutlineBlank
                                        TriState.ENABLED_IS -> Icons.Rounded.CheckBox
                                        TriState.ENABLED_NOT -> Icons.Rounded.DisabledByDefault
                                    },
                                    tint = if (state == TriState.DISABLED) {
                                        LocalContentColor.current
                                    } else {
                                        MaterialTheme.colorScheme.primary
                                    },
                                    contentDescription = stringResource(MR.strings.disabled),
                                )
                                Text(text = itemLabel(item))
                            }
                        }
                    }

                    if (listState.canScrollBackward) HorizontalDivider(modifier = Modifier.align(Alignment.TopCenter))
                    if (listState.canScrollForward) HorizontalDivider(modifier = Modifier.align(Alignment.BottomCenter))
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismissRequest) {
                Text(text = stringResource(MR.strings.action_cancel))
            }
        },
        confirmButton = {
            TextButton(
                onClick = confirm,
            ) {
                Text(text = stringResource(MR.strings.action_ok))
            }
        },
    )
}
