package io.github.patrikstar.plaza.core.presentation.format

import io.github.patrikstar.plaza.shared.kernel.Money
import platform.Foundation.NSDecimalNumber
import platform.Foundation.NSLocale
import platform.Foundation.NSNumberFormatter
import platform.Foundation.NSNumberFormatterCurrencyStyle
import platform.Foundation.currentLocale

public actual fun platformMoneyFormatter(languageTag: String?): MoneyFormatter =
    AppleMoneyFormatter(fixedLocale = languageTag?.let { NSLocale(localeIdentifier = it) })

/** [fixedLocale] `null` follows the device locale, read on every call so a locale change applies immediately. */
private class AppleMoneyFormatter(private val fixedLocale: NSLocale?) : MoneyFormatter {

    override fun formatAbsolute(money: Money): String {
        val digits = money.currency.fractionDigits.toULong()
        val formatter = NSNumberFormatter().apply {
            numberStyle = NSNumberFormatterCurrencyStyle
            locale = fixedLocale ?: NSLocale.currentLocale
            currencyCode = money.currency.code
            minimumFractionDigits = digits
            maximumFractionDigits = digits
        }
        // Exact decimal = mantissa × 10^exponent: 123456 × 10^-2 = 1234.56.
        val number = NSDecimalNumber(
            mantissa = magnitude(money.amountMinor),
            exponent = (-money.currency.fractionDigits).toShort(),
            isNegative = false,
        )
        return formatter.stringFromNumber(number) ?: "${money.currency.code} $number"
    }

    /** `abs(Long.MIN_VALUE)` overflows; the two's-complement form does not. */
    private fun magnitude(value: Long): ULong =
        if (value < 0) 0uL - value.toULong() else value.toULong()
}
