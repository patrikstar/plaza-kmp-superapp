package io.github.patrikstar.plaza.server.auth

import io.github.patrikstar.plaza.feature.auth.contract.AuthApiErrorCodes
import io.github.patrikstar.plaza.feature.auth.contract.SignUpRequest
import io.github.patrikstar.plaza.feature.auth.contract.SignUpRules
import io.github.patrikstar.plaza.feature.profile.contract.ProfileApiErrorCodes
import io.github.patrikstar.plaza.feature.profile.contract.ProfileFields
import io.github.patrikstar.plaza.feature.profile.contract.UpdateProfileRequest
import io.github.patrikstar.plaza.server.common.validationFailed
import io.github.patrikstar.plaza.shared.contract.FieldError
import io.github.patrikstar.plaza.shared.contract.ValidationCodes
import io.github.patrikstar.plaza.shared.kernel.Country
import io.github.patrikstar.plaza.shared.kernel.PersonRules
import io.github.patrikstar.plaza.shared.kernel.PhoneNumber
import java.time.LocalDate
import java.time.format.DateTimeParseException

internal class ValidSignUp(val person: PersonalData, val email: String, val password: String)

/** All that is wrong at once, so the user doesn't fix one field after another. */
internal fun SignUpRequest.validated(today: LocalDate): ValidSignUp {
    val firstName = firstName.trim()
    val lastName = lastName.trim()
    val birthDate = parseDate(birthDate)
    val country = Country.of(country)
    val email = normalizeEmail(email)
    val errors = listOfNotNull(
        nameError(firstName)?.let { FieldError("firstName", it) },
        nameError(lastName)?.let { FieldError("lastName", it) },
        birthDateError(birthDate, today)?.let { FieldError("birthDate", it) },
        ValidationCodes.INVALID_FORMAT.takeIf { country == null }?.let { FieldError("country", it) },
        phoneError(phone)?.let { FieldError("phone", it) },
        emailError(email)?.let { FieldError("email", it) },
        passwordError(password)?.let { FieldError("password", it) },
    )
    if (birthDate == null || country == null || errors.isNotEmpty()) throw validationFailed(errors)
    return ValidSignUp(PersonalData(firstName, lastName, birthDate, country, phone), email, password)
}

/** Which of [ProfileFields] may be changed: what the bank was told stays, but what was never said can be added. */
internal fun PersonalData.editable(isIdentityCheckSent: Boolean): List<String> =
    if (isIdentityCheckSent) {
        ProfileFields.ALL.filter { it == ProfileFields.PHONE || value(it) == null }
    } else {
        ProfileFields.ALL
    }

/** All that is wrong at once, by the rules of a sign-up. */
internal fun PersonalData.changedBy(
    request: UpdateProfileRequest,
    editable: List<String>,
    today: LocalDate,
): PersonalData {
    val firstName = request.firstName?.trim()
    val lastName = request.lastName?.trim()
    val birthDate = request.birthDate?.let(::parseDate)
    val country = request.country?.let(Country::of)
    val changes = mapOf(
        ProfileFields.FIRST_NAME to firstName,
        ProfileFields.LAST_NAME to lastName,
        ProfileFields.BIRTH_DATE to request.birthDate,
        ProfileFields.COUNTRY to request.country,
        ProfileFields.PHONE to request.phone,
    ).filter { (field, new) -> new != null && new != value(field) }
    val errors = changes.keys.mapNotNull { field ->
        val code = if (field !in editable) {
            ProfileApiErrorCodes.FIELD_LOCKED
        } else {
            when (field) {
                ProfileFields.FIRST_NAME -> nameError(firstName.orEmpty())
                ProfileFields.LAST_NAME -> nameError(lastName.orEmpty())
                ProfileFields.BIRTH_DATE -> birthDateError(birthDate, today)
                ProfileFields.COUNTRY -> ValidationCodes.INVALID_FORMAT.takeIf { country == null }
                else -> phoneError(request.phone.orEmpty())
            }
        }
        code?.let { FieldError(field, it) }
    }
    if (errors.isNotEmpty()) throw validationFailed(errors)
    return PersonalData(
        firstName = firstName ?: this.firstName,
        lastName = lastName ?: this.lastName,
        birthDate = birthDate ?: this.birthDate,
        country = country ?: this.country,
        phone = request.phone ?: phone,
    )
}

/** As it travels. */
private fun PersonalData.value(field: String): String? = when (field) {
    ProfileFields.FIRST_NAME -> firstName
    ProfileFields.LAST_NAME -> lastName
    ProfileFields.BIRTH_DATE -> birthDate?.toString()
    ProfileFields.COUNTRY -> country.code
    ProfileFields.PHONE -> phone
    else -> error("Not a field of the profile: $field")
}

/** The same rule as for a new account. */
internal fun requireNewPassword(password: String) {
    passwordError(password)?.let { throw validationFailed(listOf(FieldError("newPassword", it))) }
}

/** Normalized. Whether it has an account is another question. */
internal fun requireEmail(email: String): String = normalizeEmail(email).also { normalized ->
    emailError(normalized)?.let { throw validationFailed(listOf(FieldError("email", it))) }
}

/** One address is one account, however it is typed. */
internal fun normalizeEmail(email: String): String = email.trim().lowercase()

private fun nameError(name: String): String? = when {
    name.isEmpty() -> ValidationCodes.REQUIRED
    name.length > PersonRules.MAX_NAME_LENGTH -> ValidationCodes.TOO_LONG
    name.any(Char::isISOControl) -> ValidationCodes.INVALID_FORMAT
    else -> null
}

private fun parseDate(text: String): LocalDate? = try {
    LocalDate.parse(text)
} catch (_: DateTimeParseException) {
    null
}

private fun birthDateError(date: LocalDate?, today: LocalDate): String? = when {
    date == null || date.isAfter(today) || date.year < EARLIEST_BIRTH_YEAR -> ValidationCodes.INVALID_FORMAT
    date.plusYears(PersonRules.MIN_AGE_YEARS.toLong()).isAfter(today) -> AuthApiErrorCodes.TOO_YOUNG
    else -> null
}

private fun phoneError(phone: String): String? = when {
    phone.isEmpty() -> ValidationCodes.REQUIRED
    PhoneNumber.parse(phone)?.value != phone -> ValidationCodes.INVALID_FORMAT
    else -> null
}

private fun emailError(email: String): String? = when {
    email.isEmpty() -> ValidationCodes.REQUIRED
    email.length > SignUpRules.MAX_EMAIL_LENGTH -> ValidationCodes.TOO_LONG
    !email.matches(EMAIL) -> ValidationCodes.INVALID_FORMAT
    else -> null
}

private fun passwordError(password: String): String? = when {
    password.isEmpty() -> ValidationCodes.REQUIRED
    password.length < SignUpRules.MIN_PASSWORD_LENGTH -> ValidationCodes.TOO_SHORT
    password.length > SignUpRules.MAX_PASSWORD_LENGTH -> ValidationCodes.TOO_LONG
    else -> null
}

private const val EARLIEST_BIRTH_YEAR = 1900

/** `something@something.tld`, as in the app: whether the address exists is what the code proves. */
private val EMAIL = Regex("""[^\s@<>,;:"()\[\]\\]+@[^\s@<>,;:"()\[\]\\]+\.[^\s@<>,;:"()\[\]\\.]+""")
