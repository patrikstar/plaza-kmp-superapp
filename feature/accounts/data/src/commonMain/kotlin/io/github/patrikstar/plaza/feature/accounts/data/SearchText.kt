package io.github.patrikstar.plaza.feature.accounts.data

/**
 * Folds text for the history search (ADR-029): "Bean & Leaf Café" and "cafe" meet, and so do "Тарас" and "тарас".
 * SQLite can't: its `LIKE` and `LOWER` only know the case of ASCII letters. Both the stored `search_text` and what the
 * user typed go through [fold], so they always follow the same rules.
 */
internal object SearchText {

    /** What a transaction is found by. The line break keeps a search from matching across the two. */
    fun of(title: String, purpose: String? = null): String =
        listOfNotNull(title, purpose).map(::fold).filter { it.isNotEmpty() }.joinToString("\n")

    fun fold(text: String): String = buildString(text.length) {
        for (char in text.lowercase()) {
            when {
                char in combiningMarks -> Unit
                char.isWhitespace() -> if (isNotEmpty() && last() != ' ') append(' ')
                else -> append(baseLetters[char] ?: char)
            }
        }
    }.trimEnd()

    /** An accent typed as its own character after the letter (how macOS writes file names, for one). */
    private val combiningMarks = '\u0300'..'\u036F'

    /**
     * Common Kotlin has no Unicode normalization, so the letters are listed: Latin ones of European languages, and
     * Cyrillic ones that decompose too or that people type the simpler way (ґ).
     */
    private val baseLetters: Map<Char, Char> = mapOf(
        'a' to "àáâãäåāăą",
        'c' to "çćĉċč",
        'd' to "ďđ",
        'e' to "èéêëēĕėęě",
        'g' to "ĝğġģ",
        'h' to "ĥħ",
        'i' to "ìíîïĩīĭįı",
        'j' to "ĵ",
        'k' to "ķ",
        'l' to "ĺļľŀł",
        'n' to "ñńņňŉ",
        'o' to "òóôõöøōŏő",
        'r' to "ŕŗř",
        's' to "śŝşšș",
        't' to "ţťŧț",
        'u' to "ùúûüũūŭůűų",
        'w' to "ŵ",
        'y' to "ýÿŷ",
        'z' to "źżž",
        'и' to "й",
        'і' to "ї",
        'е' to "ё",
        'г' to "ґ",
        // Ukrainian names are written with any of these (Мар’яна).
        '\'' to "’ʼ‘`´",
    ).flatMap { (base, variants) -> variants.map { it to base } }.toMap()
}
