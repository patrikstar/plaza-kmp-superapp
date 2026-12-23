package io.github.patrikstar.plaza.server.auth

import io.github.patrikstar.plaza.feature.auth.contract.AuthApiErrorCodes
import io.github.patrikstar.plaza.feature.auth.contract.SignUpRequest
import io.github.patrikstar.plaza.feature.auth.contract.SignUpRules
import io.github.patrikstar.plaza.server.common.validationFailed
import io.github.patrikstar.plaza.shared.contract.FieldError
import io.github.patrikstar.plaza.shared.contract.ValidationCodes
import java.time.LocalDate
import java.time.format.DateTimeParseException

internal class ValidSignUp(val person: PersonalData, val email: String, val password: String)

/** All that is wrong at once, so the user doesn't fix one field after another. */
internal fun SignUpRequest.validated(today: LocalDate): ValidSignUp {
    val firstName = firstName.trim()
    val lastName = lastName.trim()
    val birthDate = parseDate(birthDate)
    val email = normalizeEmail(email)
    val errors = listOfNotNull(
        nameError(firstName)?.let { FieldError("firstName", it) },
        nameError(lastName)?.let { FieldError("lastName", it) },
        birthDateError(birthDate, today)?.let { FieldError("birthDate", it) },
        phoneError(phone)?.let { FieldError("phone", it) },
        emailError(email)?.let { FieldError("email", it) },
        passwordError(password)?.let { FieldError("password", it) },
    )
    if (birthDate == null || errors.isNotEmpty()) throw validationFailed(errors)
    return ValidSignUp(PersonalData(firstName, lastName, birthDate, phone), email, password)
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
    name.length > SignUpRules.MAX_NAME_LENGTH -> ValidationCodes.TOO_LONG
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
    date.plusYears(SignUpRules.MIN_AGE_YEARS.toLong()).isAfter(today) -> AuthApiErrorCodes.TOO_YOUNG
    else -> null
}

private fun phoneError(phone: String): String? = when {
    phone.isEmpty() -> ValidationCodes.REQUIRED
    !phone.matches(PHONE) -> ValidationCodes.INVALID_FORMAT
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

/** A country code never starts with zero. Whether the number is in use isn't checked: nothing is sent to it. */
private val PHONE = Regex("""\+[1-9]\d{${SignUpRules.MIN_PHONE_DIGITS - 1},${SignUpRules.MAX_PHONE_DIGITS - 1}}""")

/** `something@something.tld`, as in the app: whether the address exists is what the code proves. */
private val EMAIL = Regex("""[^\s@<>,;:"()\[\]\\]+@[^\s@<>,;:"()\[\]\\]+\.[^\s@<>,;:"()\[\]\\.]+""")
