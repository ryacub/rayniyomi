package eu.kanade.presentation.theme.cover

import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.core.graphics.ColorUtils
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin

class StrongestHuePaletteTest {
    @Test
    fun `strongest chromatic bin wins over larger dull cover area`() {
        val pixels = List(60) { 0xFF5B493F.toInt() } + List(40) { oklch(0.62, 0.2, 240f) }

        assertTrue(angleDistance(StrongestHuePalette.strongestHue(pixels)!!, 240f) < 2f)
    }

    @Test
    fun `hue selection excludes exact limits and wraps around zero`() {
        assertEquals(null, StrongestHuePalette.strongestHue(listOf(oklch(0.6, 0.05, 2f))))
        assertEquals(null, StrongestHuePalette.strongestHue(listOf(oklch(0.25, 0.2, 2f))))
        assertEquals(null, StrongestHuePalette.strongestHue(listOf(oklch(0.93, 0.2, 2f))))
        assertEquals(null, StrongestHuePalette.strongestHue(listOf(oklch(0.6, 0.2, 2f).andAlpha(127))))

        val aroundZero = listOf(oklch(0.6, 0.2, 2f), oklch(0.6, 0.2, 358f))
        assertTrue(angleDistance(StrongestHuePalette.strongestHue(aroundZero)!!, 0f) < 2f)
    }

    @Test
    fun `equal bin sums select the lower bin and weak winning share returns no hue`() {
        val equalBins = listOf(oklch(0.6, 0.2, 5f), oklch(0.6, 0.2, 185f))
        assertTrue(angleDistance(StrongestHuePalette.strongestHue(equalBins)!!, 5f) < 2f)

        val weak = List(80) { 0xFF777777.toInt() } + oklch(0.6, 0.1, 120f)
        val strong = List(80) { 0xFF777777.toInt() } + oklch(0.6, 0.2, 120f)
        assertEquals(null, StrongestHuePalette.strongestHue(weak))
        assertTrue(StrongestHuePalette.strongestHue(strong) != null)
        assertEquals(null, StrongestHuePalette.strongestHue(listOf(0xFF777777.toInt(), 0x7FFF0000)))
    }

    @Test
    fun `all hues keep palette colors inside contrast floors in each mode`() {
        for (hue in 0..359) {
            for (mode in listOf(Mode(false, false), Mode(true, false), Mode(true, true), Mode(false, true))) {
                val scheme = StrongestHuePalette.colorScheme(hue.toFloat(), mode.dark, mode.amoled, lightColorScheme())
                val surfaces = listOf(
                    scheme.background,
                    scheme.surfaceContainerLowest,
                    scheme.surfaceContainerLow,
                    scheme.surfaceContainer,
                    scheme.surfaceContainerHigh,
                    scheme.surfaceContainerHighest,
                )
                assertTrue(surfaces.all { ColorUtils.calculateContrast(scheme.onSurface.toArgb(), it.toArgb()) >= 4.5 })
                assertTrue(surfaces.all { ColorUtils.calculateContrast(scheme.onSurfaceVariant.toArgb(), it.toArgb()) >= 4.5 })
                assertTrue(surfaces.all { ColorUtils.calculateContrast(scheme.primary.toArgb(), it.toArgb()) >= 4.5 })
                assertTrue(ColorUtils.calculateContrast(scheme.onPrimary.toArgb(), scheme.primary.toArgb()) >= 4.5)
                assertTrue(ColorUtils.calculateContrast(scheme.onPrimaryContainer.toArgb(), scheme.primaryContainer.toArgb()) >= 4.5)
                assertTrue(ColorUtils.calculateContrast(scheme.outline.toArgb(), scheme.background.toArgb()) >= 3.0)
                assertTrue(scheme.primary.red in 0f..1f && scheme.primary.green in 0f..1f && scheme.primary.blue in 0f..1f)
            }
        }
    }

    @Test
    fun `AMOLED uses black paper and fixed dark containers`() {
        val scheme = StrongestHuePalette.colorScheme(220f, isDark = true, amoled = true, lightColorScheme())

        assertEquals(Color.Black, scheme.background)
        assertEquals(Color.Black, scheme.surface)
        assertEquals(Color(0xFF0C0C0C), scheme.surfaceContainer)
        assertFalse(scheme.primary == lightColorScheme().primary)
    }

    private data class Mode(val dark: Boolean, val amoled: Boolean)

    private fun angleDistance(first: Float, second: Float): Float = abs((first - second + 540f) % 360f - 180f)

    private fun Color.andAlpha(alpha: Int): Int = copy(alpha = alpha / 255f).toArgb()

    private fun oklch(lightness: Double, chroma: Double, hue: Float): Int {
        val radians = Math.toRadians(hue.toDouble())
        val a = chroma * cos(radians)
        val b = chroma * sin(radians)
        val l = lightness + 0.3963377774 * a + 0.2158037573 * b
        val m = lightness - 0.1055613458 * a - 0.0638541728 * b
        val s = lightness - 0.0894841775 * a - 1.2914855480 * b
        val red = 4.0767416621 * l.pow(3) - 3.3077115913 * m.pow(3) + 0.2309699292 * s.pow(3)
        val green = -1.2684380046 * l.pow(3) + 2.6097574011 * m.pow(3) - 0.3413193965 * s.pow(3)
        val blue = -0.0041960863 * l.pow(3) - 0.7034186147 * m.pow(3) + 1.7076147010 * s.pow(3)
        return Color(srgb(red), srgb(green), srgb(blue)).toArgb()
    }

    private fun srgb(linear: Double): Float {
        val encoded = if (linear <= 0.0031308) linear * 12.92 else 1.055 * linear.pow(1.0 / 2.4) - 0.055
        return encoded.coerceIn(0.0, 1.0).toFloat()
    }
}
