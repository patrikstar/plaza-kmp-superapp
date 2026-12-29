package io.github.patrikstar.plaza.feature.profile.presentation.deleteprofile

import io.github.patrikstar.plaza.core.common.outcome.onError
import io.github.patrikstar.plaza.core.navigation.Navigator
import io.github.patrikstar.plaza.core.presentation.MviViewModel
import io.github.patrikstar.plaza.feature.profile.domain.ProfileErrorCodes
import io.github.patrikstar.plaza.feature.profile.domain.ProfileRepository

/** Navigates nowhere after success: the session is over, and the app graph leads to sign-in (ADR-034). */
public class DeleteProfileViewModel internal constructor(
    private val repository: ProfileRepository,
    private val navigator: Navigator,
) : MviViewModel<DeleteProfileUiState, DeleteProfileIntent, DeleteProfileEffect>(DeleteProfileUiState()) {

    private var password = ""

    override fun onIntent(intent: DeleteProfileIntent) {
        when (intent) {
            is DeleteProfileIntent.PasswordChanged -> {
                password = intent.password
                reduce { copy(passwordError = null) }
            }
            DeleteProfileIntent.SubmitClicked -> submit()
            DeleteProfileIntent.BackClicked -> navigator.back()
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
                repository.delete(password).onError { error ->
                    when (error.code) {
                        DeletePasswordError.Wrong.code -> reduce { copy(passwordError = DeletePasswordError.Wrong) }
                        ProfileErrorCodes.MONEY_HELD -> showDialog(DeleteProfileDialog.MoneyHeld)
                        ProfileErrorCodes.LOAN_OPEN -> showDialog(DeleteProfileDialog.LoanOpen)
                        else -> showError(error)
                    }
                }
            } finally {
                reduce { copy(canSubmit = true) }
            }
        }
    }
}
