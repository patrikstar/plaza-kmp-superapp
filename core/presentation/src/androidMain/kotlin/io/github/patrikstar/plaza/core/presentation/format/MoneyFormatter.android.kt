package io.github.patrikstar.plaza.core.presentation.format

import io.github.patrikstar.plaza.shared.kernel.Money
import java.math.BigDecimal
import java.text.NumberFormat
import java.util.Locale
import java.util.Currency as JavaCurrency

public actual fun platformMoneyFormatter(languageTag: String?): MoneyFormatter =
    JavaMoneyFormatter(if (languageTag == null) Locale.getDefault() else Locale.forLanguageTag(languageTag))

private class JavaMoneyFormatter(private val locale: Locale) : MoneyFormatter {

    override fun formatAbsolute(money: Money): String {
        val digits = money.currency.fractionDigits
        // NumberFormat is mutable and not thread-safe: a new instance per call instead of a shared one.
        val format = NumberFormat.getCurrencyInstance(locale).apply {
            currency = JavaCurrency.getInstance(money.currency.code)
            minimumFractionDigits = digits
            maximumFractionDigits = digits
        }
        // BigDecimal(unscaled = minor units, scale = fraction digits): 123456 with scale 2 is exactly 1234.56.
        // No Double anywhere, so nothing is rounded on the way to the screen.
        return format.format(BigDecimal.valueOf(money.amountMinor, digits).abs())
    }
}
