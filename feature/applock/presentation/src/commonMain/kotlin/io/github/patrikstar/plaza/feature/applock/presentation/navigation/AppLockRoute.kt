package io.github.patrikstar.plaza.feature.applock.presentation.navigation

import io.github.patrikstar.plaza.core.navigation.Route

/** The lock itself is not a route: it covers whatever is open. */
public sealed interface AppLockRoute : Route {
    /** Right after sign-in, over the screen it leads to. */
    public data object Offer : AppLockRoute

    /** Opened from the app's Settings. */
    public data object Settings : AppLockRoute

    public data class EnterPin(val goal: PinGoal) : AppLockRoute
}

public enum class PinGoal {
    Create,

    /** Asks for the current PIN first. */
    Change,

    /** Asks for the current PIN. */
    TurnOff,
}
