package eu.kanade.tachiyomi.data.translation.renderer

import android.icu.text.BreakIterator
import android.text.Layout
import android.text.StaticLayout
import android.text.TextDirectionHeuristic
import android.text.TextDirectionHeuristics
import android.text.TextPaint
import java.util.Locale
import kotlin.math.max

/**
 * Utility for fitting translated text within a bounding rectangle.
 * Uses binary search to find the largest font size that fits.
 */
object TextFitter {

    private const val MIN_FONT_SIZE = 6f
    private const val MAX_FONT_SIZE = 120f
    private const val PADDING_RATIO = 0.05f
    private const val MIN_WHOLE_WORD_PAGE_RATIO = 0.02f

    // StaticLayout ends a line after a hyphen only when it splits the word there by accident.
    private const val HYPHENS = "-\u2010\u2013"

    /** [minWholeWordSize] is null when a line can end inside a word. */
    class LayoutRules(val direction: TextDirectionHeuristic, val minWholeWordSize: Float?)

    fun layoutRules(targetLang: String, pageWidth: Int): LayoutRules {
        val direction = if (targetLang == "ar") {
            TextDirectionHeuristics.ANYRTL_LTR
        } else {
            TextDirectionHeuristics.FIRSTSTRONG_LTR
        }
        val wordsCanSplit = Locale.forLanguageTag(targetLang).language in setOf("ja", "zh", "ko")
        return LayoutRules(direction, if (wordsCanSplit) null else minWholeWordSize(pageWidth))
    }

    internal fun minWholeWordSize(pageWidth: Int): Float =
        max(MIN_FONT_SIZE, pageWidth * MIN_WHOLE_WORD_PAGE_RATIO)

    /**
     * Find the optimal font size and create a StaticLayout that fits within the given bounds.
     *
     * @param text The text to fit.
     * @param width Available width in pixels.
     * @param height Available height in pixels.
     * @param textPaint The paint to configure with the optimal size.
     * @param rules Direction and whole-word rules of the target language.
     * @return A pair of (fontSize, StaticLayout) that fits within bounds, or null if text can't fit.
     */
    fun fitText(
        text: String,
        width: Int,
        height: Int,
        textPaint: TextPaint,
        rules: LayoutRules,
    ): StaticLayout? {
        if (text.isBlank() || width <= 0 || height <= 0) return null

        val paddedWidth = padded(width)
        val paddedHeight = padded(height)
        if (paddedWidth <= 0 || paddedHeight <= 0) return null

        val wholeWordSize = rules.minWholeWordSize?.let { minSize ->
            largestSize(textPaint) { wholeWordsFit(text, width, height, textPaint, rules.direction) }
                ?.takeIf { it >= minSize }
        }
        textPaint.textSize = wholeWordSize
            ?: largestSize(textPaint) {
                createLayout(text, textPaint, paddedWidth, rules.direction).height <= paddedHeight
            }
            ?: MIN_FONT_SIZE
        return createLayout(text, textPaint, paddedWidth, rules.direction)
    }

    internal fun wholeWordsFit(
        text: String,
        width: Int,
        height: Int,
        textPaint: TextPaint,
        direction: TextDirectionHeuristic,
    ): Boolean {
        val layout = createLayout(text, textPaint, padded(width), direction)
        return layout.height <= padded(height) && !splitsWord(layout)
    }

    private fun splitsWord(layout: StaticLayout): Boolean {
        if (layout.lineCount < 2) return false
        val lineBreaks = BreakIterator.getLineInstance(layout.paint.textLocale)
        lineBreaks.setText(layout.text.toString())
        return (0 until layout.lineCount - 1).any { line ->
            val end = layout.getLineEnd(line)
            layout.text[end - 1] in HYPHENS || !lineBreaks.isBoundary(end)
        }
    }

    private inline fun largestSize(textPaint: TextPaint, fits: () -> Boolean): Float? {
        var low = MIN_FONT_SIZE
        var high = MAX_FONT_SIZE
        var best: Float? = null
        while (high - low > 0.5f) {
            val mid = (low + high) / 2f
            textPaint.textSize = mid
            if (fits()) {
                best = mid
                low = mid
            } else {
                high = mid
            }
        }
        return best
    }

    private fun padded(size: Int): Int = (size * (1f - 2 * PADDING_RATIO)).toInt()

    private fun createLayout(
        text: String,
        textPaint: TextPaint,
        width: Int,
        direction: TextDirectionHeuristic,
    ): StaticLayout {
        return StaticLayout.Builder.obtain(text, 0, text.length, textPaint, max(1, width))
            .setAlignment(Layout.Alignment.ALIGN_CENTER)
            .setIncludePad(false)
            .setLineSpacing(0f, 1f)
            .setTextDirection(direction)
            .build()
    }
}
