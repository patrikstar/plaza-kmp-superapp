package io.github.patrikstar.plaza.feature.auth.presentation.signup

import io.github.patrikstar.plaza.feature.auth.domain.AccountRules
import io.github.patrikstar.plaza.feature.auth.presentation.signin.EmailError

/**
 * Registration: the form, then the same code step as sign-in (ADR-021). Field errors work as at sign-in, and the
 * password stays out of the state for the same reason.
 */
public data class SignUpUiState(
    val name: String = "",
    val email: String = "",
    val nameError: NameError? = null,
    val emailError: EmailError? = null,
    val passwordError: NewPasswordError? = null,
    val canSubmit: Boolean = true,
) {
    val maxNameLength: Int get() = AccountRules.MAX_NAME_LENGTH
    val minPasswordLength: Int get() = AccountRules.MIN_PASSWORD_LENGTH
    val maxPasswordLength: Int get() = AccountRules.MAX_PASSWORD_LENGTH
}

public sealed interface SignUpIntent {
    public data class NameChanged(val name: String) : SignUpIntent
    public data class EmailChanged(val email: String) : SignUpIntent
    public data class PasswordChanged(val password: String) : SignUpIntent
    public data object SubmitClicked : SignUpIntent

    /** The toolbar's back arrow and "I already have an account". */
    public data object BackClicked : SignUpIntent
}

public sealed interface SignUpEffect
