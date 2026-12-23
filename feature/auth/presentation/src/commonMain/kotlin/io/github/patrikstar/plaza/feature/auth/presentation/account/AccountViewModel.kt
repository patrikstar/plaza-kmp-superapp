package io.github.patrikstar.plaza.feature.auth.presentation.account

import io.github.patrikstar.plaza.core.navigation.Navigator
import io.github.patrikstar.plaza.core.presentation.MviViewModel
import io.github.patrikstar.plaza.feature.auth.domain.AuthRepository
import io.github.patrikstar.plaza.feature.auth.presentation.navigation.AccountIdentity
import io.github.patrikstar.plaza.feature.auth.presentation.navigation.AuthRoute
import io.github.patrikstar.plaza.feature.auth.presentation.navigation.IdentityState
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.onStart

/** The user's own page (ADR-045). Navigates nowhere after signing out: the app graph leads to the intro (ADR-034). */
public class AccountViewModel internal constructor(
    private val repository: AuthRepository,
    identity: IdentityState,
    private val navigator: Navigator,
) : MviViewModel<AccountUiState, AccountIntent, AccountEffect>(AccountUiState()) {

    init {
        // Signing out leaves this screen: what it shows stays until it is gone.
        val session = repository.session.filterNotNull()
        // The user is known offline, too: they don't wait for the identity.
        val identityStatus = identity.observe().onStart<AccountIdentity?> { emit(null) }
        combine(session, identityStatus, ::Pair)
            // A tab: a failed load is shown inline (ADR-017 Amendment 2).
            .observeScreenContent(onBack = null) { (session, identity) ->
                reduce {
                    copy(
                        isLoading = false,
                        name = session.name,
                        email = session.email,
                        isDemo = session.isDemo,
                        identity = identity,
                    )
                }
            }
    }

    override fun onIntent(intent: AccountIntent) {
        when (intent) {
            AccountIntent.SignOutClicked -> showDialog(AccountDialog.ConfirmSignOut(currentState.isDemo))
            AccountIntent.SignOutConfirmed -> {
                dismiss<AccountDialog.ConfirmSignOut>()
                launchWithLoading { repository.signOut() }
            }
            AccountIntent.DeleteAccountClicked -> navigator.navigate(AuthRoute.DeleteAccount)
        }
    }
}
