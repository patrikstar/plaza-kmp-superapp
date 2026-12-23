package io.github.patrikstar.plaza.feature.auth.presentation.account

import io.github.patrikstar.plaza.core.presentation.ScreenDialog
import io.github.patrikstar.plaza.feature.auth.presentation.navigation.AccountIdentity

/** Who the user is, and the ways out: signing out and deleting the account. */
public data class AccountUiState(
    val isLoading: Boolean = true,
    val name: String = "",
    val email: String = "",
    /** Can be left, but there is no account to delete (ADR-040). */
    val isDemo: Boolean = false,
    /** `null` while it isn't known, e.g. offline. */
    val identity: AccountIdentity? = null,
)

public sealed interface AccountIntent {
    /** Asks first: opens [AccountDialog.ConfirmSignOut]. */
    public data object SignOutClicked : AccountIntent

    /** The confirm button of [AccountDialog.ConfirmSignOut]; closes the dialog. */
    public data object SignOutConfirmed : AccountIntent

    public data object DeleteAccountClicked : AccountIntent
}

public sealed interface AccountDialog : ScreenDialog.FeatureDialog {
    /** Signing out erases what the app keeps on the device (ADR-034); a demo has nothing to lose, but it starts over. */
    public data class ConfirmSignOut(val isDemo: Boolean) : AccountDialog
}

public sealed interface AccountEffect
