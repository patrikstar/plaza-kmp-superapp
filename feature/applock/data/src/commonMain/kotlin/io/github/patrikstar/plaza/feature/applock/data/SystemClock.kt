package io.github.patrikstar.plaza.feature.applock.data

import io.github.patrikstar.plaza.feature.applock.domain.DeviceClock
import kotlin.time.Clock
import kotlin.time.Duration
import kotlin.time.Instant

internal object SystemClock : DeviceClock {
    override fun uptime(): Duration = deviceUptime()

    override fun now(): Instant = Clock.System.now()
}

/** Not `TimeSource.Monotonic`: on Android it stands still while the device sleeps. */
internal expect fun deviceUptime(): Duration
