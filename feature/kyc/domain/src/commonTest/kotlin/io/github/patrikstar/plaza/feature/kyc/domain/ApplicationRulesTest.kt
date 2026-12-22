package io.github.patrikstar.plaza.feature.kyc.domain

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlinx.datetime.LocalDate

class ApplicationRulesTest {

    private val today = LocalDate(2026, 12, 22)

    @Test
    fun aNameIsInLatinLetters() {
        val names = listOf("Olena", "O", "Anna-Maria", "O'Neil", "Van der Berg")
        assertEquals(names, names.filter(ApplicationRules::isName))
        val others = listOf("", "Олена", "K0val", "-Olena", "Olena ")
        assertEquals(emptyList(), others.filter(ApplicationRules::isName))
    }

    @Test
    fun eachDocumentHasItsNumber() {
        assertTrue(ApplicationRules.isDocumentNumber(DocumentType.IdCard, "123456789"))
        assertFalse(ApplicationRules.isDocumentNumber(DocumentType.IdCard, "AB123456"))
        assertTrue(ApplicationRules.isDocumentNumber(DocumentType.Passport, "AB123456"))
        assertFalse(ApplicationRules.isDocumentNumber(DocumentType.Passport, "123456789"))
    }

    @Test
    fun eighteenIsReachedOnTheBirthday() {
        assertTrue(ApplicationRules.isOldEnough(LocalDate(2008, 12, 22), today))
        assertFalse(ApplicationRules.isOldEnough(LocalDate(2008, 12, 23), today))
    }

    @Test
    fun aDocumentIsValidOnItsLastDay() {
        assertTrue(ApplicationRules.isDocumentValid(today, today))
        assertFalse(ApplicationRules.isDocumentValid(LocalDate(2026, 12, 21), today))
    }

    @Test
    fun detailsDoNotShowInLogs() {
        val application = IdentityApplication(ApplicationStatus.Draft, PersonDetails(taxNumber = "1234567890"))
        assertFalse("1234567890" in application.toString())
    }
}
