package io.github.patrikstar.plaza.feature.auth.presentation.deleteaccount

import io.github.patrikstar.plaza.core.common.outcome.onError
import io.github.patrikstar.plaza.core.navigation.Navigator
import io.github.patrikstar.plaza.core.presentation.MviViewModel
import io.github.patrikstar.plaza.feature.auth.domain.AuthRepository

/** Navigates nowhere after success: the session is over, and the app graph leads to sign-in (ADR-034). */
public class DeleteAccountViewModel internal constructor(
    private val repository: AuthRepository,
    private val navigator: Navigator,
) : MviViewModel<DeleteAccountUiState, DeleteAccountIntent, DeleteAccountEffect>(DeleteAccountUiState()) {

    private var password = ""

    override fun onIntent(intent: DeleteAccountIntent) {
        when (intent) {
            is DeleteAccountIntent.PasswordChanged -> {
                password = intent.password
                reduce { copy(passwordError = null) }
            }
            DeleteAccountIntent.SubmitClicked -> submit()
            DeleteAccountIntent.BackClicked -> navigator.back()
        }
    }

    private fun submit() {
        if (!currentState.canSubmit) return
        if (password.isEmpty()) {
            reduce { copy(passwordError = DeletePasswordError.Required) }
            return
        }
        reduce { copy(canSubmit = false) }
        launchWithLoading {
            try {
                repository.deleteAccount(password).onError { error ->
                    if (error.code == DeletePasswordError.Wrong.code) {
                        reduce { copy(passwordError = DeletePasswordError.Wrong) }
                    } else {
                        showError(error)
                    }
                }
            } finally {
                reduce { copy(canSubmit = true) }
            }
        }
    }
}
