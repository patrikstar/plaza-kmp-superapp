package io.github.patrikstar.plaza.designtokens.emit

import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToLong

/** `48.0` -> `48`, `34.0004` -> `34`, `0.25` -> `0.25` (max 2 decimals, locale-independent). */
internal fun Double.compact(): String {
    val rounded = Math.round(this * 100) / 100.0
    return if (abs(rounded - rounded.roundToLong()) < 1e-9) rounded.roundToLong().toString()
    else String.format(Locale.ROOT, "%.2f", rounded).trimEnd('0')
}

/** Kotlin Float literal: `0.2` -> `0.2f`, `0` -> `0f`. */
internal fun Double.floatLiteral(): String = compact() + "f"

/** `spacing.xs` -> `PlazaSpacing`. */
internal fun groupTypeName(group: String): String =
    "Plaza" + group.split('-', '_').joinToString("") { it.replaceFirstChar(Char::uppercaseChar) }

/** KDoc / Swift doc line for a token: path plus optional description. */
internal fun docLine(path: Any, description: String?): String =
    "`$path`" + (description?.let { " — $it" } ?: "")
