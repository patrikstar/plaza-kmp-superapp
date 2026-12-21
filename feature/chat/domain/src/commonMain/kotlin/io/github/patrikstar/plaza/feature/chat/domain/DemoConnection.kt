package io.github.patrikstar.plaza.feature.chat.domain

import kotlinx.coroutines.flow.StateFlow

/**
 * The simulated connection to the people on the other side (ADR-031): switched off, nothing is sent or received, which
 * shows the outbox at work. Goes away with the simulation. Always on after a restart.
 */
public interface DemoConnection {
    public val isOnline: StateFlow<Boolean>

    public fun setOnline(isOnline: Boolean)
}
