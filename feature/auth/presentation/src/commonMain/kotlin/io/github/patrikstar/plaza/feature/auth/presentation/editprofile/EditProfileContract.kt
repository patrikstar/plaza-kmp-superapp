package io.github.patrikstar.plaza.feature.auth.presentation.editprofile

import io.github.patrikstar.plaza.feature.auth.domain.AccountRules
import io.github.patrikstar.plaza.feature.auth.presentation.navigation.ProfilePart
import io.github.patrikstar.plaza.feature.auth.presentation.signup.BirthDateError
import io.github.patrikstar.plaza.feature.auth.presentation.signup.BirthDateUi
import io.github.patrikstar.plaza.feature.auth.presentation.signup.PersonNameError
import io.github.patrikstar.plaza.feature.auth.presentation.signup.PhoneError

/** The sheet that changes one [part] of the profile (ADR-045). Only the fields of that part have a meaning. */
public data class EditProfileUiState(
    val part: ProfilePart,
    /** Until then there is nothing to put into the fields. */
    val isLoading: Boolean = true,
    /** `null` for a name that can't be changed any more, while the other one is still missing. */
    val firstName: String? = null,
    val lastName: String? = null,
    val birthDate: BirthDateUi? = null,
    /** ISO 3166-1 alpha-2. */
    val countryCode: String? = null,
    /** As in the field: a plus and digits. */
    val phone: String = "",
    val firstNameError: PersonNameError? = null,
    val lastNameError: PersonNameError? = null,
    val birthDateError: BirthDateError? = null,
    val phoneError: PhoneError? = null,
    /** The identity check was sent in the meantime, maybe from another device. */
    val isLocked: Boolean = false,
) {
    val canSave: Boolean get() = !isLoading && !isLocked && (part != ProfilePart.Country || countryCode != null)
    val maxNameLength: Int get() = AccountRules.MAX_NAME_LENGTH
    val minAge: Int get() = AccountRules.MIN_AGE_YEARS

    internal val hasErrors: Boolean
        get() = listOf(firstNameError, lastNameError, birthDateError, phoneError).any { it != null }

    /** Personal data must not get into a log. */
    override fun toString(): String = "EditProfileUiState($part)"
}

public sealed interface EditProfileIntent {
    public data class FirstNameChanged(val name: String) : EditProfileIntent
    public data class LastNameChanged(val name: String) : EditProfileIntent
    public data class BirthDateSelected(val epochDay: Long) : EditProfileIntent
    public data class CountrySelected(val countryCode: String) : EditProfileIntent
    public data class PhoneChanged(val phone: String) : EditProfileIntent
    public data object SaveClicked : EditProfileIntent
    public data object CloseClicked : EditProfileIntent
}

public sealed interface EditProfileEffect
