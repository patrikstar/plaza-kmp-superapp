package io.github.patrikstar.plaza.feature.auth.presentation.navigation

/** Opens Settings from the intro. Auth knows no other feature (ADR-004): the app graph implements this. */
public fun interface OpenAppSettings {
    public fun open()
}
