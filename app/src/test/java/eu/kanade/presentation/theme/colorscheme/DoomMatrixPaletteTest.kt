package eu.kanade.presentation.theme.colorscheme

import android.content.Context
import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import eu.kanade.domain.ui.UiPreferences
import eu.kanade.presentation.theme.resolveBaseColorScheme
import io.mockk.mockk
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import java.util.Locale

private const val TEXT = 4.5
private const val BORDER = 3.0

private val PureBlackRoles = mapOf(
    "background" to Color.Black,
    "surface" to Color.Black,
    "onBackground" to Color.White,
    "onSurface" to Color.White,
    "surfaceVariant" to Color(0xFF0C0C0C),
    "surfaceContainerLowest" to Color(0xFF0C0C0C),
    "surfaceContainerLow" to Color(0xFF0C0C0C),
    "surfaceContainer" to Color(0xFF0C0C0C),
    "surfaceContainerHigh" to Color(0xFF131313),
    "surfaceContainerHighest" to Color(0xFF1B1B1B),
)

class DoomMatrixPaletteTest {

    private val context: Context = mockk(relaxed = true)

    @Test
    fun `each palette has the 36 approved roles`() {
        ApprovedPalette.entries.forEach { palette ->
            assertEquals(palette.colors(), scheme(palette).rolesByName(), palette.name)
        }
    }

    @Test
    fun `text and accents are readable on every surface`() {
        val failures = ApprovedPalette.entries.flatMap { palette ->
            val scheme = scheme(palette)
            surfaces(scheme).flatMap { (surfaceName, surface) ->
                val texts = mapOf(
                    "onSurface" to scheme.onSurface,
                    "onBackground" to scheme.onBackground,
                    "onSurfaceVariant" to scheme.onSurfaceVariant,
                    "primary" to scheme.primary,
                    "tertiary" to scheme.tertiary,
                    "error" to scheme.error,
                ).mapNotNull { (name, color) -> miss("$palette $name on $surfaceName", surface, color, TEXT) }
                texts + listOfNotNull(miss("$palette outline on $surfaceName", surface, scheme.outline, BORDER))
            }
        }

        assertEquals(emptyList<String>(), failures)
    }

    @Test
    fun `each on color is readable on its fill`() {
        val failures = ApprovedPalette.entries.flatMap { palette ->
            val s = scheme(palette)
            listOfNotNull(
                miss("$palette onPrimary", s.primary, s.onPrimary, TEXT),
                miss("$palette onSecondary", s.secondary, s.onSecondary, TEXT),
                miss("$palette onTertiary", s.tertiary, s.onTertiary, TEXT),
                miss("$palette onError", s.error, s.onError, TEXT),
                miss("$palette onPrimaryContainer", s.primaryContainer, s.onPrimaryContainer, TEXT),
                miss("$palette onSecondaryContainer", s.secondaryContainer, s.onSecondaryContainer, TEXT),
                miss("$palette onTertiaryContainer", s.tertiaryContainer, s.onTertiaryContainer, TEXT),
                miss("$palette onErrorContainer", s.errorContainer, s.onErrorContainer, TEXT),
                miss("$palette inverseOnSurface", s.inverseSurface, s.inverseOnSurface, TEXT),
                miss("$palette inversePrimary", s.inverseSurface, s.inversePrimary, TEXT),
            )
        }

        assertEquals(emptyList<String>(), failures)
    }

    @Test
    fun `the selected progress bar is visible on its track`() {
        val failures = ApprovedPalette.entries.mapNotNull { palette ->
            val s = scheme(palette)
            val track = s.onSecondaryContainer.copy(alpha = 0.3f).compositeOver(s.secondaryContainer)
            miss("$palette bar", track, s.onSecondaryContainer, BORDER)
        }

        assertEquals(emptyList<String>(), failures)
    }

    @Test
    fun `delete text is readable`() {
        val failures = ApprovedPalette.entries.flatMap { palette ->
            val s = scheme(palette)
            val text = s.error.copy(alpha = 0.6f).compositeOver(s.onSurface)
            mapOf("surface" to s.surface, "surfaceContainer" to s.surfaceContainer).mapNotNull { (name, base) ->
                val fill = s.error.copy(alpha = 0.17f).compositeOver(base)
                miss("$palette delete on $name", fill, text, TEXT)
            }
        }

        assertEquals(emptyList<String>(), failures)
    }

    @Test
    fun `pure black changes only its own roles`() {
        listOf(ApprovedPalette.DOOM_DARK, ApprovedPalette.MATRIX_DARK).forEach { palette ->
            assertEquals(
                palette.colors() + PureBlackRoles,
                scheme(palette, isAmoled = true).rolesByName(),
                palette.name,
            )
        }
    }

    @Test
    fun `accents and quiet text are readable in pure black`() {
        val failures = listOf(ApprovedPalette.DOOM_DARK, ApprovedPalette.MATRIX_DARK).flatMap { palette ->
            val s = scheme(palette, isAmoled = true)
            val surfaces = mapOf(
                "black" to Color.Black,
                "0C" to Color(0xFF0C0C0C),
                "13" to Color(0xFF131313),
                "1B" to Color(0xFF1B1B1B),
                "surfaceDim" to s.surfaceDim,
                "surfaceBright" to s.surfaceBright,
            )
            surfaces.flatMap { (surfaceName, surface) ->
                mapOf(
                    "primary" to s.primary,
                    "tertiary" to s.tertiary,
                    "error" to s.error,
                    "onSurfaceVariant" to s.onSurfaceVariant,
                ).mapNotNull { (name, color) -> miss("$palette $name on $surfaceName", surface, color, TEXT) }
            }
        }

        assertEquals(emptyList<String>(), failures)
    }

    @Test
    fun `pure black does not change light mode`() {
        listOf(ApprovedPalette.DOOM_LIGHT, ApprovedPalette.MATRIX_LIGHT).forEach { palette ->
            assertEquals(palette.colors(), scheme(palette, isAmoled = true).rolesByName(), palette.name)
        }
    }

    private fun scheme(palette: ApprovedPalette, isAmoled: Boolean = false): ColorScheme =
        resolveBaseColorScheme(palette.theme, UiPreferences.CUSTOM_THEME_ACCENT_SEED_UNSET, context)
            .getColorScheme(palette.isDark, isAmoled)

    private fun ApprovedPalette.colors(): Map<String, Color> = roles.mapValues { Color(it.value) }

    private fun surfaces(scheme: ColorScheme): Map<String, Color> = mapOf(
        "background" to scheme.background,
        "surface" to scheme.surface,
        "surfaceVariant" to scheme.surfaceVariant,
        "surfaceDim" to scheme.surfaceDim,
        "surfaceBright" to scheme.surfaceBright,
        "surfaceContainerLowest" to scheme.surfaceContainerLowest,
        "surfaceContainerLow" to scheme.surfaceContainerLow,
        "surfaceContainer" to scheme.surfaceContainer,
        "surfaceContainerHigh" to scheme.surfaceContainerHigh,
        "surfaceContainerHighest" to scheme.surfaceContainerHighest,
    )

    private fun miss(name: String, fill: Color, color: Color, minimum: Double): String? {
        val ratio = contrastRatio(fill, color.compositeOver(fill))
        return "$name ${"%.2f".format(Locale.ROOT, ratio)}".takeIf { ratio < minimum }
    }
}
