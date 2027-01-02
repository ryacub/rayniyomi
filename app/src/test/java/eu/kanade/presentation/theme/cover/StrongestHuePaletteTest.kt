package eu.kanade.presentation.theme.cover

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.core.graphics.ColorUtils
import io.mockk.every
import io.mockk.mockkStatic
import io.mockk.unmockkStatic
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import kotlin.math.abs
import kotlin.math.cbrt
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin

class StrongestHuePaletteTest {
    @BeforeEach
    fun setUp() {
        mockkStatic(android.graphics.Color::class)
        every { android.graphics.Color.alpha(any()) } answers { firstArg<Int>() ushr 24 and 0xFF }
        every { android.graphics.Color.red(any()) } answers { firstArg<Int>() shr 16 and 0xFF }
        every { android.graphics.Color.green(any()) } answers { firstArg<Int>() shr 8 and 0xFF }
        every { android.graphics.Color.blue(any()) } answers { firstArg<Int>() and 0xFF }
        every { android.graphics.Color.rgb(any<Int>(), any<Int>(), any<Int>()) } answers {
            (0xFF shl 24) or (firstArg<Int>() shl 16) or (secondArg<Int>() shl 8) or thirdArg<Int>()
        }
    }

    @AfterEach
    fun tearDown() {
        unmockkStatic(android.graphics.Color::class)
    }

    @Test
    fun `strongest chromatic bin wins over larger dull cover area`() {
        val pixels = List(60) { sample(0.55, 0.04, 35f) } + List(40) { sample(0.62, 0.2, 240f) }

        assertTrue(angleDistance(StrongestHuePalette.strongestHueFromOklab(pixels)!!, 240f) < 2f)
    }

    @Test
    fun `RGB pixels choose a vivid blue hue over a dull brown majority`() {
        val pixels = List(60) { oklch(0.55, 0.03, 35f) } + List(40) { oklch(0.62, 0.12, 240f) }

        assertTrue(angleDistance(StrongestHuePalette.strongestHue(pixels)!!, 240f) < 2f)
    }

    @Test
    fun `hue selection excludes exact limits and wraps around zero`() {
        assertEquals(null, StrongestHuePalette.strongestHueFromOklab(listOf(sample(0.6, 0.05, 2f))))
        assertEquals(null, StrongestHuePalette.strongestHueFromOklab(listOf(sample(0.25, 0.2, 2f))))
        assertEquals(null, StrongestHuePalette.strongestHueFromOklab(listOf(sample(0.93, 0.2, 2f))))
        assertEquals(null, StrongestHuePalette.strongestHueFromOklab(listOf(sample(0.6, 0.2, 2f, alpha = 127))))

        val aroundZero = listOf(sample(0.6, 0.2, 2f), sample(0.6, 0.2, 2f), sample(0.6, 0.2, 358f))
        assertTrue(angleDistance(StrongestHuePalette.strongestHueFromOklab(aroundZero)!!, 2f) < 2f)
    }

    @Test
    fun `equal bin sums select the lower bin and weak winning share returns no hue`() {
        val equalBins = listOf(sample(0.6, 0.2, 5f), sample(0.6, 0.2, 185f))
        assertTrue(angleDistance(StrongestHuePalette.strongestHueFromOklab(equalBins)!!, 5f) < 2f)

        val neutral = sample(0.5, 0.0, 0f)
        val weak = List(249) { neutral } + sample(0.6, 0.25, 0f)
        val strong = weak.drop(1)
        assertEquals(null, StrongestHuePalette.strongestHue(listOf(0x00FF0000)))
        assertEquals(null, StrongestHuePalette.strongestHueFromOklab(weak))
        assertTrue(StrongestHuePalette.strongestHueFromOklab(strong) != null)
        assertEquals(null, StrongestHuePalette.strongestHueFromOklab(listOf(neutral, sample(0.6, 0.2, 0f, 127))))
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
                assertTrue(
                    surfaces.all { ColorUtils.calculateContrast(scheme.onSurfaceVariant.toArgb(), it.toArgb()) >= 4.5 },
                )
                assertTrue(surfaces.all { ColorUtils.calculateContrast(scheme.primary.toArgb(), it.toArgb()) >= 4.5 })
                assertTrue(
                    surfaces.all { ColorUtils.calculateContrast(scheme.error.toArgb(), it.toArgb()) >= 4.5 },
                )
                assertTrue(ColorUtils.calculateContrast(scheme.onPrimary.toArgb(), scheme.primary.toArgb()) >= 4.5)
                assertTrue(
                    ColorUtils.calculateContrast(
                        scheme.onPrimaryContainer.toArgb(),
                        scheme.primaryContainer.toArgb(),
                    ) >= 4.5,
                )
                assertTrue(ColorUtils.calculateContrast(scheme.outline.toArgb(), scheme.background.toArgb()) >= 3.0)
                assertTrue(
                    scheme.primary.red in 0f..1f && scheme.primary.green in 0f..1f && scheme.primary.blue in 0f..1f,
                )
                assertTableRoles(scheme, mode)
            }
        }
    }

    @Test
    fun `sheet rows keep contrast floors on the sheet and the pill for all hues`() {
        for (hue in 0..359) {
            for (mode in listOf(Mode(false, false), Mode(true, false), Mode(true, true), Mode(false, true))) {
                val scheme = StrongestHuePalette.colorScheme(hue.toFloat(), mode.dark, mode.amoled, lightColorScheme())
                val sheet = scheme.surfaceContainer
                val pill = scheme.secondaryContainer
                assertTrue(
                    ColorUtils.calculateContrast(scheme.onSurface.toArgb(), sheet.toArgb()) >= 4.5,
                    "text hue $hue $mode",
                )
                assertTrue(
                    ColorUtils.calculateContrast(scheme.onSurfaceVariant.toArgb(), sheet.toArgb()) >= 4.5,
                    "soft text hue $hue $mode",
                )
                assertTrue(
                    ColorUtils.calculateContrast(scheme.onSecondaryContainer.toArgb(), pill.toArgb()) >= 4.5,
                    "pill text hue $hue $mode",
                )
                assertTrue(
                    ColorUtils.calculateContrast(scheme.outline.toArgb(), sheet.toArgb()) >= 3.0,
                    "outline hue $hue $mode",
                )
                assertTrue(
                    ColorUtils.calculateContrast(scheme.primary.toArgb(), sheet.toArgb()) >= 3.0,
                    "primary icon hue $hue $mode",
                )
                assertTrue(
                    ColorUtils.calculateContrast(scheme.onPrimary.toArgb(), scheme.primary.toArgb()) >= 3.0,
                    "on primary hue $hue $mode",
                )
            }
        }
    }

    @Test
    fun `contrast correction and error pairs handle failing app colors`() {
        val corrected = StrongestHuePalette.ensureReadableAcross(
            Color(0xFFDDDDDD),
            listOf(Color.White, Color(0xFFFAFAFA)),
        )
        assertEquals(Color.Black, corrected)
        assertTrue(ColorUtils.calculateContrast(corrected.toArgb(), Color.White.toArgb()) >= 4.5)

        assertEquals(Color.DarkGray, StrongestHuePalette.readableOutline(Color.White, Color.White, Color.DarkGray))

        val lightApp = lightColorScheme(error = Color(0xFFFFEEEE))
        val light = StrongestHuePalette.colorScheme(220f, false, false, lightApp)
        assertEquals(Color(0xFFBA1A1A), light.error)
        assertEquals(Color.White, light.onError)

        val darkApp = lightColorScheme(error = Color(0xFF888888))
        val dark = StrongestHuePalette.colorScheme(220f, true, false, darkApp)
        assertEquals(Color(0xFFFFB4AB), dark.error)
        assertEquals(Color(0xFF690005), dark.onError)
    }

    @Test
    fun `AMOLED uses black paper and fixed dark containers`() {
        val scheme = StrongestHuePalette.colorScheme(220f, isDark = true, amoled = true, lightColorScheme())

        assertEquals(Color.Black, scheme.background)
        assertEquals(Color.Black, scheme.surface)
        assertEquals(Color(0xFF0C0C0C), scheme.surfaceContainerLowest)
        assertEquals(Color(0xFF0C0C0C), scheme.surfaceContainerLow)
        assertEquals(Color(0xFF0C0C0C), scheme.surfaceContainer)
        assertFalse(scheme.primary == lightColorScheme().primary)
        val lightWithAmoledFlag = StrongestHuePalette.colorScheme(
            220f,
            isDark = false,
            amoled = true,
            app = lightColorScheme(),
        )
        val lightWithoutAmoled = StrongestHuePalette.colorScheme(
            220f,
            isDark = false,
            amoled = false,
            app = lightColorScheme(),
        )
        assertEquals(lightWithoutAmoled.background, lightWithAmoledFlag.background)
        assertEquals(lightWithoutAmoled.primary, lightWithAmoledFlag.primary)
        assertEquals(lightWithoutAmoled.onSurfaceVariant, lightWithAmoledFlag.onSurfaceVariant)
    }

    private fun assertTableRoles(scheme: ColorScheme, mode: Mode) {
        val dark = mode.dark
        if (mode.amoled && dark) {
            assertEquals(Color.Black, scheme.background)
            assertEquals(Color.Black, scheme.surface)
            assertEquals(Color(0xFF0C0C0C), scheme.surfaceContainerLowest)
            assertEquals(Color(0xFF0C0C0C), scheme.surfaceContainerLow)
            assertEquals(Color(0xFF0C0C0C), scheme.surfaceContainer)
            assertOklch(scheme.surfaceContainerHigh, 0.21, 0.035)
            assertOklch(scheme.surfaceContainerHighest, 0.24, 0.035)
            assertOklch(scheme.surfaceVariant, 0.24, 0.035)
        } else {
            assertOklch(scheme.background, if (dark) 0.205 else 0.965, if (dark) 0.03 else 0.02)
            assertOklch(scheme.surface, if (dark) 0.205 else 0.965, if (dark) 0.03 else 0.02)
            assertOklch(scheme.surfaceContainerLowest, if (dark) 0.175 else 0.985, if (dark) 0.025 else 0.01)
            assertOklch(scheme.surfaceContainerLow, if (dark) 0.225 else 0.95, if (dark) 0.03 else 0.02)
            assertOklch(scheme.surfaceContainer, if (dark) 0.24 else 0.935, if (dark) 0.03 else 0.022)
            assertOklch(scheme.surfaceContainerHigh, if (dark) 0.285 else 0.915, 0.035)
            assertOklch(scheme.surfaceContainerHighest, if (dark) 0.31 else 0.90, if (dark) 0.035 else 0.03)
            assertOklch(scheme.surfaceVariant, if (dark) 0.31 else 0.90, if (dark) 0.035 else 0.03)
        }
        assertOklch(scheme.onBackground, if (dark) 0.95 else 0.24, if (dark) 0.012 else 0.03)
        assertOklch(scheme.onSurface, if (dark) 0.95 else 0.24, if (dark) 0.012 else 0.03)
        assertOklch(scheme.onSurfaceVariant, if (dark) 0.82 else 0.42, if (dark) 0.035 else 0.05)
        assertOklch(scheme.primary, if (dark) 0.82 else 0.48, if (dark) 0.12 else 0.15)
        assertOklch(scheme.onPrimary, if (dark) 0.24 else 1.0, if (dark) 0.06 else 0.0)
        assertOklch(scheme.primaryContainer, if (dark) 0.42 else 0.89, if (dark) 0.10 else 0.06)
        assertOklch(scheme.onPrimaryContainer, if (dark) 0.94 else 0.27, if (dark) 0.04 else 0.08)
        assertOklch(scheme.outline, 0.58, if (dark) 0.04 else 0.05)
        assertOklch(scheme.outlineVariant, if (dark) 0.38 else 0.82, 0.03)
        if (!dark) assertEquals(Color.White, scheme.onPrimary)
    }

    private fun assertOklch(color: Color, expectedLightness: Double, maximumChroma: Double) {
        val lab = toOklab(color)
        assertTrue(
            kotlin.math.abs(lab.lightness - expectedLightness) <= 0.008,
            "L ${lab.lightness} expected $expectedLightness",
        )
        assertTrue(lab.chroma <= maximumChroma + 0.0045, "C ${lab.chroma} exceeded $maximumChroma")
    }

    private data class Mode(val dark: Boolean, val amoled: Boolean)

    private fun angleDistance(first: Float, second: Float): Float = abs((first - second + 540f) % 360f - 180f)

    private data class Lab(val lightness: Double, val chroma: Double)

    private fun toOklab(color: Color): Lab {
        val red = linear(color.red.toDouble())
        val green = linear(color.green.toDouble())
        val blue = linear(color.blue.toDouble())
        val l = cbrt(0.4122214708 * red + 0.5363325363 * green + 0.0514459929 * blue)
        val m = cbrt(0.2119034982 * red + 0.6806995451 * green + 0.1073969566 * blue)
        val ss = cbrt(0.0883024619 * red + 0.2817188376 * green + 0.6299787005 * blue)
        val lightness = 0.2104542553 * l + 0.7936177850 * m - 0.0040720468 * ss
        val a = 1.9779984951 * l - 2.4285922050 * m + 0.4505937099 * ss
        val b = 0.0259040371 * l + 0.7827717662 * m - 0.8086757660 * ss
        return Lab(lightness, kotlin.math.sqrt(a * a + b * b))
    }

    private fun linear(value: Double): Double =
        if (value <= 0.04045) value / 12.92 else ((value + 0.055) / 1.055).pow(2.4)

    private fun sample(
        lightness: Double,
        chroma: Double,
        hue: Float,
        alpha: Int = 255,
    ): StrongestHuePalette.OklabPixel {
        val radians = Math.toRadians(hue.toDouble())
        return StrongestHuePalette.OklabPixel(
            lightness,
            chroma * kotlin.math.cos(radians),
            chroma * kotlin.math.sin(radians),
            alpha,
        )
    }

    private fun oklch(lightness: Double, chroma: Double, hue: Float): Int {
        val radians = Math.toRadians(hue.toDouble())
        val a = chroma * cos(radians)
        val b = chroma * sin(radians)
        val lAdjustment = (0.3963377774 * a) + (0.2158037573 * b)
        val l = lightness + lAdjustment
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
