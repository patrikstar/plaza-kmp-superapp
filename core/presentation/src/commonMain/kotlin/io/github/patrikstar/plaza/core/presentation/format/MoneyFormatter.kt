package io.github.patrikstar.plaza.core.presentation.format

import io.github.patrikstar.plaza.shared.kernel.Money

/**
 * Turns [Money] into text for the UI, following the user's locale: "₴ 1 234,50" (uk-UA), "UAH 1,234.50" (en-US).
 *
 * An interface (not a top-level function) so ViewModels get it injected and tests use a fake with stable output —
 * real locale data differs between JVM and iOS versions (spaces, symbol placement).
 */
public interface MoneyFormatter {
    /** Formats the magnitude only, without any sign: Money(-12345, UAH) -> "₴ 123,45". */
    public fun formatAbsolute(money: Money): String
}

/**
 * Formats with an explicit sign: "+₴ 230,00", "−₴ 1 450,00", "₴ 0,00".
 *
 * The sign is ours, not the platform's: locales disagree on negative formats ("-₴1", "₴-1", "(₴1)"), while the
 * design system needs one consistent rule (ADR-010: sign is always part of the text, color is never the only signal).
 * U+2212 MINUS SIGN is used instead of the hyphen-minus: same width as "+", reads correctly in VoiceOver/TalkBack.
 */
public fun MoneyFormatter.formatSigned(money: Money): String {
    val absolute = formatAbsolute(money)
    return when {
        money.isPositive -> "+$absolute"
        money.isNegative -> "−$absolute"
        else -> absolute
    }
}

/**
 * The platform formatter: `java.text.NumberFormat` on Android, `NSNumberFormatter` on iOS.
 *
 * @param languageTag BCP 47 tag ("uk-UA", "en-US"); `null` = the device locale. Prepared for the in-app language
 * switch (ADR-009): changing the language will create a new formatter instead of reading global state.
 */
public expect fun platformMoneyFormatter(languageTag: String? = null): MoneyFormatter

/**
 * Formatter for the device locale. A separate no-argument function so DI can reference it
 * (`create(::deviceMoneyFormatter)`) without relying on default arguments.
 */
public fun deviceMoneyFormatter(): MoneyFormatter = platformMoneyFormatter(languageTag = null)
