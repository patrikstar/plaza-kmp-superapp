package io.github.patrikstar.plaza.shared.kernel

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class PhoneNumberTest {

    private fun parsed(input: String, home: Country? = null) = PhoneNumber.parse(input, home)?.value

    @Test
    fun separatorsAndTheTrunkZeroDontMatter() {
        assertEquals("+380501234567", parsed("+380501234567"))
        assertEquals("+380501234567", parsed("+38 (050) 123-45-67"))
        assertEquals("+380501234567", parsed("00380 50 123 45 67"))
        assertEquals("+4915123456789", parsed("+49 (0) 151 23456789"))
        assertEquals("+390612345678", parsed("+39 06 1234 5678"), "Italy keeps the zero")
    }

    @Test
    fun aNumberWithoutACountryCodeIsOfTheHomeCountry() {
        assertEquals("+380501234567", parsed("050 123 45 67", Country.UA))
        assertEquals("+33612345678", parsed("06 12 34 56 78", Country.FR))
        assertNull(parsed("0501234567"))
    }

    @Test
    fun theLengthIsTheCountrys() {
        assertNull(parsed("+38050123456"))
        assertNull(parsed("+3805012345678"))
        assertNull(parsed("+351 91234567"))
        assertEquals("+3726441234", parsed("+372 644 1234"))
    }

    @Test
    fun aNumberFromElsewhereNeedsOnlyAPossibleLength() {
        assertEquals("+48512345678", parsed("+48 512 345 678", Country.DE))
        assertNull(parsed("+1234567"))
        assertNull(parsed("+1234567890123456"))
        assertNull(parsed("+48 512 abc 678"))
        assertNull(parsed(""))
    }

    @Test
    fun formattingFollowsTheTyping() {
        assertEquals(
            listOf("", "+", "+38", "+380", "+380 5", "+380 50 1", "+380 50 123 45 67", "+380 50 123 45 678"),
            listOf("", "+", "+38", "+380", "+3805", "+380501", "+380501234567", "+3805012345678")
                .map(PhoneNumber::format),
        )
        assertEquals("+33 6 12 34 56 78", PhoneNumber.parse("+33612345678")?.formatted)
        assertEquals("+48512345678", PhoneNumber.format("+48512345678"))
        assertEquals("0501234567", PhoneNumber.format("0501234567"))
    }

    @Test
    fun aDialCodeAloneIsNoNumberYet() {
        assertTrue(PhoneNumber.isOnlyDialCode("+380"))
        assertFalse(PhoneNumber.isOnlyDialCode("+3805"))
        assertFalse(PhoneNumber.isOnlyDialCode(""))
    }

    @Test
    fun personalDataStaysOutOfLogs() {
        assertFalse("50" in PhoneNumber.parse("+380501234567").toString())
    }
}
