package io.github.patrikstar.plaza.core.designsystem.component

/**
 * The first user-perceived character of this string: a code point with what attaches to it, so an avatar
 * initial never splits a surrogate pair, a combining accent, an emoji with a skin tone or ZWJ sequence, or a
 * flag. A pragmatic subset of Unicode extended grapheme clusters (UAX #29), enough for people's names;
 * scripts that form clusters by other rules (Hangul jamo, Indic conjuncts) may come out shorter.
 */
internal fun String.firstGrapheme(): String {
    if (isEmpty()) return ""
    var end = codePointEnd(0)
    if (isRegionalIndicator(codePointAt(0))) {
        // A flag is a pair of regional indicators.
        if (end < length && isRegionalIndicator(codePointAt(end))) end = codePointEnd(end)
        return substring(0, end)
    }
    while (end < length) {
        val codePoint = codePointAt(end)
        end = when {
            isExtender(codePoint) -> codePointEnd(end)
            codePoint == ZERO_WIDTH_JOINER && codePointEnd(end) < length -> codePointEnd(codePointEnd(end))
            else -> break
        }
    }
    return substring(0, end)
}

private const val ZERO_WIDTH_JOINER = 0x200D

private fun String.codePointEnd(index: Int): Int {
    val isSurrogatePair = this[index].isHighSurrogate() && index + 1 < length && this[index + 1].isLowSurrogate()
    return if (isSurrogatePair) index + 2 else index + 1
}

private fun String.codePointAt(index: Int): Int {
    val high = this[index]
    if (high.isHighSurrogate() && index + 1 < length) {
        val low = this[index + 1]
        if (low.isLowSurrogate()) return 0x10000 + ((high.code - 0xD800) shl 10) + (low.code - 0xDC00)
    }
    return high.code
}

private fun isRegionalIndicator(codePoint: Int): Boolean = codePoint in 0x1F1E6..0x1F1FF

/** Code points that extend the previous one instead of starting a new character. */
private fun isExtender(codePoint: Int): Boolean =
    if (codePoint <= 0xFFFF) {
        // Combining marks and variation selectors.
        codePoint.toChar().category in MARK_CATEGORIES
    } else {
        codePoint in EMOJI_SKIN_TONES || codePoint in TAG_CHARACTERS || codePoint in VARIATION_SELECTORS_SUPPLEMENT
    }

private val EMOJI_SKIN_TONES = 0x1F3FB..0x1F3FF

/** Subdivision flags (e.g. Scotland) are tag sequences. */
private val TAG_CHARACTERS = 0xE0020..0xE007F

private val VARIATION_SELECTORS_SUPPLEMENT = 0xE0100..0xE01EF

private val MARK_CATEGORIES = setOf(
    CharCategory.NON_SPACING_MARK,
    CharCategory.COMBINING_SPACING_MARK,
    CharCategory.ENCLOSING_MARK,
)
