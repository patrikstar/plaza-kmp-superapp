package io.github.patrikstar.plaza.feature.auth.presentation.editprofile

import io.github.patrikstar.plaza.core.common.outcome.onError
import io.github.patrikstar.plaza.core.common.outcome.onSuccess
import io.github.patrikstar.plaza.core.common.time.Today
import io.github.patrikstar.plaza.core.navigation.Navigator
import io.github.patrikstar.plaza.core.presentation.MviViewModel
import io.github.patrikstar.plaza.feature.auth.domain.Profile
import io.github.patrikstar.plaza.feature.auth.domain.ProfileChange
import io.github.patrikstar.plaza.feature.auth.domain.ProfileField
import io.github.patrikstar.plaza.feature.auth.domain.ProfileRepository
import io.github.patrikstar.plaza.feature.auth.presentation.account.canChange
import io.github.patrikstar.plaza.feature.auth.presentation.navigation.AuthRoute
import io.github.patrikstar.plaza.feature.auth.presentation.navigation.ProfilePart
import io.github.patrikstar.plaza.feature.auth.presentation.signup.toUi
import io.github.patrikstar.plaza.feature.auth.presentation.signup.validateBirthDate
import io.github.patrikstar.plaza.feature.auth.presentation.signup.validateName
import io.github.patrikstar.plaza.feature.auth.presentation.signup.validatePhone
import io.github.patrikstar.plaza.shared.kernel.Country
import io.github.patrikstar.plaza.shared.kernel.PhoneNumber
import kotlinx.datetime.LocalDate
import org.koin.core.annotation.InjectedParam

/** Changes one part of the profile. The server decides what can be changed (ADR-044); closes when it has the change. */
public class EditProfileViewModel internal constructor(
    @InjectedParam private val route: AuthRoute.EditProfile,
    private val repository: ProfileRepository,
    private val today: Today,
    private val navigator: Navigator,
) : MviViewModel<EditProfileUiState, EditProfileIntent, EditProfileEffect>(EditProfileUiState(route.part)) {

    private var profile: Profile? = null
    private var selectedBirthDate: LocalDate? = null
    private var submitAttempted = false
    private var isSaving = false
    private var isSaved = false

    init {
        repository.observeProfile().observeScreenContent(onBack = { navigator.back() }) { profile ->
            val isFirst = this.profile == null
            this.profile = profile
            // What the user has typed by now stays.
            if (isFirst) fillIn(profile)
            // Saving may lock the part: that is the answer, not a reason it can't be saved.
            if (!isSaving && !isSaved) reduce { copy(isLocked = !profile.canChange(route.part)) }
        }
    }

    override fun onIntent(intent: EditProfileIntent) {
        when (intent) {
            is EditProfileIntent.FirstNameChanged -> updateForm { copy(firstName = intent.name) }
            is EditProfileIntent.LastNameChanged -> updateForm { copy(lastName = intent.name) }
            is EditProfileIntent.BirthDateSelected -> {
                val date = LocalDate.fromEpochDays(intent.epochDay)
                selectedBirthDate = date
                updateForm { copy(birthDate = date.toUi()) }
            }
            is EditProfileIntent.CountrySelected -> Country.of(intent.countryCode)?.let { country ->
                updateForm { copy(countryCode = country.code) }
            }
            is EditProfileIntent.PhoneChanged -> updateForm { copy(phone = intent.phone) }
            EditProfileIntent.SaveClicked -> save()
            EditProfileIntent.CloseClicked -> navigator.back()
        }
    }

    private fun fillIn(profile: Profile) {
        selectedBirthDate = profile.birthDate
        reduce {
            copy(
                isLoading = false,
                firstName = profile.firstName.orEmpty().takeIf { ProfileField.FirstName in profile.editable },
                lastName = profile.lastName.orEmpty().takeIf { ProfileField.LastName in profile.editable },
                birthDate = profile.birthDate?.toUi(),
                countryCode = profile.country?.code,
                phone = profile.phone ?: profile.country?.let { "+${it.dialCode}" }.orEmpty(),
            )
        }
    }

    private fun save() {
        if (isSaving || isSaved || !currentState.canSave) return
        submitAttempted = true
        updateForm { this }
        if (currentState.hasErrors) return
        val change = currentState.toChange()
        isSaving = true
        launchWithLoading {
            try {
                repository.update(change)
                    .onSuccess {
                        isSaved = true
                        navigator.back()
                    }
                    .onError(::showError)
            } finally {
                isSaving = false
            }
        }
    }

    private fun EditProfileUiState.toChange(): ProfileChange = when (part) {
        ProfilePart.Name -> ProfileChange(firstName = firstName?.trim(), lastName = lastName?.trim())
        ProfilePart.BirthDate -> ProfileChange(birthDate = selectedBirthDate)
        ProfilePart.Country -> ProfileChange(country = countryCode?.let(Country::of))
        ProfilePart.Phone -> ProfileChange(phone = PhoneNumber.parse(phone, profile?.country)?.value)
    }

    private fun updateForm(change: EditProfileUiState.() -> EditProfileUiState) {
        reduce {
            val form = change()
            if (!submitAttempted) return@reduce form
            when (part) {
                ProfilePart.Name -> form.copy(
                    firstNameError = form.firstName?.let(::validateName),
                    lastNameError = form.lastName?.let(::validateName),
                )
                ProfilePart.BirthDate -> form.copy(birthDateError = validateBirthDate(selectedBirthDate, today()))
                ProfilePart.Country -> form
                ProfilePart.Phone -> form.copy(phoneError = validatePhone(form.phone, profile?.country))
            }
        }
    }
}
