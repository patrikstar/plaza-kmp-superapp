package io.github.patrikstar.plaza.core.presentation.format

import io.github.patrikstar.plaza.shared.kernel.Money
import platform.Foundation.NSDecimalNumber
import platform.Foundation.NSLocale
import platform.Foundation.NSNumberFormatter
import platform.Foundation.NSNumberFormatterCurrencyStyle
import platform.Foundation.currentLocale

public actual fun platformMoneyFormatter(languageTag: String?): MoneyFormatter =
    AppleMoneyFormatter(if (languageTag == null) NSLocale.currentLocale else NSLocale(localeIdentifier = languageTag))

private class AppleMoneyFormatter(private val locale: NSLocale) : MoneyFormatter {

    override fun formatAbsolute(money: Money): String {
        val digits = money.currency.fractionDigits.toULong()
        // NSNumberFormatter is documented as thread-safe on iOS 7+, but it is cheap enough to create per call,
        // and a per-call instance mirrors the Android side.
        val formatter = NSNumberFormatter().apply {
            numberStyle = NSNumberFormatterCurrencyStyle
            locale = this@AppleMoneyFormatter.locale
            currencyCode = money.currency.code
            minimumFractionDigits = digits
            maximumFractionDigits = digits
        }
        // Exact decimal = mantissa × 10^exponent: 123456 × 10^-2 = 1234.56 (Foundation's BigDecimal counterpart).
        val number = NSDecimalNumber(
            mantissa = magnitude(money.amountMinor),
            exponent = (-money.currency.fractionDigits).toShort(),
            isNegative = false,
        )
        return formatter.stringFromNumber(number) ?: "${money.currency.code} $number"
    }

    /** |value| as ULong. Plain `abs(Long.MIN_VALUE)` overflows; the two's-complement trick doesn't. */
    private fun magnitude(value: Long): ULong =
        if (value < 0) 0uL - value.toULong() else value.toULong()
}
