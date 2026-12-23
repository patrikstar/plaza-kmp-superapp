package io.github.patrikstar.plaza.feature.auth.presentation.navigation

import kotlinx.coroutines.flow.Flow

/** Whether the bank knows who the user is. Auth knows no other feature (ADR-004): the app graph implements this. */
public fun interface IdentityState {
    /** Emits nothing until it is known. */
    public fun observe(): Flow<AccountIdentity>
}

public enum class AccountIdentity {
    Unconfirmed,
    InReview,
    Confirmed,
}
