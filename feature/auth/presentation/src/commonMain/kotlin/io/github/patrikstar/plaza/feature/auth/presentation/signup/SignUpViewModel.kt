package io.github.patrikstar.plaza.feature.auth.presentation.signup

import io.github.patrikstar.plaza.core.common.outcome.onError
import io.github.patrikstar.plaza.core.common.outcome.onSuccess
import io.github.patrikstar.plaza.core.common.time.Today
import io.github.patrikstar.plaza.core.navigation.Navigator
import io.github.patrikstar.plaza.core.presentation.MviViewModel
import io.github.patrikstar.plaza.core.presentation.person.toUi
import io.github.patrikstar.plaza.core.presentation.person.validateBirthDate
import io.github.patrikstar.plaza.core.presentation.person.validateName
import io.github.patrikstar.plaza.core.presentation.person.validatePhone
import io.github.patrikstar.plaza.feature.auth.domain.AuthRepository
import io.github.patrikstar.plaza.feature.auth.domain.NewAccount
import io.github.patrikstar.plaza.feature.auth.presentation.navigation.AuthRoute
import io.github.patrikstar.plaza.feature.auth.presentation.navigation.CodePurpose
import io.github.patrikstar.plaza.feature.auth.presentation.signin.validateEmail
import io.github.patrikstar.plaza.shared.kernel.Country
import io.github.patrikstar.plaza.shared.kernel.PhoneNumber
import kotlinx.datetime.LocalDate
import kotlinx.datetime.number

public class SignUpViewModel internal constructor(
    private val repository: AuthRepository,
    private val today: Today,
    private val navigator: Navigator,
) : MviViewModel<SignUpUiState, SignUpIntent, SignUpEffect>(SignUpUiState()) {

    private var selectedBirthDate: LocalDate? = null
    private var selectedCountry: Country? = null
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
            is SignUpIntent.CountrySelected -> Country.of(intent.countryCode)?.let(::selectCountry)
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

    private fun selectCountry(country: Country) {
        selectedCountry = country
        updateForm {
            // A number the user has begun stays: people keep theirs when they move.
            val isUntouched = phone.isBlank() || PhoneNumber.isOnlyDialCode(phone)
            copy(countryCode = country.code, phone = if (isUntouched) "+${country.dialCode}" else phone)
        }
    }

    private fun submit() {
        if (isSubmitting) return
        submitAttempted = true
        updateForm { this }
        val form = currentState
        val account = form.takeUnless { it.hasErrors }?.toAccount() ?: return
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

    /** `null` while something is missing. */
    private fun SignUpUiState.toAccount(): NewAccount? = NewAccount(
        firstName = firstName.trim(),
        lastName = lastName.trim(),
        birthDate = selectedBirthDate ?: return null,
        country = selectedCountry ?: return null,
        phone = PhoneNumber.parse(phone, selectedCountry)?.value ?: return null,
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
                countryError = CountryError.Required.takeIf { submitAttempted && selectedCountry == null },
                phoneError = validatePhone(form.phone, selectedCountry).takeIf { submitAttempted },
                emailError = validateEmail(form.email).takeIf { submitAttempted },
                passwordError = validateNewPassword(password).takeIf { submitAttempted },
                canSubmit = !isSubmitting,
            )
        }
    }
}
