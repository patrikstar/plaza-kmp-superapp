package io.github.patrikstar.plaza.feature.profile.presentation.profile

import io.github.patrikstar.plaza.core.navigation.Navigator
import io.github.patrikstar.plaza.core.presentation.MviViewModel
import io.github.patrikstar.plaza.feature.auth.api.UserSession
import io.github.patrikstar.plaza.feature.profile.domain.ProfileRepository
import io.github.patrikstar.plaza.feature.profile.presentation.navigation.IdentityState
import io.github.patrikstar.plaza.feature.profile.presentation.navigation.ProfileIdentity
import io.github.patrikstar.plaza.feature.profile.presentation.navigation.ProfileRoute
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.update

/** The user's own page (ADR-045). Navigates nowhere after signing out: the app graph leads to the intro (ADR-034). */
public class ProfileViewModel internal constructor(
    private val userSession: UserSession,
    private val profiles: ProfileRepository,
    identity: IdentityState,
    private val navigator: Navigator,
) : MviViewModel<ProfileUiState, ProfileIntent, ProfileEffect>(ProfileUiState()) {

    private val profileAttempt = MutableStateFlow(0)

    init {
        // Signing out leaves this screen: what it shows stays until it is gone.
        val session = userSession.session.filterNotNull()
        // The user is known offline, too: they don't wait for the identity.
        val identityStatus = identity.observe().onStart<ProfileIdentity?> { emit(null) }
        combine(session, identityStatus, observeProfile(), ::Triple)
            // A tab: a failed load is shown inline (ADR-017 Amendment 2).
            .observeScreenContent(onBack = null) { (session, identity, profile) ->
                reduce {
                    copy(
                        isLoading = false,
                        name = session.name,
                        email = session.email,
                        isDemo = session.isDemo,
                        identity = identity,
                        profile = profile,
                    )
                }
            }
    }

    /** Never fails: the page is useful without it. */
    @OptIn(ExperimentalCoroutinesApi::class)
    private fun observeProfile(): Flow<ProfileContent> = profileAttempt.flatMapLatest {
        profiles.observeProfile()
            .map<_, ProfileContent> { it.toContent() }
            .onStart { emit(ProfileContent.Loading) }
            .catch { emit(ProfileContent.Unavailable) }
    }

    override fun onIntent(intent: ProfileIntent) {
        when (intent) {
            is ProfileIntent.PartClicked -> {
                val profile = currentState.profile
                if (profile is ProfileContent.Loaded && intent.part in profile.editable) {
                    navigator.navigate(ProfileRoute.EditProfile(intent.part))
                }
            }
            ProfileIntent.ProfileRetryClicked -> profileAttempt.update { it + 1 }
            ProfileIntent.SignOutClicked -> showDialog(ProfileDialog.ConfirmSignOut(currentState.isDemo))
            ProfileIntent.SignOutConfirmed -> {
                dismiss<ProfileDialog.ConfirmSignOut>()
                launchWithLoading { userSession.signOut() }
            }
            ProfileIntent.DeleteProfileClicked -> navigator.navigate(ProfileRoute.DeleteProfile)
        }
    }
}
