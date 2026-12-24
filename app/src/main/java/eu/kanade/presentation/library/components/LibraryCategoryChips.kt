package eu.kanade.presentation.library.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import eu.kanade.domain.ui.model.AppTheme
import eu.kanade.presentation.theme.TachiyomiPreviewTheme
import eu.kanade.presentation.theme.pairedColorOrNull

@Immutable
data class LibraryCategoryChip(val name: String, val count: Int?)

@Composable
fun LibraryCategoryChips(
    chips: List<LibraryCategoryChip>,
    selectedIndex: Int,
    onClick: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .horizontalScroll(rememberScrollState())
            .padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        chips.forEachIndexed { index, chip ->
            CategoryChip(chip = chip, selected = index == selectedIndex, onClick = { onClick(index) })
        }
    }
}

@Composable
private fun CategoryChip(chip: LibraryCategoryChip, selected: Boolean, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val label = chip.count?.let { "${chip.name} ($it)" } ?: chip.name
    Surface(
        modifier = Modifier
            .height(36.dp)
            .selectable(selected = selected, role = Role.Tab, onClick = onClick),
        shape = RoundedCornerShape(8.dp),
        color = if (selected) colors.primaryContainer else colors.surface,
        border = BorderStroke(1.dp, if (selected) colors.primary else colors.outlineVariant),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (selected) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .background(
                            color = pairedColorOrNull(colors.primaryContainer, colors.onPrimaryContainer)
                                ?: colors.primary,
                            shape = CircleShape,
                        ),
                )
            }
            Text(
                text = label,
                color = if (selected) colors.onPrimaryContainer else colors.onSurfaceVariant,
                fontSize = 13.sp,
                lineHeight = 18.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
            )
        }
    }
}

@BoardWidthPreview
@Composable
private fun LibraryCategoryChipsPreview() = CategoryChipsPreview(AppTheme.DEFAULT)

@BoardWidthPreview
@Composable
private fun LibraryCategoryChipsDoomPreview() = CategoryChipsPreview(AppTheme.DOOM)

@BoardWidthPreview
@Composable
private fun LibraryCategoryChipsMatrixPreview() = CategoryChipsPreview(AppTheme.MATRIX)

@Composable
private fun CategoryChipsPreview(appTheme: AppTheme) {
    TachiyomiPreviewTheme(appTheme = appTheme) {
        Surface {
            LibraryCategoryChips(
                chips = listOf(
                    LibraryCategoryChip("Default", 30),
                    LibraryCategoryChip("Favorites", 12),
                    LibraryCategoryChip("Weekly", null),
                ),
                selectedIndex = 1,
                onClick = {},
            )
        }
    }
}
