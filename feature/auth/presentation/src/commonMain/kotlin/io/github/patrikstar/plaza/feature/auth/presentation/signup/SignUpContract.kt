package io.github.patrikstar.plaza.feature.auth.presentation.signup

import io.github.patrikstar.plaza.core.presentation.person.BirthDateError
import io.github.patrikstar.plaza.core.presentation.person.BirthDateUi
import io.github.patrikstar.plaza.core.presentation.person.PersonNameError
import io.github.patrikstar.plaza.core.presentation.person.PhoneError
import io.github.patrikstar.plaza.feature.auth.domain.AccountRules
import io.github.patrikstar.plaza.feature.auth.presentation.signin.EmailError
import io.github.patrikstar.plaza.shared.kernel.PersonRules

/**
 * Registration: the form, then the same code step as sign-in (ADR-021). Field errors work as at sign-in, and the
 * password stays out of the state for the same reason.
 *
 * @property canSavePassword the server accepted what is in the fields, so a password manager may keep it (ADR-021 Amendment 1).
 */
public data class SignUpUiState(
    val firstName: String = "",
    val lastName: String = "",
    val birthDate: BirthDateUi? = null,
    /** ISO 3166-1 alpha-2; `null` while none is chosen. */
    val countryCode: String? = null,
    /** As in the field: a plus and digits. Choosing a country puts its code here (ADR-044). */
    val phone: String = "",
    val email: String = "",
    val firstNameError: PersonNameError? = null,
    val lastNameError: PersonNameError? = null,
    val birthDateError: BirthDateError? = null,
    val countryError: CountryError? = null,
    val phoneError: PhoneError? = null,
    val emailError: EmailError? = null,
    val passwordError: NewPasswordError? = null,
    val canSubmit: Boolean = true,
    val canSavePassword: Boolean = false,
) {
    val maxNameLength: Int get() = PersonRules.MAX_NAME_LENGTH
    val minAge: Int get() = PersonRules.MIN_AGE_YEARS
    val minPasswordLength: Int get() = AccountRules.MIN_PASSWORD_LENGTH
    val maxPasswordLength: Int get() = AccountRules.MAX_PASSWORD_LENGTH

    internal val hasErrors: Boolean
        get() = listOf(
            firstNameError,
            lastNameError,
            birthDateError,
            countryError,
            phoneError,
            emailError,
            passwordError,
        ).any { it != null }
}

public sealed interface SignUpIntent {
    public data class FirstNameChanged(val name: String) : SignUpIntent
    public data class LastNameChanged(val name: String) : SignUpIntent
    public data class BirthDateSelected(val epochDay: Long) : SignUpIntent

    public data class CountrySelected(val countryCode: String) : SignUpIntent

    /** As typed: spaces, hyphens and brackets are fine. */
    public data class PhoneChanged(val phone: String) : SignUpIntent
    public data class EmailChanged(val email: String) : SignUpIntent
    public data class PasswordChanged(val password: String) : SignUpIntent
    public data object SubmitClicked : SignUpIntent
    public data object LogInClicked : SignUpIntent
    public data object BackClicked : SignUpIntent
}

public sealed interface SignUpEffect
