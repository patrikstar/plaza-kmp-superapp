package io.github.patrikstar.plaza.feature.auth.presentation.account

import io.github.patrikstar.plaza.core.common.error.AppError
import io.github.patrikstar.plaza.core.common.error.ClientErrorCodes
import io.github.patrikstar.plaza.core.navigation.Navigator
import io.github.patrikstar.plaza.core.testing.MainDispatcherTest
import io.github.patrikstar.plaza.feature.auth.domain.ProfileField
import io.github.patrikstar.plaza.feature.auth.domain.Session
import io.github.patrikstar.plaza.feature.auth.presentation.navigation.AccountIdentity
import io.github.patrikstar.plaza.feature.auth.presentation.navigation.AuthRoute
import io.github.patrikstar.plaza.feature.auth.presentation.navigation.ProfilePart
import io.github.patrikstar.plaza.feature.auth.presentation.signup.BirthDateUi
import io.github.patrikstar.plaza.feature.auth.presentation.testing.FakeAuthRepository
import io.github.patrikstar.plaza.feature.auth.presentation.testing.FakeProfileRepository
import io.github.patrikstar.plaza.feature.auth.presentation.testing.OLENA_PROFILE
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlinx.coroutines.flow.MutableSharedFlow

class AccountViewModelTest : MainDispatcherTest() {

    private val repository = FakeAuthRepository().apply { startSession(OLENA) }
    private val profiles = FakeProfileRepository()
    private val identity = MutableSharedFlow<AccountIdentity>(replay = 1)
    private val navigator = Navigator(AuthRoute.Account)

    private fun viewModel() = AccountViewModel(repository, profiles, { identity }, navigator)

    @Test
    fun showsTheUserBeforeTheirIdentityIsKnown() {
        val viewModel = viewModel()
        assertEquals(
            AccountUiState(
                isLoading = false,
                name = "Olena Koval",
                email = "olena@example.com",
                profile = ProfileContent.Loaded(
                    birthDate = BirthDateUi(epochDay = 7669, year = 1990, month = 12, day = 31),
                    countryCode = "UA",
                    phone = "+380 50 123 45 67",
                    editable = ProfilePart.entries.toSet(),
                ),
            ),
            viewModel.state.value,
        )

        identity.tryEmit(AccountIdentity.Confirmed)

        assertEquals(AccountIdentity.Confirmed, viewModel.state.value.identity)
    }

    @Test
    fun opensOnlyWhatCanBeChanged() {
        profiles.profile.value = OLENA_PROFILE.copy(editable = setOf(ProfileField.Phone))
        val viewModel = viewModel()

        viewModel.onIntent(AccountIntent.PartClicked(ProfilePart.Country))
        assertEquals(AuthRoute.Account, navigator.current)

        viewModel.onIntent(AccountIntent.PartClicked(ProfilePart.Phone))
        assertEquals(AuthRoute.EditProfile(ProfilePart.Phone), navigator.current)
    }

    @Test
    fun withoutTheServerThePageStaysAndTheProfileCanBeLoadedAgain() {
        profiles.error = AppError(ClientErrorCodes.NO_CONNECTION)
        val viewModel = viewModel()
        assertEquals("Olena Koval", viewModel.state.value.name)
        assertEquals(ProfileContent.Unavailable, viewModel.state.value.profile)

        profiles.error = null
        viewModel.onIntent(AccountIntent.ProfileRetryClicked)

        assertIs<ProfileContent.Loaded>(viewModel.state.value.profile)
    }

    @Test
    fun signOutAsksFirst() {
        val viewModel = viewModel()

        viewModel.onIntent(AccountIntent.SignOutClicked)
        assertEquals(AccountDialog.ConfirmSignOut(isDemo = false), viewModel.overlays.value.dialog)
        assertNotNull(repository.session.value)

        viewModel.onIntent(AccountIntent.SignOutConfirmed)
        assertNull(viewModel.overlays.value.dialog)
        assertNull(repository.session.value)
        // The screen slides away with the user still on it.
        assertEquals("Olena Koval", viewModel.state.value.name)
    }

    @Test
    fun leavingADemoIsAskedDifferently() {
        repository.startSession(OLENA.copy(isDemo = true))
        val viewModel = viewModel()

        viewModel.onIntent(AccountIntent.SignOutClicked)

        assertEquals(AccountDialog.ConfirmSignOut(isDemo = true), viewModel.overlays.value.dialog)
    }

    @Test
    fun deletingTheAccountHasItsOwnScreen() {
        viewModel().onIntent(AccountIntent.DeleteAccountClicked)

        assertEquals(AuthRoute.DeleteAccount, navigator.current)
    }

    private companion object {
        val OLENA = Session(userId = "user-1", name = "Olena Koval", email = "olena@example.com")
    }
}
