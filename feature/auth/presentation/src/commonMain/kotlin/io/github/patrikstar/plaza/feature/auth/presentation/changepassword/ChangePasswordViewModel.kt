package io.github.patrikstar.plaza.feature.auth.presentation.changepassword

import androidx.lifecycle.viewModelScope
import io.github.patrikstar.plaza.core.common.outcome.onError
import io.github.patrikstar.plaza.core.common.outcome.onSuccess
import io.github.patrikstar.plaza.core.navigation.Navigator
import io.github.patrikstar.plaza.core.presentation.MviViewModel
import io.github.patrikstar.plaza.feature.auth.domain.AuthRepository
import io.github.patrikstar.plaza.feature.auth.presentation.signup.validateNewPassword
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

public class ChangePasswordViewModel internal constructor(
    private val repository: AuthRepository,
    private val navigator: Navigator,
) : MviViewModel<ChangePasswordUiState, ChangePasswordIntent, ChangePasswordEffect>(ChangePasswordUiState()) {

    private var current = ""
    private var new = ""
    private var submitAttempted = false

    init {
        viewModelScope.launch {
            val email = repository.session.first()?.email.orEmpty()
            reduce { copy(email = email) }
        }
    }

    override fun onIntent(intent: ChangePasswordIntent) {
        when (intent) {
            is ChangePasswordIntent.CurrentChanged -> {
                current = intent.password
                reduce { copy(currentError = null) }
            }
            is ChangePasswordIntent.NewChanged -> {
                new = intent.password
                if (submitAttempted) reduce { copy(newError = validateNewPassword(new)) }
            }
            ChangePasswordIntent.SubmitClicked -> submit()
            ChangePasswordIntent.BackClicked -> navigator.back()
        }
    }

    private fun submit() {
        if (!currentState.canSubmit || currentState.isChanged) return
        submitAttempted = true
        reduce {
            copy(
                currentError = if (current.isEmpty()) CurrentPasswordError.Required else null,
                newError = validateNewPassword(new),
            )
        }
        if (currentState.currentError != null || currentState.newError != null) return
        reduce { copy(canSubmit = false) }
        launchWithLoading {
            try {
                repository.changePassword(current, new)
                    .onSuccess { reduce { copy(isChanged = true) } }
                    .onError { error ->
                        if (error.code == CurrentPasswordError.Wrong.code) {
                            reduce { copy(currentError = CurrentPasswordError.Wrong) }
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
