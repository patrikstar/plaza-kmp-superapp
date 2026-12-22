package io.github.patrikstar.plaza.shared.kernel

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class CardNumberTest {

    @Test
    fun luhnAcceptsValidNumbersAndCatchesOneWrongDigit() {
        assertTrue(CardNumber.isLuhnValid("4111111111111111"))
        assertTrue(CardNumber.isLuhnValid("5555555555554444"))
        assertFalse(CardNumber.isLuhnValid("4111111111111112"))
        assertFalse(CardNumber.isLuhnValid("41111a1111111111"))
        assertFalse(CardNumber.isLuhnValid(""))
    }

    @Test
    fun luhnCatchesTwoSwappedNeighbours() {
        assertFalse(CardNumber.isLuhnValid("1411111111111111"))
    }

    @Test
    fun showsTheLastFourDigitsOrTheWholeNumberInGroups() {
        val number = CardNumber("4111111111111111")

        assertEquals("1111", number.last4)
        assertEquals("•••• 1111", number.masked)
        assertEquals("4111 1111 1111 1111", number.grouped)
        assertEquals(number.masked, number.toString())
    }

    @Test
    fun refusesWhatIsNotACardNumber() {
        assertFailsWith<IllegalArgumentException> { CardNumber("4111111111111112") }
        assertFailsWith<IllegalArgumentException> { CardNumber("411111111111") }
    }

    @Test
    fun theCheckDigitCompletesANumber() {
        assertEquals("4111111111111111", CardNumber.of("411111111111111").digits)
    }
}
