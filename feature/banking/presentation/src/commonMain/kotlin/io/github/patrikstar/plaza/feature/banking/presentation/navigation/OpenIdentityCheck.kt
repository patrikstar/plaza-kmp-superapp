package io.github.patrikstar.plaza.feature.banking.presentation.navigation

/**
 * Opens the identity check, which leads to the first account (ADR-037). Banking knows only its status (`feature:kyc:api`):
 * the app graph implements this.
 */
public fun interface OpenIdentityCheck {
    public fun open()
}
