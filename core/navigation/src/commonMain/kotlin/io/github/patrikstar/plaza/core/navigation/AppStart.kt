package io.github.patrikstar.plaza.core.navigation

import kotlinx.coroutines.flow.StateFlow

/**
 * Chooses the first screen from what the device stores, once per process (ADR-028). The platform keeps its splash
 * screen and draws nothing until [isReady]; the app graph implements it, so the shell knows no feature.
 */
public interface AppStart {
    /** `true` once the [Navigator]'s back stack starts on the right screen. Never goes back to `false`. */
    public val isReady: StateFlow<Boolean>

    /** Reads what the choice needs and sets the back stack. Safe to call again (after a configuration change). */
    public suspend fun start()
}
