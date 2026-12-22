package io.github.patrikstar.plaza.feature.auth.presentation.deleteaccount

import io.github.patrikstar.plaza.feature.auth.domain.AuthErrorCodes

/** Deleting the account needs the password, which is also the confirmation (ADR-033). It stays out of the state. */
public data class DeleteAccountUiState(
    val passwordError: DeletePasswordError? = null,
    val canSubmit: Boolean = true,
)

/** [code]: the ADR-009 code, of the field or from the server. */
public enum class DeletePasswordError(public val code: String) {
    Required("validation.required"),
    Wrong(AuthErrorCodes.CREDENTIALS_INVALID),
}

public sealed interface DeleteAccountIntent {
    public data class PasswordChanged(val password: String) : DeleteAccountIntent
    public data object SubmitClicked : DeleteAccountIntent
    public data object BackClicked : DeleteAccountIntent
}

public sealed interface DeleteAccountEffect
