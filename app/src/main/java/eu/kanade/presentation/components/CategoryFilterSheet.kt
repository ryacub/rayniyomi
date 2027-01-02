package eu.kanade.presentation.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Label
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import eu.kanade.presentation.category.visualName
import eu.kanade.presentation.entries.components.rememberCountFormat
import eu.kanade.presentation.more.settings.components.EmptyPage
import eu.kanade.presentation.more.settings.components.EmptyPageAction
import eu.kanade.presentation.more.settings.components.LargeTextPreviewContent
import eu.kanade.presentation.more.settings.components.SheetListBody
import eu.kanade.presentation.more.settings.components.SheetTitle
import eu.kanade.presentation.theme.TachiyomiPreviewTheme
import eu.kanade.presentation.updates.filterState
import tachiyomi.core.common.preference.TriState
import tachiyomi.domain.category.model.Category
import tachiyomi.i18n.MR
import tachiyomi.i18n.aniyomi.AYMR
import tachiyomi.presentation.core.components.ScrollbarLazyColumn
import tachiyomi.presentation.core.i18n.pluralStringResource
import tachiyomi.presentation.core.i18n.stringResource

@Composable
fun CategoryFilterSheet(
    categories: List<Category>,
    included: Set<String>,
    excluded: Set<String>,
    detailsText: String,
    onCycleCategory: (Category) -> Unit,
    onReset: () -> Unit,
    onDismissRequest: () -> Unit,
) {
    SettingsSheet(onDismissRequest = onDismissRequest) {
        CategoryFilterContent(
            categories = categories,
            included = included,
            excluded = excluded,
            detailsText = detailsText,
            onCycleCategory = onCycleCategory,
            onReset = onReset,
        )
    }
}

@Composable
internal fun CategoryFilterContent(
    categories: List<Category>,
    included: Set<String>,
    excluded: Set<String>,
    detailsText: String,
    onCycleCategory: (Category) -> Unit,
    onReset: () -> Unit,
) {
    val count = categoryFilterCount(included, excluded)
    val countFormat = rememberCountFormat()
    val countText = if (count == 0) {
        stringResource(AYMR.strings.filter_sheet_all_shown)
    } else {
        pluralStringResource(AYMR.plurals.filter_sheet_filters_on, count, countFormat.format(count))
    }
    val lineText = if (count == 0) {
        pluralStringResource(AYMR.plurals.filter_sheet_categories_no_filter, categories.size)
    } else {
        pluralStringResource(
            AYMR.plurals.filter_sheet_of_categories,
            categories.size,
            countFormat.format(categories.size),
        )
    }
    SheetListBody(
        title = {
            Column {
                SheetTitle(stringResource(MR.strings.categories))
                FilterHeader(
                    count = countText,
                    line = lineText,
                    onReset = onReset,
                    resetEnabled = count > 0,
                    countMaxLines = Int.MAX_VALUE,
                )
            }
        },
        buttons = {},
        rows = {
            items(categories, key = { it.id }) { category ->
                val name = category.visualName
                SheetFilterRow(
                    icon = SheetRowIcon(Icons.AutoMirrored.Outlined.Label),
                    offName = name,
                    onName = stringResource(AYMR.strings.filter_sheet_only, name),
                    oppositeName = stringResource(AYMR.strings.filter_sheet_hide, name),
                    state = category.filterState(included, excluded),
                    onClick = { onCycleCategory(category) },
                    oppositeIcon = SheetRowIcon(Icons.AutoMirrored.Outlined.Label, crossedOut = true),
                )
            }
            item(key = "details") {
                Text(
                    text = detailsText,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp),
                )
            }
        },
    )
}

@Composable
internal fun CategoryFilterEmptyPage(
    text: String,
    onClearFilters: () -> Unit,
    modifier: Modifier = Modifier,
) {
    EmptyPage(
        icon = Icons.AutoMirrored.Outlined.Label,
        text = text,
        modifier = modifier,
        action = EmptyPageAction(
            label = stringResource(AYMR.strings.filter_sheet_clear_filters),
            onClick = onClearFilters,
        ),
    )
}

internal fun categoryFilterCount(included: Set<String>, excluded: Set<String>): Int = (included + excluded).size

@Composable
internal fun filterActionCount(filterCount: Int): AppBar.ActionCount? {
    if (filterCount == 0) return null
    return AppBar.ActionCount(
        count = filterCount,
        contentDescription = pluralStringResource(
            AYMR.plurals.filter_sheet_action_filters_on,
            filterCount,
            filterCount,
        ),
    )
}

@PreviewLightDark
@Composable
internal fun CategoryFilterSheetPreview() {
    TachiyomiPreviewTheme {
        Surface(color = MaterialTheme.colorScheme.surfaceContainer) {
            CategoryFilterContent(
                categories = previewCategories(),
                included = setOf("2"),
                excluded = setOf("3"),
                detailsText = "Updates in a hidden category never show, even if they are also in another one.",
                onCycleCategory = {},
                onReset = {},
            )
        }
    }
}

@PreviewLightDark
@Composable
internal fun CategoryFilterEmptyPagePreview() {
    TachiyomiPreviewTheme {
        Surface(color = MaterialTheme.colorScheme.surfaceContainer) {
            Column(Modifier.width(320.dp).height(400.dp)) {
                CategoryFilterEmptyPage(text = "No updates in these categories", onClearFilters = {})
            }
        }
    }
}

@Preview(name = "Light", widthDp = 320, heightDp = 640)
@Composable
internal fun CategoryFilterSheetLargeTextPreview() {
    LargeTextPreviewContent {
        TachiyomiPreviewTheme {
            Surface(color = MaterialTheme.colorScheme.surfaceContainer) {
                CategoryFilterContent(
                    categories = listOf(
                        Category(1, "A category with a really very long name of sixty letters or so", 0, 0, false),
                        Category(2, "Watching", 1, 0, false),
                    ),
                    included = setOf("1"),
                    excluded = emptySet(),
                    detailsText = "Updates in a hidden category never show.",
                    onCycleCategory = {},
                    onReset = {},
                )
            }
        }
    }
}

private fun previewCategories() = listOf(
    Category(1, "Watching", 0, 0, false),
    Category(2, "Reading", 1, 0, false),
    Category(3, "Completed", 2, 0, false),
    Category(4, "Dropped", 3, 0, false),
)
