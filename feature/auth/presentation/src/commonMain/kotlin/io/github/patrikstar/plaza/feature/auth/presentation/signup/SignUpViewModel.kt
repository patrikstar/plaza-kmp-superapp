package io.github.patrikstar.plaza.feature.auth.presentation.signup

import io.github.patrikstar.plaza.core.common.outcome.onError
import io.github.patrikstar.plaza.core.common.outcome.onSuccess
import io.github.patrikstar.plaza.core.common.time.Today
import io.github.patrikstar.plaza.core.navigation.Navigator
import io.github.patrikstar.plaza.core.presentation.MviViewModel
import io.github.patrikstar.plaza.feature.auth.domain.AuthRepository
import io.github.patrikstar.plaza.feature.auth.domain.NewAccount
import io.github.patrikstar.plaza.feature.auth.presentation.navigation.AuthRoute
import io.github.patrikstar.plaza.feature.auth.presentation.navigation.CodePurpose
import io.github.patrikstar.plaza.feature.auth.presentation.signin.validateEmail
import kotlinx.datetime.LocalDate
import kotlinx.datetime.number

public class SignUpViewModel internal constructor(
    private val repository: AuthRepository,
    private val today: Today,
    private val navigator: Navigator,
) : MviViewModel<SignUpUiState, SignUpIntent, SignUpEffect>(SignUpUiState()) {

    private var selectedBirthDate: LocalDate? = null
    private var password = ""
    private var submitAttempted = false
    private var isSubmitting = false

    override fun onIntent(intent: SignUpIntent) {
        when (intent) {
            is SignUpIntent.FirstNameChanged -> updateForm { copy(firstName = intent.name) }
            is SignUpIntent.LastNameChanged -> updateForm { copy(lastName = intent.name) }
            is SignUpIntent.BirthDateSelected -> {
                val date = LocalDate.fromEpochDays(intent.epochDay)
                selectedBirthDate = date
                updateForm { copy(birthDate = date.toUi()) }
            }
            is SignUpIntent.PhoneChanged -> updateForm { copy(phone = intent.phone) }
            is SignUpIntent.EmailChanged -> updateForm { copy(email = intent.email, canSavePassword = false) }
            is SignUpIntent.PasswordChanged -> {
                password = intent.password
                updateForm { copy(canSavePassword = false) }
            }
            SignUpIntent.SubmitClicked -> submit()
            SignUpIntent.LogInClicked -> navigator.replaceCurrent(AuthRoute.SignIn)
            SignUpIntent.BackClicked -> navigator.back()
        }
    }

    private fun submit() {
        if (isSubmitting) return
        submitAttempted = true
        updateForm { this }
        val form = currentState
        val account = selectedBirthDate?.takeUnless { form.hasErrors }?.let { form.toAccount(it) } ?: return
        isSubmitting = true
        updateForm { this }
        launchWithLoading {
            try {
                repository.signUp(account)
                    .onSuccess { challengeId ->
                        reduce { copy(canSavePassword = true) }
                        navigator.navigate(AuthRoute.VerifyCode(challengeId.value, CodePurpose.SignUp))
                    }
                    .onError(::showError)
            } finally {
                isSubmitting = false
                updateForm { this }
            }
        }
    }

    private fun SignUpUiState.toAccount(birthDate: LocalDate) = NewAccount(
        firstName = firstName.trim(),
        lastName = lastName.trim(),
        birthDate = birthDate,
        phone = normalizePhone(phone),
        email = email.trim(),
        password = password,
    )

    private fun updateForm(change: SignUpUiState.() -> SignUpUiState) {
        reduce {
            val form = change()
            form.copy(
                firstNameError = validateName(form.firstName).takeIf { submitAttempted },
                lastNameError = validateName(form.lastName).takeIf { submitAttempted },
                birthDateError = validateBirthDate(selectedBirthDate, today()).takeIf { submitAttempted },
                phoneError = validatePhone(form.phone).takeIf { submitAttempted },
                emailError = validateEmail(form.email).takeIf { submitAttempted },
                passwordError = validateNewPassword(password).takeIf { submitAttempted },
                canSubmit = !isSubmitting,
            )
        }
    }
}

private fun LocalDate.toUi() = BirthDateUi(epochDay = toEpochDays(), year = year, month = month.number, day = day)
