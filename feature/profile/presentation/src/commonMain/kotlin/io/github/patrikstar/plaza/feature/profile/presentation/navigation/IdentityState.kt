package io.github.patrikstar.plaza.feature.profile.presentation.navigation

import kotlinx.coroutines.flow.Flow

/** Whether the bank knows who the user is. The app graph implements this with the identity check (ADR-004). */
public fun interface IdentityState {
    /** Emits nothing until it is known. */
    public fun observe(): Flow<ProfileIdentity>
}

public enum class ProfileIdentity {
    Unconfirmed,
    InReview,
    Confirmed,
}
