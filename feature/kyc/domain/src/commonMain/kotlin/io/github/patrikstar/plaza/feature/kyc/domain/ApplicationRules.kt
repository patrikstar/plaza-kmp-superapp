package io.github.patrikstar.plaza.feature.kyc.domain

import io.github.patrikstar.plaza.shared.kernel.Currency
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.plus

/** What an application must look like to be sent (ADR-037). The server checks it again. */
public object ApplicationRules {
    public const val MIN_AGE_YEARS: Int = 18
    public const val MAX_TEXT_LENGTH: Int = 70
    public const val MAX_POSTAL_CODE_LENGTH: Int = 12
    public const val TAX_NUMBER_LENGTH: Int = 10
    public val CURRENCIES: List<Currency> = listOf(Currency.UAH, Currency.EUR, Currency.USD)

    /** Latin letters, with spaces, hyphens and apostrophes between them. */
    public fun isName(text: String): Boolean = LATIN_NAME.matches(text)

    public fun isTaxNumber(text: String): Boolean = TAX_NUMBER.matches(text)

    public fun isDocumentNumber(type: DocumentType, text: String): Boolean = when (type) {
        DocumentType.IdCard -> ID_CARD_NUMBER
        DocumentType.Passport -> PASSPORT_NUMBER
    }.matches(text)

    public fun isOldEnough(birthDate: LocalDate, today: LocalDate): Boolean =
        birthDate.plus(MIN_AGE_YEARS, DateTimeUnit.YEAR) <= today

    /** A passport has one page to show. */
    public fun photosWith(type: DocumentType): Set<PhotoKind> = when (type) {
        DocumentType.IdCard -> setOf(PhotoKind.DocumentFront, PhotoKind.DocumentBack, PhotoKind.Selfie)
        DocumentType.Passport -> setOf(PhotoKind.DocumentFront, PhotoKind.Selfie)
    }

    /** A document is valid on its last day, too. */
    public fun isDocumentValid(expiresOn: LocalDate, today: LocalDate): Boolean = expiresOn >= today

    private val LATIN_NAME = Regex("[A-Za-z]([A-Za-z' -]*[A-Za-z])?")
    private val TAX_NUMBER = Regex("[0-9]{$TAX_NUMBER_LENGTH}")
    private val ID_CARD_NUMBER = Regex("[0-9]{9}")
    private val PASSPORT_NUMBER = Regex("[A-Z]{2}[0-9]{6}")
}
