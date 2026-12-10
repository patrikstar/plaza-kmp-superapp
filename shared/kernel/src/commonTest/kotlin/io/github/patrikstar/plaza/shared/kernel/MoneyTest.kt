package io.github.patrikstar.plaza.shared.kernel

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class MoneyTest {

    private fun uah(minor: Long) = Money(minor, Currency.UAH)

    @Test
    fun addsAndSubtractsInMinorUnitsExactly() {
        // The classic floating point trap: 0.10 + 0.20 must be exactly 0.30.
        assertEquals(uah(30), uah(10) + uah(20))
        assertEquals(uah(-5), uah(10) - uah(15))
        assertEquals(uah(-10), -uah(10))
    }

    @Test
    fun signHelpers() {
        assertTrue(uah(1).isPositive)
        assertTrue(uah(-1).isNegative)
        assertTrue(Money.zero(Currency.UAH).isZero)
    }

    @Test
    fun differentCurrenciesCannotBeMixed() {
        val eur = Money(100, Currency.EUR)
        assertFailsWith<IllegalArgumentException> { uah(100) + eur }
        assertFailsWith<IllegalArgumentException> { uah(100) < eur }
    }

    @Test
    fun overflowFailsInsteadOfWrappingAround() {
        assertFailsWith<ArithmeticException> { uah(Long.MAX_VALUE) + uah(1) }
        assertFailsWith<ArithmeticException> { uah(Long.MIN_VALUE) - uah(1) }
        assertFailsWith<ArithmeticException> { -uah(Long.MIN_VALUE) }
    }

    @Test
    fun comparesWithinOneCurrency() {
        assertTrue(uah(100) > uah(99))
        assertEquals(listOf(uah(-1), uah(0), uah(5)), listOf(uah(5), uah(-1), uah(0)).sorted())
    }

    @Test
    fun rejectsInvalidCurrencyCodes() {
        assertFailsWith<IllegalArgumentException> { Currency("uah", 2) }
        assertFailsWith<IllegalArgumentException> { Currency("HRYV", 2) }
    }
}
