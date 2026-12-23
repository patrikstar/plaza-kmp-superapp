package io.github.patrikstar.plaza.feature.settings.presentation.navigation

/** Opens the settings of the PIN and biometrics. They are the app lock's, and the app graph knows it (ADR-004). */
public fun interface OpenAppLock {
    public fun open()
}
