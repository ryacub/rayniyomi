package eu.kanade.tachiyomi.data.translation

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import eu.kanade.tachiyomi.data.translation.renderer.TranslationRenderer
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import java.io.ByteArrayOutputStream
import java.io.File

private const val PAGE_WIDTH = 800
private const val PAGE_HEIGHT = 1600
private const val BUBBLE_LEFT = 100
private const val BUBBLE_TOP = 200

private const val RIGHT_TO_LEFT_MARK = "\u200F"

private const val CELL_SIZE = 320
private const val COLUMNS = 3

private class Bubble(val width: Int, val height: Int) {
    val onPage get() = Rect(BUBBLE_LEFT, BUBBLE_TOP, BUBBLE_LEFT + width, BUBBLE_TOP + height)

    // Half a pixel keeps the size exact when the renderer truncates.
    val normalized
        get() = NormalizedRect(
            left = (onPage.left + 0.5f) / PAGE_WIDTH,
            top = (onPage.top + 0.5f) / PAGE_HEIGHT,
            right = (onPage.right + 0.5f) / PAGE_WIDTH,
            bottom = (onPage.bottom + 0.5f) / PAGE_HEIGHT,
        )
}

private class Sample(val number: Int, val text: String, val targetLang: String, val bubble: Bubble)

private val SAMPLES = listOf(
    Sample(1, "مرحبا يا صديقي", "ar", Bubble(300, 120)),
    Sample(2, "Luffy هو ملك القراصنة!", "ar", Bubble(300, 120)),
    Sample(7, "لا", "ar", Bubble(300, 120)),
    Sample(9, "لا أستطيع الاستمرار", "ar", Bubble(70, 280)),
    Sample(11, "Impossible", "en", Bubble(150, 200)),
    Sample(12, "مستحيل", "ar", Bubble(150, 200)),
)

private fun sample(number: Int): Sample = SAMPLES.single { it.number == number }

/** Draws the samples with the fonts of the device. */
@RunWith(AndroidJUnit4::class)
class TranslationPageRenderAndroidTest {

    private val whitePage by lazy {
        val page = Bitmap.createBitmap(PAGE_WIDTH, PAGE_HEIGHT, Bitmap.Config.ARGB_8888)
        page.eraseColor(Color.WHITE)
        ByteArrayOutputStream().also { page.compress(Bitmap.CompressFormat.PNG, 100, it) }.toByteArray()
    }

    private fun page(text: String, targetLang: String, bubble: Bubble): Bitmap {
        val result = TranslationResult(listOf(TextRegion(bubble.normalized, "", text)))
        val png = TranslationRenderer.render(whitePage, result, targetLang)
        return BitmapFactory.decodeByteArray(png, 0, png.size)
    }

    /** The number of separate bands of dark pixels in the bubble, from top to bottom. */
    private fun darkRows(page: Bitmap, bubble: Bubble): Int {
        val rect = bubble.onPage
        var rows = 0
        var inRow = false
        for (y in rect.top until rect.bottom) {
            val dark = (rect.left until rect.right).any { x -> Color.blue(page.getPixel(x, y)) < 128 }
            if (dark && !inRow) rows++
            inRow = dark
        }
        return rows
    }

    @Test
    fun arabicSamplesReadFromRightToLeft() {
        val wrong = listOf(1, 2, 7, 9).filterNot { number ->
            val sample = sample(number)
            page(sample.text, sample.targetLang, sample.bubble)
                .sameAs(page(RIGHT_TO_LEFT_MARK + sample.text, "en", sample.bubble))
        }

        assertEquals(emptyList<Int>(), wrong)
    }

    @Test
    fun wordsStayInOneRow() {
        val rows = listOf(11, 12).associateWith { number ->
            val sample = sample(number)
            darkRows(page(sample.text, sample.targetLang, sample.bubble), sample.bubble)
        }

        assertEquals(mapOf(11 to 1, 12 to 1), rows)
    }

    @Test
    fun writesOnePictureOfTheSamples() {
        val rows = (SAMPLES.size + COLUMNS - 1) / COLUMNS
        val picture = Bitmap.createBitmap(COLUMNS * CELL_SIZE, rows * CELL_SIZE, Bitmap.Config.ARGB_8888)
        picture.eraseColor(Color.WHITE)
        val canvas = Canvas(picture)
        val line = Paint().apply {
            color = Color.LTGRAY
            style = Paint.Style.STROKE
        }
        val label = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            textSize = 20f
        }
        val empty = mutableListOf<Int>()

        SAMPLES.forEachIndexed { index, sample ->
            val left = index % COLUMNS * CELL_SIZE
            val top = index / COLUMNS * CELL_SIZE
            val page = page(sample.text, sample.targetLang, sample.bubble)
            if (darkRows(page, sample.bubble) == 0) empty += sample.number
            val target = Rect(left + 10, top + 30, left + 10 + sample.bubble.width, top + 30 + sample.bubble.height)
            canvas.drawBitmap(page, sample.bubble.onPage, target, null)
            canvas.drawRect(target, line)
            canvas.drawText(sample.number.toString(), left + 10f, top + 22f, label)
            if (index % COLUMNS == 0) canvas.drawLine(0f, top.toFloat(), picture.width.toFloat(), top.toFloat(), line)
        }

        // Gradle copies the first folder to the computer.
        val folder = InstrumentationRegistry.getArguments().getString("additionalTestOutputDir")?.let(::File)
            ?: InstrumentationRegistry.getInstrumentation().targetContext.cacheDir
        File(folder, "android-samples.png").outputStream().use {
            picture.compress(Bitmap.CompressFormat.PNG, 100, it)
        }

        assertEquals(emptyList<Int>(), empty)
    }
}
