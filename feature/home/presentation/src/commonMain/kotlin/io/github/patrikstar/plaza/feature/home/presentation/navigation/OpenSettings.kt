package io.github.patrikstar.plaza.feature.home.presentation.navigation

/**
 * Opens Settings from Home's app bar. Home knows no other feature (ADR-004, ADR-022): the app graph implements this,
 * as it does `PostSignInNavigation` for Auth.
 */
public fun interface OpenSettings {
    public fun open()
}
