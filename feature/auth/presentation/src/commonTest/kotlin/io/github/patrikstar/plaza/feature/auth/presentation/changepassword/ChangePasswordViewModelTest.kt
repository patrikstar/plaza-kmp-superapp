package io.github.patrikstar.plaza.feature.auth.presentation.changepassword

import io.github.patrikstar.plaza.core.common.error.AppError
import io.github.patrikstar.plaza.core.common.error.ClientErrorCodes
import io.github.patrikstar.plaza.core.navigation.Navigator
import io.github.patrikstar.plaza.core.presentation.ScreenDialog
import io.github.patrikstar.plaza.core.testing.MainDispatcherTest
import io.github.patrikstar.plaza.feature.auth.api.Session
import io.github.patrikstar.plaza.feature.auth.domain.AuthErrorCodes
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
class ChangePasswordViewModelTest : MainDispatcherTest() {

    private val repository = FakeAuthRepository().apply {
        startSession(Session("user-1", "Demo User", "demo@plaza.dev"))
    }

    // Any screen to come back to.
    private val navigator = Navigator(AuthRoute.Intro).apply { navigate(AuthRoute.ChangePassword) }

    private fun createViewModel() = ChangePasswordViewModel(repository, navigator)

    private fun ChangePasswordViewModel.submit(current: String, new: String) {
        onIntent(ChangePasswordIntent.CurrentChanged(current))
        onIntent(ChangePasswordIntent.NewChanged(new))
        onIntent(ChangePasswordIntent.SubmitClicked)
    }

    @Test
    fun anAcceptedPasswordIsSaidAndBackLeaves() {
        val viewModel = createViewModel()
        assertEquals("demo@plaza.dev", viewModel.state.value.email)

        viewModel.submit("correct horse", "battery staple")

        assertEquals(listOf("correct horse" to "battery staple"), repository.passwordChanges)
        assertTrue(viewModel.state.value.isChanged)

        viewModel.onIntent(ChangePasswordIntent.SubmitClicked)
        assertEquals(1, repository.passwordChanges.size)
        viewModel.onIntent(ChangePasswordIntent.BackClicked)
        assertEquals(AuthRoute.Intro, navigator.backStack.value.single())
    }

    @Test
    fun bothFieldsAreCheckedBeforeSending() {
        val viewModel = createViewModel()
        viewModel.onIntent(ChangePasswordIntent.NewChanged("short"))
        assertNull(viewModel.state.value.newError)

        viewModel.onIntent(ChangePasswordIntent.SubmitClicked)
        assertEquals(CurrentPasswordError.Required, viewModel.state.value.currentError)
        assertEquals(NewPasswordError.TooShort, viewModel.state.value.newError)
        assertTrue(repository.passwordChanges.isEmpty())

        viewModel.onIntent(ChangePasswordIntent.CurrentChanged("correct horse"))
        viewModel.onIntent(ChangePasswordIntent.NewChanged("long enough"))
        assertNull(viewModel.state.value.currentError)
        assertNull(viewModel.state.value.newError)
    }

    @Test
    fun aWrongCurrentPasswordIsSaidUnderItsField() {
        repository.changePasswordError = AppError(AuthErrorCodes.CREDENTIALS_INVALID)
        val viewModel = createViewModel()

        viewModel.submit("guess", "battery staple")

        assertEquals(CurrentPasswordError.Wrong, viewModel.state.value.currentError)
        assertNull(viewModel.overlays.value.dialog)
        assertFalse(viewModel.state.value.isChanged)
        assertTrue(viewModel.state.value.canSubmit)
    }

    @Test
    fun otherFailuresAreDialogsAndCanBeTriedAgain() {
        repository.changePasswordError = AppError(ClientErrorCodes.NO_CONNECTION)
        val viewModel = createViewModel()

        viewModel.submit("correct horse", "battery staple")

        assertEquals(ScreenDialog.NoInternet, viewModel.overlays.value.dialog)
        assertTrue(viewModel.state.value.canSubmit)
    }

    @Test
    fun thePasswordsStayOutOfTheState() {
        val viewModel = createViewModel()

        viewModel.onIntent(ChangePasswordIntent.CurrentChanged("s3cret-old"))
        viewModel.onIntent(ChangePasswordIntent.NewChanged("s3cret-new"))

        assertFalse("s3cret" in viewModel.state.value.toString())
    }
}
