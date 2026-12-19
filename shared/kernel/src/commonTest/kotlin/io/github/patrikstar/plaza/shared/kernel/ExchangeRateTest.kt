package io.github.patrikstar.plaza.shared.kernel

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class ExchangeRateTest {

    private val jpy = Currency("JPY", 0)
    private val eurToUah = ExchangeRate.parse(Currency.EUR, Currency.UAH, "48.498")

    @Test
    fun parsesDecimalLiterals() {
        assertEquals(ExchangeRate(Currency.EUR, Currency.UAH, 48498, 3), eurToUah)
        assertEquals(
            ExchangeRate(Currency.EUR, Currency.USD, 1071, 3),
            ExchangeRate.parse(Currency.EUR, Currency.USD, "1.0710"),
        )
        assertEquals(
            ExchangeRate(Currency.UAH, Currency.EUR, 206, 4),
            ExchangeRate.parse(Currency.UAH, Currency.EUR, "0.0206"),
        )
        assertEquals(ExchangeRate(Currency.EUR, jpy, 163, 0), ExchangeRate.parse(Currency.EUR, jpy, "163"))
        assertEquals(ExchangeRate(Currency.EUR, jpy, 1630, 0), ExchangeRate.parse(Currency.EUR, jpy, "1.63E3"))
        assertEquals(
            ExchangeRate(Currency.UAH, Currency.USD, 61, 6),
            ExchangeRate.parse(Currency.UAH, Currency.USD, "6.1e-5"),
        )
    }

    @Test
    fun rejectsWhatIsNotAPositiveDecimal() {
        listOf("", "0", "0.000", "-1.5", "1,5", "abc", "1.2.3", "1e", "99999999999999999999").forEach { text ->
            assertFailsWith<IllegalArgumentException>(text) { ExchangeRate.parse(Currency.EUR, Currency.UAH, text) }
        }
    }

    @Test
    fun convertsBetweenMinorUnits() {
        // 100.00 EUR × 48.498 = 4849.80 UAH
        assertEquals(Money(4_849_80, Currency.UAH), eurToUah.convert(Money(100_00, Currency.EUR)))
        // 1.00 EUR × 163 = 163 JPY (no minor unit)
        assertEquals(Money(163, jpy), ExchangeRate.parse(Currency.EUR, jpy, "163").convert(Money(1_00, Currency.EUR)))
        // 500 JPY × 0.0061 = 3.05 EUR
        assertEquals(
            Money(3_05, Currency.EUR),
            ExchangeRate.parse(jpy, Currency.EUR, "0.0061").convert(Money(500, jpy)),
        )
    }

    @Test
    fun roundsHalfToEven() {
        val rate = ExchangeRate.parse(Currency.EUR, Currency.USD, "0.125")
        // 0.01 × 0.125 = 0.00125 → 0.00; 0.04 × 0.125 = 0.005 → 0.00 (even); 0.12 × 0.125 = 0.015 → 0.02 (even)
        assertEquals(Money(0, Currency.USD), rate.convert(Money(1, Currency.EUR)))
        assertEquals(Money(0, Currency.USD), rate.convert(Money(4, Currency.EUR)))
        assertEquals(Money(2, Currency.USD), rate.convert(Money(12, Currency.EUR)))
        // 0.13 × 0.125 = 0.01625 → 0.02 (above half)
        assertEquals(Money(2, Currency.USD), rate.convert(Money(13, Currency.EUR)))
    }

    @Test
    fun overflowThrowsInsteadOfWrapping() {
        assertFailsWith<ArithmeticException> { eurToUah.convert(Money(Long.MAX_VALUE / 10, Currency.EUR)) }
    }

    @Test
    fun convertingAnotherCurrencyIsABug() {
        assertFailsWith<IllegalArgumentException> { eurToUah.convert(Money(1_00, Currency.USD)) }
    }

    @Test
    fun plainStringKeepsTheDecimal() {
        assertEquals("48.498", eurToUah.toPlainString())
        assertEquals("0.0206", ExchangeRate.parse(Currency.UAH, Currency.EUR, "0.0206").toPlainString())
        assertEquals("163", ExchangeRate.parse(Currency.EUR, jpy, "163").toPlainString())
    }
}
