package io.github.patrikstar.plaza.feature.auth.presentation.signup

import io.github.patrikstar.plaza.core.common.error.AppError
import io.github.patrikstar.plaza.core.common.error.ClientErrorCodes
import io.github.patrikstar.plaza.core.common.outcome.Outcome
import io.github.patrikstar.plaza.core.navigation.Navigator
import io.github.patrikstar.plaza.core.presentation.ScreenDialog
import io.github.patrikstar.plaza.core.testing.MainDispatcherTest
import io.github.patrikstar.plaza.feature.auth.presentation.navigation.AuthRoute
import io.github.patrikstar.plaza.feature.auth.presentation.signin.EmailError
import io.github.patrikstar.plaza.feature.auth.presentation.testing.FakeAuthRepository
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.ExperimentalCoroutinesApi

@OptIn(ExperimentalCoroutinesApi::class)
class SignUpViewModelTest : MainDispatcherTest() {

    private val repository = FakeAuthRepository()
    private val navigator = Navigator(AuthRoute.SignIn).apply { navigate(AuthRoute.SignUp) }
    private val viewModel = SignUpViewModel(repository, navigator)
    private val state get() = viewModel.state.value

    private fun fill(name: String = "Olena", email: String = "olena@plaza.dev", password: String = "long enough") {
        viewModel.onIntent(SignUpIntent.NameChanged(name))
        viewModel.onIntent(SignUpIntent.EmailChanged(email))
        viewModel.onIntent(SignUpIntent.PasswordChanged(password))
    }

    @Test
    fun errorsAppearAfterSubmitThenFollowInput() {
        assertNull(state.nameError)

        viewModel.onIntent(SignUpIntent.SubmitClicked)
        assertEquals(NameError.Required, state.nameError)
        assertEquals(EmailError.Required, state.emailError)
        assertEquals(NewPasswordError.Required, state.passwordError)

        fill(name = "n".repeat(51), email = "olena", password = "1234567")
        assertEquals(NameError.TooLong, state.nameError)
        assertEquals(EmailError.InvalidFormat, state.emailError)
        assertEquals(NewPasswordError.TooShort, state.passwordError)

        fill(password = "p".repeat(129))
        assertEquals(NewPasswordError.TooLong, state.passwordError)
        assertTrue(repository.signUpCalls.isEmpty())
    }

    @Test
    fun limitsAreInclusive() {
        fill(name = " ${"n".repeat(50)} ", password = "12345678")
        viewModel.onIntent(SignUpIntent.SubmitClicked)

        assertEquals("n".repeat(50), repository.signUpCalls.single().first)
    }

    @Test
    fun submitOpensTheCodeStepAndKeepsThePasswordAsTyped() {
        fill(name = " Olena ", email = " olena@plaza.dev ", password = " with spaces ")

        viewModel.onIntent(SignUpIntent.SubmitClicked)

        assertEquals(listOf(Triple("Olena", "olena@plaza.dev", " with spaces ")), repository.signUpCalls)
        assertEquals(AuthRoute.VerifyCode("challenge-1"), navigator.backStack.value.last())
        assertTrue(state.canSubmit)
    }

    @Test
    fun failuresAreDialogs() {
        repository.signUpResult = Outcome.Failure(AppError(ClientErrorCodes.NO_CONNECTION))
        fill()

        viewModel.onIntent(SignUpIntent.SubmitClicked)

        assertEquals(ScreenDialog.NoInternet, viewModel.overlays.value.dialog)
        assertEquals(AuthRoute.SignUp, navigator.backStack.value.last())
    }

    @Test
    fun backReturnsToSignIn() {
        viewModel.onIntent(SignUpIntent.BackClicked)

        assertEquals(listOf(AuthRoute.SignIn), navigator.backStack.value)
    }

    @Test
    fun passwordStaysOutOfState() {
        fill(password = "s3cret-pass")

        assertFalse("s3cret-pass" in state.toString())
    }
}
