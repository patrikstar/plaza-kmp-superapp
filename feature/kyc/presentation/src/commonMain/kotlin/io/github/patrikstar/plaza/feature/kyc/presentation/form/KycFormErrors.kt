package io.github.patrikstar.plaza.feature.kyc.presentation.form

import io.github.patrikstar.plaza.feature.kyc.domain.ApplicationRules
import io.github.patrikstar.plaza.feature.kyc.domain.DocumentType
import io.github.patrikstar.plaza.feature.kyc.domain.PersonDetails
import kotlinx.datetime.LocalDate

/** What keeps these details from being sent, in the order of the form. */
internal fun PersonDetails.errors(today: LocalDate): Map<KycField, KycFieldError> = buildMap {
    fun check(field: KycField, error: KycFieldError?) {
        if (error != null) put(field, error)
    }
    check(KycField.FirstName, nameError(firstName))
    check(KycField.LastName, nameError(lastName))
    check(
        KycField.BirthDate,
        dateError(birthDate, KycFieldError.TooYoung) { ApplicationRules.isOldEnough(it, today) },
    )
    check(KycField.TaxNumber, textError(taxNumber, KycFieldError.TaxNumberFormat, ApplicationRules::isTaxNumber))
    check(KycField.DocumentType, KycFieldError.Required.takeIf { documentType == null })
    check(KycField.DocumentNumber, documentNumberError(documentType ?: DocumentType.IdCard, documentNumber))
    check(
        KycField.DocumentExpiresOn,
        dateError(documentExpiresOn, KycFieldError.DocumentExpired) { ApplicationRules.isDocumentValid(it, today) },
    )
    check(KycField.Country, lengthError(country))
    check(KycField.City, lengthError(city))
    check(KycField.Street, lengthError(street))
    check(KycField.PostalCode, lengthError(postalCode, ApplicationRules.MAX_POSTAL_CODE_LENGTH))
    check(KycField.Currency, KycFieldError.Required.takeIf { currency == null })
}

private fun nameError(name: String): KycFieldError? =
    lengthError(name) ?: KycFieldError.NotLatin.takeUnless { ApplicationRules.isName(name) }

private fun documentNumberError(type: DocumentType, number: String): KycFieldError? {
    val formatError = when (type) {
        DocumentType.IdCard -> KycFieldError.IdCardNumberFormat
        DocumentType.Passport -> KycFieldError.PassportNumberFormat
    }
    return textError(number, formatError) { ApplicationRules.isDocumentNumber(type, it) }
}

private fun lengthError(text: String, max: Int = ApplicationRules.MAX_TEXT_LENGTH): KycFieldError? =
    textError(text, KycFieldError.TooLong) { it.length <= max }

private fun textError(text: String, error: KycFieldError, isValid: (String) -> Boolean): KycFieldError? = when {
    text.isEmpty() -> KycFieldError.Required
    isValid(text) -> null
    else -> error
}

private fun dateError(date: LocalDate?, error: KycFieldError, isValid: (LocalDate) -> Boolean): KycFieldError? = when {
    date == null -> KycFieldError.Required
    isValid(date) -> null
    else -> error
}
