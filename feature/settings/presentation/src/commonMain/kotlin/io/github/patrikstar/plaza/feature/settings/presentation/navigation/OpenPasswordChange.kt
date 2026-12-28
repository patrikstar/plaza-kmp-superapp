package io.github.patrikstar.plaza.feature.settings.presentation.navigation

/** Opens the screen for a new password. It is Auth's, and the app graph knows it (ADR-004). */
public fun interface OpenPasswordChange {
    public fun open()
}
