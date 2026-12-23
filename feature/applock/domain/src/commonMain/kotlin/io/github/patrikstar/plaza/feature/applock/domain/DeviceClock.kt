package io.github.patrikstar.plaza.feature.applock.domain

import kotlin.time.Duration
import kotlin.time.Instant

public interface DeviceClock {
    /** Since the device started. Runs while it sleeps, and the user can't change it. */
    public fun uptime(): Duration

    /** The wall clock. */
    public fun now(): Instant
}

/** When the user last did something, by both clocks: it must make sense after a restart of the device too. */
public data class ActionMark(val uptime: Duration, val at: Instant) {
    /**
     * How long ago that was. [uptime] alone starts over with the device, and the wall clock alone can be set back: the
     * longer time counts.
     */
    public fun age(clock: DeviceClock): Duration =
        maxOf(clock.uptime() - uptime, clock.now() - at, Duration.ZERO)
}
