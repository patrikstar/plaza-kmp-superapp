package io.github.patrikstar.plaza.feature.accounts.presentation.navigation

/** Opens the bank's main screen after an account was closed (ADR-047): Accounts doesn't know it, the app graph does. */
public fun interface OpenBank {
    public fun open()
}
