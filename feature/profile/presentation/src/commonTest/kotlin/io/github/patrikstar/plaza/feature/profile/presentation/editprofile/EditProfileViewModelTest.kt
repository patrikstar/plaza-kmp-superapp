package io.github.patrikstar.plaza.feature.profile.presentation.editprofile

import io.github.patrikstar.plaza.core.common.error.AppError
import io.github.patrikstar.plaza.core.common.error.ClientErrorCodes
import io.github.patrikstar.plaza.core.navigation.Navigator
import io.github.patrikstar.plaza.core.presentation.ScreenDialog
import io.github.patrikstar.plaza.core.presentation.person.BirthDateError
import io.github.patrikstar.plaza.core.presentation.person.PersonNameError
import io.github.patrikstar.plaza.core.presentation.person.PhoneError
import io.github.patrikstar.plaza.core.testing.MainDispatcherTest
import io.github.patrikstar.plaza.feature.profile.domain.ProfileField
import io.github.patrikstar.plaza.feature.profile.presentation.navigation.ProfilePart
import io.github.patrikstar.plaza.feature.profile.presentation.navigation.ProfileRoute
import io.github.patrikstar.plaza.feature.profile.presentation.testing.FakeProfileRepository
import io.github.patrikstar.plaza.feature.profile.presentation.testing.OLENA_PROFILE
import io.github.patrikstar.plaza.shared.kernel.Country
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.datetime.LocalDate

class EditProfileViewModelTest : MainDispatcherTest() {

    private val repository = FakeProfileRepository()
    private val navigator = Navigator(ProfileRoute.Profile)

    private fun viewModel(part: ProfilePart): EditProfileViewModel {
        val route = ProfileRoute.EditProfile(part)
        navigator.navigate(route)
        return EditProfileViewModel(route, repository, { LocalDate(2026, 12, 24) }, navigator)
    }

    @Test
    fun savesOnlyItsOwnPartAndCloses() {
        val viewModel = viewModel(ProfilePart.Phone)
        assertEquals("+380501234567", viewModel.state.value.phone)

        viewModel.onIntent(EditProfileIntent.PhoneChanged("0671234567"))
        viewModel.onIntent(EditProfileIntent.SaveClicked)

        val change = repository.changes.single()
        assertEquals("+380671234567", change.phone)
        assertNull(change.firstName)
        assertNull(change.country)
        assertEquals(ProfileRoute.Profile, navigator.current)
    }

    @Test
    fun aMissingPhoneStartsWithTheCodeOfTheCountry() {
        repository.profile.value = OLENA_PROFILE.copy(phone = null, country = Country.DE)

        assertEquals("+49", viewModel(ProfilePart.Phone).state.value.phone)
    }

    @Test
    fun wrongFieldsAreShownAfterSaveAndNotSent() {
        val phone = viewModel(ProfilePart.Phone)
        phone.onIntent(EditProfileIntent.PhoneChanged("+38050"))
        assertNull(phone.state.value.phoneError)
        phone.onIntent(EditProfileIntent.SaveClicked)
        assertEquals(PhoneError.InvalidFormat, phone.state.value.phoneError)

        val name = viewModel(ProfilePart.Name)
        name.onIntent(EditProfileIntent.LastNameChanged(" "))
        name.onIntent(EditProfileIntent.SaveClicked)
        assertEquals(PersonNameError.Required, name.state.value.lastNameError)

        val birthDate = viewModel(ProfilePart.BirthDate)
        birthDate.onIntent(EditProfileIntent.BirthDateSelected(LocalDate(2020, 1, 1).toEpochDays()))
        birthDate.onIntent(EditProfileIntent.SaveClicked)
        assertEquals(BirthDateError.TooYoung, birthDate.state.value.birthDateError)

        assertTrue(repository.changes.isEmpty())
    }

    @Test
    fun changesTheCountry() {
        val viewModel = viewModel(ProfilePart.Country)

        viewModel.onIntent(EditProfileIntent.CountrySelected("DE"))
        viewModel.onIntent(EditProfileIntent.SaveClicked)

        assertEquals(Country.DE, repository.changes.single().country)
    }

    @Test
    fun aCheckedNameIsNotAskedForNextToAMissingOne() {
        repository.profile.value = OLENA_PROFILE.copy(lastName = null, editable = setOf(ProfileField.LastName))
        // The bank keeps the added name, too, but the sheet says nothing about it while it closes.
        repository.answer = OLENA_PROFILE.copy(editable = emptySet())
        val viewModel = viewModel(ProfilePart.Name)
        assertNull(viewModel.state.value.firstName)

        viewModel.onIntent(EditProfileIntent.LastNameChanged("Koval "))
        viewModel.onIntent(EditProfileIntent.SaveClicked)

        val change = repository.changes.single()
        assertNull(change.firstName)
        assertEquals("Koval", change.lastName)
        assertFalse(viewModel.state.value.isLocked)
    }

    @Test
    fun aNewerProfileLocksThePartButKeepsWhatIsTyped() {
        val viewModel = viewModel(ProfilePart.Name)
        viewModel.onIntent(EditProfileIntent.FirstNameChanged("Olha"))

        repository.profile.value = OLENA_PROFILE.copy(editable = setOf(ProfileField.Phone))

        assertEquals("Olha", viewModel.state.value.firstName)
        assertTrue(viewModel.state.value.isLocked)
        assertFalse(viewModel.state.value.canSave)
    }

    @Test
    fun aFailedSaveKeepsTheSheet() {
        val viewModel = viewModel(ProfilePart.Country)
        repository.error = AppError(ClientErrorCodes.NO_CONNECTION)

        viewModel.onIntent(EditProfileIntent.CountrySelected("DE"))
        viewModel.onIntent(EditProfileIntent.SaveClicked)

        assertEquals(ScreenDialog.NoInternet, viewModel.overlays.value.dialog)
        assertEquals(ProfileRoute.EditProfile(ProfilePart.Country), navigator.current)
        assertEquals("DE", viewModel.state.value.countryCode)
    }
}
