package eu.kanade.presentation.theme.cover

import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color
import io.mockk.every
import io.mockk.mockkStatic
import io.mockk.unmockkStatic
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test

class LegacyCoverThemeColorsTest {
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
        every { android.graphics.Color.argb(any<Int>(), any<Int>(), any<Int>(), any<Int>()) } answers {
            (firstArg<Int>() shl 24) or (secondArg<Int>() shl 16) or (thirdArg<Int>() shl 8) or lastArg<Int>()
        }
    }

    @AfterEach
    fun tearDown() {
        unmockkStatic(android.graphics.Color::class)
    }

    @Test
    fun `legacy token builder and scheme application keep the pinned seed colors`() {
        val seed = Color(0xFF336699)
        val light = CoverThemeColorUtils.buildTokens(seed, isDark = false).applyTo(lightColorScheme())
        val dark = CoverThemeColorUtils.buildTokens(seed, isDark = true).applyTo(darkColorScheme())

        assertEquals(Color(0xFF2B5783), light.primary)
        assertEquals(Color(0xFFD8E0E8), light.primaryContainer)
        assertEquals(Color.White, light.onPrimary)
        assertEquals(Color(0xFF5F87AF), dark.primary)
        assertEquals(Color(0xFF789ABB), dark.primaryContainer)
        assertEquals(Color.Black, dark.onPrimary)
        assertEquals(light.primary, light.secondary)
        assertEquals(dark.primary, dark.secondary)
    }
}
