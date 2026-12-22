package io.github.patrikstar.plaza.shared.kernel

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class IbanTest {

    @Test
    fun aValidIbanParsesWhateverTheSpacesAndCase() {
        val iban = Iban.parse("ua21 3223 1300 0002 6007 2335 6600 1")!!

        assertEquals("UA213223130000026007233566001", iban.value)
        assertEquals("UA", iban.countryCode)
        assertEquals("UA21 3223 1300 0002 6007 2335 6600 1", iban.grouped)
        assertEquals("UA21 … 6001", iban.short)
    }

    @Test
    fun aMistypedCharacterFailsTheCheckDigits() {
        assertNull(Iban.parse("UA213223130000026007233566002"))
        assertNull(Iban.parse("DE89370400440532013001"))
    }

    @Test
    fun theLengthMustFitTheCountry() {
        assertNull(Iban.parse("UA21322313000002600723356600"))
        assertNull(Iban.parse("XX89370400440532013000"))
        assertNull(Iban.parse(""))
    }

    @Test
    fun checkDigitsCanBeMadeForADomesticNumber() {
        assertEquals("DE89370400440532013000", Iban.of("DE", "370400440532013000").value)
    }

    @Test
    fun ukrainianAccountsHoldForeignMoneyAndEuroAreaOnesOnlyTheEuro() {
        val ukrainian = Iban.parse("UA213223130000026007233566001")!!
        val german = Iban.parse("DE89370400440532013000")!!
        val polish = Iban.of("PL", "109010140000071219812874")

        assertTrue(listOf(Currency.UAH, Currency.EUR, Currency.USD).all(ukrainian::takes))
        assertFalse(ukrainian.takes(Currency("PLN", 2)))
        assertTrue(german.takes(Currency.EUR))
        assertFalse(german.takes(Currency.UAH))
        assertFalse(polish.takes(Currency.EUR))
    }
}
