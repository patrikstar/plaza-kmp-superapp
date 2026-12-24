package io.github.patrikstar.plaza.feature.auth.presentation.signup

import io.github.patrikstar.plaza.feature.auth.domain.AccountRules
import io.github.patrikstar.plaza.shared.kernel.Country
import io.github.patrikstar.plaza.shared.kernel.PhoneNumber
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.plus

/**
 * Not just `NameError`: Split has one, and Swift sees the types of all features in one namespace.
 *
 * [code]: ADR-009 field validation code.
 */
public enum class PersonNameError(public val code: String) {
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
public enum class CountryError(public val code: String) {
    Required("validation.required"),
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

/** A number without a country code is one of the [home] country. */
internal fun validatePhone(phone: String, home: Country?): PhoneError? = when {
    phone.isBlank() || PhoneNumber.isOnlyDialCode(phone) -> PhoneError.Required
    PhoneNumber.parse(phone, home) == null -> PhoneError.InvalidFormat
    else -> null
}

internal fun validateName(name: String): PersonNameError? = when {
    name.isBlank() -> PersonNameError.Required
    name.trim().length > AccountRules.MAX_NAME_LENGTH -> PersonNameError.TooLong
    else -> null
}

internal fun validateNewPassword(password: String): NewPasswordError? = when {
    password.isEmpty() -> NewPasswordError.Required
    password.length < AccountRules.MIN_PASSWORD_LENGTH -> NewPasswordError.TooShort
    password.length > AccountRules.MAX_PASSWORD_LENGTH -> NewPasswordError.TooLong
    else -> null
}
