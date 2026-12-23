package io.github.patrikstar.plaza.feature.auth.presentation.forgotpassword

import io.github.patrikstar.plaza.feature.auth.presentation.signin.EmailError

/** The first step of a password reset: whose password it is (ADR-043). The field error works as at sign-in. */
public data class ForgotPasswordUiState(
    val email: String = "",
    val emailError: EmailError? = null,
    val canSubmit: Boolean = true,
)

public sealed interface ForgotPasswordIntent {
    public data class EmailChanged(val email: String) : ForgotPasswordIntent
    public data object SubmitClicked : ForgotPasswordIntent
    public data object BackClicked : ForgotPasswordIntent
}

public sealed interface ForgotPasswordEffect
