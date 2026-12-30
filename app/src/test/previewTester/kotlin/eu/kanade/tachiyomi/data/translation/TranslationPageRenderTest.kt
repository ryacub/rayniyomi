package eu.kanade.tachiyomi.data.translation

import android.app.Application
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.text.TextPaint
import eu.kanade.tachiyomi.data.download.manga.model.DownloadedChapterPage
import eu.kanade.tachiyomi.data.translation.renderer.TextFitter
import eu.kanade.tachiyomi.source.MangaSource
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.JsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import tachiyomi.domain.entries.manga.model.Manga
import tachiyomi.domain.items.chapter.model.Chapter
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File

private const val PAGE_WIDTH = 800
private const val PAGE_HEIGHT = 1600
private const val BUBBLE_LEFT = 100
private const val BUBBLE_TOP = 200

private const val RIGHT_TO_LEFT_MARK = "\u200F"
private const val LEFT_TO_RIGHT_MARK = "\u200E"
private const val NON_JOINER = "\u200C"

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

private val WIDE = Bubble(300, 120)
private val TALL = Bubble(300, 200)
private val NARROW = Bubble(70, 280)
private val SMALL = Bubble(60, 200)
private val MEDIUM = Bubble(150, 200)

private val SAMPLES = listOf(
    Sample(1, "مرحبا يا صديقي", "ar", WIDE),
    Sample(2, "Luffy هو ملك القراصنة!", "ar", WIDE),
    Sample(3, "Luffy انتظر 25 دقيقة.", "ar", WIDE),
    Sample(4, "انتظر 25 دقيقة", "ar", WIDE),
    Sample(5, "ماذا تفعل؟!", "ar", WIDE),
    Sample(6, "Luffy أين أنت؟!", "ar", WIDE),
    Sample(7, "لا", "ar", WIDE),
    Sample(8, "Luffy لم أكن أتوقع أن نلتقي هنا مرة أخرى بعد كل هذه السنوات!", "ar", TALL),
    Sample(9, "لا أستطيع الاستمرار", "ar", NARROW),
    Sample(10, "Naruto!", "ar", WIDE),
    Sample(11, "Impossible", "en", MEDIUM),
    Sample(12, "مستحيل", "ar", MEDIUM),
    Sample(13, "ماذا؟!", "ar", MEDIUM),
    Sample(14, "Impossible", "en", NARROW),
    Sample(15, "えっ？", "ja", SMALL),
    Sample(16, "私はもう行かなければならない。", "ja", MEDIUM),
    Sample(17, "我不能再等下去了，我们走吧！", "zh-CN", MEDIUM),
    Sample(18, "什么？！", "zh-CN", SMALL),
    Sample(19, "나는 더 이상 기다릴 수 없습니다", "ko", MEDIUM),
    Sample(20, "Tanaka-san", "en", MEDIUM),
    Sample(21, "왜?", "ko", SMALL),
)

private fun sample(number: Int): Sample = SAMPLES.single { it.number == number }

private val PRESENT_LANGUAGES = listOf("en", "it", "es", "fr", "de", "pt-BR", "ru", "ja", "ko", "zh-CN")

private val OUTPUT = File("build/outputs/translation-samples")

private fun Bitmap.toPng(): ByteArray =
    ByteArrayOutputStream().also { compress(Bitmap.CompressFormat.PNG, 100, it) }.toByteArray()

private fun decode(png: ByteArray): Bitmap = BitmapFactory.decodeByteArray(png, 0, png.size)

private fun writeOutput(name: String, png: ByteArray) {
    OUTPUT.mkdirs()
    File(OUTPUT, name).writeBytes(png)
}

/** Draws each page through [TranslationChapterRunner] with its default renderer. */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [34])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class TranslationPageRenderTest {

    private val storage = mockk<TranslationStorageManager>(relaxed = true)
    private val storedPages = mutableListOf<ByteArray>()
    private val whitePage by lazy {
        Bitmap.createBitmap(PAGE_WIDTH, PAGE_HEIGHT, Bitmap.Config.ARGB_8888)
            .apply { eraseColor(Color.WHITE) }
            .toPng()
    }

    private val manga = Manga.create().copy(id = 1L, title = "Test Manga")
    private val chapter = Chapter(
        id = 100L,
        mangaId = 1L,
        read = false,
        bookmark = false,
        lastPageRead = 0L,
        dateFetch = 0L,
        sourceOrder = 0L,
        url = "",
        name = "Chapter 1",
        dateUpload = 0L,
        chapterNumber = 1.0,
        scanlator = null,
        lastModifiedAt = 0L,
        version = 0L,
        memo = JsonObject(emptyMap()),
    )

    @Before
    fun setUp() {
        // A relaxed mock returns a non-null file, which would skip every page.
        every { storage.getTranslatedPageFile(any(), any(), any(), any(), any(), any()) } returns null
        every { storage.getTranslationCoverage(any(), any(), any(), any(), any()) } returns null
        every {
            storage.initializeTranslationCoverage(any(), any(), any(), any(), any(), any(), any())
        } returns true
        every { storage.writePageOutcome(any(), any(), any(), any(), any(), any(), any()) } returns true
        every {
            storage.writeTranslatedPage(any(), any(), any(), any(), any(), any(), capture(storedPages))
        } returns mockk()
    }

    private fun storedPage(text: String, targetLang: String, bubble: Bubble): ByteArray {
        storedPages.clear()
        val engine = object : TranslationEngine {
            override suspend fun detectAndTranslate(imageBytes: ByteArray, targetLang: String) =
                TranslationResult(listOf(TextRegion(bubble.normalized, "", text)))
        }
        runBlocking {
            TranslationChapterRunner(storage).run(
                manga,
                chapter,
                mockk<MangaSource>(),
                listOf(DownloadedChapterPage(0) { ByteArrayInputStream(whitePage) }),
                engine,
                targetLang,
                "CLAUDE",
            ) {}
        }
        assertEquals("stored pages", 1, storedPages.size)
        return storedPages.single()
    }

    private fun pixels(text: String, targetLang: String, bubble: Bubble): IntArray {
        val page = decode(storedPage(text, targetLang, bubble))
        return IntArray(page.width * page.height).also {
            page.getPixels(it, 0, page.width, 0, 0, page.width, page.height)
        }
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

    private fun darkRows(text: String, targetLang: String, bubble: Bubble): Int =
        darkRows(decode(storedPage(text, targetLang, bubble)), bubble)

    private fun darkRows(numbers: List<Int>): Map<Int, Int> =
        numbers.associateWith { number ->
            with(sample(number)) { darkRows(text, targetLang, bubble) }
        }

    /** The samples whose page differs from the page of "[mark] + text" with the default direction. */
    private fun samplesUnlike(mark: String, numbers: List<Int>): List<Int> =
        numbers.filterNot { number ->
            with(sample(number)) {
                pixels(text, targetLang, bubble).contentEquals(pixels(mark + text, "en", bubble))
            }
        }

    @Test
    fun `samples that start with a Latin name read from right to left`() {
        assertEquals(emptyList<Int>(), samplesUnlike(RIGHT_TO_LEFT_MARK, listOf(2, 3, 6, 8)))
    }

    @Test
    fun `samples that start with an Arabic letter stay correct`() {
        assertEquals(emptyList<Int>(), samplesUnlike(RIGHT_TO_LEFT_MARK, listOf(1, 4, 5, 7, 9)))
    }

    @Test
    fun `a text without Arabic letters stays left to right`() {
        assertEquals(emptyList<Int>(), samplesUnlike(LEFT_TO_RIGHT_MARK, listOf(10)))
    }

    @Test
    fun `the target language reaches the renderer`() {
        val sample = sample(2)

        assertFalse(
            "the page with target ar equals the page with target en",
            pixels(sample.text, "ar", sample.bubble).contentEquals(pixels(sample.text, "en", sample.bubble)),
        )
    }

    @Test
    fun `Arabic letters are joined`() {
        val joined = "مستحيل"
        val apart = joined.toList().joinToString(NON_JOINER)
        val paint = TextPaint().apply { textSize = 40f }

        assertFalse(pixels(joined, "ar", WIDE).contentEquals(pixels(apart, "ar", WIDE)))
        assertTrue(paint.measureText(joined) < paint.measureText(apart))
    }

    @Test
    fun `the present languages keep their direction`() {
        val hello = "Hello, my old friend!"
        val mixed = "He said سلام to me!"

        val wrong = PRESENT_LANGUAGES.filterNot { language ->
            listOf(hello, mixed).all { text ->
                pixels(text, language, WIDE).contentEquals(pixels(LEFT_TO_RIGHT_MARK + text, language, WIDE))
            } &&
                !pixels(mixed, language, WIDE).contentEquals(pixels(RIGHT_TO_LEFT_MARK + mixed, language, WIDE))
        }

        assertEquals(emptyList<String>(), wrong)
    }

    @Test
    fun `words stay in one row`() {
        assertEquals(mapOf(11 to 1, 12 to 1, 13 to 1, 20 to 1), darkRows(listOf(11, 12, 13, 20)))
    }

    @Test
    fun `a word splits when whole words are too small to read`() {
        assertEquals(mapOf(14 to 5), darkRows(listOf(14)))
    }

    @Test
    fun `Japanese, Chinese and Korean keep their line breaks`() {
        assertEquals(mapOf(15 to 5, 18 to 6, 21 to 3), darkRows(listOf(15, 18, 21)))
    }

    @Test
    fun `a text that fits at no size is still drawn`() {
        assertTrue(darkRows("Impossible", "en", Bubble(20, 10)) > 0)
    }

    @Test
    fun `each size below the result fits and each size above it does not`() {
        val sizes = generateSequence(6f) { it + 0.25f }.takeWhile { it <= 120f }.toList()

        // Sample 20 covers "-". The two other hyphens need their own texts.
        val samples = listOf(9, 11, 12, 13, 20).map(::sample) +
            listOf("Tanaka\u2010san", "Tanaka\u2013san").map { Sample(20, it, "en", MEDIUM) }

        val gaps = samples.filterNot { sample ->
            val (width, height) = sample.bubble.width to sample.bubble.height
            val paint = TextPaint(Paint.ANTI_ALIAS_FLAG)
            val rules = TextFitter.layoutRules(sample.targetLang, PAGE_WIDTH)
            TextFitter.fitText(sample.text, width, height, paint, rules)
            val result = paint.textSize

            sizes.all { size ->
                paint.textSize = size
                val fits = TextFitter.wholeWordsFit(sample.text, width, height, paint, rules.direction)
                when {
                    size <= result - 0.5f -> fits
                    size >= result + 0.5f -> !fits
                    else -> true
                }
            }
        }.map { it.text }

        assertEquals(emptyList<String>(), gaps)
    }

    @Test
    fun `the smallest size for whole words follows the page width`() {
        assertEquals(16f, TextFitter.minWholeWordSize(800), 0.001f)
        assertEquals(32f, TextFitter.minWholeWordSize(1600), 0.001f)
        assertEquals(6f, TextFitter.minWholeWordSize(200), 0.001f)
    }

    @Test
    fun `writes the pages that must not change`() {
        val pages = listOf(14, 15, 16, 17, 18, 19, 21).associate { number ->
            val sample = sample(number)
            "page-$number.png" to Triple(sample.text, sample.targetLang, sample.bubble)
        } + mapOf(
            "page-hello.png" to Triple("Hello, my old friend!", "en", WIDE),
            "page-wait.png" to Triple("I will wait for you there, my dear friend", "en", Bubble(160, 220)),
        )

        val empty = pages.filterNot { (name, page) ->
            val (text, targetLang, bubble) = page
            val png = storedPage(text, targetLang, bubble)
            writeOutput(name, png)
            darkRows(decode(png), bubble) > 0
        }

        assertEquals(emptySet<String>(), empty.keys)
    }

    @Test
    fun `writes one picture of samples 1 to 21`() {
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
            val page = decode(storedPage(sample.text, sample.targetLang, sample.bubble))
            if (darkRows(page, sample.bubble) == 0) empty += sample.number
            val target = Rect(left + 10, top + 30, left + 10 + sample.bubble.width, top + 30 + sample.bubble.height)
            canvas.drawBitmap(page, sample.bubble.onPage, target, null)
            canvas.drawRect(target, line)
            canvas.drawText(sample.number.toString(), left + 10f, top + 22f, label)
            if (index % COLUMNS == 0) canvas.drawLine(0f, top.toFloat(), picture.width.toFloat(), top.toFloat(), line)
        }
        writeOutput("samples-1-21.png", picture.toPng())

        assertEquals(emptyList<Int>(), empty)
    }
}
