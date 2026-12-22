package io.github.patrikstar.plaza.feature.auth.presentation.signin

import io.github.patrikstar.plaza.feature.auth.domain.AccountRules

/** [code]: ADR-009 field validation code. */
public enum class EmailError(public val code: String) {
    Required("validation.required"),
    InvalidFormat("validation.invalid_format"),
}

/**
 * Only presence is checked: password rules belong to sign-up (and the server), and checking them at sign-in would
 * lock out accounts made under older rules.
 */
public enum class PasswordError(public val code: String) {
    Required("validation.required"),
}

/**
 * `something@something.tld`, as on the server: catches typos; whether the mailbox exists only the code email can tell.
 */
private val emailShape = Regex("""[^\s@<>,;:"()\[\]\\]+@[^\s@<>,;:"()\[\]\\]+\.[^\s@<>,;:"()\[\]\\.]+""")

internal fun validateEmail(email: String): EmailError? {
    val trimmed = email.trim()
    return when {
        trimmed.isEmpty() -> EmailError.Required
        trimmed.length > AccountRules.MAX_EMAIL_LENGTH || !emailShape.matches(trimmed) -> EmailError.InvalidFormat
        else -> null
    }
}

internal fun validatePassword(password: String): PasswordError? =
    if (password.isEmpty()) PasswordError.Required else null
