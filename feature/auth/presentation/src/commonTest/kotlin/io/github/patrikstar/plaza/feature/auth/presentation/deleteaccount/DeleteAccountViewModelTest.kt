package io.github.patrikstar.plaza.feature.auth.presentation.deleteaccount

import io.github.patrikstar.plaza.core.common.error.AppError
import io.github.patrikstar.plaza.core.common.error.ClientErrorCodes
import io.github.patrikstar.plaza.core.common.outcome.Outcome
import io.github.patrikstar.plaza.core.navigation.Navigator
import io.github.patrikstar.plaza.core.navigation.Route
import io.github.patrikstar.plaza.core.presentation.ScreenDialog
import io.github.patrikstar.plaza.core.testing.MainDispatcherTest
import io.github.patrikstar.plaza.feature.auth.domain.AuthErrorCodes
import io.github.patrikstar.plaza.feature.auth.presentation.navigation.AuthRoute
import io.github.patrikstar.plaza.feature.auth.presentation.testing.FakeAuthRepository
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.ExperimentalCoroutinesApi

@OptIn(ExperimentalCoroutinesApi::class)
class DeleteAccountViewModelTest : MainDispatcherTest() {

    private data object Settings : Route

    private val repository = FakeAuthRepository()
    private val navigator = Navigator(Settings).apply { navigate(AuthRoute.DeleteAccount) }
    private val viewModel = DeleteAccountViewModel(repository, navigator)
    private val state get() = viewModel.state.value

    @Test
    fun nothingIsSentWithoutAPassword() {
        viewModel.onIntent(DeleteAccountIntent.SubmitClicked)

        assertEquals(DeletePasswordError.Required, state.passwordError)
        assertTrue(repository.deletePasswords.isEmpty())
    }

    @Test
    fun aWrongPasswordIsShownUntilEdited() {
        repository.deleteResult = Outcome.Failure(AppError(AuthErrorCodes.CREDENTIALS_INVALID))
        viewModel.onIntent(DeleteAccountIntent.PasswordChanged("wrong"))
        viewModel.onIntent(DeleteAccountIntent.SubmitClicked)

        assertEquals(DeletePasswordError.Wrong, state.passwordError)
        assertTrue(state.canSubmit)
        assertNull(viewModel.overlays.value.dialog)

        viewModel.onIntent(DeleteAccountIntent.PasswordChanged("wrong2"))
        assertNull(state.passwordError)
    }

    @Test
    fun otherFailuresAreDialogs() {
        repository.deleteResult = Outcome.Failure(AppError(ClientErrorCodes.NO_CONNECTION))
        viewModel.onIntent(DeleteAccountIntent.PasswordChanged("plaza-demo"))

        viewModel.onIntent(DeleteAccountIntent.SubmitClicked)

        assertEquals(ScreenDialog.NoInternet, viewModel.overlays.value.dialog)
    }

    @Test
    fun successLeavesNavigationToTheAppGraph() {
        viewModel.onIntent(DeleteAccountIntent.PasswordChanged("plaza-demo"))

        viewModel.onIntent(DeleteAccountIntent.SubmitClicked)

        assertEquals(listOf("plaza-demo"), repository.deletePasswords)
        assertEquals(listOf(Settings, AuthRoute.DeleteAccount), navigator.backStack.value)
    }

    @Test
    fun backKeepsTheAccount() {
        viewModel.onIntent(DeleteAccountIntent.BackClicked)

        assertEquals(listOf<Route>(Settings), navigator.backStack.value)
        assertTrue(repository.deletePasswords.isEmpty())
    }
}
