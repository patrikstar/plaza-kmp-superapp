package io.github.patrikstar.plaza.feature.auth.presentation.signin

import io.github.patrikstar.plaza.core.common.error.AppError
import io.github.patrikstar.plaza.core.common.error.ClientErrorCodes
import io.github.patrikstar.plaza.core.common.outcome.Outcome
import io.github.patrikstar.plaza.core.navigation.Navigator
import io.github.patrikstar.plaza.core.presentation.ScreenDialog
import io.github.patrikstar.plaza.feature.auth.domain.AuthErrorCodes
import io.github.patrikstar.plaza.feature.auth.presentation.navigation.AuthRoute
import io.github.patrikstar.plaza.feature.auth.presentation.testing.FakeAuthRepository
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain

@OptIn(ExperimentalCoroutinesApi::class)
class SignInViewModelTest {

    private val repository = FakeAuthRepository()
    private val navigator = Navigator(AuthRoute.SignIn)

    @BeforeTest
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
    }

    @AfterTest
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun createViewModel() = SignInViewModel(repository, navigator)

    private fun SignInViewModel.fill(email: String, password: String) {
        onIntent(SignInIntent.EmailChanged(email))
        onIntent(SignInIntent.PasswordChanged(password))
    }

    @Test
    fun startsWithoutErrorsAndShowsDemoAccount() {
        val state = createViewModel().state.value

        assertEquals(DemoAccountUi("demo@plaza.dev", "plaza-demo"), state.demoAccount)
        assertNull(state.emailError)
        assertNull(state.passwordError)
        assertTrue(state.canSubmit)
    }

    @Test
    fun noDemoAccountWithoutOneInBackend() {
        val viewModel = SignInViewModel(FakeAuthRepository(demoAccount = null), navigator)

        assertNull(viewModel.state.value.demoAccount)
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
        assertEquals(listOf(AuthRoute.SignIn, AuthRoute.VerifyCode("challenge-1")), navigator.backStack.value)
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
        assertEquals(listOf(AuthRoute.SignIn), navigator.backStack.value)

        viewModel.onIntent(SignInIntent.PasswordChanged("wrong2"))
        assertFalse(viewModel.state.value.isCredentialsRejected)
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
    fun passwordStaysOutOfState() {
        val viewModel = createViewModel()

        viewModel.fill("demo@plaza.dev", "s3cret-pass")

        assertFalse(viewModel.state.value.toString().contains("s3cret-pass"))
    }
}
