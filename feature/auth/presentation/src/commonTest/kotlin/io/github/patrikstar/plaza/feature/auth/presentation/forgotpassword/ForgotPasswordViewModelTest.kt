package io.github.patrikstar.plaza.feature.auth.presentation.forgotpassword

import io.github.patrikstar.plaza.core.common.error.AppError
import io.github.patrikstar.plaza.core.common.error.ClientErrorCodes
import io.github.patrikstar.plaza.core.common.outcome.Outcome
import io.github.patrikstar.plaza.core.navigation.Navigator
import io.github.patrikstar.plaza.core.presentation.ScreenDialog
import io.github.patrikstar.plaza.core.testing.MainDispatcherTest
import io.github.patrikstar.plaza.feature.auth.presentation.navigation.AuthRoute
import io.github.patrikstar.plaza.feature.auth.presentation.navigation.CodePurpose
import io.github.patrikstar.plaza.feature.auth.presentation.signin.EmailError
import io.github.patrikstar.plaza.feature.auth.presentation.testing.FakeAuthRepository
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.ExperimentalCoroutinesApi

@OptIn(ExperimentalCoroutinesApi::class)
class ForgotPasswordViewModelTest : MainDispatcherTest() {

    private val repository = FakeAuthRepository()
    private val navigator = Navigator(AuthRoute.SignIn)

    private fun createViewModel(email: String = ""): ForgotPasswordViewModel {
        val route = AuthRoute.ForgotPassword(email)
        navigator.navigate(route)
        return ForgotPasswordViewModel(route, repository, navigator)
    }

    @Test
    fun startsWithTheEmailFromSignIn() {
        assertEquals("demo@plaza.dev", createViewModel("demo@plaza.dev").state.value.email)
    }

    @Test
    fun theErrorAppearsOnlyAfterSubmitThenFollowsTheInput() {
        val viewModel = createViewModel("demo@")
        assertNull(viewModel.state.value.emailError)

        viewModel.onIntent(ForgotPasswordIntent.SubmitClicked)
        assertEquals(EmailError.InvalidFormat, viewModel.state.value.emailError)
        assertTrue(repository.resetEmails.isEmpty())

        viewModel.onIntent(ForgotPasswordIntent.EmailChanged("demo@plaza.dev"))
        assertNull(viewModel.state.value.emailError)
    }

    @Test
    fun submitSendsTheTrimmedEmailAndOpensTheCodeStep() {
        val viewModel = createViewModel()
        viewModel.onIntent(ForgotPasswordIntent.EmailChanged(" demo@plaza.dev "))

        viewModel.onIntent(ForgotPasswordIntent.SubmitClicked)

        assertEquals(listOf("demo@plaza.dev"), repository.resetEmails)
        assertEquals(
            AuthRoute.VerifyCode("challenge-1", CodePurpose.PasswordReset),
            navigator.backStack.value.last(),
        )
        assertTrue(viewModel.state.value.canSubmit)
    }

    @Test
    fun aFailureIsADialog() {
        repository.resetRequestResult = Outcome.Failure(AppError(ClientErrorCodes.NO_CONNECTION))
        val viewModel = createViewModel("demo@plaza.dev")

        viewModel.onIntent(ForgotPasswordIntent.SubmitClicked)

        assertEquals(ScreenDialog.NoInternet, viewModel.overlays.value.dialog)
        assertEquals(AuthRoute.ForgotPassword("demo@plaza.dev"), navigator.backStack.value.last())
    }

    @Test
    fun backReturnsToSignIn() {
        createViewModel().onIntent(ForgotPasswordIntent.BackClicked)

        assertEquals(AuthRoute.SignIn, navigator.backStack.value.single())
    }
}
