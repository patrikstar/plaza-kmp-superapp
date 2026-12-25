package io.github.patrikstar.plaza.feature.profile.presentation.profile

import io.github.patrikstar.plaza.core.common.error.AppError
import io.github.patrikstar.plaza.core.common.error.ClientErrorCodes
import io.github.patrikstar.plaza.core.navigation.Navigator
import io.github.patrikstar.plaza.core.presentation.person.BirthDateUi
import io.github.patrikstar.plaza.core.testing.MainDispatcherTest
import io.github.patrikstar.plaza.feature.auth.api.Session
import io.github.patrikstar.plaza.feature.profile.domain.ProfileField
import io.github.patrikstar.plaza.feature.profile.presentation.navigation.ProfileIdentity
import io.github.patrikstar.plaza.feature.profile.presentation.navigation.ProfilePart
import io.github.patrikstar.plaza.feature.profile.presentation.navigation.ProfileRoute
import io.github.patrikstar.plaza.feature.profile.presentation.testing.FakeProfileRepository
import io.github.patrikstar.plaza.feature.profile.presentation.testing.FakeUserSession
import io.github.patrikstar.plaza.feature.profile.presentation.testing.OLENA_PROFILE
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlinx.coroutines.flow.MutableSharedFlow

class ProfileViewModelTest : MainDispatcherTest() {

    private val userSession = FakeUserSession(OLENA)
    private val profiles = FakeProfileRepository()
    private val identity = MutableSharedFlow<ProfileIdentity>(replay = 1)
    private val navigator = Navigator(ProfileRoute.Profile)

    private fun viewModel() = ProfileViewModel(userSession, profiles, { identity }, navigator)

    @Test
    fun showsTheUserBeforeTheirIdentityIsKnown() {
        val viewModel = viewModel()
        assertEquals(
            ProfileUiState(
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

        identity.tryEmit(ProfileIdentity.Confirmed)

        assertEquals(ProfileIdentity.Confirmed, viewModel.state.value.identity)
    }

    @Test
    fun opensOnlyWhatCanBeChanged() {
        profiles.profile.value = OLENA_PROFILE.copy(editable = setOf(ProfileField.Phone))
        val viewModel = viewModel()

        viewModel.onIntent(ProfileIntent.PartClicked(ProfilePart.Country))
        assertEquals(ProfileRoute.Profile, navigator.current)

        viewModel.onIntent(ProfileIntent.PartClicked(ProfilePart.Phone))
        assertEquals(ProfileRoute.EditProfile(ProfilePart.Phone), navigator.current)
    }

    @Test
    fun withoutTheServerThePageStaysAndTheProfileCanBeLoadedAgain() {
        profiles.error = AppError(ClientErrorCodes.NO_CONNECTION)
        val viewModel = viewModel()
        assertEquals("Olena Koval", viewModel.state.value.name)
        assertEquals(ProfileContent.Unavailable, viewModel.state.value.profile)

        profiles.error = null
        viewModel.onIntent(ProfileIntent.ProfileRetryClicked)

        assertIs<ProfileContent.Loaded>(viewModel.state.value.profile)
    }

    @Test
    fun signOutAsksFirst() {
        val viewModel = viewModel()

        viewModel.onIntent(ProfileIntent.SignOutClicked)
        assertEquals(ProfileDialog.ConfirmSignOut(isDemo = false), viewModel.overlays.value.dialog)
        assertNotNull(userSession.session.value)

        viewModel.onIntent(ProfileIntent.SignOutConfirmed)
        assertNull(viewModel.overlays.value.dialog)
        assertNull(userSession.session.value)
        // The screen slides away with the user still on it.
        assertEquals("Olena Koval", viewModel.state.value.name)
    }

    @Test
    fun leavingADemoIsAskedDifferently() {
        userSession.session.value = OLENA.copy(isDemo = true)
        val viewModel = viewModel()

        viewModel.onIntent(ProfileIntent.SignOutClicked)

        assertEquals(ProfileDialog.ConfirmSignOut(isDemo = true), viewModel.overlays.value.dialog)
    }

    @Test
    fun deletingTheProfileHasItsOwnScreen() {
        viewModel().onIntent(ProfileIntent.DeleteProfileClicked)

        assertEquals(ProfileRoute.DeleteProfile, navigator.current)
    }

    private companion object {
        val OLENA = Session(userId = "user-1", name = "Olena Koval", email = "olena@example.com")
    }
}
