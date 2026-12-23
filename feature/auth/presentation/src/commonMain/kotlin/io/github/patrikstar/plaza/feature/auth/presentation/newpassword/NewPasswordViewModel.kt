package io.github.patrikstar.plaza.feature.auth.presentation.newpassword

import io.github.patrikstar.plaza.core.common.outcome.onError
import io.github.patrikstar.plaza.core.common.outcome.onSuccess
import io.github.patrikstar.plaza.core.navigation.Navigator
import io.github.patrikstar.plaza.core.presentation.MviViewModel
import io.github.patrikstar.plaza.feature.auth.domain.AuthErrorCodes
import io.github.patrikstar.plaza.feature.auth.domain.AuthRepository
import io.github.patrikstar.plaza.feature.auth.domain.ChallengeId
import io.github.patrikstar.plaza.feature.auth.presentation.navigation.AppEntry
import io.github.patrikstar.plaza.feature.auth.presentation.navigation.AuthRoute
import io.github.patrikstar.plaza.feature.auth.presentation.navigation.PostSignInNavigation
import io.github.patrikstar.plaza.feature.auth.presentation.signup.validateNewPassword
import org.koin.core.annotation.InjectedParam

public class NewPasswordViewModel internal constructor(
    @InjectedParam private val route: AuthRoute.NewPassword,
    private val repository: AuthRepository,
    private val navigator: Navigator,
    private val postSignInNavigation: PostSignInNavigation,
) : MviViewModel<NewPasswordUiState, NewPasswordIntent, NewPasswordEffect>(NewPasswordUiState(email = route.email)) {

    private var password = ""
    private var submitAttempted = false
    private var isSubmitting = false

    override fun onIntent(intent: NewPasswordIntent) {
        when (intent) {
            is NewPasswordIntent.PasswordChanged -> {
                password = intent.password
                updateForm { copy(canSavePassword = false) }
            }
            NewPasswordIntent.SubmitClicked -> submit()
            NewPasswordIntent.BackClicked -> navigator.back()
        }
    }

    private fun submit() {
        if (!currentState.canSubmit) return
        submitAttempted = true
        updateForm { this }
        if (currentState.passwordError != null) return
        isSubmitting = true
        updateForm { this }
        launchWithLoading {
            try {
                repository.resetPassword(ChallengeId(route.challengeId), password)
                    .onSuccess {
                        reduce { copy(canSavePassword = true) }
                        postSignInNavigation.open(AppEntry.SignIn)
                    }
                    .onError { error ->
                        if (error.code == AuthErrorCodes.PASSWORD_RESET_EXPIRED) {
                            reduce { copy(isExpired = true) }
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

    private fun updateForm(change: NewPasswordUiState.() -> NewPasswordUiState) {
        reduce {
            val form = change()
            form.copy(
                passwordError = validateNewPassword(password).takeIf { submitAttempted },
                canSubmit = !isSubmitting && !form.isExpired,
            )
        }
    }
}
