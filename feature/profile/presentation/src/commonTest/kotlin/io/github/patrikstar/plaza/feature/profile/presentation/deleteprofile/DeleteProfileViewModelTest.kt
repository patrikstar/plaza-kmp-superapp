package io.github.patrikstar.plaza.feature.profile.presentation.deleteprofile

import io.github.patrikstar.plaza.core.common.error.AppError
import io.github.patrikstar.plaza.core.common.error.ClientErrorCodes
import io.github.patrikstar.plaza.core.common.outcome.Outcome
import io.github.patrikstar.plaza.core.navigation.Navigator
import io.github.patrikstar.plaza.core.navigation.Route
import io.github.patrikstar.plaza.core.presentation.ScreenDialog
import io.github.patrikstar.plaza.core.testing.MainDispatcherTest
import io.github.patrikstar.plaza.feature.profile.domain.ProfileErrorCodes
import io.github.patrikstar.plaza.feature.profile.presentation.navigation.ProfileRoute
import io.github.patrikstar.plaza.feature.profile.presentation.testing.FakeProfileRepository
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.ExperimentalCoroutinesApi

@OptIn(ExperimentalCoroutinesApi::class)
class DeleteProfileViewModelTest : MainDispatcherTest() {

    private data object Settings : Route

    private val repository = FakeProfileRepository()
    private val navigator = Navigator(Settings).apply { navigate(ProfileRoute.DeleteProfile) }
    private val viewModel = DeleteProfileViewModel(repository, navigator)
    private val state get() = viewModel.state.value

    @Test
    fun nothingIsSentWithoutAPassword() {
        viewModel.onIntent(DeleteProfileIntent.SubmitClicked)

        assertEquals(DeletePasswordError.Required, state.passwordError)
        assertTrue(repository.deletePasswords.isEmpty())
    }

    @Test
    fun aWrongPasswordIsShownUntilEdited() {
        repository.deleteResult = Outcome.Failure(AppError(ProfileErrorCodes.PASSWORD_WRONG))
        viewModel.onIntent(DeleteProfileIntent.PasswordChanged("wrong"))
        viewModel.onIntent(DeleteProfileIntent.SubmitClicked)

        assertEquals(DeletePasswordError.Wrong, state.passwordError)
        assertTrue(state.canSubmit)
        assertNull(viewModel.overlays.value.dialog)

        viewModel.onIntent(DeleteProfileIntent.PasswordChanged("wrong2"))
        assertNull(state.passwordError)
    }

    @Test
    fun otherFailuresAreDialogs() {
        repository.deleteResult = Outcome.Failure(AppError(ClientErrorCodes.NO_CONNECTION))
        viewModel.onIntent(DeleteProfileIntent.PasswordChanged("plaza-demo"))

        viewModel.onIntent(DeleteProfileIntent.SubmitClicked)

        assertEquals(ScreenDialog.NoInternet, viewModel.overlays.value.dialog)
    }

    @Test
    fun successLeavesNavigationToTheAppGraph() {
        viewModel.onIntent(DeleteProfileIntent.PasswordChanged("plaza-demo"))

        viewModel.onIntent(DeleteProfileIntent.SubmitClicked)

        assertEquals(listOf("plaza-demo"), repository.deletePasswords)
        assertEquals(listOf(Settings, ProfileRoute.DeleteProfile), navigator.backStack.value)
    }

    @Test
    fun backKeepsTheProfile() {
        viewModel.onIntent(DeleteProfileIntent.BackClicked)

        assertEquals(listOf<Route>(Settings), navigator.backStack.value)
        assertTrue(repository.deletePasswords.isEmpty())
    }

    @Test
    fun saysWhatIsInTheWay() {
        listOf(
            ProfileErrorCodes.MONEY_HELD to DeleteProfileDialog.MoneyHeld,
            ProfileErrorCodes.LOAN_OPEN to DeleteProfileDialog.LoanOpen,
        ).forEach { (code, dialog) ->
            repository.deleteResult = Outcome.Failure(AppError(code))
            viewModel.onIntent(DeleteProfileIntent.PasswordChanged("plaza-demo"))

            viewModel.onIntent(DeleteProfileIntent.SubmitClicked)

            assertEquals(dialog, viewModel.overlays.value.dialog)
            viewModel.onDialogDismissed(dialog)
        }
    }
}
