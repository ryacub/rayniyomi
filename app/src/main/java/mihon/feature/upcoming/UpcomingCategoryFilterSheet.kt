package mihon.feature.upcoming

import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import eu.kanade.presentation.components.SettingsSheet
import eu.kanade.presentation.library.components.LibrarySettingsHint
import eu.kanade.presentation.updates.UpdatesCategoryFilterContent
import tachiyomi.domain.category.model.Category
import tachiyomi.i18n.MR
import tachiyomi.i18n.aniyomi.AYMR
import tachiyomi.presentation.core.i18n.stringResource

/** The Upcoming category filter in the shared sheet frame, used by the anime and manga Upcoming screens. */
@Composable
fun UpcomingCategoryFilterSheet(
    categories: List<Category>,
    included: Set<String>,
    excluded: Set<String>,
    detailsText: String,
    onCycleCategory: (Category) -> Unit,
    onReset: () -> Unit,
    onDismissRequest: () -> Unit,
) {
    SettingsSheet(
        onDismissRequest = onDismissRequest,
        title = stringResource(MR.strings.categories),
        trailing = {
            TextButton(onClick = onReset) {
                Text(stringResource(MR.strings.action_reset))
            }
        },
    ) {
        LibrarySettingsHint(text = stringResource(AYMR.strings.library_filter_hint))
        UpdatesCategoryFilterContent(
            categories = categories,
            included = included,
            excluded = excluded,
            detailsText = detailsText,
            onCycleCategory = onCycleCategory,
            showTitle = false,
        )
    }
}
