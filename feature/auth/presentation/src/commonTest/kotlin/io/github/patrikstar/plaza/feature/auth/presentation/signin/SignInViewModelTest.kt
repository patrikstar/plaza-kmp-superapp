package io.github.patrikstar.plaza.feature.auth.presentation.signin

import io.github.patrikstar.plaza.core.common.error.AppError
import io.github.patrikstar.plaza.core.common.error.ClientErrorCodes
import io.github.patrikstar.plaza.core.common.outcome.Outcome
import io.github.patrikstar.plaza.core.navigation.Navigator
import io.github.patrikstar.plaza.core.navigation.Route
import io.github.patrikstar.plaza.core.presentation.ScreenDialog
import io.github.patrikstar.plaza.core.testing.MainDispatcherTest
import io.github.patrikstar.plaza.feature.auth.domain.AuthErrorCodes
import io.github.patrikstar.plaza.feature.auth.domain.ChallengeId
import io.github.patrikstar.plaza.feature.auth.presentation.navigation.AuthRoute
import io.github.patrikstar.plaza.feature.auth.presentation.navigation.CodePurpose
import io.github.patrikstar.plaza.feature.auth.presentation.testing.FakeAuthRepository
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.ExperimentalCoroutinesApi

@OptIn(ExperimentalCoroutinesApi::class)
class SignInViewModelTest : MainDispatcherTest() {

    private val repository = FakeAuthRepository()
    private val navigator = Navigator(AuthRoute.Intro).apply { navigate(AuthRoute.SignIn) }

    private fun createViewModel() = SignInViewModel(repository, navigator)

    private fun SignInViewModel.fill(email: String, password: String) {
        onIntent(SignInIntent.EmailChanged(email))
        onIntent(SignInIntent.PasswordChanged(password))
    }

    @Test
    fun startsWithoutErrors() {
        val state = createViewModel().state.value

        assertNull(state.emailError)
        assertNull(state.passwordError)
        assertTrue(state.canSubmit)
    }

    @Test
    fun fieldErrorsAppearOnlyAfterSubmitThenFollowInput() {
        val viewModel = createViewModel()

        viewModel.onIntent(SignInIntent.EmailChanged("not-an-email"))
        assertNull(viewModel.state.value.emailError)

        viewModel.onIntent(SignInIntent.SubmitClicked)
        assertEquals(EmailError.InvalidFormat, viewModel.state.value.emailError)
        assertEquals(PasswordError.Required, viewModel.state.value.passwordError)
        assertTrue(repository.signInCalls.isEmpty())

        viewModel.onIntent(SignInIntent.EmailChanged(""))
        assertEquals(EmailError.Required, viewModel.state.value.emailError)

        viewModel.fill("demo@plaza.dev", "secret")
        assertNull(viewModel.state.value.emailError)
        assertNull(viewModel.state.value.passwordError)
    }

    @Test
    fun submitSendsTrimmedEmailAndOpensCodeStep() {
        val viewModel = createViewModel()
        viewModel.fill("  demo@plaza.dev ", " pass with spaces ")

        viewModel.onIntent(SignInIntent.SubmitClicked)

        assertEquals(listOf("demo@plaza.dev" to " pass with spaces "), repository.signInCalls)
        assertEquals(
            listOf(AuthRoute.Intro, AuthRoute.SignIn, AuthRoute.VerifyCode("challenge-1", CodePurpose.SignIn)),
            navigator.backStack.value,
        )
        assertTrue(viewModel.state.value.canSubmit)
    }

    @Test
    fun rejectedCredentialsAreShownUntilNextEdit() {
        repository.signInResult = Outcome.Failure(AppError(AuthErrorCodes.CREDENTIALS_INVALID))
        val viewModel = createViewModel()
        viewModel.fill("demo@plaza.dev", "wrong")

        viewModel.onIntent(SignInIntent.SubmitClicked)

        assertTrue(viewModel.state.value.isCredentialsRejected)
        assertNull(viewModel.overlays.value.dialog)
        assertEquals(listOf(AuthRoute.Intro, AuthRoute.SignIn), navigator.backStack.value)

        viewModel.onIntent(SignInIntent.PasswordChanged("wrong2"))
        assertFalse(viewModel.state.value.isCredentialsRejected)
    }

    @Test
    fun onlyAcceptedCredentialsMayBeSaved() {
        val viewModel = createViewModel()
        repository.signInResult = Outcome.Failure(AppError(AuthErrorCodes.CREDENTIALS_INVALID))
        viewModel.fill("demo@plaza.dev", "wrong")
        viewModel.onIntent(SignInIntent.SubmitClicked)
        assertFalse(viewModel.state.value.canSavePassword)

        repository.signInResult = Outcome.Success(ChallengeId("challenge-1"))
        viewModel.fill("demo@plaza.dev", "right")
        viewModel.onIntent(SignInIntent.SubmitClicked)
        assertTrue(viewModel.state.value.canSavePassword)

        viewModel.onIntent(SignInIntent.PasswordChanged("right2"))
        assertFalse(viewModel.state.value.canSavePassword)
    }

    @Test
    fun otherFailuresAreDialogs() {
        repository.signInResult = Outcome.Failure(AppError(ClientErrorCodes.NO_CONNECTION))
        val viewModel = createViewModel()
        viewModel.fill("demo@plaza.dev", "plaza-demo")

        viewModel.onIntent(SignInIntent.SubmitClicked)

        assertEquals(ScreenDialog.NoInternet, viewModel.overlays.value.dialog)
        assertFalse(viewModel.state.value.isCredentialsRejected)
    }

    @Test
    fun createAccountOpensSignUpInsteadOfSignIn() {
        createViewModel().onIntent(SignInIntent.SignUpClicked)

        assertEquals(listOf(AuthRoute.Intro, AuthRoute.SignUp), navigator.backStack.value)
    }

    @Test
    fun forgotPasswordStartsWithTheTypedEmail() {
        val viewModel = createViewModel()
        viewModel.onIntent(SignInIntent.EmailChanged(" demo@plaza.dev "))

        viewModel.onIntent(SignInIntent.ForgotPasswordClicked)

        assertEquals(
            listOf(AuthRoute.Intro, AuthRoute.SignIn, AuthRoute.ForgotPassword("demo@plaza.dev")),
            navigator.backStack.value,
        )
        assertNull(viewModel.state.value.passwordError)
    }

    @Test
    fun backReturnsToTheIntro() {
        createViewModel().onIntent(SignInIntent.BackClicked)

        assertEquals(listOf<Route>(AuthRoute.Intro), navigator.backStack.value)
    }

    @Test
    fun passwordStaysOutOfState() {
        val viewModel = createViewModel()

        viewModel.fill("demo@plaza.dev", "s3cret-pass")

        assertFalse(viewModel.state.value.toString().contains("s3cret-pass"))
    }
}
