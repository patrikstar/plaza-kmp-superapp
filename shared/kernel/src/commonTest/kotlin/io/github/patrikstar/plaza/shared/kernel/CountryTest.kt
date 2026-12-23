package io.github.patrikstar.plaza.shared.kernel

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class CountryTest {

    @Test
    fun codesAreExact() {
        assertEquals(Country.UA, Country.of("UA"))
        assertNull(Country.of("ua"))
        assertNull(Country.of("PL"))
    }

    @Test
    fun theCurrencyIsTheCountrys() {
        assertEquals(Currency.UAH, Country.UA.currency)
        assertEquals(setOf(Currency.EUR), (Country.entries - Country.UA).map { it.currency }.toSet())
    }

    /** Otherwise the country of a number would depend on the order of the list. */
    @Test
    fun noDialCodeBeginsAnother() {
        for (one in Country.entries) {
            assertEquals(listOf(one), Country.entries.filter { it.dialCode.startsWith(one.dialCode) })
        }
    }

    /** The last group takes the digits that are left, so it needs some. */
    @Test
    fun theGroupsFitTheLongestCommonNumber() {
        for (country in Country.entries) {
            assertEquals(true, country.phoneGroups.dropLast(1).sum() < country.nationalDigits.last, country.code)
        }
    }
}
