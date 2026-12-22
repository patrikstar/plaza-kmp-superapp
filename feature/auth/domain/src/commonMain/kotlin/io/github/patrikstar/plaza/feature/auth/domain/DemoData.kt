package io.github.patrikstar.plaza.feature.auth.domain

/**
 * Fills the mini-apps that keep their data only on the device, for the demo (ADR-040); the others get theirs from the
 * demo's server. The app graph implements it: Auth knows no other feature (ADR-004).
 */
public fun interface DemoData {
    /** Called when there is nothing on the device. Throws when it can't be written. */
    public suspend fun fill()
}
