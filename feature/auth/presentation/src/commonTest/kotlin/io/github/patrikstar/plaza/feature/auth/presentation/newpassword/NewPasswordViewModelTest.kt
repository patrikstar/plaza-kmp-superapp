package io.github.patrikstar.plaza.feature.auth.presentation.newpassword

import io.github.patrikstar.plaza.core.common.error.AppError
import io.github.patrikstar.plaza.core.common.error.ClientErrorCodes
import io.github.patrikstar.plaza.core.navigation.Navigator
import io.github.patrikstar.plaza.core.presentation.ScreenDialog
import io.github.patrikstar.plaza.core.testing.MainDispatcherTest
import io.github.patrikstar.plaza.feature.auth.domain.AuthErrorCodes
import io.github.patrikstar.plaza.feature.auth.domain.ChallengeId
import io.github.patrikstar.plaza.feature.auth.presentation.navigation.AppEntry
import io.github.patrikstar.plaza.feature.auth.presentation.navigation.AuthRoute
import io.github.patrikstar.plaza.feature.auth.presentation.signup.NewPasswordError
import io.github.patrikstar.plaza.feature.auth.presentation.testing.FakeAuthRepository
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.ExperimentalCoroutinesApi

@OptIn(ExperimentalCoroutinesApi::class)
class NewPasswordViewModelTest : MainDispatcherTest() {

    private val repository = FakeAuthRepository()
    private val route = AuthRoute.NewPassword("challenge-1", "demo@plaza.dev")
    private val emailStep = AuthRoute.ForgotPassword("demo@plaza.dev")
    private val navigator = Navigator(emailStep).apply { navigate(route) }
    private val signedIn = mutableListOf<AppEntry>()

    private fun createViewModel() = NewPasswordViewModel(route, repository, navigator) { signedIn += it }

    private fun NewPasswordViewModel.submit(password: String) {
        onIntent(NewPasswordIntent.PasswordChanged(password))
        onIntent(NewPasswordIntent.SubmitClicked)
    }

    @Test
    fun anAcceptedPasswordSignsInAndMayBeSaved() {
        val viewModel = createViewModel()
        assertEquals("demo@plaza.dev", viewModel.state.value.email)

        viewModel.submit("battery staple")

        assertEquals(listOf(ChallengeId("challenge-1") to "battery staple"), repository.newPasswords)
        assertEquals(listOf(AppEntry.SignIn), signedIn)
        assertTrue(viewModel.state.value.canSavePassword)
    }

    @Test
    fun theErrorAppearsOnlyAfterSubmitThenFollowsTheInput() {
        val viewModel = createViewModel()
        viewModel.onIntent(NewPasswordIntent.PasswordChanged("short"))
        assertNull(viewModel.state.value.passwordError)

        viewModel.onIntent(NewPasswordIntent.SubmitClicked)
        assertEquals(NewPasswordError.TooShort, viewModel.state.value.passwordError)
        assertTrue(repository.newPasswords.isEmpty())

        viewModel.onIntent(NewPasswordIntent.PasswordChanged("long enough"))
        assertNull(viewModel.state.value.passwordError)
    }

    @Test
    fun anExpiredResetTakesNothingMoreAndBackStartsAgain() {
        repository.resetError = AppError(AuthErrorCodes.PASSWORD_RESET_EXPIRED)
        val viewModel = createViewModel()

        viewModel.submit("battery staple")
        assertTrue(viewModel.state.value.isExpired)
        assertFalse(viewModel.state.value.canSubmit)
        assertFalse(viewModel.state.value.canSavePassword)
        assertNull(viewModel.overlays.value.dialog)

        viewModel.submit("battery staple 2")
        assertEquals(1, repository.newPasswords.size)

        viewModel.onIntent(NewPasswordIntent.BackClicked)
        assertEquals(emailStep, navigator.backStack.value.single())
    }

    @Test
    fun otherFailuresAreDialogsAndCanBeTriedAgain() {
        repository.resetError = AppError(ClientErrorCodes.NO_CONNECTION)
        val viewModel = createViewModel()

        viewModel.submit("battery staple")

        assertEquals(ScreenDialog.NoInternet, viewModel.overlays.value.dialog)
        assertTrue(viewModel.state.value.canSubmit)
        assertTrue(signedIn.isEmpty())
    }

    @Test
    fun thePasswordStaysOutOfTheState() {
        val viewModel = createViewModel()

        viewModel.onIntent(NewPasswordIntent.PasswordChanged("s3cret-pass"))

        assertFalse("s3cret-pass" in viewModel.state.value.toString())
    }
}
