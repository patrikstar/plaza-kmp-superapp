package io.github.patrikstar.plaza.core.presentation.format

import io.github.patrikstar.plaza.shared.kernel.Money
import java.math.BigDecimal
import java.text.NumberFormat
import java.util.Currency as JavaCurrency
import java.util.Locale

public actual fun platformMoneyFormatter(languageTag: String?): MoneyFormatter =
    JavaMoneyFormatter(fixedLocale = languageTag?.let(Locale::forLanguageTag))

/** [fixedLocale] `null` follows the device locale, read on every call so a locale change applies immediately. */
private class JavaMoneyFormatter(private val fixedLocale: Locale?) : MoneyFormatter {

    override fun formatAbsolute(money: Money): String {
        val locale = fixedLocale ?: Locale.getDefault()
        val digits = money.currency.fractionDigits
        // Exact decimal from minor units, never a Double: 123456 with scale 2 is 1234.56.
        val amount = BigDecimal.valueOf(money.amountMinor, digits).abs()
        val javaCurrency = runCatching { JavaCurrency.getInstance(money.currency.code) }.getOrNull()
            ?: return "${money.currency.code} ${numberFormat(locale, digits).format(amount)}"
        // NumberFormat is mutable and not thread-safe: a new instance per call.
        val format = NumberFormat.getCurrencyInstance(locale).apply {
            currency = javaCurrency
            minimumFractionDigits = digits
            maximumFractionDigits = digits
        }
        return format.format(amount)
    }

    private fun numberFormat(locale: Locale, digits: Int): NumberFormat =
        NumberFormat.getNumberInstance(locale).apply {
            minimumFractionDigits = digits
            maximumFractionDigits = digits
        }
}
