package io.github.patrikstar.plaza.feature.auth.presentation.signup

import io.github.patrikstar.plaza.core.common.outcome.onError
import io.github.patrikstar.plaza.core.common.outcome.onSuccess
import io.github.patrikstar.plaza.core.navigation.Navigator
import io.github.patrikstar.plaza.core.presentation.MviViewModel
import io.github.patrikstar.plaza.feature.auth.domain.AuthRepository
import io.github.patrikstar.plaza.feature.auth.presentation.navigation.AuthRoute
import io.github.patrikstar.plaza.feature.auth.presentation.signin.validateEmail

public class SignUpViewModel internal constructor(
    private val repository: AuthRepository,
    private val navigator: Navigator,
) : MviViewModel<SignUpUiState, SignUpIntent, SignUpEffect>(SignUpUiState()) {

    private var password = ""
    private var submitAttempted = false
    private var isSubmitting = false

    override fun onIntent(intent: SignUpIntent) {
        when (intent) {
            is SignUpIntent.NameChanged -> updateForm { copy(name = intent.name) }
            is SignUpIntent.EmailChanged -> updateForm { copy(email = intent.email) }
            is SignUpIntent.PasswordChanged -> {
                password = intent.password
                updateForm { this }
            }
            SignUpIntent.SubmitClicked -> submit()
            SignUpIntent.BackClicked -> navigator.back()
        }
    }

    private fun submit() {
        if (isSubmitting) return
        submitAttempted = true
        updateForm { this }
        val form = currentState
        if (form.nameError != null || form.emailError != null || form.passwordError != null) return
        isSubmitting = true
        updateForm { this }
        launchWithLoading {
            try {
                repository.signUp(form.name.trim(), form.email.trim(), password)
                    .onSuccess { challengeId -> navigator.navigate(AuthRoute.VerifyCode(challengeId.value)) }
                    .onError(::showError)
            } finally {
                isSubmitting = false
                updateForm { this }
            }
        }
    }

    private fun updateForm(change: SignUpUiState.() -> SignUpUiState) {
        reduce {
            val form = change()
            form.copy(
                nameError = validateName(form.name).takeIf { submitAttempted },
                emailError = validateEmail(form.email).takeIf { submitAttempted },
                passwordError = validateNewPassword(password).takeIf { submitAttempted },
                canSubmit = !isSubmitting,
            )
        }
    }
}
