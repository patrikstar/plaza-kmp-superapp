package io.github.patrikstar.plaza.feature.auth.presentation.newpassword

import io.github.patrikstar.plaza.feature.auth.domain.AccountRules
import io.github.patrikstar.plaza.feature.auth.presentation.signup.NewPasswordError

/**
 * The last step of a password reset (ADR-043): the new password, under the rules of a sign-up. It stays out of the state
 * for the same reason as there.
 *
 * @property email whose password it is; shown, so a password manager knows which one to replace.
 * @property isExpired too much time since the code: nothing can be sent any more, the way out is to start again.
 * @property canSavePassword the server accepted it, so a password manager may keep it (ADR-021 Amendment 1).
 */
public data class NewPasswordUiState(
    val email: String = "",
    val passwordError: NewPasswordError? = null,
    val isExpired: Boolean = false,
    val canSubmit: Boolean = true,
    val canSavePassword: Boolean = false,
) {
    val minPasswordLength: Int get() = AccountRules.MIN_PASSWORD_LENGTH
    val maxPasswordLength: Int get() = AccountRules.MAX_PASSWORD_LENGTH
}

public sealed interface NewPasswordIntent {
    public data class PasswordChanged(val password: String) : NewPasswordIntent
    public data object SubmitClicked : NewPasswordIntent

    /** Also the way out once the reset [NewPasswordUiState.isExpired]: to the email step. */
    public data object BackClicked : NewPasswordIntent
}

public sealed interface NewPasswordEffect
