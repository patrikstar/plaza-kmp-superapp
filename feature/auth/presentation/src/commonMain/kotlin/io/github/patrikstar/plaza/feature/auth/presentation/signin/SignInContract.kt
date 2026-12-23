package io.github.patrikstar.plaza.feature.auth.presentation.signin

/**
 * The first sign-in step: email and password (ADR-021). Field errors appear once Continue was tapped and then follow
 * the input. The password is not part of the state: state is compared, logged and kept for previews, a password
 * stays inside the ViewModel.
 *
 * @property isCredentialsRejected the server didn't accept the pair; cleared by any edit.
 */
public data class SignInUiState(
    val email: String = "",
    val emailError: EmailError? = null,
    val passwordError: PasswordError? = null,
    val isCredentialsRejected: Boolean = false,
    val canSubmit: Boolean = true,
)

public sealed interface SignInIntent {
    public data class EmailChanged(val email: String) : SignInIntent
    public data class PasswordChanged(val password: String) : SignInIntent
    public data object SubmitClicked : SignInIntent
    public data object SignUpClicked : SignInIntent
    public data object BackClicked : SignInIntent
}

public sealed interface SignInEffect
