package eu.kanade.presentation.entries.components

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import eu.kanade.presentation.components.SettingsSheetBody
import eu.kanade.presentation.components.TabbedDialogPaddings
import eu.kanade.presentation.components.SettingsSheetTitleRow
import eu.kanade.presentation.components.isLargeTextSheet
import eu.kanade.presentation.library.components.librarySheetTitle
import eu.kanade.presentation.theme.TachiyomiPreviewTheme
import eu.kanade.presentation.theme.cover.CoverThemeColorUtils
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.i18n.stringResource

@Composable
internal fun EntrySheetPageColumn(
    footer: (@Composable () -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier = Modifier
            .padding(vertical = TabbedDialogPaddings.Vertical)
            .verticalScroll(rememberScrollState()),
    ) {
        content()
        footer?.invoke()
    }
}

@Composable
internal fun EntrySheetPreviewFrame(
    page: Int,
    title: String,
    onResetToDefaults: (() -> Unit)? = null,
    fontScale: Float = 1f,
    lowContrastCover: Boolean = false,
    sheetWidthDp: Int = 411,
    coverPage: (@Composable () -> Unit)? = null,
    content: @Composable (page: Int, footer: (@Composable () -> Unit)?) -> Unit,
) {
    TachiyomiPreviewTheme {
        val appScheme = MaterialTheme.colorScheme
        val isDark = isSystemInDarkTheme()
        val scheme = if (lowContrastCover) {
            val tokens = CoverThemeColorUtils.buildTokens(seed = appScheme.surfaceContainer, isDark = isDark)
            entrySheetScheme(appScheme, tokens.applyTo(appScheme), isDark)
        } else {
            appScheme
        }
        val density = LocalDensity.current
        MaterialTheme(
            colorScheme = scheme,
            typography = MaterialTheme.typography,
            shapes = MaterialTheme.shapes,
        ) {
            // The preview is 320 dp wide, so the density makes room for the width of the sheet.
            CompositionLocalProvider(
                LocalDensity provides Density(density.density * 320f / sheetWidthDp, fontScale),
            ) {
                Surface(color = MaterialTheme.colorScheme.surfaceContainer) {
                    val footer: @Composable () -> Unit = {
                        EntryOnlyForFooter(
                            title = title,
                            onSetAsDefault = {},
                            onResetToDefaults = onResetToDefaults,
                        )
                    }
                    val footerInPage = isLargeTextSheet()
                    // 78% of an 891 dp high screen, as the real sheet.
                    Column(Modifier.heightIn(max = 695.dp)) {
                        val titleRow: @Composable () -> Unit = {
                            SettingsSheetTitleRow(stringResource(librarySheetTitle(page)), null)
                        }
                        SettingsSheetBody(
                            titleRow = titleRow.takeIf { coverPage != null },
                            footer = footer.takeUnless { footerInPage },
                            coverPage = coverPage,
                            coverPageVisible = coverPage != null,
                        ) {
                            content(page, footer.takeIf { footerInPage })
                        }
                    }
                }
            }
        }
    }
}
