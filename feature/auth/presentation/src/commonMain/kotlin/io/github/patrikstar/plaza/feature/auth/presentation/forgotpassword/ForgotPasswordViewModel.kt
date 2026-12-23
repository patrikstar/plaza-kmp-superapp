package io.github.patrikstar.plaza.feature.auth.presentation.forgotpassword

import io.github.patrikstar.plaza.core.common.outcome.onError
import io.github.patrikstar.plaza.core.common.outcome.onSuccess
import io.github.patrikstar.plaza.core.navigation.Navigator
import io.github.patrikstar.plaza.core.presentation.MviViewModel
import io.github.patrikstar.plaza.feature.auth.domain.AuthRepository
import io.github.patrikstar.plaza.feature.auth.presentation.navigation.AuthRoute
import io.github.patrikstar.plaza.feature.auth.presentation.navigation.CodePurpose
import io.github.patrikstar.plaza.feature.auth.presentation.signin.validateEmail
import org.koin.core.annotation.InjectedParam

public class ForgotPasswordViewModel internal constructor(
    @InjectedParam route: AuthRoute.ForgotPassword,
    private val repository: AuthRepository,
    private val navigator: Navigator,
) : MviViewModel<ForgotPasswordUiState, ForgotPasswordIntent, ForgotPasswordEffect>(
    ForgotPasswordUiState(email = route.email),
) {

    private var submitAttempted = false
    private var isSubmitting = false

    override fun onIntent(intent: ForgotPasswordIntent) {
        when (intent) {
            is ForgotPasswordIntent.EmailChanged -> updateForm { copy(email = intent.email) }
            ForgotPasswordIntent.SubmitClicked -> submit()
            ForgotPasswordIntent.BackClicked -> navigator.back()
        }
    }

    private fun submit() {
        if (isSubmitting) return
        submitAttempted = true
        updateForm { this }
        if (currentState.emailError != null) return
        isSubmitting = true
        updateForm { this }
        launchWithLoading {
            try {
                repository.requestPasswordReset(currentState.email.trim())
                    .onSuccess { challengeId ->
                        navigator.navigate(AuthRoute.VerifyCode(challengeId.value, CodePurpose.PasswordReset))
                    }
                    .onError(::showError)
            } finally {
                isSubmitting = false
                updateForm { this }
            }
        }
    }

    private fun updateForm(change: ForgotPasswordUiState.() -> ForgotPasswordUiState) {
        reduce {
            val form = change()
            form.copy(
                emailError = validateEmail(form.email).takeIf { submitAttempted },
                canSubmit = !isSubmitting,
            )
        }
    }
}
