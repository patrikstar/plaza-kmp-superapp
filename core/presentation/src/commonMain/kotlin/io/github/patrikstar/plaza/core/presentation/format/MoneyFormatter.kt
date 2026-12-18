package io.github.patrikstar.plaza.core.presentation.format

import io.github.patrikstar.plaza.shared.kernel.Money

/**
 * Locale-aware: "₴ 1 234,50" (uk-UA), "UAH 1,234.50" (en-US). An interface so tests can use a fake with stable
 * output: real locale data differs between JVM and iOS versions.
 */
public interface MoneyFormatter {
    /** Money(-12345, UAH) -> "₴ 123,45". */
    public fun formatAbsolute(money: Money): String
}

/** The sign of an amount in the UI (ADR-010): ours, not the locale's, which disagree ("-₴1", "₴-1", "(₴1)"). */
public const val PLUS_SIGN: Char = '+'

/** U+2212 MINUS SIGN, not the hyphen-minus: as wide as [PLUS_SIGN], read correctly by VoiceOver / TalkBack. */
public const val MINUS_SIGN: Char = '\u2212'

/** Formats with an explicit sign: "+₴ 230,00", "−₴ 1 450,00", "₴ 0,00". */
public fun MoneyFormatter.formatSigned(money: Money): String {
    val absolute = formatAbsolute(money)
    return when {
        money.isPositive -> "$PLUS_SIGN$absolute"
        money.isNegative -> "$MINUS_SIGN$absolute"
        else -> absolute
    }
}

/** @param languageTag BCP 47 ("uk-UA"); `null` follows the device locale. */
public expect fun platformMoneyFormatter(languageTag: String? = null): MoneyFormatter

/** No arguments, so DI can reference it: `create(::deviceMoneyFormatter)`. */
public fun deviceMoneyFormatter(): MoneyFormatter = platformMoneyFormatter(languageTag = null)
