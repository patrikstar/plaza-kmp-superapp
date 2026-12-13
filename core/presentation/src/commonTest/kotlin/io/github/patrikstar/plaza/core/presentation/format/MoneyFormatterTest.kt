package io.github.patrikstar.plaza.core.presentation.format

import io.github.patrikstar.plaza.shared.kernel.Currency
import io.github.patrikstar.plaza.shared.kernel.Money
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Runs against the REAL platform formatter: JVM locale data in host tests, ICU/Foundation on the iOS simulator. */
class MoneyFormatterTest {

    private val usFormatter = platformMoneyFormatter("en-US")

    @Test
    fun formatsUsdInUsLocale() {
        assertEquals("$1,234.56", usFormatter.formatAbsolute(Money(123_456, Currency.USD)))
    }

    @Test
    fun absoluteDropsTheSign() {
        assertEquals("$1,234.56", usFormatter.formatAbsolute(Money(-123_456, Currency.USD)))
    }

    @Test
    fun signedUsesPlusAndTrueMinus() {
        assertEquals("+$0.50", usFormatter.formatSigned(Money(50, Currency.USD)))
        assertEquals("−$0.50", usFormatter.formatSigned(Money(-50, Currency.USD)))
        assertEquals("$0.00", usFormatter.formatSigned(Money(0, Currency.USD)))
    }

    @Test
    fun ukrainianLocaleUsesCommaAndHryvnia() {
        // Exact spacing differs between platforms (no-break space vs narrow no-break space), so check the parts.
        val text = platformMoneyFormatter("uk-UA").formatAbsolute(Money(123_456, Currency.UAH))
        assertTrue("234,56" in text, "Expected decimal comma in '$text'")
        assertTrue("₴" in text || "грн" in text, "Expected hryvnia sign in '$text'")
    }

    @Test
    fun hugeAmountsAreExact() {
        // 2^53 + 1 minor units: a Double would print ...992 instead of ...993.
        val text = usFormatter.formatAbsolute(Money(9_007_199_254_740_993, Currency.USD))
        assertEquals("$90,071,992,547,409.93", text)
    }

    @Test
    fun minValueDoesNotOverflow() {
        val text = usFormatter.formatAbsolute(Money(Long.MIN_VALUE, Currency.USD))
        assertEquals("$92,233,720,368,547,758.08", text)
    }

    @Test
    fun formatsUnknownCurrencyCode() {
        val text = usFormatter.formatAbsolute(Money(123_456, Currency("XYZ", 2)))
        assertTrue("XYZ" in text, "Expected the currency code in '$text'")
        assertTrue("1,234.56" in text, "Expected the amount in '$text'")
    }
}
