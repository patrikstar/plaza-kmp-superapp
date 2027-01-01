package io.github.patrikstar.plaza.core.common.time

import kotlin.time.Clock
import kotlin.time.Instant

/** This moment by the device's clock. An interface, so tests pick it. */
public fun interface Now {
    public operator fun invoke(): Instant

    public companion object {
        public val Device: Now = Now { Clock.System.now() }
    }
}
