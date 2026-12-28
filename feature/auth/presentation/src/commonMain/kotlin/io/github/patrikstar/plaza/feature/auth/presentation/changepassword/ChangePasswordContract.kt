package io.github.patrikstar.plaza.feature.auth.presentation.changepassword

import io.github.patrikstar.plaza.feature.auth.domain.AccountRules
import io.github.patrikstar.plaza.feature.auth.domain.AuthErrorCodes
import io.github.patrikstar.plaza.feature.auth.presentation.signup.NewPasswordError

/**
 * A new password for somebody who knows the current one (ADR-043 Amendment 1). Both stay out of the state, as at sign-up.
 *
 * @property email whose password it is; shown, so a password manager knows which one to replace.
 * @property isChanged the server has the new one: nothing is left to type, and a password manager may keep it.
 */
public data class ChangePasswordUiState(
    val email: String = "",
    val currentError: CurrentPasswordError? = null,
    val newError: NewPasswordError? = null,
    val canSubmit: Boolean = true,
    val isChanged: Boolean = false,
) {
    val minPasswordLength: Int get() = AccountRules.MIN_PASSWORD_LENGTH
    val maxPasswordLength: Int get() = AccountRules.MAX_PASSWORD_LENGTH
}

/** [code]: the ADR-009 code, of the field or from the server. */
public enum class CurrentPasswordError(public val code: String) {
    Required("validation.required"),
    Wrong(AuthErrorCodes.CREDENTIALS_INVALID),
}

public sealed interface ChangePasswordIntent {
    public data class CurrentChanged(val password: String) : ChangePasswordIntent
    public data class NewChanged(val password: String) : ChangePasswordIntent
    public data object SubmitClicked : ChangePasswordIntent

    /** Also the way out once it [ChangePasswordUiState.isChanged]. */
    public data object BackClicked : ChangePasswordIntent
}

public sealed interface ChangePasswordEffect
