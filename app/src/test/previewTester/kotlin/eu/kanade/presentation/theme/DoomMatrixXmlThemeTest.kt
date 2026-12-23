package eu.kanade.presentation.theme

import android.app.Application
import android.content.res.Configuration
import android.view.ContextThemeWrapper
import androidx.test.core.app.ApplicationProvider
import eu.kanade.presentation.theme.colorscheme.ApprovedPalette
import eu.kanade.tachiyomi.R
import eu.kanade.tachiyomi.ui.base.delegate.ThemingDelegate
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [34])
class DoomMatrixXmlThemeTest {

    private val context: Application = ApplicationProvider.getApplicationContext()

    private val attributes = mapOf(
        "primary" to R.attr.colorPrimary,
        "onPrimary" to R.attr.colorOnPrimary,
        "primaryContainer" to R.attr.colorPrimaryContainer,
        "onPrimaryContainer" to R.attr.colorOnPrimaryContainer,
        "inversePrimary" to R.attr.colorPrimaryInverse,
        "secondary" to R.attr.colorSecondary,
        "onSecondary" to R.attr.colorOnSecondary,
        "secondaryContainer" to R.attr.colorSecondaryContainer,
        "onSecondaryContainer" to R.attr.colorOnSecondaryContainer,
        "tertiary" to R.attr.colorTertiary,
        "onTertiary" to R.attr.colorOnTertiary,
        "tertiaryContainer" to R.attr.colorTertiaryContainer,
        "onTertiaryContainer" to R.attr.colorOnTertiaryContainer,
        "background" to android.R.attr.colorBackground,
        "onBackground" to R.attr.colorOnBackground,
        "surface" to R.attr.colorSurface,
        "onSurface" to R.attr.colorOnSurface,
        "surfaceVariant" to R.attr.colorSurfaceVariant,
        "onSurfaceVariant" to R.attr.colorOnSurfaceVariant,
        "surfaceTint" to R.attr.elevationOverlayColor,
        "inverseSurface" to R.attr.colorSurfaceInverse,
        "inverseOnSurface" to R.attr.colorOnSurfaceInverse,
        "error" to R.attr.colorError,
        "onError" to R.attr.colorOnError,
        "errorContainer" to R.attr.colorErrorContainer,
        "onErrorContainer" to R.attr.colorOnErrorContainer,
        "outline" to R.attr.colorOutline,
        "outlineVariant" to R.attr.colorOutlineVariant,
        "scrim" to R.attr.scrimBackground,
        "surfaceBright" to R.attr.colorSurfaceBright,
        "surfaceDim" to R.attr.colorSurfaceDim,
        "surfaceContainer" to R.attr.colorSurfaceContainer,
        "surfaceContainerHigh" to R.attr.colorSurfaceContainerHigh,
        "surfaceContainerHighest" to R.attr.colorSurfaceContainerHighest,
        "surfaceContainerLow" to R.attr.colorSurfaceContainerLow,
        "surfaceContainerLowest" to R.attr.colorSurfaceContainerLowest,
    )

    @Test
    fun `xml attributes equal the approved palettes`() {
        ApprovedPalette.entries.forEach { palette ->
            assertEquals(palette.name, palette.roles, xmlRoles(palette, isAmoled = false))
        }
    }

    @Test
    fun `the pure black overlay changes only its seven attributes`() {
        listOf(ApprovedPalette.DOOM_DARK, ApprovedPalette.MATRIX_DARK).forEach { palette ->
            val expected = palette.roles + mapOf(
                "background" to 0xFF000000,
                "surface" to 0xFF000000,
                "onBackground" to 0xFFFFFFFF,
                "onSurface" to 0xFFFFFFFF,
                "surfaceContainer" to 0xFF0C0C0C,
                "surfaceContainerHigh" to 0xFF131313,
                "surfaceContainerHighest" to 0xFF1B1B1B,
            )
            assertEquals(palette.name, expected, xmlRoles(palette, isAmoled = true))
        }
    }

    @Test
    fun `the pure black overlay does nothing in light mode`() {
        listOf(ApprovedPalette.DOOM_LIGHT, ApprovedPalette.MATRIX_LIGHT).forEach { palette ->
            assertEquals(palette.name, palette.roles, xmlRoles(palette, isAmoled = true))
        }
    }

    private fun xmlRoles(palette: ApprovedPalette, isAmoled: Boolean): Map<String, Long> {
        val configuration = Configuration(context.resources.configuration).apply {
            val night = if (palette.isDark) Configuration.UI_MODE_NIGHT_YES else Configuration.UI_MODE_NIGHT_NO
            uiMode = (uiMode and Configuration.UI_MODE_NIGHT_MASK.inv()) or night
        }
        val ids = ThemingDelegate.getThemeResIds(palette.theme, isAmoled)
        val themed = ContextThemeWrapper(context.createConfigurationContext(configuration), ids.first())
        ids.drop(1).forEach { themed.theme.applyStyle(it, true) }
        return attributes.mapValues { (_, attribute) ->
            val values = themed.theme.obtainStyledAttributes(intArrayOf(attribute))
            // An attribute that the theme does not set reads as transparent, which no palette has.
            values.getColor(0, 0).toLong().and(0xFFFFFFFF).also { values.recycle() }
        }
    }
}
