package io.github.patrikstar.plaza.server.app

import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset

/** Goes on from wherever it is moved to: what happens later must also have a later time. */
internal class MovableClock(moment: Instant = Instant.now()) : Clock() {

    @Volatile
    private var ahead: Duration = Duration.between(Instant.now(), moment)

    fun moveTo(moment: Instant) {
        ahead = Duration.between(Instant.now(), moment)
    }

    override fun instant(): Instant = Instant.now() + ahead

    override fun getZone(): ZoneId = ZoneOffset.UTC

    override fun withZone(zone: ZoneId): Clock = offset(system(zone), ahead)
}
