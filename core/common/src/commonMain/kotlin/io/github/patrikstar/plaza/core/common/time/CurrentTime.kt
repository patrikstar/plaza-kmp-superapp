package io.github.patrikstar.plaza.core.common.time

import kotlin.time.Clock
import kotlinx.datetime.LocalTime
import kotlinx.datetime.TimeZoneContext
import kotlinx.datetime.toLocalDateTime

/** The time on the user's clock. An interface, so tests pick the hour. */
public fun interface CurrentTime {
    public operator fun invoke(): LocalTime

    public companion object {
        /** The device's time zone, read on every call: it changes when the user travels. */
        public val Device: CurrentTime = CurrentTime {
            Clock.System.now().toLocalDateTime(TimeZoneContext.System.currentTimeZone()).time
        }
    }
}
