package io.github.patrikstar.plaza.core.presentation.person

import io.github.patrikstar.plaza.shared.kernel.Country
import io.github.patrikstar.plaza.shared.kernel.PersonRules
import io.github.patrikstar.plaza.shared.kernel.PhoneNumber
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.plus

// What a form asks a person about themselves: sign-up and the profile check it the same way (ADR-048).

/**
 * Not just `NameError`: Split has one, and Swift sees the types of all features in one namespace.
 *
 * [code]: ADR-009 field validation code.
 */
public enum class PersonNameError(public val code: String) {
    Required("validation.required"),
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

public fun validateBirthDate(date: LocalDate?, today: LocalDate): BirthDateError? = when {
    date == null -> BirthDateError.Required
    date > today -> BirthDateError.InTheFuture
    date.plus(PersonRules.MIN_AGE_YEARS, DateTimeUnit.YEAR) > today -> BirthDateError.TooYoung
    else -> null
}

/** A number without a country code is one of the [home] country. */
public fun validatePhone(phone: String, home: Country?): PhoneError? = when {
    phone.isBlank() || PhoneNumber.isOnlyDialCode(phone) -> PhoneError.Required
    PhoneNumber.parse(phone, home) == null -> PhoneError.InvalidFormat
    else -> null
}

public fun validateName(name: String): PersonNameError? = when {
    name.isBlank() -> PersonNameError.Required
    name.trim().length > PersonRules.MAX_NAME_LENGTH -> PersonNameError.TooLong
    else -> null
}
