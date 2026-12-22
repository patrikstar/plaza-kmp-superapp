package io.github.patrikstar.plaza.server.auth

import io.github.patrikstar.plaza.feature.auth.contract.SignUpRequest
import io.github.patrikstar.plaza.feature.auth.contract.SignUpRules
import io.github.patrikstar.plaza.server.common.validationFailed
import io.github.patrikstar.plaza.shared.contract.FieldError
import io.github.patrikstar.plaza.shared.contract.ValidationCodes

internal class ValidSignUp(val name: String, val email: String, val password: String)

/** All that is wrong at once, so the user doesn't fix one field after another. */
internal fun SignUpRequest.validated(): ValidSignUp {
    val name = name.trim()
    val email = normalizeEmail(email)
    val errors = listOfNotNull(
        nameError(name)?.let { FieldError("name", it) },
        emailError(email)?.let { FieldError("email", it) },
        passwordError(password)?.let { FieldError("password", it) },
    )
    if (errors.isNotEmpty()) throw validationFailed(errors)
    return ValidSignUp(name, email, password)
}

/** One address is one account, however it is typed. */
internal fun normalizeEmail(email: String): String = email.trim().lowercase()

private fun nameError(name: String): String? = when {
    name.isEmpty() -> ValidationCodes.REQUIRED
    name.length > SignUpRules.MAX_NAME_LENGTH -> ValidationCodes.TOO_LONG
    name.any(Char::isISOControl) -> ValidationCodes.INVALID_FORMAT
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

/** `something@something.tld`, as in the app: whether the address exists is what the code proves. */
private val EMAIL = Regex("""[^\s@<>,;:"()\[\]\\]+@[^\s@<>,;:"()\[\]\\]+\.[^\s@<>,;:"()\[\]\\.]+""")
