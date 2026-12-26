package eu.kanade.presentation.theme.cover

import android.content.Context
import android.graphics.Bitmap
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.util.concurrent.Executors

class CoverThemeHueServiceTest {
    @Test
    fun `hue cache shares completed colors across appearances and dispatches pixel work`() = runTest {
        CoverThemePaletteService.clearHueCache()
        val context = mockk<Context>(relaxed = true)
        val executor = Executors.newSingleThreadExecutor { task -> Thread(task, "cover-pixels") }
        val dispatcher = executor.asCoroutineDispatcher()
        var loads = 0
        var pixelThread: String? = null
        val bitmap = bitmapOfBlue { pixelThread = Thread.currentThread().name }

        try {
            val hue = CoverThemePaletteService.hueFor(context, "cover", "cover-key", dispatcher) { _, _ ->
                loads++
                bitmap
            }
            val cached = CoverThemePaletteService.hueFor(context, "cover", "cover-key", dispatcher) { _, _ ->
                loads++
                bitmap
            }

            assertEquals(hue, cached)
            assertEquals(1, loads)
            assertEquals("cover-pixels", pixelThread)
        } finally {
            dispatcher.close()
        }
    }

    @Test
    fun `failed image load does not cache no hue and later visit can load`() = runTest {
        CoverThemePaletteService.clearHueCache()
        val context = mockk<Context>(relaxed = true)
        var loads = 0

        CoverThemePaletteService.hueFor(context, "cover", "retry-key") { _, _ ->
            loads++
            null
        }
        assertEquals(CoverThemePaletteService.HueLookup.Missing, CoverThemePaletteService.cachedHue("retry-key"))
        val unreadable = mockk<Bitmap>()
        every { unreadable.config } returns Bitmap.Config.HARDWARE
        every { unreadable.copy(Bitmap.Config.ARGB_8888, false) } returns null
        CoverThemePaletteService.hueFor(context, "cover", "retry-key") { _, _ -> unreadable }
        assertEquals(CoverThemePaletteService.HueLookup.Missing, CoverThemePaletteService.cachedHue("retry-key"))
        CoverThemePaletteService.hueFor(context, "cover", "retry-key") { _, _ ->
            loads++
            bitmapOfBlue {}
        }

        assertEquals(2, loads)
        val ready = CoverThemePaletteService.cachedHue("retry-key") as CoverThemePaletteService.HueLookup.Ready
        assertTrue(ready.hue != null)
    }

    private fun bitmapOfBlue(onPixelRead: () -> Unit): Bitmap {
        val bitmap = mockk<Bitmap>()
        every { bitmap.config } returns Bitmap.Config.ARGB_8888
        every { bitmap.width } returns 2
        every { bitmap.height } returns 2
        every { bitmap.getPixel(any(), any()) } answers {
            onPixelRead()
            0xFF0050FF.toInt()
        }
        return bitmap
    }
}
