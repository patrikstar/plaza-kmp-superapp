package io.github.patrikstar.plaza.core.designsystem.component

/** The first characters of the first and the last word: "Olena Maria Koval" is "OK". One word gives one. */
internal fun String.initials(): String {
    val words = split(' ').filter { it.isNotEmpty() }
    return listOfNotNull(words.firstOrNull(), words.drop(1).lastOrNull())
        .joinToString("") { it.firstGrapheme().uppercase() }
}
