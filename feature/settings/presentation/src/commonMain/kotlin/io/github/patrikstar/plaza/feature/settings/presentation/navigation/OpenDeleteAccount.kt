package io.github.patrikstar.plaza.feature.settings.presentation.navigation

/** Opens the screen that deletes the account. It is Auth's, and the app graph knows it (ADR-004). */
public fun interface OpenDeleteAccount {
    public fun open()
}
