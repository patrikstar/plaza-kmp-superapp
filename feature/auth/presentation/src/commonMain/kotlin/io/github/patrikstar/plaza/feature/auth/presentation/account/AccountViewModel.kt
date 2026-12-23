package io.github.patrikstar.plaza.feature.auth.presentation.account

import io.github.patrikstar.plaza.core.navigation.Navigator
import io.github.patrikstar.plaza.core.presentation.MviViewModel
import io.github.patrikstar.plaza.feature.auth.domain.AuthRepository
import io.github.patrikstar.plaza.feature.auth.domain.ProfileRepository
import io.github.patrikstar.plaza.feature.auth.presentation.navigation.AccountIdentity
import io.github.patrikstar.plaza.feature.auth.presentation.navigation.AuthRoute
import io.github.patrikstar.plaza.feature.auth.presentation.navigation.IdentityState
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
public class AccountViewModel internal constructor(
    private val repository: AuthRepository,
    private val profiles: ProfileRepository,
    identity: IdentityState,
    private val navigator: Navigator,
) : MviViewModel<AccountUiState, AccountIntent, AccountEffect>(AccountUiState()) {

    private val profileAttempt = MutableStateFlow(0)

    init {
        // Signing out leaves this screen: what it shows stays until it is gone.
        val session = repository.session.filterNotNull()
        // The user is known offline, too: they don't wait for the identity.
        val identityStatus = identity.observe().onStart<AccountIdentity?> { emit(null) }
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

    override fun onIntent(intent: AccountIntent) {
        when (intent) {
            is AccountIntent.PartClicked -> {
                val profile = currentState.profile
                if (profile is ProfileContent.Loaded && intent.part in profile.editable) {
                    navigator.navigate(AuthRoute.EditProfile(intent.part))
                }
            }
            AccountIntent.ProfileRetryClicked -> profileAttempt.update { it + 1 }
            AccountIntent.SignOutClicked -> showDialog(AccountDialog.ConfirmSignOut(currentState.isDemo))
            AccountIntent.SignOutConfirmed -> {
                dismiss<AccountDialog.ConfirmSignOut>()
                launchWithLoading { repository.signOut() }
            }
            AccountIntent.DeleteAccountClicked -> navigator.navigate(AuthRoute.DeleteAccount)
        }
    }
}
