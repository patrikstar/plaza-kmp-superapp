package io.github.patrikstar.plaza.core.common.time

import kotlin.time.Clock
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZoneContext
import kotlinx.datetime.todayIn

/** Today's date where the user is. An interface, so tests pick the day. */
public fun interface Today {
    public operator fun invoke(): LocalDate

    public companion object {
        /** The device's time zone, read on every call: it changes when the user travels. */
        public val Device: Today = Today { Clock.System.todayIn(TimeZoneContext.System.currentTimeZone()) }
    }
}
