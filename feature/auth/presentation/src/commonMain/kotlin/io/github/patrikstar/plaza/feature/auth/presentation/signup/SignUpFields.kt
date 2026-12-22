package io.github.patrikstar.plaza.feature.auth.presentation.signup

import io.github.patrikstar.plaza.feature.auth.domain.AccountRules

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
