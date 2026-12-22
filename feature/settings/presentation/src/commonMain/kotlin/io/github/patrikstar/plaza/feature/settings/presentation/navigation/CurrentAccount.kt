package io.github.patrikstar.plaza.feature.settings.presentation.navigation

import kotlinx.coroutines.flow.Flow

/** Whose app it is now: Settings also opens from the intro. */
public enum class AccountKind {
    /** Nobody is signed in: nothing to sign out of or delete. */
    None,

    /** Can be left, but there is no account to delete. */
    Demo,
    Own,
}

/** Settings knows no other feature (ADR-004): the app graph implements this with Auth. */
public fun interface CurrentAccount {
    public fun observe(): Flow<AccountKind>
}
