package io.github.patrikstar.plaza.server.kyc

import io.github.patrikstar.plaza.feature.kyc.contract.ApplicationDetails
import io.github.patrikstar.plaza.feature.kyc.contract.DocumentTypes
import io.github.patrikstar.plaza.feature.kyc.contract.KycApiErrorCodes
import io.github.patrikstar.plaza.feature.kyc.contract.KycRules
import io.github.patrikstar.plaza.feature.kyc.contract.PhotoKinds
import io.github.patrikstar.plaza.server.common.validationFailed
import io.github.patrikstar.plaza.shared.contract.FieldError
import io.github.patrikstar.plaza.shared.contract.ValidationCodes
import java.time.LocalDate
import java.time.format.DateTimeParseException

/** What was left empty counts as not filled in. */
internal fun ApplicationDetails.trimmed() = ApplicationDetails(
    firstName = firstName.filled(),
    lastName = lastName.filled(),
    birthDate = birthDate.filled(),
    taxNumber = taxNumber.filled(),
    documentType = documentType.filled(),
    documentNumber = documentNumber.filled()?.uppercase(),
    documentExpiresOn = documentExpiresOn.filled(),
    country = country.filled(),
    city = city.filled(),
    street = street.filled(),
    postalCode = postalCode.filled(),
    currency = currency.filled(),
)

internal val ApplicationDetails.fullName: String get() = "$firstName $lastName"

internal fun ApplicationDetails.withNumbers(change: (String?) -> String?) =
    with(taxNumber = change(taxNumber), documentNumber = change(documentNumber))

internal fun ApplicationDetails.withCountry(country: String?) = with(country = country)

private fun ApplicationDetails.with(
    taxNumber: String? = this.taxNumber,
    documentNumber: String? = this.documentNumber,
    country: String? = this.country,
) = ApplicationDetails(
    firstName = firstName,
    lastName = lastName,
    birthDate = birthDate,
    taxNumber = taxNumber,
    documentType = documentType,
    documentNumber = documentNumber,
    documentExpiresOn = documentExpiresOn,
    country = country,
    city = city,
    street = street,
    postalCode = postalCode,
    currency = currency,
)

/** A draft may be unfinished or wrong, but not endless, and PostgreSQL can't store every character. */
internal fun ApplicationDetails.requireStorable() {
    refuse(fields().mapNotNull { (name, value) -> storageError(value)?.let { FieldError(name, it) } })
}

internal fun requireComplete(details: ApplicationDetails, photos: List<String>, today: LocalDate) {
    val missingPhotos = PhotoKinds.neededFor(details.documentType) - photos.toSet()
    refuse(details.problems(today) + missingPhotos.map { FieldError("photos.$it", ValidationCodes.REQUIRED) })
}

private fun ApplicationDetails.problems(today: LocalDate): List<FieldError> {
    val problems = mapOf(
        "firstName" to firstName.problem { nameProblem(it) },
        "lastName" to lastName.problem { nameProblem(it) },
        "birthDate" to birthDate.problem { text ->
            dateProblem(text) { date ->
                when {
                    date.isAfter(today) -> ValidationCodes.INVALID_FORMAT
                    date.plusYears(KycRules.MIN_AGE_YEARS.toLong()).isAfter(today) -> KycApiErrorCodes.TOO_YOUNG
                    else -> null
                }
            }
        },
        "taxNumber" to taxNumber.problem { invalidUnless(TAX_NUMBER.matches(it)) },
        "documentType" to documentType.problem { invalidUnless(it in DOCUMENT_NUMBERS) },
        "documentNumber" to documentNumber.problem { number ->
            invalidUnless(DOCUMENT_NUMBERS[documentType]?.matches(number) != false)
        },
        "documentExpiresOn" to documentExpiresOn.problem { text ->
            dateProblem(text) { KycApiErrorCodes.DOCUMENT_EXPIRED.takeIf { _ -> it.isBefore(today) } }
        },
        "country" to country.problem { null },
        "city" to city.problem { null },
        "street" to street.problem { null },
        "postalCode" to postalCode.problem { code ->
            ValidationCodes.TOO_LONG.takeIf { code.length > KycRules.MAX_POSTAL_CODE_LENGTH }
        },
        "currency" to currency.problem { invalidUnless(it in KycRules.CURRENCIES) },
    )
    return problems.mapNotNull { (name, code) -> code?.let { FieldError(name, it) } }
}

private fun ApplicationDetails.fields(): Map<String, String?> = mapOf(
    "firstName" to firstName,
    "lastName" to lastName,
    "birthDate" to birthDate,
    "taxNumber" to taxNumber,
    "documentType" to documentType,
    "documentNumber" to documentNumber,
    "documentExpiresOn" to documentExpiresOn,
    "country" to country,
    "city" to city,
    "street" to street,
    "postalCode" to postalCode,
    "currency" to currency,
)

private fun refuse(errors: List<FieldError>) {
    if (errors.isNotEmpty()) throw validationFailed(errors)
}

private fun String?.filled(): String? = this?.trim()?.ifEmpty { null }

private fun String?.problem(check: (String) -> String?): String? =
    if (this == null) ValidationCodes.REQUIRED else check(this)

private fun storageError(value: String?): String? = when {
    value == null -> null
    value.length > KycRules.MAX_TEXT_LENGTH -> ValidationCodes.TOO_LONG
    value.any(Char::isISOControl) -> ValidationCodes.INVALID_FORMAT
    else -> null
}

private fun nameProblem(name: String): String? = invalidUnless(isLatinName(name))

internal fun isLatinName(name: String): Boolean = LATIN_NAME.matches(name)

private fun dateProblem(text: String, check: (LocalDate) -> String?): String? {
    val date = try {
        LocalDate.parse(text)
    } catch (_: DateTimeParseException) {
        return ValidationCodes.INVALID_FORMAT
    }
    return check(date)
}

private fun invalidUnless(isValid: Boolean): String? = ValidationCodes.INVALID_FORMAT.takeUnless { isValid }

private val LATIN_NAME = Regex("[A-Za-z]([A-Za-z' -]*[A-Za-z])?")
private val TAX_NUMBER = Regex("[0-9]{${KycRules.TAX_NUMBER_LENGTH}}")
private val DOCUMENT_NUMBERS = mapOf(
    DocumentTypes.ID_CARD to Regex("[0-9]{9}"),
    DocumentTypes.PASSPORT to Regex("[A-Z]{2}[0-9]{6}"),
)
