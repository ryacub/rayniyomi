package eu.kanade.presentation.components

import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.FilterList
import androidx.compose.material.icons.outlined.SwapVert
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import tachiyomi.i18n.MR
import tachiyomi.i18n.aniyomi.AYMR
import tachiyomi.presentation.core.components.material.DISABLED_ALPHA
import tachiyomi.presentation.core.i18n.pluralStringResource
import tachiyomi.presentation.core.i18n.stringResource

private val ToolPillPadding = 12.dp
private val ToolPillIconSize = 18.dp
private val ToolPillGap = 6.dp

@Composable
internal fun SortAndFilterButtons(
    sortLabel: String,
    activeFilterCount: Int,
    onClickSort: () -> Unit,
    onClickFilter: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val filterText = if (activeFilterCount == 0) {
        stringResource(MR.strings.action_filter)
    } else {
        stringResource(MR.strings.library_filter_count, activeFilterCount)
    }
    BoxWithConstraints(modifier) {
        val sortPillWidth = constraints.maxWidth
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.Center,
        ) {
            ToolPill(
                label = sortPillLabel(sortLabel, sortPillWidth),
                spokenLabel = stringResource(AYMR.strings.all_sort_prefix, sortLabel),
                enabled = enabled,
                icon = {
                    Icon(Icons.Outlined.SwapVert, contentDescription = null, Modifier.size(ToolPillIconSize))
                },
                onClick = onClickSort,
            )
            ToolPill(
                label = filterText,
                spokenLabel = if (activeFilterCount == 0) {
                    stringResource(MR.strings.action_filter)
                } else {
                    pluralStringResource(
                        MR.plurals.library_filter_active_count,
                        activeFilterCount,
                        activeFilterCount,
                    )
                },
                selected = activeFilterCount > 0,
                enabled = enabled,
                icon = {
                    Icon(Icons.Outlined.FilterList, contentDescription = null, Modifier.size(ToolPillIconSize))
                },
                onClick = onClickFilter,
            )
        }
    }
}

/** "Sort: name" when the whole button fits in [maxWidth] pixels, else only the name. */
@Composable
private fun sortPillLabel(name: String, maxWidth: Int): String {
    val full = stringResource(AYMR.strings.all_sort_prefix, name)
    val textWidth = rememberTextMeasurer().measure(
        text = full,
        style = MaterialTheme.typography.labelLarge,
        softWrap = false,
        maxLines = 1,
    ).size.width
    val width = with(LocalDensity.current) {
        ToolPillPadding.roundToPx() * 2 + ToolPillIconSize.roundToPx() + ToolPillGap.roundToPx() + textWidth
    }
    return if (width <= maxWidth) full else name
}

@Composable
private fun ToolPill(
    label: String,
    spokenLabel: String,
    selected: Boolean = false,
    enabled: Boolean = true,
    icon: @Composable () -> Unit,
    onClick: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    Box(
        modifier = Modifier
            .heightIn(min = 48.dp)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .focusRing(CircleShape)
            .semantics { contentDescription = spokenLabel },
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            modifier = Modifier
                .heightIn(min = 36.dp)
                .then(if (enabled) Modifier else Modifier.alpha(DISABLED_ALPHA))
                .then(if (selected) Modifier else Modifier.border(1.dp, colors.outline, CircleShape)),
            shape = CircleShape,
            color = if (selected) colors.secondaryContainer else colors.surface,
            contentColor = if (selected) colors.onSecondaryContainer else colors.onSurface,
        ) {
            Row(
                modifier = Modifier.padding(horizontal = ToolPillPadding),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(ToolPillGap),
            ) {
                icon()
                Text(label, style = MaterialTheme.typography.labelLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

internal fun Modifier.toolsRowSoftEdge(color: Color, visible: () -> Boolean): Modifier =
    drawWithContent {
        drawContent()
        if (visible()) {
            drawRect(
                brush = Brush.verticalGradient(
                    colors = listOf(color, Color.Transparent),
                    startY = size.height,
                    endY = size.height + 20.dp.toPx(),
                ),
                topLeft = Offset(0f, size.height),
                size = Size(size.width, 20.dp.toPx()),
            )
        }
    }
