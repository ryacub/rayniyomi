package eu.kanade.presentation.components

import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.luminance
import eu.kanade.presentation.theme.colorscheme.BaseColorScheme
import eu.kanade.presentation.theme.colorscheme.CloudflareColorScheme
import eu.kanade.presentation.theme.colorscheme.CottoncandyColorScheme
import eu.kanade.presentation.theme.colorscheme.DoomColorScheme
import eu.kanade.presentation.theme.colorscheme.GreenAppleColorScheme
import eu.kanade.presentation.theme.colorscheme.LavenderColorScheme
import eu.kanade.presentation.theme.colorscheme.MatrixColorScheme
import eu.kanade.presentation.theme.colorscheme.MidnightDuskColorScheme
import eu.kanade.presentation.theme.colorscheme.MochaColorScheme
import eu.kanade.presentation.theme.colorscheme.MonochromeColorScheme
import eu.kanade.presentation.theme.colorscheme.NordColorScheme
import eu.kanade.presentation.theme.colorscheme.SapphireColorScheme
import eu.kanade.presentation.theme.colorscheme.StrawberryColorScheme
import eu.kanade.presentation.theme.colorscheme.TachiyomiColorScheme
import eu.kanade.presentation.theme.colorscheme.TakoColorScheme
import eu.kanade.presentation.theme.colorscheme.TealTurqoiseColorScheme
import eu.kanade.presentation.theme.colorscheme.TidalWaveColorScheme
import eu.kanade.presentation.theme.colorscheme.YinYangColorScheme
import eu.kanade.presentation.theme.colorscheme.YotsubaColorScheme
import eu.kanade.presentation.theme.colorscheme.contrastRatio
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class SettingsSheetPartsTest {

    private val schemes: List<Pair<String, BaseColorScheme>> = listOf(
        "Cloudflare" to CloudflareColorScheme,
        "Cottoncandy" to CottoncandyColorScheme,
        "Doom" to DoomColorScheme,
        "GreenApple" to GreenAppleColorScheme,
        "Lavender" to LavenderColorScheme,
        "Matrix" to MatrixColorScheme,
        "MidnightDusk" to MidnightDuskColorScheme,
        "Mocha" to MochaColorScheme,
        "Monochrome" to MonochromeColorScheme,
        "Nord" to NordColorScheme,
        "Sapphire" to SapphireColorScheme,
        "Strawberry" to StrawberryColorScheme,
        "Tachiyomi" to TachiyomiColorScheme,
        "Tako" to TakoColorScheme,
        "TealTurqoise" to TealTurqoiseColorScheme,
        "TidalWave" to TidalWaveColorScheme,
        "YinYang" to YinYangColorScheme,
        "Yotsuba" to YotsubaColorScheme,
    )

    private fun variantsOf(base: BaseColorScheme): List<Triple<String, ColorScheme, Boolean>> {
        return listOf(
            Triple("light", base.getColorScheme(isDark = false, isAmoled = false), false),
            Triple("dark", base.getColorScheme(isDark = true, isAmoled = false), true),
            Triple("amoled", base.getColorScheme(isDark = true, isAmoled = true), true),
        )
    }

    private fun failingVariants(passes: (ColorScheme, Boolean) -> Boolean): Set<String> =
        schemes.flatMap { (name, base) ->
            variantsOf(base)
                .filterNot { (_, scheme, isDark) -> passes(scheme, isDark) }
                .map { (variant, _, _) -> "$name/$variant" }
        }.toSet()

    private fun isReadable(text: Color, background: Color): Boolean =
        contrastRatio(background, text.compositeOver(background)) >= 4.5

    @Test
    fun `the track is darker than the sheet or has a border`() {
        val failing = failingVariants { scheme, isDark ->
            val sheet = scheme.surfaceContainer
            val track = filterTrack(sheet, scheme, isDark)
            if (sheet.luminance() < 0.005f) {
                track.bordered
            } else {
                !track.bordered && track.color.luminance() < sheet.luminance()
            }
        }
        assertEquals(emptySet<String>(), failing)
    }

    @Test
    fun `words meet 4_5 to 1 on the sheet and on the track`() {
        val failingDimmedWords = failingVariants { scheme, isDark ->
            val sheet = scheme.surfaceContainer
            isReadable(scheme.onSurfaceVariant, sheet) &&
                isReadable(scheme.onSurfaceVariant, filterTrack(sheet, scheme, isDark).color)
        }
        assertEquals(emptySet<String>(), failingDimmedWords)

        val failingNames = failingVariants { scheme, _ ->
            isReadable(scheme.onSurface, scheme.surfaceContainer)
        }
        assertEquals(emptySet<String>(), failingNames)
    }

    @Test
    fun `sort choices meet 4_5 to 1 in the default theme`() {
        for (isDark in listOf(false, true)) {
            val scheme = TachiyomiColorScheme.getColorScheme(isDark = isDark, isAmoled = false)
            check(isReadable(scheme.onSecondaryContainer, scheme.secondaryContainer)) { "dark=$isDark picked" }
            check(isReadable(scheme.onSurface, scheme.surfaceContainer)) { "dark=$isDark surface" }
            check(isReadable(scheme.onSurfaceVariant, scheme.surfaceContainer)) { "dark=$isDark dimmed" }
        }
    }

    @Test
    fun `the picked word meets 4_5 to 1 on the key in the default theme`() {
        for ((variantName, scheme, _) in variantsOf(TachiyomiColorScheme)) {
            check(isReadable(scheme.onSecondaryContainer, scheme.secondaryContainer)) { variantName }
        }
    }

    @Test
    fun `the checked box and its icon meet 3 to 1 except in known themes`() {
        val failing = failingVariants { scheme, _ ->
            contrastRatio(scheme.surfaceContainer, scheme.primary) >= 3.0 &&
                contrastRatio(scheme.primary, scheme.onPrimary) >= 3.0
        }
        // Cloudflare light is below 3 to 1. A theme color change is not part of the filter list.
        assertEquals(setOf("Cloudflare/light"), failing)
    }
}
