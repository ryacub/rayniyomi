package eu.kanade.presentation.theme.cover

import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.core.graphics.ColorUtils
import kotlin.math.atan2
import kotlin.math.cbrt
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

internal object StrongestHuePalette {
    private const val BIN_COUNT = 18
    private const val MIN_CHROMA = 0.05
    private const val MIN_LIGHTNESS = 0.25
    private const val MAX_LIGHTNESS = 0.93
    private const val MIN_BIN_SHARE = 0.0005

    internal data class OklabPixel(val lightness: Double, val a: Double, val b: Double, val alpha: Int = 255)

    fun strongestHue(pixels: Iterable<Int>): Float? = strongestHueFromOklab(
        pixels.map { pixel ->
            val lab = toOklab(Color(pixel))
            OklabPixel(lab.l, lab.a, lab.b, (pixel ushr 24) and 0xFF)
        },
    )

    internal fun strongestHueFromOklab(pixels: Iterable<OklabPixel>): Float? {
        val binA = DoubleArray(BIN_COUNT)
        val binB = DoubleArray(BIN_COUNT)
        val weights = DoubleArray(BIN_COUNT)
        var opaquePixels = 0
        for (pixel in pixels) {
            if (pixel.alpha < 128) continue
            opaquePixels++
            val chroma = sqrt(pixel.a * pixel.a + pixel.b * pixel.b)
            if (chroma <= MIN_CHROMA || pixel.lightness <= MIN_LIGHTNESS || pixel.lightness >= MAX_LIGHTNESS) continue
            val angle = (Math.toDegrees(atan2(pixel.b, pixel.a)) + 360.0) % 360.0
            val bin = (angle / 20.0).toInt().coerceIn(0, BIN_COUNT - 1)
            weights[bin] += chroma.pow(1.5)
            binA[bin] += pixel.a
            binB[bin] += pixel.b
        }
        val winningBin = weights.indices.maxByOrNull { weights[it] } ?: return null
        if (weights[winningBin] / opaquePixels.coerceAtLeast(1) <= MIN_BIN_SHARE) return null
        return ((Math.toDegrees(atan2(binB[winningBin], binA[winningBin])) + 360.0) % 360.0).toFloat()
    }

    fun colorScheme(hue: Float, isDark: Boolean, amoled: Boolean, app: ColorScheme): ColorScheme {
        val dark = isDark
        val paper = oklch(if (dark) 0.205 else 0.965, if (dark) 0.03 else 0.02, hue)
        val text = oklch(if (dark) 0.95 else 0.24, if (dark) 0.012 else 0.03, hue)
        val softText = oklch(if (dark) 0.82 else 0.42, if (dark) 0.035 else 0.05, hue)
        val primary = oklch(if (dark) 0.82 else 0.48, if (dark) 0.12 else 0.15, hue)
        val textOnPrimary = oklch(if (dark) 0.24 else 1.0, if (dark) 0.06 else 0.0, hue)
        val selected = oklch(if (dark) 0.42 else 0.89, if (dark) 0.10 else 0.06, hue)
        val textOnSelected = oklch(if (dark) 0.94 else 0.27, if (dark) 0.04 else 0.08, hue)
        val containerLowest = oklch(if (dark) 0.175 else 0.985, if (dark) 0.025 else 0.01, hue)
        val containerLow = oklch(if (dark) 0.225 else 0.95, if (dark) 0.03 else 0.02, hue)
        val container = oklch(if (dark) 0.24 else 0.935, if (dark) 0.03 else 0.022, hue)
        val containerHigh = oklch(if (dark) 0.285 else 0.915, if (dark) 0.035 else 0.035, hue)
        val containerHighest = oklch(if (dark) 0.31 else 0.90, if (dark) 0.035 else 0.03, hue)
        val outline = oklch(0.58, if (dark) 0.04 else 0.05, hue)
        val softOutline = oklch(if (dark) 0.38 else 0.82, 0.03, hue)
        val paperColor = if (amoled && dark) Color.Black else paper
        val lowestSurface = if (amoled && dark) Color(0xFF0C0C0C) else containerLowest
        val lowSurface = if (amoled && dark) Color(0xFF0C0C0C) else containerLow
        val normalSurface = if (amoled && dark) Color(0xFF0C0C0C) else container
        val highSurface = if (amoled && dark) oklch(0.21, 0.035, hue) else containerHigh
        val highestSurface = if (amoled && dark) oklch(0.24, 0.035, hue) else containerHighest
        val surfaces = listOf(paperColor, lowestSurface, lowSurface, normalSurface, highSurface, highestSurface)
        val readableText = ensureReadableAcross(text, surfaces)
        val readableSoftText = ensureReadableAcross(softText, surfaces)
        val readablePrimary = ensureReadableAcross(primary, surfaces)
        val readableOnPrimary = ensureReadableAcross(textOnPrimary, listOf(readablePrimary))
        val readableOnSelected = ensureReadableAcross(textOnSelected, listOf(selected))
        val readableOutline = if (ColorUtils.calculateContrast(outline.toArgb(), paperColor.toArgb()) >=
            3.0
        ) {
            outline
        } else {
            readableSoftText
        }
        val errorNeedsCorrection = surfaces.any { ColorUtils.calculateContrast(app.error.toArgb(), it.toArgb()) < 4.5 }
        val error = if (!errorNeedsCorrection) {
            app.error
        } else if (dark) {
            Color(0xFFFFB4AB)
        } else {
            Color(0xFFBA1A1A)
        }
        val onError = if (!errorNeedsCorrection) {
            app.onError
        } else if (dark) {
            Color(0xFF690005)
        } else {
            Color.White
        }

        return app.copy(
            primary = readablePrimary,
            onPrimary = readableOnPrimary,
            primaryContainer = selected,
            onPrimaryContainer = readableOnSelected,
            secondary = readablePrimary,
            onSecondary = readableOnPrimary,
            secondaryContainer = selected,
            onSecondaryContainer = readableOnSelected,
            tertiary = readablePrimary,
            onTertiary = readableOnPrimary,
            tertiaryContainer = selected,
            onTertiaryContainer = readableOnSelected,
            background = paperColor,
            onBackground = readableText,
            surface = paperColor,
            onSurface = readableText,
            surfaceVariant = highestSurface,
            onSurfaceVariant = readableSoftText,
            surfaceContainerLowest = lowestSurface,
            surfaceContainerLow = lowSurface,
            surfaceContainer = normalSurface,
            surfaceContainerHigh = highSurface,
            surfaceContainerHighest = highestSurface,
            outline = readableOutline,
            outlineVariant = softOutline,
            surfaceTint = readablePrimary,
            error = error,
            onError = onError,
        )
    }

    internal fun ensureReadableAcross(foreground: Color, backgrounds: List<Color>, minimum: Double = 4.5): Color {
        if (backgrounds.all {
                ColorUtils.calculateContrast(foreground.toArgb(), it.toArgb()) >= minimum
            }
        ) {
            return foreground
        }
        val worstBackground = backgrounds.minBy { ColorUtils.calculateContrast(foreground.toArgb(), it.toArgb()) }
        val corrected = CoverThemeColorUtils.ensureReadable(foreground, worstBackground)
        if (backgrounds.all {
                ColorUtils.calculateContrast(corrected.toArgb(), it.toArgb()) >= minimum
            }
        ) {
            return corrected
        }
        val black = Color.Black
        val white = Color.White
        val blackFloor = backgrounds.minOf { ColorUtils.calculateContrast(black.toArgb(), it.toArgb()) }
        val whiteFloor = backgrounds.minOf { ColorUtils.calculateContrast(white.toArgb(), it.toArgb()) }
        return if (whiteFloor >= blackFloor) white else black
    }

    private fun oklch(lightness: Double, chroma: Double, hue: Float): Color {
        var currentChroma = chroma
        while (currentChroma >= 0.0) {
            val radians = Math.toRadians(hue.toDouble())
            val color = fromOklab(lightness, currentChroma * cos(radians), currentChroma * sin(radians))
            if (color != null) return color
            currentChroma -= 0.004
        }
        return fromOklab(lightness, 0.0, 0.0) ?: Color.Black
    }

    private data class Lab(val l: Double, val a: Double, val b: Double)

    private fun toOklab(color: Color): Lab {
        val red = srgbToLinear(color.red.toDouble())
        val green = srgbToLinear(color.green.toDouble())
        val blue = srgbToLinear(color.blue.toDouble())
        val l = cbrt(0.4122214708 * red + 0.5363325363 * green + 0.0514459929 * blue)
        val m = cbrt(0.2119034982 * red + 0.6806995451 * green + 0.1073969566 * blue)
        val s = cbrt(0.0883024619 * red + 0.2817188376 * green + 0.6299787005 * blue)
        return Lab(
            0.2104542553 * l + 0.7936177850 * m - 0.0040720468 * s,
            1.9779984951 * l - 2.4285922050 * m + 0.4505937099 * s,
            0.0259040371 * l + 0.7827717662 * m - 0.8086757660 * s,
        )
    }

    private fun fromOklab(lightness: Double, a: Double, b: Double): Color? {
        val l = lightness + 0.3963377774 * a + 0.2158037573 * b
        val m = lightness - 0.1055613458 * a - 0.0638541728 * b
        val s = lightness - 0.0894841775 * a - 1.2914855480 * b
        val red = 4.0767416621 * l.pow(3) - 3.3077115913 * m.pow(3) + 0.2309699292 * s.pow(3)
        val green = -1.2684380046 * l.pow(3) + 2.6097574011 * m.pow(3) - 0.3413193965 * s.pow(3)
        val blue = -0.0041960863 * l.pow(3) - 0.7034186147 * m.pow(3) + 1.7076147010 * s.pow(3)
        if (red !in 0.0..1.0 || green !in 0.0..1.0 || blue !in 0.0..1.0) return null
        return Color(
            srgbFromLinear(red).toFloat(),
            srgbFromLinear(green).toFloat(),
            srgbFromLinear(blue).toFloat(),
            1f,
        )
    }

    private fun srgbToLinear(value: Double): Double = if (value <=
        0.04045
    ) {
        value / 12.92
    } else {
        ((value + 0.055) / 1.055).pow(2.4)
    }

    private fun srgbFromLinear(value: Double): Double = if (value <=
        0.0031308
    ) {
        value * 12.92
    } else {
        1.055 * value.pow(1.0 / 2.4) - 0.055
    }
}
