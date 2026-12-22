package io.github.patrikstar.plaza.feature.auth.presentation.signup

import io.github.patrikstar.plaza.feature.auth.domain.AccountRules
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.plus

/** [code]: ADR-009 field validation code. */
public enum class NameError(public val code: String) {
    Required("validation.required"),
    TooLong("validation.too_long"),
}

/** [code]: ADR-009 field validation code. Length is the only rule: the server asks for no special characters. */
public enum class NewPasswordError(public val code: String) {
    Required("validation.required"),
    TooShort("validation.too_short"),
    TooLong("validation.too_long"),
}

/** [code]: ADR-009 field validation code. */
public enum class BirthDateError(public val code: String) {
    Required("validation.required"),
    InTheFuture("validation.invalid_format"),
    TooYoung("auth.sign_up.too_young"),
}

/** [code]: ADR-009 field validation code. */
public enum class PhoneError(public val code: String) {
    Required("validation.required"),
    InvalidFormat("validation.invalid_format"),
}

internal fun validateBirthDate(date: LocalDate?, today: LocalDate): BirthDateError? = when {
    date == null -> BirthDateError.Required
    date > today -> BirthDateError.InTheFuture
    date.plus(AccountRules.MIN_AGE_YEARS, DateTimeUnit.YEAR) > today -> BirthDateError.TooYoung
    else -> null
}

/** `+38 (050) 123-45-67` → `+380501234567`: how the server wants it. */
internal fun normalizePhone(phone: String): String = phone.filterNot { it.isWhitespace() || it in "()-" }

/** With the country code, because nobody can guess it. */
internal fun validatePhone(phone: String): PhoneError? = when {
    phone.isBlank() -> PhoneError.Required
    !phoneShape.matches(normalizePhone(phone)) -> PhoneError.InvalidFormat
    else -> null
}

private val phoneShape =
    Regex("""\+[1-9][0-9]{${AccountRules.MIN_PHONE_DIGITS - 1},${AccountRules.MAX_PHONE_DIGITS - 1}}""")

internal fun validateName(name: String): NameError? = when {
    name.isBlank() -> NameError.Required
    name.trim().length > AccountRules.MAX_NAME_LENGTH -> NameError.TooLong
    else -> null
}

internal fun validateNewPassword(password: String): NewPasswordError? = when {
    password.isEmpty() -> NewPasswordError.Required
    password.length < AccountRules.MIN_PASSWORD_LENGTH -> NewPasswordError.TooShort
    password.length > AccountRules.MAX_PASSWORD_LENGTH -> NewPasswordError.TooLong
    else -> null
}
