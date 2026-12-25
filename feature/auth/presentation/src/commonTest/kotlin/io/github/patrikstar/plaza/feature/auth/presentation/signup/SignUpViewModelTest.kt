package io.github.patrikstar.plaza.feature.auth.presentation.signup

import io.github.patrikstar.plaza.core.common.error.AppError
import io.github.patrikstar.plaza.core.common.error.ClientErrorCodes
import io.github.patrikstar.plaza.core.common.outcome.Outcome
import io.github.patrikstar.plaza.core.navigation.Navigator
import io.github.patrikstar.plaza.core.navigation.Route
import io.github.patrikstar.plaza.core.presentation.ScreenDialog
import io.github.patrikstar.plaza.core.presentation.person.BirthDateError
import io.github.patrikstar.plaza.core.presentation.person.BirthDateUi
import io.github.patrikstar.plaza.core.presentation.person.PersonNameError
import io.github.patrikstar.plaza.core.presentation.person.PhoneError
import io.github.patrikstar.plaza.core.testing.MainDispatcherTest
import io.github.patrikstar.plaza.feature.auth.presentation.navigation.AuthRoute
import io.github.patrikstar.plaza.feature.auth.presentation.navigation.CodePurpose
import io.github.patrikstar.plaza.feature.auth.presentation.signin.EmailError
import io.github.patrikstar.plaza.feature.auth.presentation.testing.FakeAuthRepository
import io.github.patrikstar.plaza.shared.kernel.Country
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.datetime.LocalDate

@OptIn(ExperimentalCoroutinesApi::class)
class SignUpViewModelTest : MainDispatcherTest() {

    private val repository = FakeAuthRepository()
    private val navigator = Navigator(AuthRoute.Intro).apply { navigate(AuthRoute.SignUp) }
    private val viewModel = SignUpViewModel(repository, { LocalDate(2026, 12, 22) }, navigator)
    private val state get() = viewModel.state.value

    private fun fill(
        firstName: String = "Olena",
        lastName: String = "Koval",
        birthDate: LocalDate = LocalDate(1990, 12, 31),
        countryCode: String = "UA",
        phone: String = "+380501234567",
        email: String = "olena@plaza.dev",
        password: String = "long enough",
    ) {
        viewModel.onIntent(SignUpIntent.FirstNameChanged(firstName))
        viewModel.onIntent(SignUpIntent.LastNameChanged(lastName))
        viewModel.onIntent(SignUpIntent.BirthDateSelected(birthDate.toEpochDays()))
        viewModel.onIntent(SignUpIntent.CountrySelected(countryCode))
        viewModel.onIntent(SignUpIntent.PhoneChanged(phone))
        viewModel.onIntent(SignUpIntent.EmailChanged(email))
        viewModel.onIntent(SignUpIntent.PasswordChanged(password))
    }

    @Test
    fun errorsAppearAfterSubmitThenFollowInput() {
        assertFalse(state.hasErrors)

        viewModel.onIntent(SignUpIntent.SubmitClicked)
        assertEquals(PersonNameError.Required, state.firstNameError)
        assertEquals(PersonNameError.Required, state.lastNameError)
        assertEquals(BirthDateError.Required, state.birthDateError)
        assertEquals(CountryError.Required, state.countryError)
        assertEquals(PhoneError.Required, state.phoneError)
        assertEquals(EmailError.Required, state.emailError)
        assertEquals(NewPasswordError.Required, state.passwordError)

        fill(lastName = "n".repeat(51), phone = "+38050123456", email = "olena", password = "1234567")
        assertNull(state.firstNameError)
        assertEquals(PersonNameError.TooLong, state.lastNameError)
        assertNull(state.countryError)
        assertEquals(PhoneError.InvalidFormat, state.phoneError)
        assertEquals(EmailError.InvalidFormat, state.emailError)
        assertEquals(NewPasswordError.TooShort, state.passwordError)

        fill(password = "p".repeat(129))
        assertEquals(NewPasswordError.TooLong, state.passwordError)
        assertTrue(repository.signUpCalls.isEmpty())
    }

    @Test
    fun limitsAreInclusive() {
        fill(firstName = " ${"n".repeat(50)} ", password = "12345678")
        viewModel.onIntent(SignUpIntent.SubmitClicked)

        assertEquals("n".repeat(50), repository.signUpCalls.single().firstName)
    }

    @Test
    fun submitOpensTheCodeStepAndKeepsThePasswordAsTyped() {
        fill(
            firstName = " Olena ",
            phone = "+38 (050) 123-45-67",
            email = " olena@plaza.dev ",
            password = " with spaces ",
        )

        viewModel.onIntent(SignUpIntent.SubmitClicked)

        val account = repository.signUpCalls.single()
        assertEquals("Olena" to "Koval", account.firstName to account.lastName)
        assertEquals(LocalDate(1990, 12, 31) to "+380501234567", account.birthDate to account.phone)
        assertEquals(Country.UA, account.country)
        assertEquals("olena@plaza.dev" to " with spaces ", account.email to account.password)
        assertEquals(AuthRoute.VerifyCode("challenge-1", CodePurpose.SignUp), navigator.backStack.value.last())
        assertTrue(state.canSubmit)
        assertTrue(state.canSavePassword)
    }

    @Test
    fun aCountryFillsInItsDialCodeUntilANumberIsTyped() {
        viewModel.onIntent(SignUpIntent.CountrySelected("UA"))
        assertEquals("UA" to "+380", state.countryCode to state.phone)
        viewModel.onIntent(SignUpIntent.CountrySelected("DE"))
        assertEquals("+49", state.phone)

        viewModel.onIntent(SignUpIntent.PhoneChanged("+38050"))
        viewModel.onIntent(SignUpIntent.CountrySelected("FR"))
        assertEquals("FR" to "+38050", state.countryCode to state.phone)
    }

    @Test
    fun onlyADialCodeIsNoNumber() {
        fill(phone = "+380")
        viewModel.onIntent(SignUpIntent.SubmitClicked)

        assertEquals(PhoneError.Required, state.phoneError)
    }

    @Test
    fun aNumberMayBeOfAnotherCountryOrWithoutACode() {
        fill(countryCode = "DE", phone = "+380501234567")
        viewModel.onIntent(SignUpIntent.SubmitClicked)
        fill(countryCode = "UA", phone = "0501234567")
        viewModel.onIntent(SignUpIntent.SubmitClicked)

        assertEquals(
            listOf(Country.DE to "+380501234567", Country.UA to "+380501234567"),
            repository.signUpCalls.map { it.country to it.phone },
        )
    }

    @Test
    fun failuresAreDialogs() {
        repository.signUpResult = Outcome.Failure(AppError(ClientErrorCodes.NO_CONNECTION))
        fill()

        viewModel.onIntent(SignUpIntent.SubmitClicked)

        assertEquals(ScreenDialog.NoInternet, viewModel.overlays.value.dialog)
        assertEquals(AuthRoute.SignUp, navigator.backStack.value.last())
        assertFalse(state.canSavePassword)
    }

    @Test
    fun anAccountIsForPeopleOfEighteen() {
        viewModel.onIntent(SignUpIntent.SubmitClicked)

        fill(birthDate = LocalDate(2008, 12, 23))
        assertEquals(BirthDateError.TooYoung, state.birthDateError)
        fill(birthDate = LocalDate(2026, 12, 23))
        assertEquals(BirthDateError.InTheFuture, state.birthDateError)
        fill(birthDate = LocalDate(2008, 12, 22))
        assertNull(state.birthDateError)
        assertEquals(BirthDateUi(epochDay = 14_235, year = 2008, month = 12, day = 22), state.birthDate)
    }

    @Test
    fun backReturnsToTheIntro() {
        viewModel.onIntent(SignUpIntent.BackClicked)

        assertEquals(listOf<Route>(AuthRoute.Intro), navigator.backStack.value)
    }

    @Test
    fun whoHasAnAccountLogsInInstead() {
        viewModel.onIntent(SignUpIntent.LogInClicked)

        assertEquals(listOf(AuthRoute.Intro, AuthRoute.SignIn), navigator.backStack.value)
    }

    @Test
    fun passwordStaysOutOfState() {
        fill(password = "s3cret-pass")

        assertFalse("s3cret-pass" in state.toString())
    }
}
