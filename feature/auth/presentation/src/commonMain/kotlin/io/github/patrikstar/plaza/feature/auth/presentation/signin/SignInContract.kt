package io.github.patrikstar.plaza.feature.auth.presentation.signin

/**
 * The first sign-in step: email and password (ADR-021). Field errors appear once Continue was tapped and then follow
 * the input. The password is not part of the state: state is compared, logged and kept for previews, a password
 * stays inside the ViewModel.
 *
 * @property isCredentialsRejected the server didn't accept the pair; cleared by any edit.
 * @property demoAccount shown as a hint when the backend offers one (the local fake does).
 */
public data class SignInUiState(
    val email: String = "",
    val emailError: EmailError? = null,
    val passwordError: PasswordError? = null,
    val isCredentialsRejected: Boolean = false,
    val demoAccount: DemoAccountUi? = null,
    val canSubmit: Boolean = true,
)

public data class DemoAccountUi(val email: String, val password: String)

public sealed interface SignInIntent {
    public data class EmailChanged(val email: String) : SignInIntent
    public data class PasswordChanged(val password: String) : SignInIntent
    public data object SubmitClicked : SignInIntent
}

public sealed interface SignInEffect
