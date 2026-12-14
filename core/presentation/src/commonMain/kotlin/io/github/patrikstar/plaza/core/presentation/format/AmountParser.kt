package io.github.patrikstar.plaza.core.presentation.format

import io.github.patrikstar.plaza.shared.kernel.Currency
import io.github.patrikstar.plaza.shared.kernel.Money

/**
 * Turns what the user typed into an amount field into [Money] — the inverse of [MoneyFormatter] (ADR-018).
 *
 * Accepted: digits with at most one decimal separator, `,` or `.` (keyboards differ by locale: "12,50" and
 * "12.50" are the same), and spaces as group separators ("1 234,50"; regular, no-break, narrow no-break and thin
 * spaces — what formatters and copy-paste produce). At most [Currency.fractionDigits] digits after the separator;
 * "12." and ",5" are fine (typing in progress / leading zero omitted).
 *
 * Rejected, with an [AmountInputError]: empty input, anything else (letters, signs, two separators, "1,234.50"
 * — mixing both separators is ambiguous), too many fraction digits, zero or negative amounts, and amounts that don't
 * fit into `Long` minor units. Integer math only, so there is no floating-point rounding and no overflow.
 */
public object AmountParser {

    private val groupSeparators = setOf(' ', ' ', ' ', ' ')
    private val minusSigns = setOf('-', '−')

    public fun parse(input: String, currency: Currency): AmountParseResult {
        val text = input.filterNot { it in groupSeparators }
        if (text.isEmpty()) return AmountParseResult.Invalid(AmountInputError.Required)
        // An expense is always positive: a leading minus gets its own message instead of "invalid format".
        if (text.first() in minusSigns) return AmountParseResult.Invalid(AmountInputError.NotPositive)
        if (text.any { !it.isAsciiDigit() && it != ',' && it != '.' }) {
            return AmountParseResult.Invalid(AmountInputError.InvalidFormat)
        }
        val separators = text.count { it == ',' || it == '.' }
        if (separators > 1) return AmountParseResult.Invalid(AmountInputError.InvalidFormat)

        val separatorIndex = text.indexOfFirst { it == ',' || it == '.' }
        val integerDigits = if (separatorIndex < 0) text else text.substring(0, separatorIndex)
        val fractionDigits = if (separatorIndex < 0) "" else text.substring(separatorIndex + 1)
        if (integerDigits.isEmpty() && fractionDigits.isEmpty()) {
            return AmountParseResult.Invalid(AmountInputError.InvalidFormat)
        }
        if (fractionDigits.length > currency.fractionDigits) {
            return AmountParseResult.Invalid(AmountInputError.TooManyFractionDigits)
        }

        val minorDigits = integerDigits + fractionDigits.padEnd(currency.fractionDigits, '0')
        val amountMinor = minorDigits.trimStart('0').toLongOrNullExact()
            ?: return AmountParseResult.Invalid(AmountInputError.TooLarge)
        if (amountMinor == 0L) return AmountParseResult.Invalid(AmountInputError.NotPositive)
        return AmountParseResult.Valid(Money(amountMinor, currency))
    }

    private fun Char.isAsciiDigit(): Boolean = this in '0'..'9'

    /** Digits only (already checked). `""` is zero. `null` when the value doesn't fit into a `Long`. */
    private fun String.toLongOrNullExact(): Long? {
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

/**
 * Why an amount input is not accepted. [code] is the ADR-009 field validation code; the UI shows a localized text
 * per case.
 */
public enum class AmountInputError(public val code: String) {
    Required("validation.required"),
    InvalidFormat("validation.invalid_format"),
    TooManyFractionDigits("validation.invalid_format"),
    NotPositive("validation.out_of_range"),
    TooLarge("validation.out_of_range"),
}
