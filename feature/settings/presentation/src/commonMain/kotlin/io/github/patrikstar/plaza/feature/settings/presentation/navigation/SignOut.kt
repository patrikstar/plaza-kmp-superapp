package io.github.patrikstar.plaza.feature.settings.presentation.navigation

/**
 * Ends the session, erases the user's data on the device and leaves the signed-in app. Settings knows no other feature
 * (ADR-004): the app graph implements this with Auth and decides where the user lands (sign-in).
 */
public fun interface SignOut {
    public suspend fun signOut()
}
