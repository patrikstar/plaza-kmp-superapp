package io.github.patrikstar.plaza.core.presentation.format

import io.github.patrikstar.plaza.shared.kernel.Currency
import io.github.patrikstar.plaza.shared.kernel.Money

/**
 * Parses an amount the user typed (ADR-018): "1 234,50", "12.5", "12.", ",5". Either `,` or `.` is the decimal
 * separator (keyboards differ by locale), so "1,234.50" is ambiguous and rejected. Integer math only.
 */
public object AmountParser {

    private const val NO_BREAK_SPACE = '\u00A0'
    private const val NARROW_NO_BREAK_SPACE = '\u202F'
    private const val THIN_SPACE = '\u2009'
    private val groupSeparators = setOf(' ', NO_BREAK_SPACE, NARROW_NO_BREAK_SPACE, THIN_SPACE)
    private val minusSigns = setOf('-', MINUS_SIGN)

    /** [AmountInputError.TooLarge] above [maxMinor], too. */
    public fun parse(input: String, currency: Currency, maxMinor: Long): AmountParseResult {
        val parsed = parse(input, currency)
        val isTooLarge = parsed is AmountParseResult.Valid && parsed.money.amountMinor > maxMinor
        return if (isTooLarge) AmountParseResult.Invalid(AmountInputError.TooLarge) else parsed
    }

    /** One end of a range, such as a filter by price: an empty field is an open end, not a mistake. */
    public fun parseBound(input: String, currency: Currency): AmountBound = when (val parsed = parse(input, currency)) {
        is AmountParseResult.Valid -> AmountBound(money = parsed.money)
        is AmountParseResult.Invalid -> AmountBound(error = parsed.error.takeIf { it != AmountInputError.Required })
    }

    public fun parse(input: String, currency: Currency): AmountParseResult {
        val text = input.filterNot { it in groupSeparators }
        if (text.isEmpty()) return AmountParseResult.Invalid(AmountInputError.Required)
        // An expense is always positive: a leading minus gets its own message instead of "invalid format".
        if (text.first() in minusSigns) return AmountParseResult.Invalid(AmountInputError.NotPositive)
        if (text.any { !it.isAsciiDigit() && !it.isDecimalSeparator() }) {
            return AmountParseResult.Invalid(AmountInputError.InvalidFormat)
        }
        if (text.count { it.isDecimalSeparator() } > 1) return AmountParseResult.Invalid(AmountInputError.InvalidFormat)

        val separatorIndex = text.indexOfFirst { it.isDecimalSeparator() }
        val integerDigits = if (separatorIndex < 0) text else text.substring(0, separatorIndex)
        val fractionDigits = if (separatorIndex < 0) "" else text.substring(separatorIndex + 1)
        if (integerDigits.isEmpty() && fractionDigits.isEmpty()) {
            return AmountParseResult.Invalid(AmountInputError.InvalidFormat)
        }
        if (fractionDigits.length > currency.fractionDigits) {
            return AmountParseResult.Invalid(AmountInputError.TooManyFractionDigits)
        }

        val minorDigits = integerDigits + fractionDigits.padEnd(currency.fractionDigits, '0')
        val amountMinor = minorDigits.trimStart('0').toLongOrNullOnOverflow()
            ?: return AmountParseResult.Invalid(AmountInputError.TooLarge)
        if (amountMinor == 0L) return AmountParseResult.Invalid(AmountInputError.NotPositive)
        return AmountParseResult.Valid(Money(amountMinor, currency))
    }

    /** The inverse of [parse] for prefilling a field: Money(123450, UAH) → "1234.50", Money(500, UAH) → "5". */
    public fun toInput(money: Money): String {
        require(!money.isNegative) { "Amounts typed by the user are never negative: $money" }
        val digits = money.currency.fractionDigits
        if (digits == 0) return money.amountMinor.toString()
        val text = money.amountMinor.toString().padStart(digits + 1, '0')
        val integer = text.dropLast(digits)
        val fraction = text.takeLast(digits)
        return if (fraction.all { it == '0' }) integer else "$integer.$fraction"
    }

    private fun Char.isAsciiDigit(): Boolean = this in '0'..'9'

    private fun Char.isDecimalSeparator(): Boolean = this == ',' || this == '.'

    /** Digits only (already checked); `""` is zero. */
    private fun String.toLongOrNullOnOverflow(): Long? {
        if (isEmpty()) return 0L
        var result = 0L
        for (char in this) {
            val digit = char - '0'
            if (result > (Long.MAX_VALUE - digit) / 10) return null
            result = result * 10 + digit
        }
        return result
    }
}

public sealed interface AmountParseResult {
    public data class Valid(val money: Money) : AmountParseResult
    public data class Invalid(val error: AmountInputError) : AmountParseResult
}

/** At most one of the two is set; neither when the end is open. */
public class AmountBound(public val money: Money? = null, public val error: AmountInputError? = null) {
    /** The two ends of a range are the wrong way round. */
    public fun isAbove(other: AmountBound): Boolean = money != null && other.money != null && money > other.money
}

/** [code]: ADR-009 field validation code. */
public enum class AmountInputError(public val code: String) {
    Required("validation.required"),
    InvalidFormat("validation.invalid_format"),
    TooManyFractionDigits("validation.invalid_format"),
    NotPositive("validation.out_of_range"),
    TooLarge("validation.out_of_range"),
}
