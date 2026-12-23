package eu.kanade.presentation.components

import androidx.compose.material3.ColorScheme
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

    @Test
    fun `the track is darker than the sheet or has a border`() {
        for ((schemeName, base) in schemes) {
            for ((variantName, scheme, isDark) in variantsOf(base)) {
                val sheet = scheme.surfaceContainer
                val track = filterTrack(sheet, scheme, isDark)
                val message = "$schemeName/$variantName sheet=${sheet.luminance()} track=${track.color.luminance()}"
                if (track.bordered) {
                    check(sheet.luminance() < 0.005f) { "bordered but sheet is not near black: $message" }
                } else {
                    check(track.color.luminance() < sheet.luminance()) { "track is not darker: $message" }
                    check(sheet.luminance() >= 0.005f) { "near-black sheet must be bordered: $message" }
                }
            }
        }
    }

    @Test
    fun `words meet 4_5 to 1 on the sheet and on the track`() {
        for ((schemeName, base) in schemes) {
            for ((variantName, scheme, isDark) in variantsOf(base)) {
                val sheet = scheme.surfaceContainer
                val trackColor = filterTrack(sheet, scheme, isDark).color
                val onSheet = contrastRatio(scheme.onSurface, sheet)
                check(onSheet >= 4.5f) {
                    "$schemeName/$variantName onSurface on sheet is $onSheet to 1"
                }
                val variantOnSheet = contrastRatio(scheme.onSurfaceVariant, sheet)
                check(variantOnSheet >= 4.5f) {
                    "$schemeName/$variantName onSurfaceVariant on sheet is $variantOnSheet to 1"
                }
                val variantOnTrack = contrastRatio(scheme.onSurfaceVariant, trackColor)
                check(variantOnTrack >= 4.5f) {
                    "$schemeName/$variantName onSurfaceVariant on track is $variantOnTrack to 1"
                }
            }
        }
    }

    @Test
    fun `the picked word meets 4_5 to 1 on the key in the default theme`() {
        for ((variantName, scheme, _) in variantsOf(TachiyomiColorScheme)) {
            val ratio = contrastRatio(scheme.onSecondaryContainer, scheme.secondaryContainer)
            check(ratio >= 4.5f) { "Tachiyomi/$variantName picked word is $ratio to 1" }
        }
    }
}
