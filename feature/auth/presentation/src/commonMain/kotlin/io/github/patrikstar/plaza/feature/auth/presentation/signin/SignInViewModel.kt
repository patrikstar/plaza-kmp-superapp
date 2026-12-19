package io.github.patrikstar.plaza.feature.auth.presentation.signin

import io.github.patrikstar.plaza.core.common.outcome.onError
import io.github.patrikstar.plaza.core.common.outcome.onSuccess
import io.github.patrikstar.plaza.core.navigation.Navigator
import io.github.patrikstar.plaza.core.presentation.MviViewModel
import io.github.patrikstar.plaza.feature.auth.domain.AuthErrorCodes
import io.github.patrikstar.plaza.feature.auth.domain.AuthRepository
import io.github.patrikstar.plaza.feature.auth.presentation.navigation.AuthRoute

/** Root screen of the signed-out app: Back leaves the app. */
public class SignInViewModel internal constructor(
    private val repository: AuthRepository,
    private val navigator: Navigator,
) : MviViewModel<SignInUiState, SignInIntent, SignInEffect>(
    SignInUiState(demoAccount = repository.demoAccount?.let { DemoAccountUi(it.email, it.password) }),
) {

    private var password = ""
    private var submitAttempted = false
    private var isSubmitting = false

    override fun onIntent(intent: SignInIntent) {
        when (intent) {
            is SignInIntent.EmailChanged -> updateForm { copy(email = intent.email, isCredentialsRejected = false) }
            is SignInIntent.PasswordChanged -> {
                password = intent.password
                updateForm { copy(isCredentialsRejected = false) }
            }
            SignInIntent.SubmitClicked -> submit()
        }
    }

    private fun submit() {
        if (isSubmitting) return
        submitAttempted = true
        updateForm { this }
        val form = currentState
        if (form.emailError != null || form.passwordError != null) return
        isSubmitting = true
        updateForm { this }
        launchWithLoading {
            try {
                repository.signIn(form.email.trim(), password)
                    .onSuccess { challengeId -> navigator.navigate(AuthRoute.VerifyCode(challengeId.value)) }
                    .onError { error ->
                        if (error.code == AuthErrorCodes.CREDENTIALS_INVALID) {
                            reduce { copy(isCredentialsRejected = true) }
                        } else {
                            showError(error)
                        }
                    }
            } finally {
                isSubmitting = false
                updateForm { this }
            }
        }
    }

    private fun updateForm(change: SignInUiState.() -> SignInUiState) {
        reduce {
            val form = change()
            form.copy(
                emailError = validateEmail(form.email).takeIf { submitAttempted },
                passwordError = validatePassword(password).takeIf { submitAttempted },
                canSubmit = !isSubmitting,
            )
        }
    }
}
