package io.github.patrikstar.plaza.feature.auth.domain

/**
 * What the app keeps on the device for the signed-in user, in every mini-app. The server has the original (ADR-034), so
 * it can be erased at sign-out. The app graph implements it: Auth knows no other feature (ADR-004).
 */
public fun interface LocalUserData {
    public suspend fun erase()
}
